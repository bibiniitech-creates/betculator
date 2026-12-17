package com.bibiniitech.betcalculator.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalibrationCalculatorTest {

  @Test
  fun perfectPredictionsProduceZeroBrierAndZeroRps() {
    val records = listOf(
      SettledPredictionRecord(1.0, 0.0, 0.0, 2, 0, "HOM Win (1)", 1.0, true),
      SettledPredictionRecord(0.0, 1.0, 0.0, 1, 1, "Draw (X)", 1.0, true),
      SettledPredictionRecord(0.0, 0.0, 1.0, 0, 2, "AWY Win (2)", 1.0, true),
    )
    val summary = CalibrationCalculator.computeSummary(records)
    assertEquals(3, summary.settledCount)
    assertEquals(0.0, summary.brierScore, 1e-6)
    assertEquals(0.0, summary.rankedProbabilityScore, 1e-6)
    assertEquals(1.0, summary.top1X2HitRate, 1e-6)
    assertEquals(1.0, summary.recommendedPickHitRate, 1e-6)
  }

  @Test
  fun uniformPredictionsMatchTheoreticalBaselineBrier() {
    val records = listOf(
      SettledPredictionRecord(1.0 / 3.0, 1.0 / 3.0, 1.0 / 3.0, 1, 0, "HOM Win (1)", 1.0 / 3.0, true),
      SettledPredictionRecord(1.0 / 3.0, 1.0 / 3.0, 1.0 / 3.0, 0, 1, "HOM Win (1)", 1.0 / 3.0, false),
    )
    val summary = CalibrationCalculator.computeSummary(records)
    // (2/3)^2 + (1/3)^2 + (1/3)^2 = 6/9 = 0.6667
    assertEquals(2.0 / 3.0, summary.brierScore, 1e-4)
    assertTrue(summary.buckets.isNotEmpty())
    assertEquals(6, summary.buckets.sumOf { it.count })
  }
}
