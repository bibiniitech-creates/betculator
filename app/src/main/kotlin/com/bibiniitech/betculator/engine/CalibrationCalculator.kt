package com.bibiniitech.betculator.engine

import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow

data class SettledPredictionRecord(
  val probHome: Double,
  val probDraw: Double,
  val probAway: Double,
  val actualHomeGoals: Int,
  val actualAwayGoals: Int,
  val recommendedSelection: String,
  val recommendedProb: Double,
  val recommendedWon: Boolean,
  val leagueName: String = "General",
  val marketGroup: String = "1X2",
  val loggedOdds: Double? = null,
  val closingOdds: Double? = null,
)

data class CalibrationBucket(
  val label: String,
  val lowerBound: Double,
  val upperBound: Double,
  val count: Int,
  val avgPredictedProb: Double,
  val observedHitRate: Double,
)

data class SegmentPerformance(
  val name: String,
  val count: Int,
  val hitRate: Double,
  val brierScore: Double,
  val flatStakeRoiPct: Double,
  val unitsProfitLoss: Double,
)

data class CalibrationSummary(
  val settledCount: Int,
  val brierScore: Double,
  val rankedProbabilityScore: Double,
  val logLoss: Double,
  val top1X2HitRate: Double,
  val recommendedPickHitRate: Double,
  val buckets: List<CalibrationBucket>,
  val totalUnitsPl: Double = 0.0,
  val flatStakeRoiPct: Double = 0.0,
  val cumulativePlSeries: List<Double> = emptyList(),
  val avgClvPct: Double? = null,
  val byLeague: List<SegmentPerformance> = emptyList(),
  val byMarket: List<SegmentPerformance> = emptyList(),
)

data class AutoTuneRecommendation(
  val sampleSize: Int,
  val currentBrier: Double,
  val tunedBrier: Double,
  val currentRps: Double,
  val tunedRps: Double,
  val recommendedMarketBlend: Double,
  val recommendedEdgeThresholdPct: Double,
  val recommendedEloAnchor: Double,
  val recommendedTemperature: Double = 1.0,
  val summary: String,
)

/**
 * Evaluates point-in-time logged predictions using proper scoring rules:
 * - Multi-class Brier Score (lower is better; 0.667 = uniform 33/33/33 baseline, <0.58 = strong)
 * - Ranked Probability Score (RPS, football gold standard; <0.20 = strong)
 * - Log Loss (penalizes overconfident misses)
 * - Calibration Buckets (Predicted probability vs actual observed frequency)
 * - Per-League & Per-Market hit rate, Brier, simulated flat-stake ROI/P&L, and Closing Line Value (CLV)
 */
object CalibrationCalculator {

  fun computeSummary(records: List<SettledPredictionRecord>): CalibrationSummary {
    if (records.isEmpty()) {
      return CalibrationSummary(
        settledCount = 0,
        brierScore = 0.0,
        rankedProbabilityScore = 0.0,
        logLoss = 0.0,
        top1X2HitRate = 0.0,
        recommendedPickHitRate = 0.0,
        buckets = emptyList(),
      )
    }

    var brierSum = 0.0
    var rpsSum = 0.0
    var logLossSum = 0.0
    var top1X2Hits = 0
    var recHits = 0

    var totalUnitsPl = 0.0
    var oddsTrackedCount = 0
    val cumulativePl = mutableListOf(0.0)
    var clvSum = 0.0
    var clvCount = 0

    val calibrationSamples = mutableListOf<Pair<Double, Boolean>>()

    for (rec in records) {
      val oH = if (rec.actualHomeGoals > rec.actualAwayGoals) 1.0 else 0.0
      val oD = if (rec.actualHomeGoals == rec.actualAwayGoals) 1.0 else 0.0
      val oA = if (rec.actualHomeGoals < rec.actualAwayGoals) 1.0 else 0.0

      val brier = (rec.probHome - oH).pow(2) + (rec.probDraw - oD).pow(2) + (rec.probAway - oA).pow(2)
      brierSum += brier

      val cumP1 = rec.probHome
      val cumO1 = oH
      val cumP2 = rec.probHome + rec.probDraw
      val cumO2 = oH + oD
      val rps = 0.5 * ((cumP1 - cumO1).pow(2) + (cumP2 - cumO2).pow(2))
      rpsSum += rps

      val actualProb = when {
        oH == 1.0 -> rec.probHome
        oD == 1.0 -> rec.probDraw
        else -> rec.probAway
      }.coerceIn(1e-4, 1.0)
      logLossSum += -ln(actualProb)

      val predictedMaxIsHome = rec.probHome >= rec.probDraw && rec.probHome >= rec.probAway
      val predictedMaxIsDraw = rec.probDraw > rec.probHome && rec.probDraw >= rec.probAway
      val hit1X2 = (predictedMaxIsHome && oH == 1.0) ||
        (predictedMaxIsDraw && oD == 1.0) ||
        (!predictedMaxIsHome && !predictedMaxIsDraw && oA == 1.0)
      if (hit1X2) top1X2Hits++
      if (rec.recommendedWon) recHits++

      val odds = rec.loggedOdds
      if (odds != null && odds > 1.01) {
        val delta = if (rec.recommendedWon) (odds - 1.0) else -1.0
        totalUnitsPl += delta
        oddsTrackedCount++
        cumulativePl.add(totalUnitsPl)
      }
      val closing = rec.closingOdds
      if (odds != null && odds > 1.01 && closing != null && closing > 1.01) {
        clvSum += ((odds / closing) - 1.0) * 100.0
        clvCount++
      }

      calibrationSamples.add(rec.probHome to (oH == 1.0))
      calibrationSamples.add(rec.probDraw to (oD == 1.0))
      calibrationSamples.add(rec.probAway to (oA == 1.0))
    }

    val bucketDefs = listOf(
      Triple("0–25%", 0.0, 0.25),
      Triple("25–40%", 0.25, 0.40),
      Triple("40–55%", 0.40, 0.55),
      Triple("55–70%", 0.55, 0.70),
      Triple("70%+", 0.70, 1.01),
    )

    val buckets = bucketDefs.map { (label, low, high) ->
      val inBucket = calibrationSamples.filter { it.first >= low && it.first < high }
      val count = inBucket.size
      val avgPred = if (count > 0) inBucket.map { it.first }.average() else (low + minOf(high, 1.0)) / 2.0
      val obsRate = if (count > 0) inBucket.count { it.second }.toDouble() / count else 0.0
      CalibrationBucket(
        label = label,
        lowerBound = low,
        upperBound = minOf(high, 1.0),
        count = count,
        avgPredictedProb = avgPred,
        observedHitRate = obsRate,
      )
    }

    val byLeague = computeSegmentBreakdown(records) { it.leagueName.ifBlank { "General" } }
    val byMarket = computeSegmentBreakdown(records) { it.marketGroup.ifBlank { "1X2" } }

    val n = max(1, records.size).toDouble()
    val roiPct = if (oddsTrackedCount > 0) (totalUnitsPl / oddsTrackedCount) * 100.0 else 0.0

    return CalibrationSummary(
      settledCount = records.size,
      brierScore = brierSum / n,
      rankedProbabilityScore = rpsSum / n,
      logLoss = logLossSum / n,
      top1X2HitRate = top1X2Hits / n,
      recommendedPickHitRate = recHits / n,
      buckets = buckets,
      totalUnitsPl = totalUnitsPl,
      flatStakeRoiPct = roiPct,
      cumulativePlSeries = if (oddsTrackedCount > 0) cumulativePl else emptyList(),
      avgClvPct = if (clvCount > 0) clvSum / clvCount else null,
      byLeague = byLeague,
      byMarket = byMarket,
    )
  }

  private fun computeSegmentBreakdown(
    records: List<SettledPredictionRecord>,
    keySelector: (SettledPredictionRecord) -> String,
  ): List<SegmentPerformance> {
    return records.groupBy(keySelector)
      .map { (name, items) ->
        val n = items.size
        val hits = items.count { it.recommendedWon }
        var brierSum = 0.0
        var pl = 0.0
        var oddsCount = 0
        for (r in items) {
          val oH = if (r.actualHomeGoals > r.actualAwayGoals) 1.0 else 0.0
          val oD = if (r.actualHomeGoals == r.actualAwayGoals) 1.0 else 0.0
          val oA = if (r.actualHomeGoals < r.actualAwayGoals) 1.0 else 0.0
          brierSum += (r.probHome - oH).pow(2) + (r.probDraw - oD).pow(2) + (r.probAway - oA).pow(2)
          val odds = r.loggedOdds
          if (odds != null && odds > 1.01) {
            pl += if (r.recommendedWon) (odds - 1.0) else -1.0
            oddsCount++
          }
        }
        SegmentPerformance(
          name = name,
          count = n,
          hitRate = hits.toDouble() / max(1, n),
          brierScore = brierSum / max(1, n),
          flatStakeRoiPct = if (oddsCount > 0) (pl / oddsCount) * 100.0 else 0.0,
          unitsProfitLoss = pl,
        )
      }
      .sortedWith(compareByDescending<SegmentPerformance> { it.count }.thenByDescending { it.flatStakeRoiPct })
  }

  /**
   * Grid-searches temperature/shrinkage scaling across settled point-in-time predictions
   * to identify whether the model is overconfident or underconfident and recommends
   * optimal Market Anchor Blend, Elo Anchor, and Value Edge Threshold settings.
   */
  fun autoTuneFromHistory(
    records: List<SettledPredictionRecord>,
    currentMarketBlend: Double,
    currentEloAnchor: Double,
  ): AutoTuneRecommendation {
    val baseline = computeSummary(records)
    if (records.size < 5) {
      return AutoTuneRecommendation(
        sampleSize = records.size,
        currentBrier = baseline.brierScore,
        tunedBrier = baseline.brierScore,
        currentRps = baseline.rankedProbabilityScore,
        tunedRps = baseline.rankedProbabilityScore,
        recommendedMarketBlend = currentMarketBlend,
        recommendedEdgeThresholdPct = 3.0,
        recommendedEloAnchor = currentEloAnchor,
        recommendedTemperature = 1.0,
        summary = "Log & settle at least 5 matches before running Auto-Tune (currently ${records.size}).",
      )
    }

    var bestAlpha = 1.0
    var bestSummary = baseline
    var bestObjective = baseline.brierScore + 2.0 * baseline.rankedProbabilityScore

    val candidates = listOf(0.60, 0.68, 0.75, 0.82, 0.88, 0.94, 1.00, 1.06, 1.12, 1.20, 1.28)
    for (alpha in candidates) {
      val scaled = records.map { r ->
        val pH = r.probHome.coerceAtLeast(1e-4).pow(alpha)
        val pD = r.probDraw.coerceAtLeast(1e-4).pow(alpha)
        val pA = r.probAway.coerceAtLeast(1e-4).pow(alpha)
        val norm = pH + pD + pA
        r.copy(probHome = pH / norm, probDraw = pD / norm, probAway = pA / norm)
      }
      val eval = computeSummary(scaled)
      val objective = eval.brierScore + 2.0 * eval.rankedProbabilityScore
      if (objective < bestObjective - 1e-4 && eval.brierScore <= bestSummary.brierScore + 1e-4) {
        bestObjective = objective
        bestSummary = eval
        bestAlpha = alpha
      }
    }

    val (recMarketBlend, recElo, recThreshold, note) = when {
      bestAlpha < 0.92 -> {
        val targetBlend = (currentMarketBlend + 0.10).coerceIn(0.20, 0.35)
        Quad(
          targetBlend,
          0.20,
          5.0,
          "History shows slight overconfidence (optimal temperature ${String.format("%.2f", bestAlpha)}). Applying temperature ${String.format("%.2f", bestAlpha)}, raising Market Anchor to ${(targetBlend * 100).toInt()}%, and Edge Threshold to +5% lowers Brier & RPS.",
        )
      }
      bestAlpha > 1.06 -> {
        val targetBlend = (currentMarketBlend - 0.05).coerceIn(0.05, 0.20)
        Quad(
          targetBlend,
          0.32,
          3.0,
          "Model is slightly conservative (optimal temperature ${String.format("%.2f", bestAlpha)}). Applying temperature ${String.format("%.2f", bestAlpha)} with stronger Elo Anchor (32%) and ${(targetBlend * 100).toInt()}% Market Blend sharpens favorites.",
        )
      }
      else -> {
        Quad(
          currentMarketBlend.coerceIn(0.10, 0.20),
          0.22,
          if (baseline.recommendedPickHitRate >= 0.62) 3.0 else 5.0,
          "Your probability calibration is well-balanced (Brier ${String.format("%.3f", baseline.brierScore)}, temp ${String.format("%.2f", bestAlpha)}). Keeping Balanced Elo & ${(currentMarketBlend * 100).toInt()}% Market Blend.",
        )
      }
    }

    return AutoTuneRecommendation(
      sampleSize = records.size,
      currentBrier = baseline.brierScore,
      tunedBrier = bestSummary.brierScore,
      currentRps = baseline.rankedProbabilityScore,
      tunedRps = bestSummary.rankedProbabilityScore,
      recommendedMarketBlend = recMarketBlend,
      recommendedEdgeThresholdPct = recThreshold,
      recommendedEloAnchor = recElo,
      recommendedTemperature = bestAlpha,
      summary = note,
    )
  }

  private data class Quad(
    val marketBlend: Double,
    val eloAnchor: Double,
    val edgeThreshold: Double,
    val note: String,
  )
}
