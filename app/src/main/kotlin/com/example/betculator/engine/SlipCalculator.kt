package com.example.betculator.engine

import kotlin.math.max

data class SlipLeg(
  val id: String,
  val matchLabel: String,
  val leagueName: String,
  val selection: String,
  val modelProbability: Double,
  val decimalOdds: Double?,
)

enum class SlipRiskTier(val label: String) {
  STEADY("Steady Setup"),
  BALANCED("Balanced Risk"),
  LONGSHOT("High Variance"),
}

data class SlipSummary(
  val legs: List<SlipLeg>,
  val combinedModelProb: Double,
  val combinedFairOdds: Double,
  val combinedBookmakerOdds: Double?,
  val combinedEvPct: Double?,
  val riskTier: SlipRiskTier,
  val guidance: String,
)

/**
 * Pure probabilistic accumulator / multi-match slip evaluator.
 * Treats legs across distinct matches as independent events and surfaces combined
 * win probability, fair odds, expected value (EV%), and variance warnings.
 */
object SlipCalculator {

  fun evaluate(legs: List<SlipLeg>): SlipSummary {
    if (legs.isEmpty()) {
      return SlipSummary(
        legs = emptyList(),
        combinedModelProb = 0.0,
        combinedFairOdds = 0.0,
        combinedBookmakerOdds = null,
        combinedEvPct = null,
        riskTier = SlipRiskTier.STEADY,
        guidance = "Tap + on any match pick to calculate combined slip probability.",
      )
    }

    var combinedProb = 1.0
    var combinedOdds = 1.0
    var allHaveOdds = true

    for (leg in legs) {
      val p = leg.modelProbability.coerceIn(0.01, 0.99)
      combinedProb *= p
      val o = leg.decimalOdds
      if (o != null && o > 1.01) {
        combinedOdds *= o
      } else {
        allHaveOdds = false
      }
    }

    val fairOdds = 1.0 / max(1e-4, combinedProb)
    val bookieOdds = if (allHaveOdds) combinedOdds else null
    val evPct = bookieOdds?.let { ((combinedProb * it) - 1.0) * 100.0 }

    val riskTier = when {
      combinedProb >= 0.45 -> SlipRiskTier.STEADY
      combinedProb >= 0.22 -> SlipRiskTier.BALANCED
      else -> SlipRiskTier.LONGSHOT
    }

    val guidance = when {
      legs.size >= 5 && combinedProb < 0.20 ->
        "Adding ${legs.size} legs drops combined hit probability to ${(combinedProb * 100).toInt()}%. Consider trimming weaker legs."
      evPct != null && evPct > 3.0 ->
        "Positive mathematical edge (${String.format("%+.1f%%", evPct)} EV) across ${legs.size} leg(s)."
      evPct != null && evPct < -3.0 ->
        "Bookmaker margin compounds across legs (${String.format("%+.1f%%", evPct)} EV). Fewer legs preserve value."
      else ->
        "Combined model likelihood: ${String.format("%.1f%%", combinedProb * 100.0)} (Fair @${String.format("%.2f", fairOdds)})."
    }

    return SlipSummary(
      legs = legs,
      combinedModelProb = combinedProb,
      combinedFairOdds = fairOdds,
      combinedBookmakerOdds = bookieOdds,
      combinedEvPct = evPct,
      riskTier = riskTier,
      guidance = guidance,
    )
  }
}
