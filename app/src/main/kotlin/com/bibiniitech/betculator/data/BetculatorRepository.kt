package com.bibiniitech.betculator.data

import android.content.Context
import com.bibiniitech.betculator.data.local.BetculatorDatabase
import com.bibiniitech.betculator.data.local.FixtureEntity
import com.bibiniitech.betculator.data.local.LeagueEntity
import com.bibiniitech.betculator.data.local.PredictionLogEntity
import com.bibiniitech.betculator.data.local.SlipLegEntity
import com.bibiniitech.betculator.data.local.TeamEntity
import com.bibiniitech.betculator.data.remote.ApiSyncResult
import com.bibiniitech.betculator.data.remote.AutoSettleMatcher
import com.bibiniitech.betculator.data.remote.FinishedMatchResult
import com.bibiniitech.betculator.data.remote.SportsApiSyncService
import com.bibiniitech.betculator.engine.DixonColesEngine
import com.bibiniitech.betculator.engine.MatchForecast
import com.bibiniitech.betculator.engine.SlipLeg
import com.bibiniitech.betculator.engine.SlipSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class BetculatorRepository(context: Context) {

  private val appContext = context.applicationContext
  private val db = BetculatorDatabase.getInstance(appContext)
  private val dao = db.dao()
  val preferencesStore = PreferencesStore(appContext)

  val leaguesFlow: Flow<List<LeagueEntity>> = dao.observeLeagues()
  val teamsFlow: Flow<List<TeamEntity>> = dao.observeTeams()
  val fixturesFlow: Flow<List<FixtureEntity>> = dao.observeFixtures()
  val predictionLogsFlow: Flow<List<PredictionLogEntity>> = dao.observePredictionLogs()
  val slipLegsFlow: Flow<List<SlipLeg>> = dao.observeSlipLegs().map { entities ->
    entities.map {
      SlipLeg(
        id = it.id,
        matchLabel = it.matchLabel,
        leagueName = it.leagueName,
        selection = it.selection,
        modelProbability = it.modelProbability,
        decimalOdds = it.decimalOdds,
      )
    }
  }
  val preferencesFlow: StateFlow<AppPreferences> = preferencesStore.state

  suspend fun ensureSeeded() {
    val existingLeagues = dao.countLeagues()
    val seedVersion = preferencesStore.getSeedVersion()
    if (existingLeagues == 0) {
      val now = System.currentTimeMillis()
      dao.upsertLeagues(SeedDataProvider.leagues)
      dao.upsertTeams(SeedDataProvider.teams)
      dao.upsertFixtures(SeedDataProvider.fixtures)
      dao.insertPredictionLogs(SeedDataProvider.initialPredictionLogs(now))
      preferencesStore.setSeedVersion(SeedDataProvider.CURRENT_SEED_VERSION)
    } else if (seedVersion < SeedDataProvider.CURRENT_SEED_VERSION || existingLeagues < SeedDataProvider.leagues.size) {
      dao.upsertLeagues(SeedDataProvider.leagues)
      dao.insertTeamsIgnore(SeedDataProvider.teams)
      dao.insertFixturesIgnore(SeedDataProvider.fixtures)
      preferencesStore.setSeedVersion(SeedDataProvider.CURRENT_SEED_VERSION)
    }
  }

  suspend fun toggleWatchlist(fixtureId: String, currentlyWatchlisted: Boolean) {
    dao.setWatchlisted(fixtureId, !currentlyWatchlisted)
  }

  // --- Persistent Slip Lab ---

  suspend fun toggleSlipLeg(leg: SlipLeg): Boolean {
    val existing = dao.getSlipLegsSnapshot()
    return if (existing.any { it.id == leg.id }) {
      dao.deleteSlipLeg(leg.id)
      false
    } else {
      // Replace any existing leg on the same match to avoid correlated same-game distortion
      dao.deleteSlipLegsByMatch(leg.matchLabel)
      dao.upsertSlipLeg(
        SlipLegEntity(
          id = leg.id,
          matchLabel = leg.matchLabel,
          leagueName = leg.leagueName,
          selection = leg.selection,
          modelProbability = leg.modelProbability,
          decimalOdds = leg.decimalOdds,
        ),
      )
      true
    }
  }

  suspend fun removeSlipLeg(legId: String) {
    dao.deleteSlipLeg(legId)
  }

  suspend fun clearSlip() {
    dao.clearSlipLegs()
  }

  suspend fun logFullSlip(summary: SlipSummary): Long {
    val distinctLeagues = summary.legs.map { it.leagueName }.distinct()
    val leagueHeader = if (distinctLeagues.size == 1) {
      "Slip • ${distinctLeagues.first()}"
    } else {
      "Slip (${summary.legs.size} Legs • ${distinctLeagues.take(2).joinToString(", ")}${if (distinctLeagues.size > 2) " +${distinctLeagues.size - 2}" else ""})"
    }
    val title = summary.legs.joinToString(" + ") { it.matchLabel }.take(96)
    val selection = summary.legs.joinToString(" | ") { "[${it.leagueName}] ${it.matchLabel}: ${it.selection}" }
    val entity = PredictionLogEntity(
      fixtureId = null,
      leagueName = leagueHeader,
      homeTeamId = "slip_home",
      awayTeamId = "slip_away",
      homeTeamName = title,
      awayTeamName = "${summary.legs.size}-Leg Accumulator",
      createdAtMillis = System.currentTimeMillis(),
      lambdaHome = 0.0,
      lambdaAway = 0.0,
      probHome = summary.combinedModelProb,
      probDraw = 0.0,
      probAway = (1.0 - summary.combinedModelProb).coerceIn(0.0, 1.0),
      probOver25 = 0.0,
      probBttsYes = 0.0,
      recommendedMarket = "Slip",
      recommendedSelection = selection,
      recommendedProb = summary.combinedModelProb,
      recommendedOdds = summary.combinedBookmakerOdds ?: summary.combinedFairOdds,
      edgePct = summary.combinedEvPct,
      confidenceScore = (summary.combinedModelProb * 100.0).toInt().coerceIn(10, 99),
      volatilityLabel = summary.riskTier.label,
      isSettled = false,
    )
    return dao.insertPredictionLog(entity)
  }

  suspend fun logPointInTimePrediction(
    fixtureId: String?,
    forecast: MatchForecast,
  ): Long {
    val rec = forecast.topRecommendation
    val entity = PredictionLogEntity(
      fixtureId = fixtureId,
      leagueName = forecast.league.name,
      homeTeamId = forecast.homeTeam.id,
      awayTeamId = forecast.awayTeam.id,
      homeTeamName = forecast.homeTeam.name,
      awayTeamName = forecast.awayTeam.name,
      createdAtMillis = System.currentTimeMillis(),
      lambdaHome = forecast.lambdaHome,
      lambdaAway = forecast.lambdaAway,
      probHome = forecast.probHomeWin,
      probDraw = forecast.probDraw,
      probAway = forecast.probAwayWin,
      probOver25 = forecast.probOver25,
      probBttsYes = forecast.probBttsYes,
      recommendedMarket = rec.marketGroup,
      recommendedSelection = rec.selection,
      recommendedProb = rec.modelProbability,
      recommendedOdds = rec.decimalOdds,
      edgePct = rec.edgePct,
      confidenceScore = forecast.volatility.confidenceScore,
      volatilityLabel = forecast.volatility.level.label,
      isSettled = false,
    )
    return dao.insertPredictionLog(entity)
  }

  /**
   * Settles a logged prediction with actual full-time scoreline, determines whether the
   * recommended pick won, and updates both teams' Dynamic Elo ratings in Room!
   */
  suspend fun settlePrediction(
    log: PredictionLogEntity,
    actualHomeGoals: Int,
    actualAwayGoals: Int,
  ) {
    val won = evaluateSelectionOutcome(
      selection = log.recommendedSelection,
      h = actualHomeGoals,
      a = actualAwayGoals,
      homeTeamName = log.homeTeamName,
      awayTeamName = log.awayTeamName,
    )
    dao.settlePredictionLog(
      logId = log.id,
      homeGoals = actualHomeGoals,
      awayGoals = actualAwayGoals,
      recommendedWon = won,
    )

    val homeTeam = dao.getTeamById(log.homeTeamId)
    val awayTeam = dao.getTeamById(log.awayTeamId)
    if (homeTeam != null && awayTeam != null) {
      val leagues = dao.getLeaguesSnapshot()
      val homeAdv = leagues.firstOrNull { it.id == homeTeam.leagueId }?.eloHomeAdvantage ?: 65.0
      val (newHomeElo, newAwayElo) = DixonColesEngine.updateEloRatings(
        homeElo = homeTeam.eloRating,
        awayElo = awayTeam.eloRating,
        homeGoals = actualHomeGoals,
        awayGoals = actualAwayGoals,
        homeAdvantage = homeAdv,
      )
      val alpha = 0.14
      val updatedHomeGf = ((1.0 - alpha) * homeTeam.homeGoalsScoredPerGame + alpha * actualHomeGoals).coerceIn(0.25, 4.2)
      val updatedHomeGa = ((1.0 - alpha) * homeTeam.homeGoalsConcededPerGame + alpha * actualAwayGoals).coerceIn(0.25, 3.8)
      val updatedAwayGf = ((1.0 - alpha) * awayTeam.awayGoalsScoredPerGame + alpha * actualAwayGoals).coerceIn(0.25, 4.0)
      val updatedAwayGa = ((1.0 - alpha) * awayTeam.awayGoalsConcededPerGame + alpha * actualHomeGoals).coerceIn(0.25, 4.0)

      dao.updateHomeTeamAfterMatch(homeTeam.id, newHomeElo, updatedHomeGf, updatedHomeGa)
      dao.updateAwayTeamAfterMatch(awayTeam.id, newAwayElo, updatedAwayGf, updatedAwayGa)
    }
  }

  suspend fun deletePredictionLog(logId: Long) {
    dao.deletePredictionLog(logId)
  }

  suspend fun addCustomTeam(team: TeamEntity) {
    dao.upsertTeams(listOf(team))
  }

  suspend fun getLeaguesSnapshot(): List<LeagueEntity> = dao.getLeaguesSnapshot()
  suspend fun getTeamsSnapshot(): List<TeamEntity> = dao.getTeamsSnapshot()
  suspend fun getFixturesSnapshot(): List<FixtureEntity> = dao.getFixturesSnapshot()
  suspend fun countRealSettledLogs(): Int = dao.countRealSettledLogs()

  suspend fun syncSharedCacheFeed(feedUrl: String): ApiSyncResult = withContext(Dispatchers.IO) {
    val cleanUrl = feedUrl.trim()
    if (!cleanUrl.startsWith("https://")) {
      return@withContext ApiSyncResult(false, "Shared Cache Feed", message = "Enter a valid HTTPS URL (https://...) to your betculator_feed.json.")
    }
    val res = SportsApiSyncService.fetchSharedCacheFeed(cleanUrl)
    res.fold(
      onSuccess = { payload ->
        runCatching {
          for (lb in payload.leagueBaselines) {
            dao.updateLeagueGoalBaselines(lb.leagueId, lb.avgHomeGoals, lb.avgAwayGoals)
          }
          if (payload.teams.isNotEmpty()) dao.upsertTeams(payload.teams)
          if (payload.fixtures.isNotEmpty()) {
            upsertFixturesPreservingWatchlist(payload.fixtures)
            updatePendingLogClosingOdds(payload.fixtures)
          }
          pruneExpiredLiveFixtures()
          if (payload.generatedAtUtc.isNotBlank()) {
            preferencesStore.setFeedGeneratedAtUtc(payload.generatedAtUtc)
          }
          val autoLoggedCount = autoLogLiveFixtures(payload.fixtures)
          val settledPendingCount = autoSettlePendingLogs(payload.recentResults)
          val backfilledResultsCount = autoRecordAndSettleRecentResults(payload.recentResults)
          val totalSettled = settledPendingCount + backfilledResultsCount
          if (autoLoggedCount > 0 || totalSettled > 0) {
            dao.deleteSeededPredictionLogs()
          }
          val settledNote = if (totalSettled > 0) " • Settled $totalSettled" else ""
          val status = "Shared feed synced: ${payload.fixtures.size} matches$settledNote (${nowClock()})"
          preferencesStore.setLastSyncStatus(status)
          ApiSyncResult(
            success = true,
            provider = "Shared Cache Feed",
            teamsSynced = payload.teams.size,
            fixturesSynced = payload.fixtures.size,
            autoSettledCount = totalSettled,
            message = "Loaded ${payload.teams.size} teams & ${payload.fixtures.size} matches$settledNote.",
          )
        }.getOrElse { err ->
          ApiSyncResult(false, "Shared Cache Feed", message = "Feed processing failed: ${err.message}")
        }
      },
      onFailure = { err ->
        ApiSyncResult(false, "Shared Cache Feed", message = "Feed sync failed: ${err.message}")
      },
    )
  }

  suspend fun autoSettlePendingLogs(results: List<FinishedMatchResult>): Int = withContext(Dispatchers.Default) {
    if (results.isEmpty()) return@withContext 0
    val pendingLogs = dao.getPendingPredictionLogs()
    if (pendingLogs.isEmpty()) return@withContext 0

    // Pre-index results by exact fixtureId and normalized names for O(1)/fast lookup
    val resultsById = results.mapNotNull { r -> r.fixtureId?.let { it to r } }.toMap()
    val normalizedResults = results.map { r ->
      Triple(AutoSettleMatcher.normalize(r.homeTeamName), AutoSettleMatcher.normalize(r.awayTeamName), r)
    }

    var settled = 0
    for (log in pendingLogs) {
      val exact = log.fixtureId?.let { resultsById[it] }
      val match = exact ?: run {
        val lh = AutoSettleMatcher.normalize(log.homeTeamName)
        val la = AutoSettleMatcher.normalize(log.awayTeamName)
        normalizedResults.firstOrNull { (rh, ra, _) ->
          AutoSettleMatcher.normalizedMatch(lh, rh) && AutoSettleMatcher.normalizedMatch(la, ra)
        }?.third
      } ?: continue
      settlePrediction(log, match.homeGoals, match.awayGoals)
      settled++
    }
    settled
  }

  /**
   * Automatically records synced live fixtures as point-in-time PENDING predictions
   * (deduplicated by fixtureId) so Stats always tracks all predicted matches to date
   * and auto-settles them once full-time results arrive.
   */
  suspend fun autoLogLiveFixtures(fixtures: List<FixtureEntity>): Int = withContext(Dispatchers.Default) {
    if (fixtures.isEmpty()) return@withContext 0
    val existingFixtureIds = dao.getLoggedFixtureIds().toMutableSet()
    val leagues = dao.getLeaguesSnapshot().associateBy { it.id }
    val teams = dao.getTeamsSnapshot().associateBy { it.id }
    val accuracyConfig = preferencesStore.state.value.toAccuracyConfig()
    val nowMs = System.currentTimeMillis()
    val newLogs = mutableListOf<PredictionLogEntity>()

    for (fx in fixtures) {
      if (fx.isSeeded || fx.id in existingFixtureIds) continue
      val home = teams[fx.homeTeamId] ?: continue
      val away = teams[fx.awayTeamId] ?: continue
      val league = leagues[fx.leagueId] ?: continue
      val fc = DixonColesEngine.forecastMatch(
        homeTeam = home.toDomain(),
        awayTeam = away.toDomain(),
        league = league.toDomain(),
        context = fx.toDefaultContext(),
        odds = fx.toOddsInput(),
        config = accuracyConfig,
      )
      val rec = fc.topRecommendation
      val matchTimeMs = if (fx.kickoffEpochMs > 0L) fx.kickoffEpochMs else nowMs
      newLogs.add(
        PredictionLogEntity(
          fixtureId = fx.id,
          leagueName = fc.league.name,
          homeTeamId = fc.homeTeam.id,
          awayTeamId = fc.awayTeam.id,
          homeTeamName = fc.homeTeam.name,
          awayTeamName = fc.awayTeam.name,
          createdAtMillis = matchTimeMs,
          lambdaHome = fc.lambdaHome,
          lambdaAway = fc.lambdaAway,
          probHome = fc.probHomeWin,
          probDraw = fc.probDraw,
          probAway = fc.probAwayWin,
          probOver25 = fc.probOver25,
          probBttsYes = fc.probBttsYes,
          recommendedMarket = rec.marketGroup,
          recommendedSelection = rec.selection,
          recommendedProb = rec.modelProbability,
          recommendedOdds = rec.decimalOdds,
          edgePct = rec.edgePct,
          confidenceScore = fc.volatility.confidenceScore,
          volatilityLabel = fc.volatility.level.label,
          isSettled = false,
          isSeeded = false,
        ),
      )
      existingFixtureIds.add(fx.id)
    }

    if (newLogs.isNotEmpty()) {
      dao.insertPredictionLogs(newLogs)
      dao.deleteSeededPredictionLogs()
    }
    newLogs.size
  }

  /**
   * Evaluates and settles played matches from the past 10 days present in recentResults
   * that were not yet logged prior to kickoff, ensuring Stats & Hit Rate reflect all
   * recently completed matches across synced leagues.
   */
  suspend fun autoRecordAndSettleRecentResults(results: List<FinishedMatchResult>): Int = withContext(Dispatchers.Default) {
    if (results.isEmpty()) return@withContext 0
    val nowMs = System.currentTimeMillis()
    val tenDaysAgoMs = nowMs - 10L * 86_400_000L

    val existingLogs = dao.getAllPredictionLogsSnapshot()
    val existingFixtureIds = existingLogs.mapNotNull { it.fixtureId }.toMutableSet()
    val existingNormalizedPairs = existingLogs
      .filter { !it.isSeeded }
      .map { log ->
        Triple(
          AutoSettleMatcher.normalize(log.homeTeamName),
          AutoSettleMatcher.normalize(log.awayTeamName),
          log.createdAtMillis,
        )
      }
      .toMutableList()

    val leagues = dao.getLeaguesSnapshot().associateBy { it.id }
    val allTeams = dao.getTeamsSnapshot()
    val normalizedTeams = allTeams.map { it to AutoSettleMatcher.normalize(it.name) }
    val normalizedByLeague = normalizedTeams.groupBy { it.first.leagueId }
    val exactTeamByLeagueAndNorm = normalizedTeams.associate { (t, n) -> (t.leagueId to n) to t }
    val exactTeamByNorm = normalizedTeams.associate { (t, n) -> n to t }

    fun resolveTeam(leagueId: String, rawName: String): TeamEntity? {
      val norm = AutoSettleMatcher.normalize(rawName)
      if (norm.isBlank()) return null
      exactTeamByLeagueAndNorm[leagueId to norm]?.let { return it }
      normalizedByLeague[leagueId]?.firstOrNull { (_, tn) ->
        AutoSettleMatcher.normalizedMatch(tn, norm)
      }?.first?.let { return it }
      exactTeamByNorm[norm]?.let { return it }
      return normalizedTeams.firstOrNull { (_, tn) ->
        AutoSettleMatcher.normalizedMatch(tn, norm)
      }?.first
    }

    val accuracyConfig = preferencesStore.state.value.toAccuracyConfig()
    val settledLogs = mutableListOf<PredictionLogEntity>()

    for (res in results) {
      val matchTimeMs = SportsApiSyncService.parseIsoEpochMs(res.utcDate).let {
        if (it > 0L) it else nowMs - 86_400_000L
      }
      if (matchTimeMs < tenDaysAgoMs) continue
      val rfid = res.fixtureId
      if (!rfid.isNullOrBlank() && rfid in existingFixtureIds) continue

      val rHomeNorm = AutoSettleMatcher.normalize(res.homeTeamName)
      val rAwayNorm = AutoSettleMatcher.normalize(res.awayTeamName)
      val alreadyLoggedByTeams = existingNormalizedPairs.any { (eh, ea, ts) ->
        kotlin.math.abs(ts - matchTimeMs) <= 72L * 3_600_000L &&
          AutoSettleMatcher.normalizedMatch(eh, rHomeNorm) &&
          AutoSettleMatcher.normalizedMatch(ea, rAwayNorm)
      }
      if (alreadyLoggedByTeams) continue

      val league = res.leagueId?.let { leagues[it] } ?: continue
      val homeTeam = resolveTeam(league.id, res.homeTeamName) ?: continue
      val awayTeam = resolveTeam(league.id, res.awayTeamName) ?: continue
      if (homeTeam.id == awayTeam.id) continue

      val fc = DixonColesEngine.forecastMatch(
        homeTeam = homeTeam.toDomain(),
        awayTeam = awayTeam.toDomain(),
        league = league.toDomain(),
        config = accuracyConfig,
      )
      val rec = fc.topRecommendation
      val won = evaluateSelectionOutcome(
        selection = rec.selection,
        h = res.homeGoals,
        a = res.awayGoals,
        homeTeamName = homeTeam.name,
        awayTeamName = awayTeam.name,
      )
      settledLogs.add(
        PredictionLogEntity(
          fixtureId = rfid,
          leagueName = league.name,
          homeTeamId = homeTeam.id,
          awayTeamId = awayTeam.id,
          homeTeamName = homeTeam.name,
          awayTeamName = awayTeam.name,
          createdAtMillis = matchTimeMs,
          lambdaHome = fc.lambdaHome,
          lambdaAway = fc.lambdaAway,
          probHome = fc.probHomeWin,
          probDraw = fc.probDraw,
          probAway = fc.probAwayWin,
          probOver25 = fc.probOver25,
          probBttsYes = fc.probBttsYes,
          recommendedMarket = rec.marketGroup,
          recommendedSelection = rec.selection,
          recommendedProb = rec.modelProbability,
          recommendedOdds = rec.decimalOdds,
          edgePct = rec.edgePct,
          confidenceScore = fc.volatility.confidenceScore,
          volatilityLabel = fc.volatility.level.label,
          isSettled = true,
          actualHomeGoals = res.homeGoals,
          actualAwayGoals = res.awayGoals,
          recommendedWon = won,
          isSeeded = false,
        ),
      )
      if (!rfid.isNullOrBlank()) existingFixtureIds.add(rfid)
      existingNormalizedPairs.add(Triple(rHomeNorm, rAwayNorm, matchTimeMs))
    }

    if (settledLogs.isNotEmpty()) {
      dao.insertPredictionLogs(settledLogs)
    }
    settledLogs.size
  }

  suspend fun syncFootballDataOrg(competitionCode: String = "PL", targetLeagueId: String = "epl"): ApiSyncResult {
    val key = preferencesStore.state.value.footballDataApiKey
    if (key.isBlank()) {
      return ApiSyncResult(false, "football-data.org", message = "Add your free football-data.org API token first.")
    }
    val res = SportsApiSyncService.fetchFootballDataOrg(key, competitionCode, targetLeagueId)
    return res.fold(
      onSuccess = { payload ->
        if (payload.teams.isNotEmpty()) dao.upsertTeams(payload.teams)
        if (payload.fixtures.isNotEmpty()) {
          upsertFixturesPreservingWatchlist(payload.fixtures)
          if (autoLogLiveFixtures(payload.fixtures) > 0) dao.deleteSeededPredictionLogs()
        }
        pruneExpiredLiveFixtures()
        val status = "Synced ${payload.fixtures.size} $competitionCode fixtures (${nowClock()})"
        preferencesStore.setLastSyncStatus(status)
        ApiSyncResult(
          success = true,
          provider = "football-data.org",
          teamsSynced = payload.teams.size,
          fixturesSynced = payload.fixtures.size,
          message = "Updated ${payload.teams.size} teams & ${payload.fixtures.size} upcoming fixtures.",
        )
      },
      onFailure = { err ->
        ApiSyncResult(false, "football-data.org", message = "Sync failed: ${err.message}")
      },
    )
  }

  suspend fun syncApiFootball(
    leagueApiId: Int = 570,
    targetLeagueId: String = "gpl",
    displayName: String = "Ghana Premier League",
  ): ApiSyncResult {
    val key = preferencesStore.state.value.apiFootballKey
    if (key.isBlank()) {
      return ApiSyncResult(false, "API-Football", message = "Add your free API-Football key first.")
    }
    val res = SportsApiSyncService.fetchApiFootballFixtures(key, leagueApiId = leagueApiId, targetLeagueId = targetLeagueId)
    return res.fold(
      onSuccess = { payload ->
        if (payload.teams.isNotEmpty()) dao.insertTeamsIgnore(payload.teams)
        if (payload.fixtures.isNotEmpty()) {
          upsertFixturesPreservingWatchlist(payload.fixtures)
          if (autoLogLiveFixtures(payload.fixtures) > 0) dao.deleteSeededPredictionLogs()
        }
        pruneExpiredLiveFixtures()
        val status = "Synced ${payload.fixtures.size} $displayName fixtures (${nowClock()})"
        preferencesStore.setLastSyncStatus(status)
        ApiSyncResult(
          success = true,
          provider = "API-Football",
          teamsSynced = payload.teams.size,
          fixturesSynced = payload.fixtures.size,
          message = "Updated ${payload.fixtures.size} $displayName fixtures.",
        )
      },
      onFailure = { err ->
        ApiSyncResult(false, "API-Football", message = "Sync failed: ${err.message}")
      },
    )
  }

  suspend fun syncTheOddsApi(sportKey: String = "soccer_epl"): ApiSyncResult {
    val key = preferencesStore.state.value.oddsApiKey
    if (key.isBlank()) {
      return ApiSyncResult(false, "The Odds API", message = "Add your free The Odds API key first.")
    }
    val res = SportsApiSyncService.fetchTheOddsApi1X2(key, sportKey)
    return res.fold(
      onSuccess = { snapshots ->
        val teams = dao.getTeamsSnapshot().associateBy { it.id }
        val fixtures = dao.getFixturesSnapshot()
        var matched = 0
        val updatedFixtures = mutableListOf<FixtureEntity>()
        for (snap in snapshots) {
          val matchFixture = fixtures.firstOrNull { f ->
            val hName = teams[f.homeTeamId]?.name.orEmpty()
            val aName = teams[f.awayTeamId]?.name.orEmpty()
            fuzzyTeamMatch(hName, snap.homeTeamName) && fuzzyTeamMatch(aName, snap.awayTeamName)
          }
          if (matchFixture != null) {
            dao.updateFixtureOddsWithOpening(
              fixtureId = matchFixture.id,
              homeOdds = snap.homeOdds,
              drawOdds = snap.drawOdds,
              awayOdds = snap.awayOdds,
            )
            updatedFixtures.add(
              matchFixture.copy(
                homeOdds = snap.homeOdds,
                drawOdds = snap.drawOdds,
                awayOdds = snap.awayOdds,
              ),
            )
            matched++
          }
        }
        if (updatedFixtures.isNotEmpty()) updatePendingLogClosingOdds(updatedFixtures)
        val status = "Updated live 1X2 odds on $matched fixtures (${nowClock()})"
        preferencesStore.setLastSyncStatus(status)
        ApiSyncResult(
          success = true,
          provider = "The Odds API",
          oddsUpdated = matched,
          message = "Fetched ${snapshots.size} odds lines; matched $matched cached fixtures (CLV preserved).",
        )
      },
      onFailure = { err ->
        ApiSyncResult(false, "The Odds API", message = "Sync failed: ${err.message}")
      },
    )
  }

  // --- Backup / Export ---

  fun buildPredictionLogsCsv(logs: List<PredictionLogEntity>): String {
    val sb = StringBuilder()
    sb.appendLine("id,createdAt,league,homeTeam,awayTeam,market,selection,modelProb,loggedOdds,closingOdds,edgePct,settled,actualHome,actualAway,won")
    val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    for (log in logs) {
      fun esc(s: String): String = "\"${s.replace("\"", "\"\"")}\""
      sb.append(log.id).append(',')
        .append(esc(fmt.format(Date(log.createdAtMillis)))).append(',')
        .append(esc(log.leagueName)).append(',')
        .append(esc(log.homeTeamName)).append(',')
        .append(esc(log.awayTeamName)).append(',')
        .append(esc(log.recommendedMarket)).append(',')
        .append(esc(log.recommendedSelection)).append(',')
        .append(String.format(Locale.US, "%.4f", log.recommendedProb)).append(',')
        .append(log.recommendedOdds?.let { String.format(Locale.US, "%.2f", it) } ?: "").append(',')
        .append(log.closingOdds?.let { String.format(Locale.US, "%.2f", it) } ?: "").append(',')
        .append(log.edgePct?.let { String.format(Locale.US, "%.2f", it) } ?: "").append(',')
        .append(log.isSettled).append(',')
        .append(log.actualHomeGoals ?: "").append(',')
        .append(log.actualAwayGoals ?: "").append(',')
        .append(log.recommendedWon ?: "")
        .appendLine()
    }
    return sb.toString()
  }

  fun buildPredictionLogsJson(logs: List<PredictionLogEntity>): String {
    val arr = JSONArray()
    for (log in logs) {
      arr.put(
        JSONObject().apply {
          put("id", log.id)
          put("createdAtMillis", log.createdAtMillis)
          put("league", log.leagueName)
          put("homeTeam", log.homeTeamName)
          put("awayTeam", log.awayTeamName)
          put("market", log.recommendedMarket)
          put("selection", log.recommendedSelection)
          put("modelProb", log.recommendedProb)
          put("loggedOdds", log.recommendedOdds)
          put("closingOdds", log.closingOdds)
          put("edgePct", log.edgePct)
          put("isSettled", log.isSettled)
          put("actualHomeGoals", log.actualHomeGoals)
          put("actualAwayGoals", log.actualAwayGoals)
          put("won", log.recommendedWon)
        },
      )
    }
    return JSONObject().apply {
      put("exportedAtUtc", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()))
      put("count", logs.size)
      put("predictions", arr)
    }.toString(2)
  }

  private suspend fun upsertFixturesPreservingWatchlist(fixtures: List<FixtureEntity>) {
    val watchlistedIds = dao.getWatchlistedFixtureIds().toSet()
    val merged = fixtures.map { fx ->
      if (fx.id in watchlistedIds) fx.copy(isWatchlisted = true) else fx
    }
    dao.upsertFixtures(merged)
  }

  private suspend fun pruneExpiredLiveFixtures() {
    val threeHoursAgo = System.currentTimeMillis() - 3L * 3_600_000L
    dao.deleteExpiredLiveFixtures(threeHoursAgo)
  }

  private suspend fun updatePendingLogClosingOdds(fixtures: List<FixtureEntity>) {
    val pendingLogs = dao.getPendingPredictionLogs()
    if (pendingLogs.isEmpty()) return
    val byId = fixtures.associateBy { it.id }
    for (log in pendingLogs) {
      val fx = log.fixtureId?.let { byId[it] } ?: continue
      val sel = log.recommendedSelection.lowercase(Locale.US)
      val closing = when {
        sel.contains("(1)") -> fx.homeOdds
        sel.contains("(x)") || sel == "draw" -> fx.drawOdds
        sel.contains("(2)") -> fx.awayOdds
        sel.contains("over 2.5") -> fx.over25Odds
        sel.contains("under 2.5") -> fx.under25Odds
        sel.contains("btts") && sel.contains("yes") -> fx.bttsYesOdds
        sel.contains("btts") && sel.contains("no") -> fx.bttsNoOdds
        else -> null
      }
      if (closing != null && closing > 1.01) {
        dao.updateLogClosingOdds(log.id, closing)
      }
    }
  }

  private fun fuzzyTeamMatch(localName: String, remoteName: String): Boolean {
    val a = localName.lowercase(Locale.US).replace(" fc", "").replace(" cf", "").trim()
    val b = remoteName.lowercase(Locale.US).replace(" fc", "").replace(" cf", "").trim()
    return a.isNotBlank() && b.isNotBlank() && (a.contains(b) || b.contains(a))
  }

  private fun nowClock(): String = SimpleDateFormat("HH:mm", Locale.US).format(Date())

  companion object {
    /**
     * Evaluates whether a logged selection won given the full-time scoreline (h - a).
     * Covers 1X2, O/U (1.5 / 2.5 / 3.5), BTTS, Double Chance (1X/X2/12), DNB,
     * Asian Handicaps, Team Totals, Clean Sheets, Win to Nil, and Combo Markets.
     */
    fun evaluateSelectionOutcome(
      selection: String,
      h: Int,
      a: Int,
      homeTeamName: String = "",
      awayTeamName: String = "",
    ): Boolean {
      val lower = selection.lowercase(Locale.US).trim()
      val total = h + a
      val leadToken = lower.substringBefore(" ").trim()
      val homeTokens = teamMatchTokens(homeTeamName)
      val awayTokens = teamMatchTokens(awayTeamName)
      val matchesHomeLead = leadToken.isNotBlank() && leadToken in homeTokens
      val matchesAwayLead = leadToken.isNotBlank() && leadToken in awayTokens
      val referencesAway = (matchesAwayLead && !matchesHomeLead) ||
        (!matchesHomeLead && awayTokens.any { it.length >= 3 && lower.contains(it) })

      return when {
        // Combo markets first (compound conditions)
        lower.contains("btts") && lower.contains("over 2.5") -> h >= 1 && a >= 1 && total >= 3
        lower.startsWith("1x") && lower.contains("under 3.5") -> h >= a && total <= 3
        lower.startsWith("x2") && lower.contains("under 3.5") -> a >= h && total <= 3
        lower.startsWith("1x") && lower.contains("over 1.5") -> h >= a && total >= 2
        lower.startsWith("x2") && lower.contains("over 1.5") -> a >= h && total >= 2
        lower.contains("win & over 1.5") -> if (referencesAway) (a > h && total >= 2) else (h > a && total >= 2)

        // Clean Sheet & Win to Nil
        lower.contains("win to nil") -> if (referencesAway) (a > 0 && h == 0) else (h > 0 && a == 0)
        lower.contains("clean sheet") -> if (referencesAway) (h == 0) else (a == 0)

        // Asian Handicaps
        lower.contains("ah -1.5") -> if (referencesAway) (a - h >= 2) else (h - a >= 2)
        lower.contains("ah -1.0") -> if (referencesAway) (a - h >= 2) else (h - a >= 2)
        lower.contains("ah -0.5") -> if (referencesAway) (a > h) else (h > a)
        lower.contains("ah +1.5") -> if (referencesAway) (h - a <= 1) else (a - h <= 1)
        lower.contains("ah +1.0") -> if (referencesAway) (a >= h) else (h >= a)
        lower.contains("ah +0.5") -> if (referencesAway) (a >= h) else (h >= a)

        // Draw No Bet
        lower.contains("dnb") -> if (referencesAway) (a > h) else (h > a)

        // Team Totals (explicit team prefix + over 0.5 / over 1.5)
        (lower.contains("team") || matchesHomeLead || matchesAwayLead) && lower.contains("over 0.5") ->
          if (referencesAway) a >= 1 else h >= 1
        (lower.contains("team") || matchesHomeLead || matchesAwayLead) && lower.contains("over 1.5") ->
          if (referencesAway) a >= 2 else h >= 2

        // Match Totals
        lower.contains("over 1.5") -> total >= 2
        lower.contains("under 1.5") -> total <= 1
        lower.contains("over 2.5") -> total >= 3
        lower.contains("under 2.5") -> total <= 2
        lower.contains("over 3.5") -> total >= 4
        lower.contains("under 3.5") -> total <= 3

        // BTTS
        lower.contains("btts") && lower.contains("yes") -> h >= 1 && a >= 1
        lower.contains("btts") && lower.contains("no") -> h == 0 || a == 0

        // Double Chance
        lower.startsWith("1x") -> h >= a
        lower.startsWith("x2") -> a >= h
        lower.startsWith("12") -> h != a

        // 1X2
        lower.contains("(1)") -> h > a
        lower.contains("(x)") || lower == "draw" -> h == a
        lower.contains("(2)") -> h < a

        else -> h > a
      }
    }

    private fun teamMatchTokens(teamName: String): Set<String> {
      val clean = teamName.lowercase(Locale.US).replace(Regex("[^a-z0-9 ]"), " ").trim()
      if (clean.isBlank()) return emptySet()
      val words = clean.split(Regex("\\s+")).filter { it.isNotBlank() }
      val tokens = mutableSetOf<String>()
      tokens.add(clean)
      if (clean.length >= 3) tokens.add(clean.take(3))
      if (clean.length >= 4) tokens.add(clean.take(4))
      words.forEach { w ->
        if (w.length >= 3) {
          tokens.add(w)
          tokens.add(w.take(3))
        }
      }
      if (words.size >= 2) {
        tokens.add(words.map { it.first() }.joinToString(""))
      }
      return tokens
    }
  }
}
