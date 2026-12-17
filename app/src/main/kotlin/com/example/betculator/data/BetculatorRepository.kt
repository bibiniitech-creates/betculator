package com.example.betculator.data

import android.content.Context
import com.example.betculator.data.local.BetculatorDatabase
import com.example.betculator.data.local.FixtureEntity
import com.example.betculator.data.local.LeagueEntity
import com.example.betculator.data.local.PredictionLogEntity
import com.example.betculator.data.local.TeamEntity
import com.example.betculator.data.remote.ApiSyncResult
import com.example.betculator.data.remote.AutoSettleMatcher
import com.example.betculator.data.remote.FinishedMatchResult
import com.example.betculator.data.remote.SportsApiSyncService
import com.example.betculator.engine.DixonColesEngine
import com.example.betculator.engine.MatchForecast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

class BetculatorRepository(context: Context) {

  private val db = BetculatorDatabase.getInstance(context)
  private val dao = db.dao()
  val preferencesStore = PreferencesStore(context)

  val leaguesFlow: Flow<List<LeagueEntity>> = dao.observeLeagues()
  val teamsFlow: Flow<List<TeamEntity>> = dao.observeTeams()
  val fixturesFlow: Flow<List<FixtureEntity>> = dao.observeFixtures()
  val predictionLogsFlow: Flow<List<PredictionLogEntity>> = dao.observePredictionLogs()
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
      // Non-destructive upgrade: add newly bundled leagues/teams/fixtures without overwriting user Elo updates or watchlists
      dao.upsertLeagues(SeedDataProvider.leagues)
      dao.insertTeamsIgnore(SeedDataProvider.teams)
      dao.insertFixturesIgnore(SeedDataProvider.fixtures)
      preferencesStore.setSeedVersion(SeedDataProvider.CURRENT_SEED_VERSION)
    }
  }

  suspend fun toggleWatchlist(fixtureId: String, currentlyWatchlisted: Boolean) {
    dao.setWatchlisted(fixtureId, !currentlyWatchlisted)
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
    val won = evaluateSelectionOutcome(log.recommendedSelection, actualHomeGoals, actualAwayGoals)
    dao.settlePredictionLog(
      logId = log.id,
      homeGoals = actualHomeGoals,
      awayGoals = actualAwayGoals,
      recommendedWon = won,
    )

    // Dynamically update Elo ratings + venue-split goal averages for both teams in Room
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

  suspend fun syncSharedCacheFeed(feedUrl: String): ApiSyncResult {
    val cleanUrl = feedUrl.trim()
    if (!cleanUrl.startsWith("https://") && !cleanUrl.startsWith("http://")) {
      return ApiSyncResult(false, "Shared Cache Feed", message = "Enter a valid HTTPS URL to your betculator_feed.json.")
    }
    val res = SportsApiSyncService.fetchSharedCacheFeed(cleanUrl)
    return res.fold(
      onSuccess = { payload ->
        if (payload.teams.isNotEmpty()) dao.upsertTeams(payload.teams)
        if (payload.fixtures.isNotEmpty()) dao.upsertFixtures(payload.fixtures)
        val settledCount = autoSettlePendingLogs(payload.recentResults)
        val settledNote = if (settledCount > 0) " • Auto-settled $settledCount" else ""
        val status = "Shared feed synced: ${payload.fixtures.size} matches$settledNote (${nowClock()})"
        preferencesStore.setLastSyncStatus(status)
        ApiSyncResult(
          success = true,
          provider = "Shared Cache Feed",
          teamsSynced = payload.teams.size,
          fixturesSynced = payload.fixtures.size,
          autoSettledCount = settledCount,
          message = "Loaded ${payload.teams.size} teams & ${payload.fixtures.size} matches$settledNote.",
        )
      },
      onFailure = { err ->
        ApiSyncResult(false, "Shared Cache Feed", message = "Feed sync failed: ${err.message}")
      },
    )
  }

  /**
   * Automatically settles any pending logged prediction matching a finished result
   * (either by exact fixtureId or normalized home/away team names), updating Elo & Brier stats.
   */
  suspend fun autoSettlePendingLogs(results: List<FinishedMatchResult>): Int {
    if (results.isEmpty()) return 0
    val pendingLogs = dao.getPendingPredictionLogs()
    if (pendingLogs.isEmpty()) return 0
    var settled = 0
    for (log in pendingLogs) {
      val match = AutoSettleMatcher.findMatch(log, results) ?: continue
      settlePrediction(log, match.homeGoals, match.awayGoals)
      settled++
    }
    return settled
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
        if (payload.fixtures.isNotEmpty()) dao.upsertFixtures(payload.fixtures)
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
        if (payload.fixtures.isNotEmpty()) dao.upsertFixtures(payload.fixtures)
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
            matched++
          }
        }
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

  private fun fuzzyTeamMatch(localName: String, remoteName: String): Boolean {
    val a = localName.lowercase(Locale.US).replace(" fc", "").replace(" cf", "").trim()
    val b = remoteName.lowercase(Locale.US).replace(" fc", "").replace(" cf", "").trim()
    return a.isNotBlank() && b.isNotBlank() && (a.contains(b) || b.contains(a))
  }

  private fun evaluateSelectionOutcome(selection: String, h: Int, a: Int): Boolean {
    val lower = selection.lowercase(Locale.US)
    return when {
      lower.contains("(1)") -> h > a
      lower.contains("(x)") || lower == "draw" -> h == a
      lower.contains("(2)") -> h < a
      lower.contains("over 2.5") -> (h + a) >= 3
      lower.contains("under 2.5") -> (h + a) <= 2
      lower.contains("btts") && lower.contains("yes") -> h >= 1 && a >= 1
      lower.contains("btts") && lower.contains("no") -> h == 0 || a == 0
      lower.startsWith("1x") -> h >= a
      lower.startsWith("x2") -> a >= h
      else -> h > a
    }
  }

  private fun nowClock(): String = SimpleDateFormat("HH:mm", Locale.US).format(Date())
}
