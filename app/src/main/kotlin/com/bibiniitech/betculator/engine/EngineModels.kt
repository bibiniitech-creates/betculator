package com.bibiniitech.betculator.engine

enum class TacticalStyle(
  val displayName: String,
  val shortTag: String,
  val summary: String,
) {
  HIGH_PRESS(
    displayName = "High Press",
    shortTag = "Press",
    summary = "Aggressive counter-pressing; forces high turnovers but leaves space behind.",
  ),
  POSSESSION(
    displayName = "Possession Control",
    shortTag = "Possession",
    summary = "Dominates ball circulation and territory; vulnerable to quick direct transitions.",
  ),
  COUNTER_ATTACK(
    displayName = "Fast Counter",
    shortTag = "Counter",
    summary = "Absorbs pressure and springs direct vertical breaks against high defensive lines.",
  ),
  LOW_BLOCK(
    displayName = "Compact Low Block",
    shortTag = "Low Block",
    summary = "Tight defensive shape that suppresses open-play xG and slows match tempo.",
  ),
  DIRECT_SET_PIECE(
    displayName = "Direct & Set-Piece",
    shortTag = "Set-Piece",
    summary = "Physical aerial threat on corners, long throws, and wide free kicks.",
  ),
}

enum class MatchStakes(
  val displayName: String,
  val volatilityPenalty: Int,
) {
  STANDARD("Standard Fixture", 0),
  TITLE_RACE("Title / Top-4 Decider", 8),
  RELEGATION_FIGHT("Relegation Six-Pointer", 12),
  DERBY_RIVALRY("Derby / Local Rivalry", 16),
  DEAD_RUBBER("Dead Rubber / Rotation", 14),
}

enum class FactorSide {
  HOME,
  AWAY,
  BOTH,
}

enum class LineDirection {
  STEAM,
  DRIFT,
  STABLE,
}

enum class VolatilityLevel(val label: String) {
  LOW("Low Volatility"),
  MODERATE("Moderate Volatility"),
  HIGH("High Volatility"),
}

data class LeagueParams(
  val id: String,
  val name: String,
  val country: String,
  val avgHomeGoals: Double = 1.54,
  val avgAwayGoals: Double = 1.18,
  val homeAdvantageFactor: Double = 1.04,
  val dixonColesRho: Double = -0.10,
  val eloHomeAdvantage: Double = 65.0,
  val avgCornersPerMatch: Double = 9.8,
  val avgCardsPerMatch: Double = 4.4,
)

data class TeamProfile(
  val id: String,
  val name: String,
  val shortName: String,
  val leagueId: String,
  val eloRating: Double,
  val homeGoalsScoredPerGame: Double,
  val homeGoalsConcededPerGame: Double,
  val awayGoalsScoredPerGame: Double,
  val awayGoalsConcededPerGame: Double,
  val homeXgFor: Double? = null,
  val homeXgAgainst: Double? = null,
  val awayXgFor: Double? = null,
  val awayXgAgainst: Double? = null,
  val matchesPlayed: Int = 18,
  val tacticalStyle: TacticalStyle = TacticalStyle.POSSESSION,
  val badgeColorHex: Long = 0xFF10B981,
  val formLast5: String = "WDWWL",
)

data class TeamContextModifiers(
  val keyStrikerOut: Boolean = false,
  val keyPlaymakerOut: Boolean = false,
  val keyDefenderOrGkOut: Boolean = false,
  val returnFromInjuryRust: Boolean = false,
  val restDays: Int = 6,
  val longTravelOrContinental: Boolean = false,
  val fixtureSandwich: Boolean = false,
)

enum class H2HTrend(val label: String) {
  HOME_EDGE("Home H2H Edge"),
  BALANCED("Balanced H2H"),
  AWAY_EDGE("Away H2H Edge"),
}

data class MatchContext(
  val home: TeamContextModifiers = TeamContextModifiers(),
  val away: TeamContextModifiers = TeamContextModifiers(),
  val stakes: MatchStakes = MatchStakes.STANDARD,
  val h2hTrend: H2HTrend = H2HTrend.BALANCED,
  val isNeutralVenue: Boolean = false,
  val strictRefereeCardsPenalties: Boolean = false,
)

data class MarketOddsInput(
  val homeOdds: Double? = null,
  val drawOdds: Double? = null,
  val awayOdds: Double? = null,
  val over25Odds: Double? = null,
  val under25Odds: Double? = null,
  val bttsYesOdds: Double? = null,
  val bttsNoOdds: Double? = null,
  val openingHomeOdds: Double? = null,
  val openingDrawOdds: Double? = null,
  val openingAwayOdds: Double? = null,
)

data class ExplanationFactor(
  val title: String,
  val side: FactorSide,
  val attackDeltaPct: Double,
  val defenseDeltaPct: Double,
  val rationale: String,
)

data class ScorelineCell(
  val homeGoals: Int,
  val awayGoals: Int,
  val probability: Double,
)

data class MarketPickEvaluation(
  val marketGroup: String,
  val selection: String,
  val modelProbability: Double,
  val decimalOdds: Double?,
  val deviggedImpliedProb: Double?,
  val edgePct: Double?,
  val expectedValuePct: Double?,
  val quarterKellyPct: Double?,
  val isValueEdge: Boolean,
)

data class LineMovementSignal(
  val outcomeLabel: String,
  val openingOdds: Double,
  val currentOdds: Double,
  val impliedShiftPct: Double,
  val direction: LineDirection,
  val summary: String,
)

data class VolatilityAssessment(
  val level: VolatilityLevel,
  val confidenceScore: Int,
  val flags: List<String>,
)

data class HistoricalMatchSample(
  val goalsFor: Double,
  val goalsAgainst: Double,
  val xgFor: Double? = null,
  val xgAgainst: Double? = null,
  val daysAgo: Int,
)

data class DecayedTeamRates(
  val weightedGoalsFor: Double,
  val weightedGoalsAgainst: Double,
  val weightedXgFor: Double?,
  val weightedXgAgainst: Double?,
)

data class ModelAccuracyConfig(
  val xgBlendWeight: Double = 0.65,
  val marketCalibrationBlend: Double = 0.15,
  val eloAnchorStrength: Double = 0.22,
  val enableDixonColesCorrection: Boolean = true,
  val enableSmallSampleShrinkage: Boolean = true,
  val strictValueThresholdPct: Double = 3.0,
  val calibrationTemperature: Double = 1.0,
)

data class HtFtOutcome(
  val code: String,
  val label: String,
  val probability: Double,
)

data class HalvesForecast(
  val firstHalfLambdaHome: Double,
  val firstHalfLambdaAway: Double,
  val secondHalfLambdaHome: Double,
  val secondHalfLambdaAway: Double,
  val prob1HHomeWin: Double,
  val prob1HDraw: Double,
  val prob1HAwayWin: Double,
  val prob1HOver05: Double,
  val prob1HUnder05: Double,
  val prob1HOver15: Double,
  val prob1HUnder15: Double,
  val prob2HOver05: Double,
  val prob2HUnder05: Double,
  val prob2HOver15: Double,
  val prob2HUnder15: Double,
  val probHighestScoring1H: Double,
  val probHighestScoringTie: Double,
  val probHighestScoring2H: Double,
  val topHtFtOutcomes: List<HtFtOutcome>,
)

data class CornersForecast(
  val expectedHomeCorners: Double,
  val expectedAwayCorners: Double,
  val expectedTotalCorners: Double,
  val probOver85: Double,
  val probUnder85: Double,
  val probOver95: Double,
  val probUnder95: Double,
  val probOver105: Double,
  val probUnder105: Double,
  val probHomeMostCorners: Double,
  val probTieCorners: Double,
  val probAwayMostCorners: Double,
)

data class BookingsForecast(
  val expectedHomeCards: Double,
  val expectedAwayCards: Double,
  val expectedTotalCards: Double,
  val probOver35: Double,
  val probUnder35: Double,
  val probOver45: Double,
  val probUnder45: Double,
  val probOver55: Double,
  val probUnder55: Double,
  val probHome2PlusCards: Double,
  val probAway2PlusCards: Double,
  val probBothTeams2PlusCards: Double,
)

data class ExtendedMarketsForecast(
  // Asian Handicaps (push-excluded for whole lines -1.0 / +1.0)
  val homeAhMinus05: Double,
  val homeAhMinus10: Double,
  val homeAhMinus15: Double,
  val homeAhPlus05: Double,
  val homeAhPlus10: Double,
  val homeAhPlus15: Double,
  val awayAhMinus05: Double,
  val awayAhMinus10: Double,
  val awayAhMinus15: Double,
  val awayAhPlus05: Double,
  val awayAhPlus10: Double,
  val awayAhPlus15: Double,
  // Team Totals & Clean Sheets
  val homeOver05: Double,
  val homeOver15: Double,
  val awayOver05: Double,
  val awayOver15: Double,
  val homeCleanSheet: Double,
  val awayCleanSheet: Double,
  val homeWinToNil: Double,
  val awayWinToNil: Double,
  // Popular Combo Markets
  val prob1XAndUnder35: Double,
  val probX2AndUnder35: Double,
  val prob1XAndOver15: Double,
  val probX2AndOver15: Double,
  val probHomeWinAndOver15: Double,
  val probAwayWinAndOver15: Double,
  val probBttsAndOver25: Double,
)

data class MatchForecast(
  val homeTeam: TeamProfile,
  val awayTeam: TeamProfile,
  val league: LeagueParams,
  val baseLambdaHome: Double,
  val baseLambdaAway: Double,
  val lambdaHome: Double,
  val lambdaAway: Double,
  val eloHomeWinProb: Double,
  val eloDrawProb: Double,
  val eloAwayWinProb: Double,
  val scoreMatrix: List<List<Double>>,
  val topScorelines: List<ScorelineCell>,
  val probHomeWin: Double,
  val probDraw: Double,
  val probAwayWin: Double,
  val probDoubleChance1X: Double,
  val probDoubleChance12: Double,
  val probDoubleChanceX2: Double,
  val probOver15: Double,
  val probUnder15: Double,
  val probOver25: Double,
  val probUnder25: Double,
  val probOver35: Double,
  val probUnder35: Double,
  val probBttsYes: Double,
  val probBttsNo: Double,
  val probHomeDnb: Double,
  val probAwayDnb: Double,
  val explanationFactors: List<ExplanationFactor>,
  val bookmakerMarginPct: Double?,
  val marketEvaluations: List<MarketPickEvaluation>,
  val lineMovements: List<LineMovementSignal>,
  val volatility: VolatilityAssessment,
  val topRecommendation: MarketPickEvaluation,
  val halves: HalvesForecast,
  val corners: CornersForecast,
  val bookings: BookingsForecast,
  val extendedMarkets: ExtendedMarketsForecast,
)
