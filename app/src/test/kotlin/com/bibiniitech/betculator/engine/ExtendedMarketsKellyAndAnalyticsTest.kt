package com.bibiniitech.betculator.engine

import com.bibiniitech.betculator.data.BetculatorRepository
import com.bibiniitech.betculator.data.SeedDataProvider
import com.bibiniitech.betculator.data.local.PredictionLogEntity
import com.bibiniitech.betculator.ui.screens.filterPredictionLogsForStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtendedMarketsKellyAndAnalyticsTest {

  @Test
  fun extendedMarketsAreMathematicallyConsistentWithMatrix() {
    val league = SeedDataProvider.leagues.first { it.id == "epl" }.toDomain()
    val home = SeedDataProvider.teams.first { it.id == "epl_ars" }.toDomain()
    val away = SeedDataProvider.teams.first { it.id == "epl_che" }.toDomain()

    val fc = DixonColesEngine.forecastMatch(home, away, league)
    val ext = fc.extendedMarkets

    // Monotonicity invariants
    assertTrue(ext.homeOver05 >= ext.homeOver15)
    assertTrue(ext.awayOver05 >= ext.awayOver15)
    assertTrue(ext.homeCleanSheet >= ext.homeWinToNil)
    assertTrue(ext.awayCleanSheet >= ext.awayWinToNil)
    assertTrue(ext.homeAhMinus05 >= ext.homeAhMinus15)
    assertTrue(ext.homeAhPlus15 >= ext.homeAhPlus05)
    assertTrue(ext.prob1XAndOver15 >= ext.probHomeWinAndOver15)
    assertTrue(fc.probBttsYes >= ext.probBttsAndOver25)

    // Exact consistency with 1X2 (no market blend)
    assertEquals(fc.probHomeWin, ext.homeAhMinus05, 1e-6)
    assertEquals(fc.probDoubleChanceX2, ext.awayAhPlus05, 1e-6)
    assertEquals(1.0, ext.homeAhMinus15 + ext.awayAhPlus15, 1e-6)
    assertEquals(1.0, ext.awayAhMinus15 + ext.homeAhPlus15, 1e-6)
  }

  @Test
  fun evaluateSelectionOutcomeCoversAllClassicAndExtendedMarkets() {
    // 2-1 Home Win
    assertTrue(BetculatorRepository.evaluateSelectionOutcome("ARS Win (1)", 2, 1, "Arsenal", "Chelsea"))
    assertFalse(BetculatorRepository.evaluateSelectionOutcome("Draw (X)", 2, 1, "Arsenal", "Chelsea"))
    assertTrue(BetculatorRepository.evaluateSelectionOutcome("Over 1.5 Goals", 2, 1, "Arsenal", "Chelsea"))
    assertTrue(BetculatorRepository.evaluateSelectionOutcome("Over 2.5 Goals", 2, 1, "Arsenal", "Chelsea"))
    assertTrue(BetculatorRepository.evaluateSelectionOutcome("Under 3.5 Goals", 2, 1, "Arsenal", "Chelsea"))
    assertTrue(BetculatorRepository.evaluateSelectionOutcome("12 (No Draw)", 2, 1, "Arsenal", "Chelsea"))
    assertTrue(BetculatorRepository.evaluateSelectionOutcome("ARS DNB", 2, 1, "Arsenal", "Chelsea"))
    assertFalse(BetculatorRepository.evaluateSelectionOutcome("CHE DNB", 2, 1, "Arsenal", "Chelsea"))
    assertTrue(BetculatorRepository.evaluateSelectionOutcome("BTTS & Over 2.5", 2, 1, "Arsenal", "Chelsea"))
    assertTrue(BetculatorRepository.evaluateSelectionOutcome("1X & Under 3.5", 2, 1, "Arsenal", "Chelsea"))
    assertTrue(BetculatorRepository.evaluateSelectionOutcome("ARS Win & Over 1.5", 2, 1, "Arsenal", "Chelsea"))
    assertFalse(BetculatorRepository.evaluateSelectionOutcome("ARS AH -1.5", 2, 1, "Arsenal", "Chelsea"))
    assertTrue(BetculatorRepository.evaluateSelectionOutcome("CHE AH +1.5", 2, 1, "Arsenal", "Chelsea"))
    assertTrue(BetculatorRepository.evaluateSelectionOutcome("ARS Team Over 1.5", 2, 1, "Arsenal", "Chelsea"))
    assertFalse(BetculatorRepository.evaluateSelectionOutcome("ARS Clean Sheet", 2, 1, "Arsenal", "Chelsea"))

    // 2-0 Home Win
    assertTrue(BetculatorRepository.evaluateSelectionOutcome("ARS Clean Sheet", 2, 0, "Arsenal", "Chelsea"))
    assertTrue(BetculatorRepository.evaluateSelectionOutcome("ARS Win to Nil", 2, 0, "Arsenal", "Chelsea"))
    assertTrue(BetculatorRepository.evaluateSelectionOutcome("ARS AH -1.5", 2, 0, "Arsenal", "Chelsea"))
    assertFalse(BetculatorRepository.evaluateSelectionOutcome("CHE Team Over 0.5", 2, 0, "Arsenal", "Chelsea"))
  }

  @Test
  fun slipCalculatorComputesCappedFractionalKellyStakes() {
    val legs = listOf(
      SlipLeg("1", "ARS vs CHE", "Premier League", "ARS Win (1)", 0.65, 1.90),
      SlipLeg("2", "KOT vs HFO", "Ghana PL", "KOT Win (1)", 0.72, 1.70),
    )
    val summary = SlipCalculator.evaluate(legs, bankroll = 1000.0)
    assertTrue("Expected positive EV", (summary.combinedEvPct ?: 0.0) > 0.0)
    assertTrue("Expected positive quarter Kelly %", summary.quarterKellyPct > 0.0)
    assertTrue("Quarter Kelly must be conservatively capped <= 4%", summary.quarterKellyPct <= 4.0)
    assertEquals(summary.bankroll * (summary.quarterKellyPct / 100.0), summary.quarterKellyStake, 1e-4)
    assertTrue(summary.halfKellyStake >= summary.quarterKellyStake)
  }

  @Test
  fun calibrationSummaryComputesLeagueMarketRoiAndClv() {
    val records = listOf(
      SettledPredictionRecord(0.60, 0.25, 0.15, 2, 0, "Home Win (1)", 0.60, true, "Premier League", "1X2", 2.00, 1.85),
      SettledPredictionRecord(0.55, 0.25, 0.20, 0, 1, "Home Win (1)", 0.55, false, "Premier League", "1X2", 1.90, 1.95),
      SettledPredictionRecord(0.62, 0.23, 0.15, 3, 1, "Over 2.5 Goals", 0.62, true, "Ghana PL", "Goals", 2.10, 1.95),
    )
    val summary = CalibrationCalculator.computeSummary(records)

    // Flat-stake P&L: (+1.0) + (-1.0) + (+1.1) = +1.10u across 3 picks => +36.67% ROI
    assertEquals(1.10, summary.totalUnitsPl, 1e-4)
    assertEquals((1.10 / 3.0) * 100.0, summary.flatStakeRoiPct, 1e-3)
    assertEquals(4, summary.cumulativePlSeries.size) // 0.0, 1.0, 0.0, 1.1
    assertNotNull(summary.avgClvPct)
    assertTrue("Expected positive average CLV", summary.avgClvPct!! > 0.0)

    assertEquals(2, summary.byLeague.size)
    assertEquals(2, summary.byMarket.size)
    val gpl = summary.byLeague.first { it.name == "Ghana PL" }
    assertEquals(1.0, gpl.hitRate, 1e-6)
    assertEquals(1.10, gpl.unitsProfitLoss, 1e-4)
  }

  @Test
  fun statsAllFilterLimitsToPast10DaysAndSupportsLeagueFiltering() {
    val now = 1_800_000_000_000L
    val dayMs = 86_400_000L

    fun makeLog(id: Long, league: String, daysOffset: Long, settled: Boolean) = PredictionLogEntity(
      id = id,
      fixtureId = "fd_$id",
      leagueName = league,
      homeTeamId = "h$id",
      awayTeamId = "a$id",
      homeTeamName = "Home $id",
      awayTeamName = "Away $id",
      createdAtMillis = now + daysOffset * dayMs,
      lambdaHome = 1.6,
      lambdaAway = 1.1,
      probHome = 0.55,
      probDraw = 0.25,
      probAway = 0.20,
      probOver25 = 0.52,
      probBttsYes = 0.50,
      recommendedMarket = "1X2",
      recommendedSelection = "HOM Win (1)",
      recommendedProb = 0.55,
      recommendedOdds = 1.90,
      edgePct = 4.0,
      confidenceScore = 72,
      volatilityLabel = "Low Volatility",
      isSettled = settled,
    )

    val logs = listOf(
      makeLog(1, "Premier League", 1, false),   // upcoming (tomorrow) -> included in All 10d & Pending
      makeLog(2, "Premier League", -3, true),   // 3d ago -> included in All 10d & Settled
      makeLog(3, "LaLiga", -9, true),           // 9d ago -> included in All 10d & Settled
      makeLog(4, "LaLiga", -14, true),          // 14d ago -> EXCLUDED from All 10d, kept in Settled
    )

    val all10d = filterPredictionLogsForStats(logs, logTab = 0, selectedLeagueName = "ALL", nowMillis = now)
    assertEquals(listOf(1L, 2L, 3L), all10d.map { it.id })

    val all10dEpl = filterPredictionLogsForStats(logs, logTab = 0, selectedLeagueName = "Premier League", nowMillis = now)
    assertEquals(listOf(1L, 2L), all10dEpl.map { it.id })

    val pendingLaLiga = filterPredictionLogsForStats(logs, logTab = 1, selectedLeagueName = "LaLiga", nowMillis = now)
    assertTrue(pendingLaLiga.isEmpty())

    val settledLaLiga = filterPredictionLogsForStats(logs, logTab = 2, selectedLeagueName = "LaLiga", nowMillis = now)
    assertEquals(listOf(3L, 4L), settledLaLiga.map { it.id })
  }
}
