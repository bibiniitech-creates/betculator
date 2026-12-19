package com.bibiniitech.betculator.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bibiniitech.betculator.data.AppAccentTheme
import com.bibiniitech.betculator.data.AppPreferences
import com.bibiniitech.betculator.data.BetculatorRepository
import com.bibiniitech.betculator.data.SeedDataProvider
import com.bibiniitech.betculator.data.ThemeMode
import com.bibiniitech.betculator.data.sync.BetculatorNotificationHelper
import com.bibiniitech.betculator.data.sync.FeedSyncScheduler
import com.bibiniitech.betculator.widget.BetculatorWidgetProvider
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import com.bibiniitech.betculator.data.local.FixtureEntity
import com.bibiniitech.betculator.data.local.PredictionLogEntity
import com.bibiniitech.betculator.data.local.TeamEntity
import com.bibiniitech.betculator.engine.AutoContextResolver
import com.bibiniitech.betculator.engine.AutoTuneRecommendation
import com.bibiniitech.betculator.engine.CalibrationCalculator
import com.bibiniitech.betculator.engine.CalibrationSummary
import com.bibiniitech.betculator.engine.DixonColesEngine
import com.bibiniitech.betculator.engine.LeagueParams
import com.bibiniitech.betculator.engine.MarketOddsInput
import com.bibiniitech.betculator.engine.MatchContext
import com.bibiniitech.betculator.engine.MatchForecast
import com.bibiniitech.betculator.engine.MatchStakes
import com.bibiniitech.betculator.engine.SettledPredictionRecord
import com.bibiniitech.betculator.engine.SlipCalculator
import com.bibiniitech.betculator.engine.SlipLeg
import com.bibiniitech.betculator.engine.SlipSummary
import com.bibiniitech.betculator.engine.TacticalStyle
import com.bibiniitech.betculator.engine.TeamContextModifiers
import com.bibiniitech.betculator.engine.TeamProfile
import com.bibiniitech.betculator.engine.VolatilityLevel
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SmartMatchPreset(val label: String) {
  ALL("All"),
  BEST_VALUE("Best Value"),
  HIGH_CONF("High Conf"),
  OVER_25("Over 2.5"),
  BTTS("BTTS"),
  SAFE_DC("Safe 1X/X2"),
}

data class FixtureForecastItem(
  val fixture: FixtureEntity,
  val forecast: MatchForecast,
)

data class MatchLabState(
  val loadedFixtureId: String? = "fix_gpl_1",
  val selectedLeagueId: String = "gpl",
  val homeTeamId: String = "gpl_kot",
  val awayTeamId: String = "gpl_hfo",
  val homeStyleOverride: TacticalStyle? = null,
  val awayStyleOverride: TacticalStyle? = null,
  val context: MatchContext = MatchContext(stakes = MatchStakes.DERBY_RIVALRY),
  val isAutoContextActive: Boolean = true,
  val autoContextSource: String = "Auto-Calculated (Fixture & Rivalry Data)",
  val autoContextTags: List<String> = listOf("Derby / Local Rivalry"),
  val homeOddsText: String = "1.92",
  val drawOddsText: String = "3.10",
  val awayOddsText: String = "4.30",
  val over25OddsText: String = "2.28",
  val under25OddsText: String = "1.62",
  val bttsYesOddsText: String = "2.15",
  val bttsNoOddsText: String = "1.68",
  val openHomeOddsText: String = "2.08",
  val openDrawOddsText: String = "3.05",
  val openAwayOddsText: String = "3.95",
)

data class BetculatorUiState(
  val leagues: List<LeagueParams> = emptyList(),
  val teams: List<TeamProfile> = emptyList(),
  val allFixtures: List<FixtureForecastItem> = emptyList(),
  val filteredFixtures: List<FixtureForecastItem> = emptyList(),
  val watchlistedFixtures: List<FixtureForecastItem> = emptyList(),
  val selectedLeagueFilter: String = "ALL",
  val selectedDayFilter: String = "ALL",
  val smartPreset: SmartMatchPreset = SmartMatchPreset.ALL,
  val dayFixtureCounts: Map<String, Int> = emptyMap(),
  val searchQuery: String = "",
  val labState: MatchLabState = MatchLabState(),
  val labForecast: MatchForecast? = null,
  val slipSummary: SlipSummary = SlipCalculator.evaluate(emptyList()),
  val predictionLogs: List<PredictionLogEntity> = emptyList(),
  val pendingLogsCount: Int = 0,
  val calibrationSummary: CalibrationSummary = CalibrationCalculator.computeSummary(emptyList()),
  val autoTuneRecommendation: AutoTuneRecommendation? = null,
  val preferences: AppPreferences = AppPreferences(),
  val isSyncing: Boolean = false,
  val hasLiveFixtures: Boolean = false,
  val feedFreshnessLabel: String = "Offline Demo",
)

class BetculatorViewModel(application: Application) : AndroidViewModel(application) {

  private val repository = BetculatorRepository(application)

  private val selectedLeagueFilter = MutableStateFlow("ALL")
  private val selectedDayFilter = MutableStateFlow("ALL")
  private val smartPresetFlow = MutableStateFlow(SmartMatchPreset.ALL)
  private val searchQuery = MutableStateFlow("")
  private val labStateFlow = MutableStateFlow(MatchLabState())
  private val slipLegsFlow = repository.slipLegsFlow
  private val isSyncingFlow = MutableStateFlow(false)

  // Real navigation back stack (bottom tab indices)
  private val _tabBackStack = MutableStateFlow(listOf(0))
  val tabBackStack: StateFlow<List<Int>> = _tabBackStack.asStateFlow()

  val selectedTab: StateFlow<Int> = _tabBackStack
    .map { stack -> stack.lastOrNull() ?: 0 }
    .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

  private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 6)
  val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

  init {
    viewModelScope.launch {
      repository.ensureSeeded()
      val prefs = repository.preferencesStore.state.value
      val liveFixturesAlreadyCached = repository.getFixturesSnapshot().filter { !it.isSeeded }
      var needsSync = false
      if (liveFixturesAlreadyCached.isNotEmpty()) {
        val logged = repository.autoLogLiveFixtures(liveFixturesAlreadyCached)
        if (logged > 0 || repository.countRealSettledLogs() == 0) {
          needsSync = true
        }
      }
      if (prefs.autoSyncEnabled) {
        FeedSyncScheduler.schedulePeriodicSync(getApplication())
        val fourHoursMs = 4 * 3_600_000L
        if ((System.currentTimeMillis() - prefs.lastSyncEpochMs) > fourHoursMs) {
          needsSync = true
        }
      }
      if (needsSync && prefs.sharedFeedUrl.isNotBlank()) {
        syncSharedCacheFeed(prefs.sharedFeedUrl)
      }
    }
  }

  private val baseDataFlow = combine(
    repository.leaguesFlow,
    repository.teamsFlow,
    repository.fixturesFlow,
    repository.predictionLogsFlow,
    repository.preferencesFlow,
  ) { leagueEntities, teamEntities, fixtureEntities, logs, prefs ->
    val leagueOrder = SeedDataProvider.leagues.mapIndexed { idx, l -> l.id to idx }.toMap()
    BaseData(
      leagues = leagueEntities
        .map { it.toDomain() }
        .sortedBy { leagueOrder[it.id] ?: 999 },
      teams = teamEntities.map { it.toDomain() },
      fixtures = fixtureEntities,
      logs = logs,
      prefs = prefs,
    )
  }

  private val queryFiltersFlow = combine(
    selectedLeagueFilter,
    selectedDayFilter,
    smartPresetFlow,
    searchQuery,
  ) { leagueFilter, dayFilter, preset, query ->
    QueryFilters(leagueFilter, dayFilter, preset, query)
  }

  private val filterFlow = combine(
    queryFiltersFlow,
    labStateFlow,
    slipLegsFlow,
    isSyncingFlow,
  ) { qf, labState, slipLegs, syncing ->
    FilterAndLab(qf.leagueFilter, qf.dayFilter, qf.preset, qf.query, labState, slipLegs, syncing)
  }

  val uiState: StateFlow<BetculatorUiState> = combine(baseDataFlow, filterFlow) { base, ui ->
    val leagueMap = base.leagues.associateBy { it.id }
    val teamMap = base.teams.associateBy { it.id }
    val accuracyConfig = base.prefs.toAccuracyConfig()

    val hasLiveFixtures = base.fixtures.any { !it.isSeeded }
    val activeFixtures = if (hasLiveFixtures && base.prefs.hideDemoFixturesWhenLive) {
      base.fixtures.filter { !it.isSeeded || it.isWatchlisted }
    } else {
      base.fixtures
    }

    val forecastFixtures = activeFixtures.mapNotNull { fix ->
      val home = teamMap[fix.homeTeamId] ?: return@mapNotNull null
      val away = teamMap[fix.awayTeamId] ?: return@mapNotNull null
      val league = leagueMap[fix.leagueId] ?: leagueMap.values.firstOrNull() ?: return@mapNotNull null
      val forecast = DixonColesEngine.forecastMatch(
        homeTeam = home,
        awayTeam = away,
        league = league,
        context = fix.toDefaultContext(),
        odds = fix.toOddsInput(),
        config = accuracyConfig,
      )
      FixtureForecastItem(fix, forecast)
    }

    val q = ui.query.trim().lowercase()
    val preDayFiltered = forecastFixtures.filter { item ->
      val fc = item.forecast
      val leagueOk = ui.leagueFilter == "ALL" || item.fixture.leagueId == ui.leagueFilter
      val searchOk = q.isEmpty() ||
        fc.homeTeam.name.lowercase().contains(q) ||
        fc.awayTeam.name.lowercase().contains(q) ||
        fc.league.name.lowercase().contains(q) ||
        fc.league.country.lowercase().contains(q)
      val presetOk = when (ui.preset) {
        SmartMatchPreset.ALL -> true
        SmartMatchPreset.BEST_VALUE -> fc.marketEvaluations.any { it.isValueEdge }
        SmartMatchPreset.HIGH_CONF -> fc.volatility.level == VolatilityLevel.LOW && fc.volatility.confidenceScore >= 70
        SmartMatchPreset.OVER_25 -> fc.probOver25 >= 0.58
        SmartMatchPreset.BTTS -> fc.probBttsYes >= 0.58
        SmartMatchPreset.SAFE_DC -> fc.probDoubleChance1X >= 0.76 || fc.probDoubleChanceX2 >= 0.76
      }
      leagueOk && searchOk && presetOk
    }

    val dayCounts = mutableMapOf<String, Int>()
    dayCounts["ALL"] = preDayFiltered.size
    preDayFiltered.forEach { item ->
      val dayKey = extractFixtureDayKey(item.fixture.kickoffLabel)
      dayCounts[dayKey] = (dayCounts[dayKey] ?: 0) + 1
    }

    val filtered = if (ui.dayFilter == "ALL") {
      preDayFiltered
    } else {
      preDayFiltered.filter { extractFixtureDayKey(it.fixture.kickoffLabel) == ui.dayFilter }
    }

    val watchlisted = forecastFixtures.filter { it.fixture.isWatchlisted }

    val labHomeRaw = teamMap[ui.labState.homeTeamId] ?: base.teams.firstOrNull()
    val labAwayRaw = teamMap[ui.labState.awayTeamId] ?: base.teams.drop(1).firstOrNull()
    val labLeague = leagueMap[ui.labState.selectedLeagueId]
      ?: leagueMap[labHomeRaw?.leagueId]
      ?: base.leagues.firstOrNull()

    val labForecast = if (labHomeRaw != null && labAwayRaw != null && labLeague != null) {
      val labHome = ui.labState.homeStyleOverride?.let { labHomeRaw.copy(tacticalStyle = it) } ?: labHomeRaw
      val labAway = ui.labState.awayStyleOverride?.let { labAwayRaw.copy(tacticalStyle = it) } ?: labAwayRaw
      DixonColesEngine.forecastMatch(
        homeTeam = labHome,
        awayTeam = labAway,
        league = labLeague,
        context = ui.labState.context,
        odds = MarketOddsInput(
          homeOdds = ui.labState.homeOddsText.toDoubleOrNull(),
          drawOdds = ui.labState.drawOddsText.toDoubleOrNull(),
          awayOdds = ui.labState.awayOddsText.toDoubleOrNull(),
          over25Odds = ui.labState.over25OddsText.toDoubleOrNull(),
          under25Odds = ui.labState.under25OddsText.toDoubleOrNull(),
          bttsYesOdds = ui.labState.bttsYesOddsText.toDoubleOrNull(),
          bttsNoOdds = ui.labState.bttsNoOddsText.toDoubleOrNull(),
          openingHomeOdds = ui.labState.openHomeOddsText.toDoubleOrNull(),
          openingDrawOdds = ui.labState.openDrawOddsText.toDoubleOrNull(),
          openingAwayOdds = ui.labState.openAwayOddsText.toDoubleOrNull(),
        ),
        config = accuracyConfig,
      )
    } else {
      null
    }

    val settledRecords = base.logs
      .filter { it.isSettled && it.actualHomeGoals != null && it.actualAwayGoals != null }
      .sortedBy { it.createdAtMillis }
      .map { log ->
        SettledPredictionRecord(
          probHome = log.probHome,
          probDraw = log.probDraw,
          probAway = log.probAway,
          actualHomeGoals = log.actualHomeGoals!!,
          actualAwayGoals = log.actualAwayGoals!!,
          recommendedSelection = log.recommendedSelection,
          recommendedProb = log.recommendedProb,
          recommendedWon = log.recommendedWon ?: false,
          leagueName = log.leagueName,
          marketGroup = log.recommendedMarket,
          loggedOdds = log.recommendedOdds,
          closingOdds = log.closingOdds,
        )
      }

    val autoTune = CalibrationCalculator.autoTuneFromHistory(
      records = settledRecords,
      currentMarketBlend = base.prefs.marketCalibrationBlend,
      currentEloAnchor = base.prefs.eloAnchorStrength,
    )

    val freshnessLabel = computeFeedFreshnessLabel(
      hasLiveFixtures = hasLiveFixtures,
      generatedAtUtc = base.prefs.feedGeneratedAtUtc,
      lastSyncEpochMs = base.prefs.lastSyncEpochMs,
    )

    BetculatorUiState(
      leagues = base.leagues,
      teams = base.teams,
      allFixtures = forecastFixtures,
      filteredFixtures = filtered,
      watchlistedFixtures = watchlisted,
      selectedLeagueFilter = ui.leagueFilter,
      selectedDayFilter = ui.dayFilter,
      smartPreset = ui.preset,
      dayFixtureCounts = dayCounts,
      searchQuery = ui.query,
      labState = ui.labState,
      labForecast = labForecast,
      slipSummary = SlipCalculator.evaluate(ui.slipLegs, bankroll = base.prefs.virtualBankroll),
      predictionLogs = base.logs,
      pendingLogsCount = base.logs.count { !it.isSettled },
      calibrationSummary = CalibrationCalculator.computeSummary(settledRecords),
      autoTuneRecommendation = autoTune,
      preferences = base.prefs,
      isSyncing = ui.syncing,
      hasLiveFixtures = hasLiveFixtures,
      feedFreshnessLabel = freshnessLabel,
    )
  }.flowOn(Dispatchers.Default).stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = BetculatorUiState(),
  )

  // --- Back-Stack Navigation ---

  fun selectTab(index: Int) {
    _tabBackStack.update { stack ->
      if (stack.lastOrNull() == index) {
        stack
      } else if (index == 0) {
        listOf(0)
      } else {
        // Keep stack clean & bounded (dedupe previous occurrence of same tab)
        (stack.filterNot { it == index } + index).takeLast(6)
      }
    }
  }

  fun canHandleBack(): Boolean {
    if (_tabBackStack.value.size > 1) return true
    val onMatchesRoot = (_tabBackStack.value.lastOrNull() ?: 0) == 0
    if (onMatchesRoot) {
      return searchQuery.value.isNotBlank() ||
        selectedLeagueFilter.value != "ALL" ||
        selectedDayFilter.value != "ALL" ||
        smartPresetFlow.value != SmartMatchPreset.ALL
    }
    return true
  }

  fun handleBackPress(): Boolean {
    val stack = _tabBackStack.value
    if (stack.size > 1) {
      _tabBackStack.value = stack.dropLast(1)
      return true
    }
    val currentTab = stack.lastOrNull() ?: 0
    if (currentTab != 0) {
      _tabBackStack.value = listOf(0)
      return true
    }
    val hasActiveFilters = searchQuery.value.isNotBlank() ||
      selectedLeagueFilter.value != "ALL" ||
      selectedDayFilter.value != "ALL" ||
      smartPresetFlow.value != SmartMatchPreset.ALL
    if (hasActiveFilters) {
      searchQuery.value = ""
      selectedLeagueFilter.value = "ALL"
      selectedDayFilter.value = "ALL"
      smartPresetFlow.value = SmartMatchPreset.ALL
      _snackbarEvents.tryEmit("Cleared active match filters")
      return true
    }
    return false
  }

  // --- Match Filters ---

  fun setLeagueFilter(leagueId: String) {
    selectedLeagueFilter.value = leagueId
  }

  fun setDayFilter(dayKey: String) {
    selectedDayFilter.value = dayKey
  }

  fun setSmartPreset(preset: SmartMatchPreset) {
    smartPresetFlow.value = preset
  }

  fun setSearchQuery(query: String) {
    searchQuery.value = query
  }

  fun toggleWatchlist(fixture: FixtureEntity) {
    viewModelScope.launch {
      repository.toggleWatchlist(fixture.id, fixture.isWatchlisted)
      BetculatorWidgetProvider.requestUpdate(getApplication())
      val msg = if (fixture.isWatchlisted) "Removed from Saved" else "Saved match"
      _snackbarEvents.tryEmit(msg)
    }
  }

  fun openFixtureInLab(item: FixtureForecastItem) {
    labStateFlow.value = buildLabStateFromFixture(item.fixture)
    selectTab(1)
  }

  fun quickLogFixture(item: FixtureForecastItem) {
    viewModelScope.launch {
      repository.logPointInTimePrediction(item.fixture.id, item.forecast)
      _snackbarEvents.tryEmit("Logged ${item.forecast.homeTeam.shortName} vs ${item.forecast.awayTeam.shortName} to Stats")
    }
  }

  // --- Multi-Match Probabilistic Slip Lab ---

  fun toggleFixtureTopPickInSlip(item: FixtureForecastItem) {
    val fc = item.forecast
    val rec = fc.topRecommendation
    val fullSelection = expandTeamNamesInSelection(rec.selection, fc.homeTeam, fc.awayTeam)
    val leg = SlipLeg(
      id = "${item.fixture.id}_${rec.selection}",
      matchLabel = "${fc.homeTeam.name} vs ${fc.awayTeam.name}",
      leagueName = fc.league.name,
      selection = fullSelection,
      modelProbability = rec.modelProbability,
      decimalOdds = rec.decimalOdds,
    )
    toggleSlipLeg(leg)
  }

  fun toggleLabPickInSlip(selection: String, probability: Double, decimalOdds: Double?) {
    val fc = uiState.value.labForecast ?: return
    val fullSelection = expandTeamNamesInSelection(selection, fc.homeTeam, fc.awayTeam)
    val leg = SlipLeg(
      id = "${fc.homeTeam.id}_${fc.awayTeam.id}_$selection",
      matchLabel = "${fc.homeTeam.name} vs ${fc.awayTeam.name}",
      leagueName = fc.league.name,
      selection = fullSelection,
      modelProbability = probability,
      decimalOdds = decimalOdds,
    )
    toggleSlipLeg(leg)
  }

  private fun expandTeamNamesInSelection(
    selection: String,
    home: TeamProfile,
    away: TeamProfile,
  ): String {
    var result = selection
    if (home.shortName.isNotBlank()) {
      result = result.replace(Regex("\\b${Regex.escape(home.shortName)}\\b"), home.name)
    }
    if (away.shortName.isNotBlank()) {
      result = result.replace(Regex("\\b${Regex.escape(away.shortName)}\\b"), away.name)
    }
    return result
  }

  fun toggleSlipLeg(leg: SlipLeg) {
    viewModelScope.launch {
      val added = repository.toggleSlipLeg(leg)
      _snackbarEvents.tryEmit(if (added) "Added ${leg.selection} to Slip" else "Removed ${leg.selection} from Slip")
    }
  }

  fun removeSlipLeg(legId: String) {
    viewModelScope.launch {
      repository.removeSlipLeg(legId)
    }
  }

  fun clearSlip() {
    viewModelScope.launch {
      repository.clearSlip()
    }
  }

  fun logCurrentSlip() {
    val summary = uiState.value.slipSummary
    if (summary.legs.isEmpty()) return
    viewModelScope.launch {
      repository.logFullSlip(summary)
      _snackbarEvents.tryEmit("Logged ${summary.legs.size}-leg slip to Stats")
    }
  }

  fun buildLabShareText(): String? {
    val fc = uiState.value.labForecast ?: return null
    val rec = fc.topRecommendation
    val p1 = String.format(Locale.US, "%.0f%%", fc.probHomeWin * 100.0)
    val px = String.format(Locale.US, "%.0f%%", fc.probDraw * 100.0)
    val p2 = String.format(Locale.US, "%.0f%%", fc.probAwayWin * 100.0)
    val o25 = String.format(Locale.US, "%.0f%%", fc.probOver25 * 100.0)
    val btts = String.format(Locale.US, "%.0f%%", fc.probBttsYes * 100.0)
    val fairOdds = 1.0 / rec.modelProbability.coerceIn(0.02, 0.99)
    val edgeStr = rec.edgePct?.let { String.format(Locale.US, " (%+.1f%% Edge)", it) } ?: ""
    return buildString {
      appendLine("Betculator Analysis • ${fc.league.name}")
      appendLine("${fc.homeTeam.name} vs ${fc.awayTeam.name}")
      appendLine("Proj xG: ${fc.lambdaHome.fmt2()} – ${fc.lambdaAway.fmt2()} | Elo: ${fc.homeTeam.eloRating.toInt()} vs ${fc.awayTeam.eloRating.toInt()}")
      appendLine("1X2: $p1 / $px / $p2 • O2.5: $o25 • BTTS: $btts")
      appendLine("Top Highlight: ${rec.selection} (${String.format(Locale.US, "%.1f%%", rec.modelProbability * 100.0)}, Fair @${fairOdds.fmt2()})$edgeStr")
      append("Confidence: ${fc.volatility.confidenceScore}% (${fc.volatility.level.label})")
    }
  }

  fun buildSlipShareText(): String? {
    val s = uiState.value.slipSummary
    if (s.legs.isEmpty()) return null
    return buildString {
      appendLine("Betculator Slip Lab (${s.legs.size} Legs • ${s.riskTier.label})")
      s.legs.forEachIndexed { idx, leg ->
        val p = String.format(Locale.US, "%.1f%%", leg.modelProbability * 100.0)
        val o = leg.decimalOdds?.let { " @${it.fmt2()}" } ?: ""
        appendLine("${idx + 1}. [${leg.leagueName}] ${leg.matchLabel} — ${leg.selection} ($p$o)")
      }
      appendLine("Combined Model Prob: ${String.format(Locale.US, "%.1f%%", s.combinedModelProb * 100.0)} | Fair @${s.combinedFairOdds.fmt2()}")
      s.combinedEvPct?.let { appendLine("Expected Value: ${String.format(Locale.US, "%+.1f%%", it)}") }
      if (s.quarterKellyStake > 0.0) {
        append("¼-Kelly Sizing: ${String.format(Locale.US, "%.2f", s.quarterKellyStake)} (${String.format(Locale.US, "%.1f%%", s.quarterKellyPct)} of bankroll)")
      }
    }
  }

  fun exportLogsCsv(): String = repository.buildPredictionLogsCsv(uiState.value.predictionLogs)
  fun exportLogsJson(): String = repository.buildPredictionLogsJson(uiState.value.predictionLogs)

  // --- Match Lab State & Custom Teams ---

  fun selectLabHomeTeam(newHome: TeamProfile) {
    val current = labStateFlow.value
    if (newHome.id == current.awayTeamId) {
      swapLabTeams()
      return
    }
    val currentAway = uiState.value.teams.firstOrNull { it.id == current.awayTeamId }
    labStateFlow.value = buildFreshPairLabState(newHome, currentAway, current.selectedLeagueId)
  }

  fun selectLabAwayTeam(newAway: TeamProfile) {
    val current = labStateFlow.value
    if (newAway.id == current.homeTeamId) {
      swapLabTeams()
      return
    }
    val currentHome = uiState.value.teams.firstOrNull { it.id == current.homeTeamId }
    labStateFlow.value = buildFreshPairLabState(currentHome, newAway, current.selectedLeagueId)
  }

  fun selectLabLeague(leagueId: String) {
    val current = labStateFlow.value
    val matchingFixture = uiState.value.allFixtures
      .map { it.fixture }
      .firstOrNull { it.leagueId == leagueId && it.homeTeamId == current.homeTeamId && it.awayTeamId == current.awayTeamId }
    if (matchingFixture != null) {
      labStateFlow.value = buildLabStateFromFixture(matchingFixture)
    } else {
      labStateFlow.update { it.copy(selectedLeagueId = leagueId, loadedFixtureId = null) }
    }
  }

  fun addCustomTeam(
    name: String,
    shortName: String,
    leagueId: String,
    eloRating: Double,
    homeGf: Double,
    homeGa: Double,
    awayGf: Double,
    awayGa: Double,
    style: TacticalStyle,
    assignToHome: Boolean,
  ) {
    val cleanName = name.trim()
    if (cleanName.isBlank()) return
    val cleanShort = shortName.trim().ifBlank { cleanName.filter(Char::isLetter).take(3) }.uppercase(Locale.US)
    val id = "custom_${System.currentTimeMillis()}"
    val entity = TeamEntity(
      id = id,
      name = cleanName,
      shortName = cleanShort,
      leagueId = leagueId,
      eloRating = eloRating.coerceIn(1200.0, 2200.0),
      homeGoalsScoredPerGame = homeGf.coerceIn(0.3, 4.0),
      homeGoalsConcededPerGame = homeGa.coerceIn(0.3, 3.8),
      awayGoalsScoredPerGame = awayGf.coerceIn(0.2, 3.8),
      awayGoalsConcededPerGame = awayGa.coerceIn(0.3, 4.0),
      homeXgFor = null,
      homeXgAgainst = null,
      awayXgFor = null,
      awayXgAgainst = null,
      matchesPlayed = 15,
      tacticalStyleName = style.name,
      badgeColorHex = 0xFF10B981,
      formLast5 = "WDLWD",
    )
    viewModelScope.launch {
      repository.addCustomTeam(entity)
      val profile = entity.toDomain()
      if (assignToHome) selectLabHomeTeam(profile) else selectLabAwayTeam(profile)
      _snackbarEvents.tryEmit("Added $cleanName & loaded into Match Lab")
    }
  }

  fun swapLabTeams() {
    val st = labStateFlow.value
    val reverseFixture = uiState.value.allFixtures
      .map { it.fixture }
      .firstOrNull { it.homeTeamId == st.awayTeamId && it.awayTeamId == st.homeTeamId }
    if (reverseFixture != null) {
      labStateFlow.value = buildLabStateFromFixture(reverseFixture)
      return
    }
    labStateFlow.value = st.copy(
      loadedFixtureId = null,
      homeTeamId = st.awayTeamId,
      awayTeamId = st.homeTeamId,
      homeStyleOverride = st.awayStyleOverride,
      awayStyleOverride = st.homeStyleOverride,
      context = st.context.copy(home = st.context.away, away = st.context.home),
      homeOddsText = st.awayOddsText,
      awayOddsText = st.homeOddsText,
      openHomeOddsText = st.openAwayOddsText,
      openAwayOddsText = st.openHomeOddsText,
    )
  }

  fun clearLabOdds() {
    labStateFlow.update {
      it.copy(
        homeOddsText = "",
        drawOddsText = "",
        awayOddsText = "",
        over25OddsText = "",
        under25OddsText = "",
        bttsYesOddsText = "",
        bttsNoOddsText = "",
        openHomeOddsText = "",
        openDrawOddsText = "",
        openAwayOddsText = "",
      )
    }
  }

  fun autoFillFairOdds() {
    val fc = uiState.value.labForecast ?: return
    fun fair(p: Double): String = (1.0 / p.coerceIn(0.02, 0.98)).fmt2()
    labStateFlow.update {
      it.copy(
        homeOddsText = fair(fc.probHomeWin),
        drawOddsText = fair(fc.probDraw),
        awayOddsText = fair(fc.probAwayWin),
        over25OddsText = fair(fc.probOver25),
        under25OddsText = fair(fc.probUnder25),
        bttsYesOddsText = fair(fc.probBttsYes),
        bttsNoOddsText = fair(fc.probBttsNo),
      )
    }
    _snackbarEvents.tryEmit("Filled fair no-vig model odds")
  }

  fun quickPasteOddsLine(rawLine: String) {
    val numbers = Regex("""\d+(\.\d+)?""")
      .findAll(rawLine)
      .mapNotNull { it.value.toDoubleOrNull() }
      .filter { it > 1.01 && it < 100.0 }
      .toList()
    if (numbers.size < 3) {
      _snackbarEvents.tryEmit("Enter at least 3 decimal odds (e.g. 1.92 3.10 4.30)")
      return
    }
    labStateFlow.update { st ->
      st.copy(
        homeOddsText = numbers[0].fmt2(),
        drawOddsText = numbers[1].fmt2(),
        awayOddsText = numbers[2].fmt2(),
        over25OddsText = numbers.getOrNull(3)?.fmt2() ?: st.over25OddsText,
        under25OddsText = numbers.getOrNull(4)?.fmt2() ?: st.under25OddsText,
        bttsYesOddsText = numbers.getOrNull(5)?.fmt2() ?: st.bttsYesOddsText,
        bttsNoOddsText = numbers.getOrNull(6)?.fmt2() ?: st.bttsNoOddsText,
      )
    }
    _snackbarEvents.tryEmit("Parsed ${minOf(numbers.size, 7)} odds values")
  }

  fun updateLabState(transform: (MatchLabState) -> MatchLabState) {
    labStateFlow.update { prev ->
      val next = transform(prev)
      if (next.context != prev.context || next.homeStyleOverride != prev.homeStyleOverride || next.awayStyleOverride != prev.awayStyleOverride) {
        next.copy(isAutoContextActive = false, autoContextSource = "Manual Override")
      } else {
        next
      }
    }
  }

  fun updateLabHomeModifiers(transform: (TeamContextModifiers) -> TeamContextModifiers) {
    labStateFlow.update { st ->
      st.copy(
        context = st.context.copy(home = transform(st.context.home)),
        isAutoContextActive = false,
        autoContextSource = "Manual Override",
      )
    }
  }

  fun updateLabAwayModifiers(transform: (TeamContextModifiers) -> TeamContextModifiers) {
    labStateFlow.update { st ->
      st.copy(
        context = st.context.copy(away = transform(st.context.away)),
        isAutoContextActive = false,
        autoContextSource = "Manual Override",
      )
    }
  }

  fun resetLabModifiers() {
    val st = labStateFlow.value
    val exactFixture = uiState.value.allFixtures
      .map { it.fixture }
      .firstOrNull { it.homeTeamId == st.homeTeamId && it.awayTeamId == st.awayTeamId }
    if (exactFixture != null) {
      labStateFlow.value = buildLabStateFromFixture(exactFixture)
      _snackbarEvents.tryEmit("Restored auto-calculated real-life factors")
      return
    }
    val home = uiState.value.teams.firstOrNull { it.id == st.homeTeamId }
    val away = uiState.value.teams.firstOrNull { it.id == st.awayTeamId }
    val league = uiState.value.leagues.firstOrNull { it.id == st.selectedLeagueId }
    if (home != null && away != null && league != null) {
      val resolved = AutoContextResolver.resolveForCustomPair(home, away, league)
      labStateFlow.update {
        it.copy(
          homeStyleOverride = null,
          awayStyleOverride = null,
          context = resolved.context,
          isAutoContextActive = true,
          autoContextSource = resolved.sourceLabel,
          autoContextTags = resolved.summaryTags,
        )
      }
      _snackbarEvents.tryEmit("Re-applied auto-calculated factors")
    } else {
      labStateFlow.update {
        it.copy(
          homeStyleOverride = null,
          awayStyleOverride = null,
          context = MatchContext(),
          isAutoContextActive = true,
          autoContextSource = "Auto-Calculated",
          autoContextTags = listOf("Clean Baseline"),
        )
      }
    }
  }

  fun logCurrentLabPrediction() {
    val forecast = uiState.value.labForecast ?: return
    val fixtureId = uiState.value.labState.loadedFixtureId
    viewModelScope.launch {
      repository.logPointInTimePrediction(fixtureId, forecast)
      _snackbarEvents.tryEmit("Logged forecast for ${forecast.homeTeam.shortName} vs ${forecast.awayTeam.shortName}")
    }
  }

  fun settlePrediction(log: PredictionLogEntity, homeGoals: Int, awayGoals: Int) {
    viewModelScope.launch {
      repository.settlePrediction(log, homeGoals, awayGoals)
      _snackbarEvents.tryEmit("Settled ${log.homeTeamName} $homeGoals–$awayGoals ${log.awayTeamName} • Elo & stats updated")
    }
  }

  fun deletePredictionLog(logId: Long) {
    viewModelScope.launch {
      repository.deletePredictionLog(logId)
      _snackbarEvents.tryEmit("Prediction log entry removed")
    }
  }

  fun applyAutoTune() {
    val rec = uiState.value.autoTuneRecommendation ?: return
    repository.preferencesStore.setMarketCalibrationBlend(rec.recommendedMarketBlend)
    repository.preferencesStore.setEloAnchorStrength(rec.recommendedEloAnchor)
    repository.preferencesStore.setStrictValueThreshold(rec.recommendedEdgeThresholdPct)
    repository.preferencesStore.setCalibrationTemperature(rec.recommendedTemperature)
    _snackbarEvents.tryEmit(
      "Applied Auto-Tune (Temp ${String.format(Locale.US, "%.2f", rec.recommendedTemperature)} • Market ${(rec.recommendedMarketBlend * 100).toInt()}%)",
    )
  }

  // --- Settings & Sync ---

  fun saveSharedFeedUrl(url: String) {
    repository.preferencesStore.setSharedFeedUrl(url)
    if (repository.preferencesStore.state.value.autoSyncEnabled && url.isNotBlank()) {
      FeedSyncScheduler.schedulePeriodicSync(getApplication())
    }
    _snackbarEvents.tryEmit("Shared cache feed URL saved")
  }

  fun syncSharedCacheFeed(url: String) {
    if (isSyncingFlow.value) return
    repository.preferencesStore.setSharedFeedUrl(url)
    viewModelScope.launch {
      isSyncingFlow.value = true
      try {
        val res = repository.syncSharedCacheFeed(url)
        BetculatorWidgetProvider.requestUpdate(getApplication())
        if (res.success) {
          BetculatorNotificationHelper.evaluateAndNotify(getApplication(), repository)
        }
        _snackbarEvents.tryEmit("${res.provider}: ${res.message}")
      } catch (err: Exception) {
        _snackbarEvents.tryEmit("Sync error: ${err.message ?: "Unable to refresh"}")
      } finally {
        isSyncingFlow.value = false
      }
    }
  }

  fun refreshMatches() {
    val url = repository.preferencesStore.state.value.sharedFeedUrl
    if (url.isBlank()) {
      _snackbarEvents.tryEmit("Add your Shared Cache Feed URL in Settings to pull live updates")
      return
    }
    syncSharedCacheFeed(url)
  }

  fun setAutoSyncEnabled(enabled: Boolean) {
    repository.preferencesStore.setAutoSyncEnabled(enabled)
    if (enabled) {
      FeedSyncScheduler.schedulePeriodicSync(getApplication())
      _snackbarEvents.tryEmit("Background auto-sync enabled (every 8h)")
    } else {
      FeedSyncScheduler.cancelPeriodicSync(getApplication())
      _snackbarEvents.tryEmit("Background auto-sync paused")
    }
  }

  fun saveApiKeys(footballData: String, apiFootball: String, oddsApi: String) {
    repository.preferencesStore.saveApiKeys(footballData, apiFootball, oddsApi)
    _snackbarEvents.tryEmit("API credentials saved locally")
  }

  fun setXgBlendWeight(weight: Double) = repository.preferencesStore.setXgBlendWeight(weight)
  fun setMarketCalibrationBlend(weight: Double) = repository.preferencesStore.setMarketCalibrationBlend(weight)
  fun setEloAnchorStrength(strength: Double) = repository.preferencesStore.setEloAnchorStrength(strength)
  fun setEnableDixonColes(enabled: Boolean) = repository.preferencesStore.setEnableDixonColes(enabled)
  fun setEnableSmallSampleShrinkage(enabled: Boolean) = repository.preferencesStore.setEnableSmallSampleShrinkage(enabled)
  fun setStrictValueThreshold(thresholdPct: Double) = repository.preferencesStore.setStrictValueThreshold(thresholdPct)
  fun setCalibrationTemperature(temperature: Double) = repository.preferencesStore.setCalibrationTemperature(temperature)
  fun setThemeMode(mode: ThemeMode) = repository.preferencesStore.setThemeMode(mode)
  fun setAccentTheme(accent: AppAccentTheme) = repository.preferencesStore.setAccentTheme(accent)
  fun dismissDisclaimer() = repository.preferencesStore.dismissDisclaimer()

  fun togglePinnedLeague(leagueId: String) {
    repository.preferencesStore.togglePinnedLeague(leagueId)
  }

  fun setHideDemoFixturesWhenLive(hide: Boolean) {
    repository.preferencesStore.setHideDemoFixturesWhenLive(hide)
    BetculatorWidgetProvider.requestUpdate(getApplication())
  }

  fun setVirtualBankroll(bankroll: Double) {
    repository.preferencesStore.setVirtualBankroll(bankroll)
  }

  fun setNotificationsEnabled(enabled: Boolean) {
    repository.preferencesStore.setNotificationsEnabled(enabled)
    if (enabled) {
      BetculatorNotificationHelper.ensureChannel(getApplication())
      _snackbarEvents.tryEmit("Match kickoff, injury & value alerts enabled")
    } else {
      _snackbarEvents.tryEmit("Match alerts paused")
    }
  }

  fun syncFootballData(competitionCode: String, leagueId: String) {
    viewModelScope.launch {
      isSyncingFlow.value = true
      val res = repository.syncFootballDataOrg(competitionCode, leagueId)
      isSyncingFlow.value = false
      _snackbarEvents.tryEmit("${res.provider}: ${res.message}")
    }
  }

  fun syncApiFootball(leagueApiId: Int, leagueId: String, displayName: String) {
    viewModelScope.launch {
      isSyncingFlow.value = true
      val res = repository.syncApiFootball(leagueApiId, leagueId, displayName)
      isSyncingFlow.value = false
      _snackbarEvents.tryEmit("${res.provider}: ${res.message}")
    }
  }

  fun syncTheOddsApi(sportKey: String) {
    viewModelScope.launch {
      isSyncingFlow.value = true
      val res = repository.syncTheOddsApi(sportKey)
      isSyncingFlow.value = false
      _snackbarEvents.tryEmit("${res.provider}: ${res.message}")
    }
  }

  private fun buildFreshPairLabState(
    home: TeamProfile?,
    away: TeamProfile?,
    fallbackLeagueId: String,
  ): MatchLabState {
    val homeId = home?.id ?: labStateFlow.value.homeTeamId
    val awayId = away?.id ?: labStateFlow.value.awayTeamId

    val exactFixture = uiState.value.allFixtures
      .map { it.fixture }
      .firstOrNull { it.homeTeamId == homeId && it.awayTeamId == awayId }
    if (exactFixture != null) {
      return buildLabStateFromFixture(exactFixture)
    }

    val resolvedLeagueId = when {
      home != null && away != null && home.leagueId == away.leagueId -> home.leagueId
      home != null && away != null -> {
        val hReg = SeedDataProvider.leagueRegionById[home.leagueId]
        val aReg = SeedDataProvider.leagueRegionById[away.leagueId]
        when {
          hReg == "Africa" && aReg == "Africa" -> "caf_cl"
          hReg == "Europe" && aReg == "Europe" -> "ucl"
          hReg == "Americas" && aReg == "Americas" -> "libertadores"
          else -> home.leagueId
        }
      }
      home != null -> home.leagueId
      else -> fallbackLeagueId
    }

    val resolvedLeague = uiState.value.leagues.firstOrNull { it.id == resolvedLeagueId }
    val autoResolved = if (home != null && away != null && resolvedLeague != null) {
      AutoContextResolver.resolveForCustomPair(home, away, resolvedLeague)
    } else {
      null
    }

    return MatchLabState(
      loadedFixtureId = null,
      selectedLeagueId = resolvedLeagueId,
      homeTeamId = homeId,
      awayTeamId = awayId,
      homeStyleOverride = null,
      awayStyleOverride = null,
      context = autoResolved?.context ?: MatchContext(),
      isAutoContextActive = true,
      autoContextSource = autoResolved?.sourceLabel ?: "Auto-Calculated",
      autoContextTags = autoResolved?.summaryTags ?: listOf("Clean Baseline"),
      homeOddsText = "",
      drawOddsText = "",
      awayOddsText = "",
      over25OddsText = "",
      under25OddsText = "",
      bttsYesOddsText = "",
      bttsNoOddsText = "",
      openHomeOddsText = "",
      openDrawOddsText = "",
      openAwayOddsText = "",
    )
  }

  private fun buildLabStateFromFixture(f: FixtureEntity): MatchLabState {
    val ctx = f.toDefaultContext()
    val home = uiState.value.teams.firstOrNull { it.id == f.homeTeamId }
    val away = uiState.value.teams.firstOrNull { it.id == f.awayTeamId }
    val tags = AutoContextResolver.summarizeContextTags(
      homeShort = home?.shortName ?: "HOM",
      awayShort = away?.shortName ?: "AWY",
      ctx = ctx,
    )
    return MatchLabState(
      loadedFixtureId = f.id,
      selectedLeagueId = f.leagueId,
      homeTeamId = f.homeTeamId,
      awayTeamId = f.awayTeamId,
      homeStyleOverride = null,
      awayStyleOverride = null,
      context = ctx,
      isAutoContextActive = true,
      autoContextSource = "Auto-Calculated (Schedule, Standings & Fixture Feed)",
      autoContextTags = tags,
      homeOddsText = f.homeOdds?.fmt2() ?: "",
      drawOddsText = f.drawOdds?.fmt2() ?: "",
      awayOddsText = f.awayOdds?.fmt2() ?: "",
      over25OddsText = f.over25Odds?.fmt2() ?: "",
      under25OddsText = f.under25Odds?.fmt2() ?: "",
      bttsYesOddsText = f.bttsYesOdds?.fmt2() ?: "",
      bttsNoOddsText = f.bttsNoOdds?.fmt2() ?: "",
      openHomeOddsText = f.openingHomeOdds?.fmt2() ?: "",
      openDrawOddsText = f.openingDrawOdds?.fmt2() ?: "",
      openAwayOddsText = f.openingAwayOdds?.fmt2() ?: "",
    )
  }

  private fun Double.fmt2(): String = String.format(Locale.US, "%.2f", this)

  private fun computeFeedFreshnessLabel(
    hasLiveFixtures: Boolean,
    generatedAtUtc: String,
    lastSyncEpochMs: Long,
  ): String {
    if (!hasLiveFixtures) return "Offline Demo"
    val refInstant = runCatching {
      if (generatedAtUtc.isNotBlank()) OffsetDateTime.parse(generatedAtUtc).toInstant() else null
    }.getOrNull() ?: if (lastSyncEpochMs > 0L) Instant.ofEpochMilli(lastSyncEpochMs) else null
    if (refInstant == null) return "Live Feed"
    val mins = Duration.between(refInstant, Instant.now()).toMinutes().coerceAtLeast(0L)
    return when {
      mins < 5L -> "Live • Just now"
      mins < 60L -> "Live • ${mins}m ago"
      mins < 24 * 60L -> "Live • ${mins / 60L}h ago"
      else -> "Live • ${mins / (24 * 60L)}d ago"
    }
  }

  private data class BaseData(
    val leagues: List<LeagueParams>,
    val teams: List<TeamProfile>,
    val fixtures: List<FixtureEntity>,
    val logs: List<PredictionLogEntity>,
    val prefs: AppPreferences,
  )

  private data class QueryFilters(
    val leagueFilter: String,
    val dayFilter: String,
    val preset: SmartMatchPreset,
    val query: String,
  )

  private data class FilterAndLab(
    val leagueFilter: String,
    val dayFilter: String,
    val preset: SmartMatchPreset,
    val query: String,
    val labState: MatchLabState,
    val slipLegs: List<SlipLeg>,
    val syncing: Boolean,
  )
}

fun extractFixtureDayKey(kickoffLabel: String): String {
  val prefix = kickoffLabel.trim().take(3).uppercase(Locale.US)
  return when (prefix) {
    "MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN" -> prefix
    else -> "OTHER"
  }
}
