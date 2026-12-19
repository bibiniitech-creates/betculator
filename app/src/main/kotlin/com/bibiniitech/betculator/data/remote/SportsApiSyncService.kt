package com.bibiniitech.betculator.data.remote

import com.bibiniitech.betculator.data.local.FixtureEntity
import com.bibiniitech.betculator.data.local.TeamEntity
import com.bibiniitech.betculator.engine.H2HTrend
import com.bibiniitech.betculator.engine.MatchStakes
import com.bibiniitech.betculator.engine.TacticalStyle
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class ApiSyncResult(
  val success: Boolean,
  val provider: String,
  val teamsSynced: Int = 0,
  val fixturesSynced: Int = 0,
  val oddsUpdated: Int = 0,
  val autoSettledCount: Int = 0,
  val message: String,
)

data class FinishedMatchResult(
  val fixtureId: String?,
  val leagueId: String?,
  val homeTeamName: String,
  val awayTeamName: String,
  val homeGoals: Int,
  val awayGoals: Int,
  val utcDate: String = "",
)

data class LeagueBaselineUpdate(
  val leagueId: String,
  val avgHomeGoals: Double,
  val avgAwayGoals: Double,
)

data class FootballDataPayload(
  val teams: List<TeamEntity>,
  val fixtures: List<FixtureEntity>,
  val recentResults: List<FinishedMatchResult> = emptyList(),
  val leagueBaselines: List<LeagueBaselineUpdate> = emptyList(),
  val generatedAtUtc: String = "",
)

data class OddsSnapshot(
  val homeTeamName: String,
  val awayTeamName: String,
  val homeOdds: Double,
  val drawOdds: Double,
  val awayOdds: Double,
)

/**
 * Lightweight, zero-dependency HTTP sync client for free-tier football & odds APIs:
 * - football-data.org v4 (10 req/min, unlimited daily for top European leagues)
 * - API-Football v3 (100 req/day, covers 1,200+ leagues including Ghana Premier League id=570)
 * - The Odds API v4 (500 credits/month, pre-match 1X2 decimal odds)
 */
object SportsApiSyncService {

  private const val TIMEOUT_MS = 12_000

  suspend fun fetchFootballDataOrg(
    apiKey: String,
    competitionCode: String = "PL",
    targetLeagueId: String = "epl",
  ): Result<FootballDataPayload> = withContext(Dispatchers.IO) {
    runCatching {
      val headers = mapOf("X-Auth-Token" to apiKey)
      // 1. Fetch current standings to derive venue-split team attack/defense averages
      val standingsJson = getJson(
        "https://api.football-data.org/v4/competitions/$competitionCode/standings",
        headers,
      )
      val teamsMap = mutableMapOf<String, TeamEntity>()
      val standingsArr = standingsJson.optJSONArray("standings") ?: JSONArray()
      var homeTable: JSONArray? = null
      var awayTable: JSONArray? = null
      var totalTable: JSONArray? = null

      for (i in 0 until standingsArr.length()) {
        val obj = standingsArr.getJSONObject(i)
        when (obj.optString("type")) {
          "HOME" -> homeTable = obj.optJSONArray("table")
          "AWAY" -> awayTable = obj.optJSONArray("table")
          "TOTAL" -> totalTable = obj.optJSONArray("table")
        }
      }

      val homeStats = parseStandingTable(homeTable)
      val awayStats = parseStandingTable(awayTable)
      val totalRows = totalTable ?: JSONArray()

      for (i in 0 until totalRows.length()) {
        val row = totalRows.getJSONObject(i)
        val teamObj = row.getJSONObject("team")
        val remoteId = teamObj.getInt("id")
        val name = teamObj.optString("name", "Team $remoteId")
        val shortName = teamObj.optString("tla").ifBlank { name.take(3).uppercase(Locale.US) }
        val played = row.optInt("playedGames", 10).coerceAtLeast(1)
        val points = row.optInt("points", played)
        val ppg = points.toDouble() / played
        val estimatedElo = (1580.0 + (ppg * 165.0)).coerceIn(1450.0, 2020.0)
        val form = row.optString("form", "WDLWD").replace(",", "").takeLast(5).ifBlank { "WDLWD" }

        val hStat = homeStats[remoteId]
        val aStat = awayStats[remoteId]
        val totalGf = row.optDouble("goalsFor", played * 1.3) / played
        val totalGa = row.optDouble("goalsAgainst", played * 1.2) / played

        val hGf = hStat?.first ?: (totalGf * 1.12)
        val hGa = hStat?.second ?: (totalGa * 0.90)
        val aGf = aStat?.first ?: (totalGf * 0.88)
        val aGa = aStat?.second ?: (totalGa * 1.10)
        val inferredStyle = inferTacticalStyle(hGf, hGa, aGf, aGa, estimatedElo)

        val id = "${targetLeagueId}_fd_$remoteId"
        teamsMap[id] = TeamEntity(
          id = id,
          name = name,
          shortName = shortName,
          leagueId = targetLeagueId,
          eloRating = estimatedElo,
          homeGoalsScoredPerGame = hGf,
          homeGoalsConcededPerGame = hGa,
          awayGoalsScoredPerGame = aGf,
          awayGoalsConcededPerGame = aGa,
          homeXgFor = null,
          homeXgAgainst = null,
          awayXgFor = null,
          awayXgAgainst = null,
          matchesPlayed = played,
          tacticalStyleName = inferredStyle.name,
          badgeColorHex = paletteColorFor(name),
          formLast5 = form,
        )
      }

      // 2. Fetch upcoming scheduled matches
      val matchesJson = getJson(
        "https://api.football-data.org/v4/competitions/$competitionCode/matches?status=SCHEDULED",
        headers,
      )
      val matchesArr = matchesJson.optJSONArray("matches") ?: JSONArray()
      val fixtures = mutableListOf<FixtureEntity>()
      val limit = minOf(matchesArr.length(), 10)

      for (i in 0 until limit) {
        val m = matchesArr.getJSONObject(i)
        val matchId = m.getInt("id")
        val homeObj = m.getJSONObject("homeTeam")
        val awayObj = m.getJSONObject("awayTeam")
        val hId = "${targetLeagueId}_fd_${homeObj.getInt("id")}"
        val aId = "${targetLeagueId}_fd_${awayObj.getInt("id")}"
        if (!teamsMap.containsKey(hId) || !teamsMap.containsKey(aId)) continue

        val utcDate = m.optString("utcDate", "")
        val kickoff = formatIsoKickoff(utcDate)
        val kickoffMs = parseIsoEpochMs(utcDate)
        val md = m.optInt("matchday", 0)
        fixtures.add(
          FixtureEntity(
            id = "fd_${competitionCode}_$matchId",
            leagueId = targetLeagueId,
            homeTeamId = hId,
            awayTeamId = aId,
            kickoffLabel = kickoff,
            matchdayLabel = if (md > 0) "$competitionCode • MD $md" else "$competitionCode Live",
            homeOdds = null,
            drawOdds = null,
            awayOdds = null,
            over25Odds = null,
            under25Odds = null,
            bttsYesOdds = null,
            bttsNoOdds = null,
            openingHomeOdds = null,
            openingDrawOdds = null,
            openingAwayOdds = null,
            researchNote = "Synced live from football-data.org",
            kickoffEpochMs = kickoffMs,
            isSeeded = false,
          ),
        )
      }

      FootballDataPayload(teams = teamsMap.values.toList(), fixtures = fixtures)
    }
  }

  suspend fun fetchApiFootballFixtures(
    apiKey: String,
    leagueApiId: Int = 570, // 570 = Ghana Premier League; 39 = EPL
    targetLeagueId: String = "gpl",
  ): Result<FootballDataPayload> = withContext(Dispatchers.IO) {
    runCatching {
      val headers = mapOf("x-apisports-key" to apiKey)
      val json = getJson(
        "https://v3.football.api-sports.io/fixtures?league=$leagueApiId&next=10",
        headers,
      )
      val response = json.optJSONArray("response") ?: JSONArray()
      val teamsMap = mutableMapOf<String, TeamEntity>()
      val fixtures = mutableListOf<FixtureEntity>()

      for (i in 0 until response.length()) {
        val item = response.getJSONObject(i)
        val fixtureObj = item.getJSONObject("fixture")
        val leagueObj = item.getJSONObject("league")
        val teamsObj = item.getJSONObject("teams")
        val homeObj = teamsObj.getJSONObject("home")
        val awayObj = teamsObj.getJSONObject("away")

        val hApiId = homeObj.getInt("id")
        val aApiId = awayObj.getInt("id")
        val hName = homeObj.getString("name")
        val aName = awayObj.getString("name")
        val hId = "${targetLeagueId}_apif_$hApiId"
        val aId = "${targetLeagueId}_apif_$aApiId"

        teamsMap.putIfAbsent(
          hId,
          TeamEntity(
            id = hId,
            name = hName,
            shortName = hName.filter { it.isLetter() }.take(3).uppercase(Locale.US),
            leagueId = targetLeagueId,
            eloRating = if (targetLeagueId == "gpl") 1560.0 else 1760.0,
            homeGoalsScoredPerGame = 1.55,
            homeGoalsConcededPerGame = 0.85,
            awayGoalsScoredPerGame = 0.92,
            awayGoalsConcededPerGame = 1.25,
            homeXgFor = null,
            homeXgAgainst = null,
            awayXgFor = null,
            awayXgAgainst = null,
            matchesPlayed = 12,
            tacticalStyleName = TacticalStyle.COUNTER_ATTACK.name,
            badgeColorHex = paletteColorFor(hName),
            formLast5 = "WDWLD",
          ),
        )
        teamsMap.putIfAbsent(
          aId,
          TeamEntity(
            id = aId,
            name = aName,
            shortName = aName.filter { it.isLetter() }.take(3).uppercase(Locale.US),
            leagueId = targetLeagueId,
            eloRating = if (targetLeagueId == "gpl") 1545.0 else 1750.0,
            homeGoalsScoredPerGame = 1.48,
            homeGoalsConcededPerGame = 0.90,
            awayGoalsScoredPerGame = 0.88,
            awayGoalsConcededPerGame = 1.30,
            homeXgFor = null,
            homeXgAgainst = null,
            awayXgFor = null,
            awayXgAgainst = null,
            matchesPlayed = 12,
            tacticalStyleName = TacticalStyle.LOW_BLOCK.name,
            badgeColorHex = paletteColorFor(aName),
            formLast5 = "DWLDW",
          ),
        )

        val dateStr = fixtureObj.optString("date", "")
        val kickoff = formatIsoKickoff(dateStr)
        val kickoffMs = parseIsoEpochMs(dateStr)
        fixtures.add(
          FixtureEntity(
            id = "apif_${leagueApiId}_${fixtureObj.getInt("id")}",
            leagueId = targetLeagueId,
            homeTeamId = hId,
            awayTeamId = aId,
            kickoffLabel = kickoff,
            matchdayLabel = leagueObj.optString("round", "Live Fixture"),
            homeOdds = null,
            drawOdds = null,
            awayOdds = null,
            over25Odds = null,
            under25Odds = null,
            bttsYesOdds = null,
            bttsNoOdds = null,
            openingHomeOdds = null,
            openingDrawOdds = null,
            openingAwayOdds = null,
            researchNote = "Synced live from API-Football",
            kickoffEpochMs = kickoffMs,
            isSeeded = false,
          ),
        )
      }

      FootballDataPayload(teams = teamsMap.values.toList(), fixtures = fixtures)
    }
  }

  suspend fun fetchTheOddsApi1X2(
    apiKey: String,
    sportKey: String = "soccer_epl",
  ): Result<List<OddsSnapshot>> = withContext(Dispatchers.IO) {
    runCatching {
      val url = "https://api.the-odds-api.com/v4/sports/$sportKey/odds/" +
        "?apiKey=$apiKey&regions=eu&markets=h2h&oddsFormat=decimal"
      val arr = getJsonArray(url)
      val snapshots = mutableListOf<OddsSnapshot>()

      for (i in 0 until arr.length()) {
        val event = arr.getJSONObject(i)
        val homeName = event.optString("home_team")
        val awayName = event.optString("away_team")
        val bookmakers = event.optJSONArray("bookmakers") ?: continue

        var homeSum = 0.0
        var drawSum = 0.0
        var awaySum = 0.0
        var count = 0

        for (b in 0 until bookmakers.length()) {
          val markets = bookmakers.getJSONObject(b).optJSONArray("markets") ?: continue
          for (m in 0 until markets.length()) {
            val mkt = markets.getJSONObject(m)
            if (mkt.optString("key") != "h2h") continue
            val outcomes = mkt.optJSONArray("outcomes") ?: continue
            var h: Double? = null
            var d: Double? = null
            var a: Double? = null
            for (o in 0 until outcomes.length()) {
              val out = outcomes.getJSONObject(o)
              val outName = out.optString("name")
              val price = out.optDouble("price", 0.0)
              when {
                outName.equals(homeName, ignoreCase = true) -> h = price
                outName.equals(awayName, ignoreCase = true) -> a = price
                outName.equals("Draw", ignoreCase = true) -> d = price
              }
            }
            if (h != null && d != null && a != null) {
              homeSum += h
              drawSum += d
              awaySum += a
              count++
            }
          }
        }
        if (count > 0) {
          snapshots.add(
            OddsSnapshot(
              homeTeamName = homeName,
              awayTeamName = awayName,
              homeOdds = homeSum / count,
              drawOdds = drawSum / count,
              awayOdds = awaySum / count,
            ),
          )
        }
      }
      snapshots
    }
  }

  /**
   * Downloads a compact pre-computed JSON feed (e.g. published by GitHub Actions,
   * Supabase Storage, or Firebase) so unlimited users stay within free third-party API quotas.
   */
  suspend fun fetchSharedCacheFeed(feedUrl: String): Result<FootballDataPayload> = withContext(Dispatchers.IO) {
    runCatching {
      parseSharedCacheFeedJson(executeGet(feedUrl, emptyMap()))
    }
  }

  fun parseSharedCacheFeedJson(rawJson: String): FootballDataPayload {
    val root = JSONObject(rawJson)
    val teamsArr = root.optJSONArray("teams") ?: JSONArray()
    val fixturesArr = root.optJSONArray("fixtures") ?: JSONArray()
    val resultsArr = root.optJSONArray("recentResults") ?: JSONArray()

    val teams = mutableListOf<TeamEntity>()
    for (i in 0 until teamsArr.length()) {
      val t = teamsArr.getJSONObject(i)
      val name = t.optString("name", "Club")
      val hGf = t.optDouble("homeGf", 1.50)
      val hGa = t.optDouble("homeGa", 1.00)
      val aGf = t.optDouble("awayGf", 1.05)
      val aGa = t.optDouble("awayGa", 1.30)
      val elo = t.optDouble("eloRating", 1650.0)
      val rawStyle = t.optString("tacticalStyle", "").trim()
      val styleName = if (rawStyle.isNotEmpty() && runCatching { TacticalStyle.valueOf(rawStyle) }.isSuccess) {
        rawStyle
      } else {
        inferTacticalStyle(hGf, hGa, aGf, aGa, elo).name
      }
      teams.add(
        TeamEntity(
          id = t.getString("id"),
          name = name,
          shortName = t.optString("shortName", name.take(3).uppercase(Locale.US)),
          leagueId = t.getString("leagueId"),
          eloRating = elo,
          homeGoalsScoredPerGame = hGf,
          homeGoalsConcededPerGame = hGa,
          awayGoalsScoredPerGame = aGf,
          awayGoalsConcededPerGame = aGa,
          homeXgFor = t.optDouble("homeXgFor").takeIf { !it.isNaN() && it > 0.0 },
          homeXgAgainst = t.optDouble("homeXgAgainst").takeIf { !it.isNaN() && it > 0.0 },
          awayXgFor = t.optDouble("awayXgFor").takeIf { !it.isNaN() && it > 0.0 },
          awayXgAgainst = t.optDouble("awayXgAgainst").takeIf { !it.isNaN() && it > 0.0 },
          matchesPlayed = t.optInt("matchesPlayed", 14),
          tacticalStyleName = styleName,
          badgeColorHex = paletteColorFor(name),
          formLast5 = t.optString("formLast5", "WDLWD"),
        ),
      )
    }

    val fixtures = mutableListOf<FixtureEntity>()
    for (i in 0 until fixturesArr.length()) {
      val f = fixturesArr.getJSONObject(i)
      val rawDate = f.optString("utcDate", "")
      val kickoff = f.optString("kickoffLabel").ifBlank { formatIsoKickoff(rawDate) }
      val kickoffMs = parseIsoEpochMs(rawDate)
      fixtures.add(
        FixtureEntity(
          id = f.getString("id"),
          leagueId = f.getString("leagueId"),
          homeTeamId = f.getString("homeTeamId"),
          awayTeamId = f.getString("awayTeamId"),
          kickoffLabel = kickoff,
          matchdayLabel = f.optString("matchdayLabel", "Live Feed"),
          homeOdds = f.optDouble("homeOdds").takeIf { !it.isNaN() && it > 1.01 },
          drawOdds = f.optDouble("drawOdds").takeIf { !it.isNaN() && it > 1.01 },
          awayOdds = f.optDouble("awayOdds").takeIf { !it.isNaN() && it > 1.01 },
          over25Odds = f.optDouble("over25Odds").takeIf { !it.isNaN() && it > 1.01 },
          under25Odds = f.optDouble("under25Odds").takeIf { !it.isNaN() && it > 1.01 },
          bttsYesOdds = f.optDouble("bttsYesOdds").takeIf { !it.isNaN() && it > 1.01 },
          bttsNoOdds = f.optDouble("bttsNoOdds").takeIf { !it.isNaN() && it > 1.01 },
          openingHomeOdds = f.optDouble("openingHomeOdds").takeIf { !it.isNaN() && it > 1.01 },
          openingDrawOdds = f.optDouble("openingDrawOdds").takeIf { !it.isNaN() && it > 1.01 },
          openingAwayOdds = f.optDouble("openingAwayOdds").takeIf { !it.isNaN() && it > 1.01 },
          stakesName = f.optString("stakesName", MatchStakes.STANDARD.name),
          homeStrikerOut = f.optBoolean("homeStrikerOut", false),
          homePlaymakerOut = f.optBoolean("homePlaymakerOut", false),
          homeDefenderOrGkOut = f.optBoolean("homeDefenderOrGkOut", false),
          awayStrikerOut = f.optBoolean("awayStrikerOut", false),
          awayPlaymakerOut = f.optBoolean("awayPlaymakerOut", false),
          awayDefenderOrGkOut = f.optBoolean("awayDefenderOrGkOut", false),
          homeRestDays = f.optInt("homeRestDays", 6).coerceIn(2, 10),
          awayRestDays = f.optInt("awayRestDays", 6).coerceIn(2, 10),
          homeFixtureSandwich = f.optBoolean("homeFixtureSandwich", false),
          awayFixtureSandwich = f.optBoolean("awayFixtureSandwich", false),
          awayLongTravel = f.optBoolean("awayLongTravel", false),
          h2hTrendName = f.optString("h2hTrendName", H2HTrend.BALANCED.name),
          strictReferee = f.optBoolean("strictReferee", false),
          researchNote = f.optString("researchNote", "Synced from shared cache feed"),
          kickoffEpochMs = kickoffMs,
          isSeeded = false,
        ),
      )
    }

    val recentResults = mutableListOf<FinishedMatchResult>()
    for (i in 0 until resultsArr.length()) {
      val r = resultsArr.getJSONObject(i)
      val hName = r.optString("homeTeamName")
      val aName = r.optString("awayTeamName")
      if (hName.isBlank() || aName.isBlank()) continue
      if (!r.has("homeGoals") || !r.has("awayGoals")) continue
      recentResults.add(
        FinishedMatchResult(
          fixtureId = r.optString("fixtureId").ifBlank { null },
          leagueId = r.optString("leagueId").ifBlank { null },
          homeTeamName = hName,
          awayTeamName = aName,
          homeGoals = r.getInt("homeGoals"),
          awayGoals = r.getInt("awayGoals"),
          utcDate = r.optString("utcDate", ""),
        ),
      )
    }

    val leagueBaselines = mutableListOf<LeagueBaselineUpdate>()
    val baselinesObj = root.optJSONObject("leagueBaselines")
    if (baselinesObj != null) {
      val keys = baselinesObj.keys()
      while (keys.hasNext()) {
        val lid = keys.next()
        val entry = baselinesObj.optJSONObject(lid) ?: continue
        val avgH = entry.optDouble("avgHomeGoals", Double.NaN)
        val avgA = entry.optDouble("avgAwayGoals", Double.NaN)
        if (!avgH.isNaN() && !avgA.isNaN() && avgH in 0.70..2.80 && avgA in 0.50..2.40) {
          leagueBaselines.add(LeagueBaselineUpdate(lid, avgH, avgA))
        }
      }
    }

    return FootballDataPayload(
      teams = teams,
      fixtures = fixtures,
      recentResults = recentResults,
      leagueBaselines = leagueBaselines,
      generatedAtUtc = root.optString("generatedAtUtc", ""),
    )
  }

  fun inferTacticalStyle(
    homeGf: Double,
    homeGa: Double,
    awayGf: Double,
    awayGa: Double,
    eloRating: Double,
  ): TacticalStyle {
    val avgGf = (homeGf + awayGf) / 2.0
    val avgGa = (homeGa + awayGa) / 2.0
    val awayToHomeAttack = awayGf / homeGf.coerceAtLeast(0.45)
    return when {
      avgGf >= 1.65 && avgGa >= 1.35 -> TacticalStyle.HIGH_PRESS
      avgGf <= 1.15 && avgGa <= 1.15 -> TacticalStyle.LOW_BLOCK
      awayToHomeAttack >= 0.88 && eloRating < 1820.0 -> TacticalStyle.COUNTER_ATTACK
      homeGf >= 1.65 && homeGa <= 0.95 && eloRating < 1850.0 -> TacticalStyle.DIRECT_SET_PIECE
      eloRating >= 1780.0 && avgGf >= 1.50 -> TacticalStyle.POSSESSION
      avgGa <= 1.10 -> TacticalStyle.LOW_BLOCK
      else -> TacticalStyle.COUNTER_ATTACK
    }
  }

  private fun parseStandingTable(table: JSONArray?): Map<Int, Pair<Double, Double>> {
    if (table == null) return emptyMap()
    val map = mutableMapOf<Int, Pair<Double, Double>>()
    for (i in 0 until table.length()) {
      val row = table.getJSONObject(i)
      val id = row.getJSONObject("team").getInt("id")
      val played = row.optInt("playedGames", 1).coerceAtLeast(1)
      val gf = row.optDouble("goalsFor", 1.2 * played) / played
      val ga = row.optDouble("goalsAgainst", 1.1 * played) / played
      map[id] = Pair(gf.coerceIn(0.3, 3.8), ga.coerceIn(0.3, 3.5))
    }
    return map
  }

  private fun getJson(urlStr: String, headers: Map<String, String> = emptyMap()): JSONObject {
    return JSONObject(executeGet(urlStr, headers))
  }

  private fun getJsonArray(urlStr: String, headers: Map<String, String> = emptyMap()): JSONArray {
    return JSONArray(executeGet(urlStr, headers))
  }

  private fun executeGet(urlStr: String, headers: Map<String, String>): String {
    val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
      requestMethod = "GET"
      connectTimeout = TIMEOUT_MS
      readTimeout = TIMEOUT_MS
      setRequestProperty("Accept", "application/json")
      headers.forEach { (k, v) -> setRequestProperty(k, v) }
    }
    return try {
      val code = conn.responseCode
      val stream = if (code in 200..299) conn.inputStream else conn.errorStream
      val body = stream?.let { BufferedReader(InputStreamReader(it)).use { br -> br.readText() } } ?: ""
      if (code !in 200..299) {
        throw IllegalStateException("HTTP $code: ${body.take(180)}")
      }
      body
    } finally {
      conn.disconnect()
    }
  }

  fun parseIsoEpochMs(isoDate: String): Long {
    if (isoDate.isBlank()) return 0L
    return runCatching {
      OffsetDateTime.parse(isoDate).toInstant().toEpochMilli()
    }.getOrDefault(0L)
  }

  private fun formatIsoKickoff(isoDate: String): String {
    if (isoDate.isBlank()) return "Upcoming"
    return runCatching {
      val localDt = OffsetDateTime.parse(isoDate).atZoneSameInstant(ZoneId.systemDefault())
      localDt.format(DateTimeFormatter.ofPattern("EEE • MM-dd HH:mm", Locale.US))
    }.getOrElse {
      if (isoDate.length >= 16) "${isoDate.substring(5, 10)} • ${isoDate.substring(11, 16)}" else "Upcoming"
    }
  }

  private fun paletteColorFor(name: String): Long {
    val palette = listOf(
      0xFF10B981,
      0xFF3B82F6,
      0xFFEF4444,
      0xFFF59E0B,
      0xFF8B5CF6,
      0xFF06B6D4,
      0xFFEC4899,
    )
    return palette[kotlin.math.abs(name.hashCode()) % palette.size]
  }
}
