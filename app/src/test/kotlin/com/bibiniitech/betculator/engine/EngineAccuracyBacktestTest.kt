package com.bibiniitech.betculator.engine

import com.bibiniitech.betculator.data.BetculatorRepository
import com.bibiniitech.betculator.data.SeedDataProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

class EngineAccuracyBacktestTest {

  private fun findFeedFile(): File? {
    val candidates = listOf(
      File("feed/betculator_feed.json"),
      File("../feed/betculator_feed.json"),
    )
    return candidates.firstOrNull { it.exists() && it.isFile }
  }

  private fun norm(s: String): String = s.lowercase(Locale.US).filter { it.isLetterOrDigit() }

  private fun deLeakRate(avg: Double, gamesAtVenue: Int, matchGoals: Int): Double {
    if (gamesAtVenue <= 2) return avg
    val total = avg * gamesAtVenue - matchGoals
    return (total / (gamesAtVenue - 1)).coerceIn(0.25, 3.80)
  }

  @Suppress("UNCHECKED_CAST")
  @Test
  fun evaluateEngineOnRealFinishedFeedResults() {
    val feedFile = findFeedFile() ?: return
    val root = MiniJson.parse(feedFile.readText(Charsets.UTF_8)) as Map<String, Any?>
    val teamsList = root["teams"] as List<Map<String, Any?>>
    val resultsList = root["recentResults"] as List<Map<String, Any?>>

    val leaguesById = SeedDataProvider.leagues.associate { it.id to it.toDomain() }
    val teamsByLeagueAndName = mutableMapOf<Pair<String, String>, TeamProfile>()

    for (t in teamsList) {
      val elo = (t["eloRating"] as? Number)?.toDouble() ?: 1650.0
      val hGf = (t["homeGf"] as? Number)?.toDouble() ?: 1.50
      val hGa = (t["homeGa"] as? Number)?.toDouble() ?: 1.00
      val aGf = (t["awayGf"] as? Number)?.toDouble() ?: 1.05
      val aGa = (t["awayGa"] as? Number)?.toDouble() ?: 1.30
      val rawStyle = (t["tacticalStyle"] as? String)?.trim().orEmpty()
      val style = if (rawStyle.isNotEmpty()) {
        runCatching { TacticalStyle.valueOf(rawStyle) }.getOrDefault(
          com.bibiniitech.betculator.data.remote.SportsApiSyncService.inferTacticalStyle(hGf, hGa, aGf, aGa, elo),
        )
      } else {
        com.bibiniitech.betculator.data.remote.SportsApiSyncService.inferTacticalStyle(hGf, hGa, aGf, aGa, elo)
      }
      val profile = TeamProfile(
        id = t["id"] as String,
        name = t["name"] as String,
        shortName = (t["shortName"] as? String) ?: "CLB",
        leagueId = t["leagueId"] as String,
        eloRating = elo,
        homeGoalsScoredPerGame = hGf,
        homeGoalsConcededPerGame = hGa,
        awayGoalsScoredPerGame = aGf,
        awayGoalsConcededPerGame = aGa,
        matchesPlayed = (t["matchesPlayed"] as? Number)?.toInt() ?: 14,
        tacticalStyle = style,
        formLast5 = (t["formLast5"] as? String) ?: "WDLWD",
      )
      teamsByLeagueAndName[profile.leagueId to norm(profile.name)] = profile
    }

    val rawRecords = mutableListOf<SettledPredictionRecord>()
    val deLeakedRecords = mutableListOf<SettledPredictionRecord>()
    var sumPredH = 0.0
    var sumPredD = 0.0
    var sumPredA = 0.0
    var sumPredGoals = 0.0
    var sumActGoals = 0.0
    val highlightMarkets = mutableMapOf<String, Int>()
    val highlightMarketHits = mutableMapOf<String, Int>()

    for (r in resultsList) {
      val lid = (r["leagueId"] as? String) ?: continue
      val hName = (r["homeTeamName"] as? String) ?: continue
      val aName = (r["awayTeamName"] as? String) ?: continue
      val hg = (r["homeGoals"] as? Number)?.toInt() ?: continue
      val ag = (r["awayGoals"] as? Number)?.toInt() ?: continue

      val home = teamsByLeagueAndName[lid to norm(hName)] ?: continue
      val away = teamsByLeagueAndName[lid to norm(aName)] ?: continue
      val league = leaguesById[lid] ?: continue

      // Standard evaluation
      val fcRaw = DixonColesEngine.forecastMatch(
        homeTeam = home,
        awayTeam = away,
        league = league,
        config = ModelAccuracyConfig(),
      )
      val wonRaw = BetculatorRepository.evaluateSelectionOutcome(
        selection = fcRaw.topRecommendation.selection,
        h = hg,
        a = ag,
        homeTeamName = home.name,
        awayTeamName = away.name,
      )
      rawRecords.add(
        SettledPredictionRecord(
          probHome = fcRaw.probHomeWin,
          probDraw = fcRaw.probDraw,
          probAway = fcRaw.probAwayWin,
          actualHomeGoals = hg,
          actualAwayGoals = ag,
          recommendedSelection = fcRaw.topRecommendation.selection,
          recommendedProb = fcRaw.topRecommendation.modelProbability,
          recommendedWon = wonRaw,
          leagueName = league.name,
          marketGroup = fcRaw.topRecommendation.marketGroup,
        ),
      )

      // Leave-one-out de-leaked evaluation (removes this match's goals from team averages)
      val hVenueGames = (home.matchesPlayed / 2).coerceAtLeast(3)
      val aVenueGames = (away.matchesPlayed / 2).coerceAtLeast(3)
      val homeDeLeaked = home.copy(
        homeGoalsScoredPerGame = deLeakRate(home.homeGoalsScoredPerGame, hVenueGames, hg),
        homeGoalsConcededPerGame = deLeakRate(home.homeGoalsConcededPerGame, hVenueGames, ag),
        matchesPlayed = (home.matchesPlayed - 1).coerceAtLeast(1),
      )
      val awayDeLeaked = away.copy(
        awayGoalsScoredPerGame = deLeakRate(away.awayGoalsScoredPerGame, aVenueGames, ag),
        awayGoalsConcededPerGame = deLeakRate(away.awayGoalsConcededPerGame, aVenueGames, hg),
        matchesPlayed = (away.matchesPlayed - 1).coerceAtLeast(1),
      )
      val fcLoo = DixonColesEngine.forecastMatch(
        homeTeam = homeDeLeaked,
        awayTeam = awayDeLeaked,
        league = league,
        config = ModelAccuracyConfig(),
      )
      val wonLoo = BetculatorRepository.evaluateSelectionOutcome(
        selection = fcLoo.topRecommendation.selection,
        h = hg,
        a = ag,
        homeTeamName = home.name,
        awayTeamName = away.name,
      )
      deLeakedRecords.add(
        SettledPredictionRecord(
          probHome = fcLoo.probHomeWin,
          probDraw = fcLoo.probDraw,
          probAway = fcLoo.probAwayWin,
          actualHomeGoals = hg,
          actualAwayGoals = ag,
          recommendedSelection = fcLoo.topRecommendation.selection,
          recommendedProb = fcLoo.topRecommendation.modelProbability,
          recommendedWon = wonLoo,
          leagueName = league.name,
          marketGroup = fcLoo.topRecommendation.marketGroup,
        ),
      )

      sumPredH += fcLoo.probHomeWin
      sumPredD += fcLoo.probDraw
      sumPredA += fcLoo.probAwayWin
      sumPredGoals += (fcLoo.lambdaHome + fcLoo.lambdaAway)
      sumActGoals += (hg + ag)
      val mg = fcLoo.topRecommendation.marketGroup
      highlightMarkets[mg] = (highlightMarkets[mg] ?: 0) + 1
      if (wonLoo) highlightMarketHits[mg] = (highlightMarketHits[mg] ?: 0) + 1
    }

    val rawSum = CalibrationCalculator.computeSummary(rawRecords)
    val looSum = CalibrationCalculator.computeSummary(deLeakedRecords)
    val n = deLeakedRecords.size.coerceAtLeast(1).toDouble()

    val report = buildString {
      appendLine("================ BACKTEST REPORT (N=${deLeakedRecords.size}) ================")
      appendLine(
        String.format(
          Locale.US,
          "STANDARD   | Brier=%.4f | RPS=%.4f | LogLoss=%.4f | Top1X2=%.1f%% | Highlight=%.1f%%",
          rawSum.brierScore,
          rawSum.rankedProbabilityScore,
          rawSum.logLoss,
          rawSum.top1X2HitRate * 100.0,
          rawSum.recommendedPickHitRate * 100.0,
        ),
      )
      appendLine(
        String.format(
          Locale.US,
          "DE-LEAKED  | Brier=%.4f | RPS=%.4f | LogLoss=%.4f | Top1X2=%.1f%% | Highlight=%.1f%%",
          looSum.brierScore,
          looSum.rankedProbabilityScore,
          looSum.logLoss,
          looSum.top1X2HitRate * 100.0,
          looSum.recommendedPickHitRate * 100.0,
        ),
      )
      appendLine(
        String.format(
          Locale.US,
          "AVG PROBS  | Pred H/D/A = %.1f%% / %.1f%% / %.1f%% | PredGoals=%.2f vs ActGoals=%.2f",
          (sumPredH / n) * 100.0,
          (sumPredD / n) * 100.0,
          (sumPredA / n) * 100.0,
          sumPredGoals / n,
          sumActGoals / n,
        ),
      )
      appendLine("BUCKETS (DE-LEAKED):")
      for (b in looSum.buckets) {
        appendLine(
          String.format(
            Locale.US,
            "  %-7s n=%3d | pred=%.1f%% vs obs=%.1f%%",
            b.label,
            b.count,
            b.avgPredictedProb * 100.0,
            b.observedHitRate * 100.0,
          ),
        )
      }
      appendLine("HIGHLIGHT MARKETS (DE-LEAKED):")
      for ((mg, cnt) in highlightMarkets.entries.sortedByDescending { it.value }) {
        val hits = highlightMarketHits[mg] ?: 0
        appendLine(String.format(Locale.US, "  %-16s n=%3d | hit=%.1f%%", mg, cnt, (hits.toDouble() / cnt) * 100.0))
      }
      appendLine("==================================================================")
    }
    println(report)
    assertTrue("Expected at least 100 matched feed results", deLeakedRecords.size >= 100)
    assertTrue("De-leaked Brier (${looSum.brierScore}) should stay below 0.68", looSum.brierScore < 0.68)
    assertTrue("De-leaked RPS (${looSum.rankedProbabilityScore}) should stay below 0.24", looSum.rankedProbabilityScore < 0.24)
    assertTrue("De-leaked Highlight hit rate (${looSum.recommendedPickHitRate}) should exceed 60%", looSum.recommendedPickHitRate > 0.60)
  }

  private class MiniJson(private val src: String) {
    private var i = 0

    companion object {
      fun parse(s: String): Any? = MiniJson(s).parseValue()
    }

    private fun skipWs() {
      while (i < src.length && src[i].isWhitespace()) i++
    }

    private fun parseValue(): Any? {
      skipWs()
      if (i >= src.length) return null
      return when (src[i]) {
        '{' -> parseObject()
        '[' -> parseArray()
        '"' -> parseString()
        't' -> { i += 4; true }
        'f' -> { i += 5; false }
        'n' -> { i += 4; null }
        else -> parseNumber()
      }
    }

    private fun parseObject(): Map<String, Any?> {
      i++ // '{'
      val map = LinkedHashMap<String, Any?>()
      skipWs()
      if (i < src.length && src[i] == '}') { i++; return map }
      while (i < src.length) {
        skipWs()
        val key = parseString()
        skipWs()
        if (i < src.length && src[i] == ':') i++
        map[key] = parseValue()
        skipWs()
        if (i < src.length && src[i] == ',') {
          i++
        } else {
          if (i < src.length && src[i] == '}') i++
          break
        }
      }
      return map
    }

    private fun parseArray(): List<Any?> {
      i++ // '['
      val list = ArrayList<Any?>()
      skipWs()
      if (i < src.length && src[i] == ']') { i++; return list }
      while (i < src.length) {
        list.add(parseValue())
        skipWs()
        if (i < src.length && src[i] == ',') {
          i++
        } else {
          if (i < src.length && src[i] == ']') i++
          break
        }
      }
      return list
    }

    private fun parseString(): String {
      i++ // '"'
      val sb = StringBuilder()
      while (i < src.length) {
        val c = src[i++]
        if (c == '"') break
        if (c == '\\' && i < src.length) {
          when (val esc = src[i++]) {
            '"', '\\', '/' -> sb.append(esc)
            'b' -> sb.append('\b')
            'f' -> sb.append('\u000C')
            'n' -> sb.append('\n')
            'r' -> sb.append('\r')
            't' -> sb.append('\t')
            'u' -> {
              val hex = src.substring(i, minOf(i + 4, src.length))
              i += 4
              sb.append(hex.toInt(16).toChar())
            }
            else -> sb.append(esc)
          }
        } else {
          sb.append(c)
        }
      }
      return sb.toString()
    }

    private fun parseNumber(): Number {
      val start = i
      while (i < src.length && src[i] in "-+0123456789.eE") i++
      val raw = src.substring(start, i)
      return if ('.' in raw || 'e' in raw || 'E' in raw) raw.toDouble() else raw.toLong()
    }
  }
}
