package com.bibiniitech.betculator.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SlipAndAutoTuneTest {

  @Test
  fun slipCalculatorComputesCombinedProbFairOddsAndPositiveEv() {
    val legs = listOf(
      SlipLeg("1", "KOT vs HFO", "Ghana PL", "KOT Win (1)", 0.60, 1.90),
      SlipLeg("2", "ARS vs CHE", "Premier League", "ARS Win (1)", 0.55, 2.00),
    )
    val summary = SlipCalculator.evaluate(legs)
    assertEquals(0.33, summary.combinedModelProb, 1e-6)
    assertEquals(1.0 / 0.33, summary.combinedFairOdds, 1e-4)
    assertNotNull(summary.combinedBookmakerOdds)
    assertEquals(3.80, summary.combinedBookmakerOdds!!, 1e-6)
    // EV = (0.33 * 3.80 - 1) * 100 = +25.4%
    assertTrue("Expected positive EV", (summary.combinedEvPct ?: 0.0) > 20.0)
    assertEquals(SlipRiskTier.BALANCED, summary.riskTier)
  }

  @Test
  fun h2hHomeDominanceIncreasesHomeExpectedGoalsAndEmitsFactor() {
    val league = LeagueParams("epl", "Premier League", "England")
    val teamA = TeamProfile("a", "Club A", "CLA", "epl", 1750.0, 1.6, 1.0, 1.2, 1.2)
    val teamB = TeamProfile("b", "Club B", "CLB", "epl", 1750.0, 1.6, 1.0, 1.2, 1.2)

    val neutral = DixonColesEngine.forecastMatch(teamA, teamB, league, MatchContext(h2hTrend = H2HTrend.BALANCED))
    val homeH2h = DixonColesEngine.forecastMatch(teamA, teamB, league, MatchContext(h2hTrend = H2HTrend.HOME_EDGE))

    assertTrue("Home H2H edge should lift home lambda", homeH2h.lambdaHome > neutral.lambdaHome)
    assertTrue("Home H2H edge should trim away lambda", homeH2h.lambdaAway < neutral.lambdaAway)
    assertTrue(homeH2h.explanationFactors.any { it.title.contains("Head-to-Head") })
  }

  @Test
  fun autoTuneDetectsOverconfidentHistoryAndImprovesBrierScore() {
    // Deliberately overconfident 95% predictions that miss 40% of the time
    val overconfidentRecords = listOf(
      SettledPredictionRecord(0.95, 0.03, 0.02, 2, 0, "1", 0.95, true),
      SettledPredictionRecord(0.95, 0.03, 0.02, 1, 0, "1", 0.95, true),
      SettledPredictionRecord(0.95, 0.03, 0.02, 3, 1, "1", 0.95, true),
      SettledPredictionRecord(0.95, 0.03, 0.02, 1, 1, "1", 0.95, false),
      SettledPredictionRecord(0.95, 0.03, 0.02, 0, 2, "1", 0.95, false),
      SettledPredictionRecord(0.95, 0.03, 0.02, 2, 1, "1", 0.95, true),
    )
    val rec = CalibrationCalculator.autoTuneFromHistory(
      records = overconfidentRecords,
      currentMarketBlend = 0.15,
      currentEloAnchor = 0.22,
    )
    assertEquals(6, rec.sampleSize)
    assertTrue("Tuned Brier (${rec.tunedBrier}) should improve over current (${rec.currentBrier})", rec.tunedBrier < rec.currentBrier)
    assertTrue("Should suggest higher market blend for overconfident model", rec.recommendedMarketBlend >= 0.20)
    assertTrue("Should recommend cooling temperature (< 0.92) for overconfident history", rec.recommendedTemperature < 0.92)
  }
}
