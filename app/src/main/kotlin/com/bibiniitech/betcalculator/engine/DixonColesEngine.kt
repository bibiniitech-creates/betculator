package com.bibiniitech.betcalculator.engine

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Core football probabilistic forecasting engine combining:
 * 1. Attack/Defense venue-split expected goals (blended with xG when available)
 * 2. Dynamic Elo rating expectation & rating updates
 * 3. Modular contextual + tactical style matchup multipliers with full explainability
 * 4. Dixon-Coles bivariate Poisson low-score correlation adjustment
 * 5. Market odds devigging, Value Edge / EV%, CLV line movement, and Volatility Index
 */
object DixonColesEngine {

  const val MAX_GOALS = 7
  private const val MIN_LAMBDA = 0.22
  private const val MAX_LAMBDA = 4.60

  /**
   * Computes time-decayed weighted goal & xG averages where a match [halfLifeDays] ago
   * carries 50% of the weight of a match played today.
   */
  fun computeTimeDecayedRates(
    samples: List<HistoricalMatchSample>,
    halfLifeDays: Double = 120.0,
  ): DecayedTeamRates {
    if (samples.isEmpty()) {
      return DecayedTeamRates(1.30, 1.30, null, null)
    }
    val decayRate = ln(2.0) / max(1.0, halfLifeDays)
    var weightSum = 0.0
    var gfSum = 0.0
    var gaSum = 0.0
    var xgWeightSum = 0.0
    var xgfSum = 0.0
    var xgaSum = 0.0

    for (sample in samples) {
      val w = exp(-decayRate * max(0, sample.daysAgo))
      weightSum += w
      gfSum += sample.goalsFor * w
      gaSum += sample.goalsAgainst * w
      if (sample.xgFor != null && sample.xgAgainst != null) {
        xgWeightSum += w
        xgfSum += sample.xgFor * w
        xgaSum += sample.xgAgainst * w
      }
    }

    return DecayedTeamRates(
      weightedGoalsFor = gfSum / weightSum,
      weightedGoalsAgainst = gaSum / weightSum,
      weightedXgFor = if (xgWeightSum > 0.0) xgfSum / xgWeightSum else null,
      weightedXgAgainst = if (xgWeightSum > 0.0) xgaSum / xgWeightSum else null,
    )
  }

  /**
   * Dynamic Elo expected result (0.0 .. 1.0) for the home side.
   */
  fun expectedEloScore(
    homeElo: Double,
    awayElo: Double,
    homeAdvantage: Double,
  ): Double {
    val diff = (homeElo + homeAdvantage) - awayElo
    return 1.0 / (1.0 + 10.0.pow(-diff / 400.0))
  }

  /**
   * Updates Elo ratings after a completed match using a goal-margin multiplier.
   * Returns Pair(newHomeElo, newAwayElo).
   */
  fun updateEloRatings(
    homeElo: Double,
    awayElo: Double,
    homeGoals: Int,
    awayGoals: Int,
    homeAdvantage: Double = 65.0,
    kFactor: Double = 24.0,
  ): Pair<Double, Double> {
    val expectedHome = expectedEloScore(homeElo, awayElo, homeAdvantage)
    val actualHome = when {
      homeGoals > awayGoals -> 1.0
      homeGoals == awayGoals -> 0.5
      else -> 0.0
    }
    val goalDiff = abs(homeGoals - awayGoals)
    val marginMultiplier = when (goalDiff) {
      0, 1 -> 1.0
      2 -> 1.5
      else -> (11.0 + goalDiff) / 8.0
    }
    val delta = kFactor * marginMultiplier * (actualHome - expectedHome)
    return Pair(homeElo + delta, awayElo - delta)
  }

  /**
   * Translates Elo difference into a baseline 3-way (1X2) probability split.
   */
  fun eloThreeWayProbabilities(
    homeElo: Double,
    awayElo: Double,
    homeAdvantage: Double,
  ): Triple<Double, Double, Double> {
    val expHome = expectedEloScore(homeElo, awayElo, homeAdvantage)
    val diff = abs((homeElo + homeAdvantage) - awayElo)
    // Draw probability peaks around 28% for evenly matched sides and decays smoothly with rating gap
    val drawProb = (0.285 * exp(-(diff * diff) / (2.0 * 240.0 * 240.0))).coerceIn(0.08, 0.32)
    val homeWin = (expHome - 0.5 * drawProb).coerceIn(0.02, 0.94)
    val awayWin = (1.0 - homeWin - drawProb).coerceIn(0.02, 0.94)
    val total = homeWin + drawProb + awayWin
    return Triple(homeWin / total, drawProb / total, awayWin / total)
  }

  fun forecastMatch(
    homeTeam: TeamProfile,
    awayTeam: TeamProfile,
    league: LeagueParams,
    context: MatchContext = MatchContext(),
    odds: MarketOddsInput = MarketOddsInput(),
    xgBlendWeight: Double = 0.60,
    config: ModelAccuracyConfig? = null,
  ): MatchForecast {
    val activeConfig = config ?: ModelAccuracyConfig(
      xgBlendWeight = xgBlendWeight,
      marketCalibrationBlend = 0.0,
    )
    val clampedXgWeight = activeConfig.xgBlendWeight.coerceIn(0.0, 1.0)
    val leagueAvgHome = league.avgHomeGoals.coerceAtLeast(0.60)
    val leagueAvgAway = league.avgAwayGoals.coerceAtLeast(0.50)

    // 1. Blend raw venue-split goals with xG/xGA where available
    val homeScored = blendMetric(homeTeam.homeGoalsScoredPerGame, homeTeam.homeXgFor, clampedXgWeight)
    val homeConceded = blendMetric(homeTeam.homeGoalsConcededPerGame, homeTeam.homeXgAgainst, clampedXgWeight)
    val awayScored = blendMetric(awayTeam.awayGoalsScoredPerGame, awayTeam.awayXgFor, clampedXgWeight)
    val awayConceded = blendMetric(awayTeam.awayGoalsConcededPerGame, awayTeam.awayXgAgainst, clampedXgWeight)

    // Optional shrinkage toward league mean when sample size is small (< 12 matches)
    val homeTrust = if (activeConfig.enableSmallSampleShrinkage) {
      (homeTeam.matchesPlayed.toDouble() / (homeTeam.matchesPlayed + 4.0)).coerceIn(0.35, 0.95)
    } else {
      1.0
    }
    val awayTrust = if (activeConfig.enableSmallSampleShrinkage) {
      (awayTeam.matchesPlayed.toDouble() / (awayTeam.matchesPlayed + 4.0)).coerceIn(0.35, 0.95)
    } else {
      1.0
    }

    val homeAttackStrength = shrinkToOne(homeScored / leagueAvgHome, homeTrust)
    val homeDefenseWeakness = shrinkToOne(homeConceded / leagueAvgAway, homeTrust)
    val awayAttackStrength = shrinkToOne(awayScored / leagueAvgAway, awayTrust)
    val awayDefenseWeakness = shrinkToOne(awayConceded / leagueAvgHome, awayTrust)

    // 2. Neutral venue removes venue asymmetry
    val venueHomeFactor = if (context.isNeutralVenue) 1.0 else league.homeAdvantageFactor
    val effectiveLeagueHome = if (context.isNeutralVenue) (leagueAvgHome + leagueAvgAway) / 2.0 else leagueAvgHome
    val effectiveLeagueAway = if (context.isNeutralVenue) (leagueAvgHome + leagueAvgAway) / 2.0 else leagueAvgAway

    // 3. Dynamic Elo anchor adjustment
    val effectiveEloHomeAdv = if (context.isNeutralVenue) 0.0 else league.eloHomeAdvantage
    val (eloHomeProb, eloDrawProb, eloAwayProb) = eloThreeWayProbabilities(
      homeTeam.eloRating,
      awayTeam.eloRating,
      effectiveEloHomeAdv,
    )
    val eloGap = (homeTeam.eloRating + effectiveEloHomeAdv) - awayTeam.eloRating
    val eloStrength = activeConfig.eloAnchorStrength.coerceIn(0.0, 0.45)
    val eloHomeScale = exp((eloGap / 400.0) * eloStrength).coerceIn(0.75, 1.32)
    val eloAwayScale = exp((-eloGap / 400.0) * eloStrength).coerceIn(0.75, 1.32)

    val baseLambdaHome = (homeAttackStrength * awayDefenseWeakness * effectiveLeagueHome * venueHomeFactor * eloHomeScale)
      .coerceIn(MIN_LAMBDA, MAX_LAMBDA)
    val baseLambdaAway = (awayAttackStrength * homeDefenseWeakness * effectiveLeagueAway * eloAwayScale)
      .coerceIn(MIN_LAMBDA, MAX_LAMBDA)

    // 4. Modular contextual & tactical multipliers
    val factors = mutableListOf<ExplanationFactor>()
    var homeAttackMult = 1.0
    var homeDefenseConcedeMult = 1.0
    var awayAttackMult = 1.0
    var awayDefenseConcedeMult = 1.0

    // Home team modifiers
    applyTeamContext(
      side = FactorSide.HOME,
      teamName = homeTeam.shortName,
      mods = context.home,
      factors = factors,
      onAttackDelta = { homeAttackMult *= (1.0 + it) },
      onDefenseDelta = { homeDefenseConcedeMult *= (1.0 + it) },
    )
    // Away team modifiers
    applyTeamContext(
      side = FactorSide.AWAY,
      teamName = awayTeam.shortName,
      mods = context.away,
      factors = factors,
      onAttackDelta = { awayAttackMult *= (1.0 + it) },
      onDefenseDelta = { awayDefenseConcedeMult *= (1.0 + it) },
    )

    // Tactical matchup interaction
    applyTacticalMatchup(
      home = homeTeam,
      away = awayTeam,
      factors = factors,
      onHomeLambdaDelta = { homeAttackMult *= (1.0 + it) },
      onAwayLambdaDelta = { awayAttackMult *= (1.0 + it) },
    )

    // Match stakes & environment
    applyMatchEnvironment(
      context = context,
      factors = factors,
      onHomeDelta = { homeAttackMult *= (1.0 + it) },
      onAwayDelta = { awayAttackMult *= (1.0 + it) },
    )

    val finalLambdaHome = (baseLambdaHome * homeAttackMult * awayDefenseConcedeMult)
      .coerceIn(MIN_LAMBDA, MAX_LAMBDA)
    val finalLambdaAway = (baseLambdaAway * awayAttackMult * homeDefenseConcedeMult)
      .coerceIn(MIN_LAMBDA, MAX_LAMBDA)

    // 5. Build Dixon-Coles adjusted Scoreline Probability Matrix (0..7 x 0..7)
    val effectiveRho = if (activeConfig.enableDixonColesCorrection) league.dixonColesRho else 0.0
    val matrix = buildDixonColesMatrix(finalLambdaHome, finalLambdaAway, effectiveRho)

    var pHome = 0.0
    var pDraw = 0.0
    var pAway = 0.0
    var pOver15 = 0.0
    var pOver25 = 0.0
    var pOver35 = 0.0
    var pBttsYes = 0.0
    val cells = mutableListOf<ScorelineCell>()

    for (h in 0..MAX_GOALS) {
      for (a in 0..MAX_GOALS) {
        val p = matrix[h][a]
        cells.add(ScorelineCell(h, a, p))
        when {
          h > a -> pHome += p
          h == a -> pDraw += p
          else -> pAway += p
        }
        val totalGoals = h + a
        if (totalGoals >= 2) pOver15 += p
        if (totalGoals >= 3) pOver25 += p
        if (totalGoals >= 4) pOver35 += p
        if (h >= 1 && a >= 1) pBttsYes += p
      }
    }

    val nonDrawTotal = max(1e-6, pHome + pAway)
    val probHomeDnb = pHome / nonDrawTotal
    val probAwayDnb = pAway / nonDrawTotal

    // 6. Market Odds Devigging, Optional Market Calibration Blend, Edge % & CLV Line Movement
    val (margin1X2, devig1X2) = devigThreeWay(odds.homeOdds, odds.drawOdds, odds.awayOdds)
    val (_, devigOU25) = devigTwoWay(odds.over25Odds, odds.under25Odds)
    val (_, devigBtts) = devigTwoWay(odds.bttsYesOdds, odds.bttsNoOdds)

    val marketBlend = activeConfig.marketCalibrationBlend.coerceIn(0.0, 0.45)
    val rawPHome = pHome
    val rawPDraw = pDraw
    val rawPAway = pAway
    if (devig1X2 != null && marketBlend > 0.0) {
      val bH = (1.0 - marketBlend) * pHome + marketBlend * devig1X2.first
      val bD = (1.0 - marketBlend) * pDraw + marketBlend * devig1X2.second
      val bA = (1.0 - marketBlend) * pAway + marketBlend * devig1X2.third
      val norm = max(1e-6, bH + bD + bA)
      pHome = bH / norm
      pDraw = bD / norm
      pAway = bA / norm
      factors.add(
        ExplanationFactor(
          title = "Market Anchor Blend (${(marketBlend * 100).toInt()}%)",
          side = FactorSide.BOTH,
          attackDeltaPct = 0.0,
          defenseDeltaPct = 0.0,
          rationale = "Blends statistical 1X2 (${(rawPHome * 100).toInt()}/${(rawPDraw * 100).toInt()}/${(rawPAway * 100).toInt()}%) with devigged market prices to guard against unmodeled team news.",
        ),
      )
    }

    val edgeThreshold = activeConfig.strictValueThresholdPct.coerceIn(1.0, 12.0)

    val marketEvaluations = listOf(
      evaluatePick("1X2", "${homeTeam.shortName} Win (1)", pHome, odds.homeOdds, devig1X2?.first, edgeThreshold),
      evaluatePick("1X2", "Draw (X)", pDraw, odds.drawOdds, devig1X2?.second, edgeThreshold),
      evaluatePick("1X2", "${awayTeam.shortName} Win (2)", pAway, odds.awayOdds, devig1X2?.third, edgeThreshold),
      evaluatePick("Goals", "Over 2.5 Goals", pOver25, odds.over25Odds, devigOU25?.first, edgeThreshold),
      evaluatePick("Goals", "Under 2.5 Goals", 1.0 - pOver25, odds.under25Odds, devigOU25?.second, edgeThreshold),
      evaluatePick("BTTS", "BTTS — Yes", pBttsYes, odds.bttsYesOdds, devigBtts?.first, edgeThreshold),
      evaluatePick("BTTS", "BTTS — No", 1.0 - pBttsYes, odds.bttsNoOdds, devigBtts?.second, edgeThreshold),
      evaluatePick("Double Chance", "1X (${homeTeam.shortName} or Draw)", pHome + pDraw, null, null, edgeThreshold),
      evaluatePick("Double Chance", "X2 (Draw or ${awayTeam.shortName})", pAway + pDraw, null, null, edgeThreshold),
    )

    val lineMovements = buildLineMovements(homeTeam.shortName, awayTeam.shortName, odds)

    // 7. Volatility & Confidence Index
    val volatility = assessVolatility(
      homeTeam = homeTeam,
      awayTeam = awayTeam,
      context = context,
      probHome = pHome,
      probDraw = pDraw,
      probAway = pAway,
      devig1X2 = devig1X2,
      lineMovements = lineMovements,
    )

    // Choose best highlighted analytical pick: highest positive Edge if odds provided & edge >= 3%, else highest-probability core market
    val bestValuePick = marketEvaluations
      .filter { it.isValueEdge && it.modelProbability >= 0.36 }
      .maxByOrNull { it.edgePct ?: Double.NEGATIVE_INFINITY }

    val highestProbCorePick = marketEvaluations
      .filter { it.marketGroup == "1X2" || it.marketGroup == "Goals" || it.marketGroup == "BTTS" }
      .maxByOrNull { it.modelProbability }!!

    val halvesForecast = computeHalvesForecast(
      lambdaHome = finalLambdaHome,
      lambdaAway = finalLambdaAway,
      rho = effectiveRho,
      homeTeam = homeTeam,
      awayTeam = awayTeam,
      context = context,
    )

    val cornersForecast = computeCornersForecast(
      homeTeam = homeTeam,
      awayTeam = awayTeam,
      league = league,
      homeAttackStrength = homeAttackStrength,
      awayAttackStrength = awayAttackStrength,
      context = context,
    )

    val bookingsForecast = computeBookingsForecast(
      homeTeam = homeTeam,
      awayTeam = awayTeam,
      league = league,
      context = context,
    )

    val extendedMarkets = computeExtendedMarkets(matrix)

    return MatchForecast(
      homeTeam = homeTeam,
      awayTeam = awayTeam,
      league = league,
      baseLambdaHome = baseLambdaHome,
      baseLambdaAway = baseLambdaAway,
      lambdaHome = finalLambdaHome,
      lambdaAway = finalLambdaAway,
      eloHomeWinProb = eloHomeProb,
      eloDrawProb = eloDrawProb,
      eloAwayWinProb = eloAwayProb,
      scoreMatrix = matrix,
      topScorelines = cells.sortedByDescending { it.probability }.take(6),
      probHomeWin = pHome,
      probDraw = pDraw,
      probAwayWin = pAway,
      probDoubleChance1X = pHome + pDraw,
      probDoubleChance12 = pHome + pAway,
      probDoubleChanceX2 = pAway + pDraw,
      probOver15 = pOver15,
      probUnder15 = 1.0 - pOver15,
      probOver25 = pOver25,
      probUnder25 = 1.0 - pOver25,
      probOver35 = pOver35,
      probUnder35 = 1.0 - pOver35,
      probBttsYes = pBttsYes,
      probBttsNo = 1.0 - pBttsYes,
      probHomeDnb = probHomeDnb,
      probAwayDnb = probAwayDnb,
      explanationFactors = factors,
      bookmakerMarginPct = margin1X2,
      marketEvaluations = marketEvaluations,
      lineMovements = lineMovements,
      volatility = volatility,
      topRecommendation = bestValuePick ?: highestProbCorePick,
      halves = halvesForecast,
      corners = cornersForecast,
      bookings = bookingsForecast,
      extendedMarkets = extendedMarkets,
    )
  }

  private fun computeExtendedMarkets(matrix: List<List<Double>>): ExtendedMarketsForecast {
    var homeWin = 0.0
    var draw = 0.0
    var awayWin = 0.0
    var homeBy1 = 0.0
    var homeBy2Plus = 0.0
    var awayBy1 = 0.0
    var awayBy2Plus = 0.0

    var homeO05 = 0.0
    var homeO15 = 0.0
    var awayO05 = 0.0
    var awayO15 = 0.0
    var homeCs = 0.0
    var awayCs = 0.0
    var homeWtn = 0.0
    var awayWtn = 0.0

    var p1xU35 = 0.0
    var px2U35 = 0.0
    var p1xO15 = 0.0
    var px2O15 = 0.0
    var pHomeO15 = 0.0
    var pAwayO15 = 0.0
    var pBttsO25 = 0.0

    for (h in 0..MAX_GOALS) {
      for (a in 0..MAX_GOALS) {
        val p = matrix[h][a]
        val diff = h - a
        val tot = h + a
        when {
          diff > 0 -> homeWin += p
          diff == 0 -> draw += p
          else -> awayWin += p
        }
        if (diff == 1) homeBy1 += p
        if (diff >= 2) homeBy2Plus += p
        if (diff == -1) awayBy1 += p
        if (diff <= -2) awayBy2Plus += p

        if (h >= 1) homeO05 += p
        if (h >= 2) homeO15 += p
        if (a >= 1) awayO05 += p
        if (a >= 2) awayO15 += p
        if (a == 0) homeCs += p
        if (h == 0) awayCs += p
        if (h >= 1 && a == 0) homeWtn += p
        if (a >= 1 && h == 0) awayWtn += p

        if (h >= a && tot <= 3) p1xU35 += p
        if (a >= h && tot <= 3) px2U35 += p
        if (h >= a && tot >= 2) p1xO15 += p
        if (a >= h && tot >= 2) px2O15 += p
        if (h > a && tot >= 2) pHomeO15 += p
        if (a > h && tot >= 2) pAwayO15 += p
        if (h >= 1 && a >= 1 && tot >= 3) pBttsO25 += p
      }
    }

    val nonHomeBy1 = max(1e-6, 1.0 - homeBy1)
    val nonAwayBy1 = max(1e-6, 1.0 - awayBy1)

    return ExtendedMarketsForecast(
      homeAhMinus05 = homeWin.coerceIn(0.0, 1.0),
      homeAhMinus10 = (homeBy2Plus / nonHomeBy1).coerceIn(0.0, 1.0),
      homeAhMinus15 = homeBy2Plus.coerceIn(0.0, 1.0),
      homeAhPlus05 = (homeWin + draw).coerceIn(0.0, 1.0),
      homeAhPlus10 = ((homeWin + draw) / nonAwayBy1).coerceIn(0.0, 1.0),
      homeAhPlus15 = (1.0 - awayBy2Plus).coerceIn(0.0, 1.0),
      awayAhMinus05 = awayWin.coerceIn(0.0, 1.0),
      awayAhMinus10 = (awayBy2Plus / nonAwayBy1).coerceIn(0.0, 1.0),
      awayAhMinus15 = awayBy2Plus.coerceIn(0.0, 1.0),
      awayAhPlus05 = (awayWin + draw).coerceIn(0.0, 1.0),
      awayAhPlus10 = ((awayWin + draw) / nonHomeBy1).coerceIn(0.0, 1.0),
      awayAhPlus15 = (1.0 - homeBy2Plus).coerceIn(0.0, 1.0),
      homeOver05 = homeO05.coerceIn(0.0, 1.0),
      homeOver15 = homeO15.coerceIn(0.0, 1.0),
      awayOver05 = awayO05.coerceIn(0.0, 1.0),
      awayOver15 = awayO15.coerceIn(0.0, 1.0),
      homeCleanSheet = homeCs.coerceIn(0.0, 1.0),
      awayCleanSheet = awayCs.coerceIn(0.0, 1.0),
      homeWinToNil = homeWtn.coerceIn(0.0, 1.0),
      awayWinToNil = awayWtn.coerceIn(0.0, 1.0),
      prob1XAndUnder35 = p1xU35.coerceIn(0.0, 1.0),
      probX2AndUnder35 = px2U35.coerceIn(0.0, 1.0),
      prob1XAndOver15 = p1xO15.coerceIn(0.0, 1.0),
      probX2AndOver15 = px2O15.coerceIn(0.0, 1.0),
      probHomeWinAndOver15 = pHomeO15.coerceIn(0.0, 1.0),
      probAwayWinAndOver15 = pAwayO15.coerceIn(0.0, 1.0),
      probBttsAndOver25 = pBttsO25.coerceIn(0.0, 1.0),
    )
  }

  /**
   * Builds the (MAX_GOALS+1) x (MAX_GOALS+1) probability matrix using Poisson probabilities
   * modified by Dixon-Coles tau(h, a, lambdaH, lambdaA, rho) for low-scoring cells.
   */
  fun buildDixonColesMatrix(
    lambdaHome: Double,
    lambdaAway: Double,
    rho: Double,
  ): List<List<Double>> {
    val homeP = DoubleArray(MAX_GOALS + 1) { k -> poissonPmf(k, lambdaHome) }
    val awayP = DoubleArray(MAX_GOALS + 1) { k -> poissonPmf(k, lambdaAway) }

    // Safe bound on rho so tau never produces negative probabilities
    val safeRho = rho.coerceIn(
      max(-0.25, -1.0 / max(1e-6, lambdaHome * lambdaAway) + 0.01),
      min(0.25, 1.0 / max(1e-6, max(lambdaHome, lambdaAway)) - 0.01),
    )

    val raw = Array(MAX_GOALS + 1) { DoubleArray(MAX_GOALS + 1) }
    var totalSum = 0.0

    for (h in 0..MAX_GOALS) {
      for (a in 0..MAX_GOALS) {
        val tau = dixonColesTau(h, a, lambdaHome, lambdaAway, safeRho)
        val p = max(0.0, homeP[h] * awayP[a] * tau)
        raw[h][a] = p
        totalSum += p
      }
    }

    val norm = if (totalSum > 0.0) totalSum else 1.0
    return List(MAX_GOALS + 1) { h ->
      List(MAX_GOALS + 1) { a -> raw[h][a] / norm }
    }
  }

  fun poissonPmf(k: Int, lambda: Double): Double {
    if (k < 0 || lambda <= 0.0) return 0.0
    var factorial = 1.0
    for (i in 2..k) factorial *= i
    return (lambda.pow(k) * exp(-lambda)) / factorial
  }

  private fun dixonColesTau(
    h: Int,
    a: Int,
    lambdaH: Double,
    lambdaA: Double,
    rho: Double,
  ): Double = when {
    h == 0 && a == 0 -> 1.0 - (lambdaH * lambdaA * rho)
    h == 0 && a == 1 -> 1.0 + (lambdaH * rho)
    h == 1 && a == 0 -> 1.0 + (lambdaA * rho)
    h == 1 && a == 1 -> 1.0 - rho
    else -> 1.0
  }

  private fun blendMetric(raw: Double, xg: Double?, xgWeight: Double): Double {
    return if (xg != null && xg > 0.0) {
      (xg * xgWeight) + (raw * (1.0 - xgWeight))
    } else {
      raw
    }
  }

  private fun shrinkToOne(ratio: Double, trust: Double): Double {
    return (ratio * trust + 1.0 * (1.0 - trust)).coerceIn(0.45, 2.15)
  }

  private fun applyTeamContext(
    side: FactorSide,
    teamName: String,
    mods: TeamContextModifiers,
    factors: MutableList<ExplanationFactor>,
    onAttackDelta: (Double) -> Unit,
    onDefenseDelta: (Double) -> Unit,
  ) {
    if (mods.keyStrikerOut) {
      onAttackDelta(-0.13)
      factors.add(
        ExplanationFactor(
          title = "$teamName: Primary Goalscorer Out",
          side = side,
          attackDeltaPct = -13.0,
          defenseDeltaPct = 0.0,
          rationale = "Absence of main finisher directly lowers shot-conversion & expected goals.",
        ),
      )
    }
    if (mods.keyPlaymakerOut) {
      onAttackDelta(-0.08)
      onDefenseDelta(0.03)
      factors.add(
        ExplanationFactor(
          title = "$teamName: Key Playmaker / DM Out",
          side = side,
          attackDeltaPct = -8.0,
          defenseDeltaPct = 3.0,
          rationale = "Loss of primary ball-progressor disrupts midfield control and chance creation.",
        ),
      )
    }
    if (mods.keyDefenderOrGkOut) {
      onDefenseDelta(0.12)
      factors.add(
        ExplanationFactor(
          title = "$teamName: Starting GK / CB Missing",
          side = side,
          attackDeltaPct = 0.0,
          defenseDeltaPct = 12.0,
          rationale = "Weakened central defensive spine increases opponent expected goal quality.",
        ),
      )
    }
    if (mods.returnFromInjuryRust) {
      onAttackDelta(-0.04)
      factors.add(
        ExplanationFactor(
          title = "$teamName: Return-from-Injury Rust",
          side = side,
          attackDeltaPct = -4.0,
          defenseDeltaPct = 0.0,
          rationale = "Key starter returning from layoff typically operates slightly below peak sharpness.",
        ),
      )
    }
    if (mods.restDays <= 3) {
      val fatiguePenalty = if (mods.restDays <= 2) -0.09 else -0.06
      val defPenalty = if (mods.restDays <= 2) 0.06 else 0.04
      onAttackDelta(fatiguePenalty)
      onDefenseDelta(defPenalty)
      factors.add(
        ExplanationFactor(
          title = "$teamName: Short Turnaround (${mods.restDays}d rest)",
          side = side,
          attackDeltaPct = fatiguePenalty * 100.0,
          defenseDeltaPct = defPenalty * 100.0,
          rationale = "Under 4 days recovery reduces second-half pressing and late defensive focus.",
        ),
      )
    }
    if (mods.longTravelOrContinental) {
      onAttackDelta(-0.05)
      onDefenseDelta(0.04)
      factors.add(
        ExplanationFactor(
          title = "$teamName: Heavy Travel / Continental Trip",
          side = side,
          attackDeltaPct = -5.0,
          defenseDeltaPct = 4.0,
          rationale = "Long-haul travel or climate shift adds stamina drain across both halves.",
        ),
      )
    }
    if (mods.fixtureSandwich) {
      onAttackDelta(-0.05)
      onDefenseDelta(0.03)
      factors.add(
        ExplanationFactor(
          title = "$teamName: Fixture Sandwich Rotation",
          side = side,
          attackDeltaPct = -5.0,
          defenseDeltaPct = 3.0,
          rationale = "Match squeezed between high-stakes cup/continental ties invites rotation.",
        ),
      )
    }
  }

  private fun applyTacticalMatchup(
    home: TeamProfile,
    away: TeamProfile,
    factors: MutableList<ExplanationFactor>,
    onHomeLambdaDelta: (Double) -> Unit,
    onAwayLambdaDelta: (Double) -> Unit,
  ) {
    val hStyle = home.tacticalStyle
    val aStyle = away.tacticalStyle

    // Possession vs Counter-Attack: counter side gets transition boost
    if (hStyle == TacticalStyle.POSSESSION && aStyle == TacticalStyle.COUNTER_ATTACK) {
      onAwayLambdaDelta(0.07)
      factors.add(
        ExplanationFactor(
          title = "Style Clash: Possession vs Counter",
          side = FactorSide.AWAY,
          attackDeltaPct = 7.0,
          defenseDeltaPct = 0.0,
          rationale = "${away.shortName}'s vertical transitions punish ${home.shortName}'s high fullbacks.",
        ),
      )
    } else if (aStyle == TacticalStyle.POSSESSION && hStyle == TacticalStyle.COUNTER_ATTACK) {
      onHomeLambdaDelta(0.07)
      factors.add(
        ExplanationFactor(
          title = "Style Clash: Counter vs Possession",
          side = FactorSide.HOME,
          attackDeltaPct = 7.0,
          defenseDeltaPct = 0.0,
          rationale = "${home.shortName}'s direct counters exploit space left by ${away.shortName}'s high line.",
        ),
      )
    }

    // High Press vs High Press: open end-to-end game boosts both sides
    if (hStyle == TacticalStyle.HIGH_PRESS && aStyle == TacticalStyle.HIGH_PRESS) {
      onHomeLambdaDelta(0.06)
      onAwayLambdaDelta(0.06)
      factors.add(
        ExplanationFactor(
          title = "High-Tempo Press Battle",
          side = FactorSide.BOTH,
          attackDeltaPct = 6.0,
          defenseDeltaPct = 0.0,
          rationale = "Two aggressive pressing teams raise turnover frequency and total expected goals.",
        ),
      )
    }

    // Low Block suppresses opponent open-play creation
    if (hStyle == TacticalStyle.LOW_BLOCK && aStyle != TacticalStyle.DIRECT_SET_PIECE) {
      onAwayLambdaDelta(-0.07)
      onHomeLambdaDelta(-0.03)
      factors.add(
        ExplanationFactor(
          title = "${home.shortName} Compact Low Block",
          side = FactorSide.BOTH,
          attackDeltaPct = -7.0,
          defenseDeltaPct = 0.0,
          rationale = "Deep defensive block compresses box space and lowers total match tempo.",
        ),
      )
    }
    if (aStyle == TacticalStyle.LOW_BLOCK && hStyle != TacticalStyle.DIRECT_SET_PIECE) {
      onHomeLambdaDelta(-0.07)
      onAwayLambdaDelta(-0.03)
      factors.add(
        ExplanationFactor(
          title = "${away.shortName} Compact Low Block",
          side = FactorSide.BOTH,
          attackDeltaPct = -7.0,
          defenseDeltaPct = 0.0,
          rationale = "${away.shortName}'s compact shape frustrates open-play penetration.",
        ),
      )
    }

    // Direct/Set-Piece vs Low Block breaks deadlocks via aerials/corners
    if (hStyle == TacticalStyle.DIRECT_SET_PIECE && aStyle == TacticalStyle.LOW_BLOCK) {
      onHomeLambdaDelta(0.05)
      factors.add(
        ExplanationFactor(
          title = "Set-Piece Edge vs Low Block",
          side = FactorSide.HOME,
          attackDeltaPct = 5.0,
          defenseDeltaPct = 0.0,
          rationale = "${home.shortName}'s dead-ball & aerial strength unlocks deep-lying defenses.",
        ),
      )
    } else if (aStyle == TacticalStyle.DIRECT_SET_PIECE && hStyle == TacticalStyle.LOW_BLOCK) {
      onAwayLambdaDelta(0.05)
      factors.add(
        ExplanationFactor(
          title = "Set-Piece Edge vs Low Block",
          side = FactorSide.AWAY,
          attackDeltaPct = 5.0,
          defenseDeltaPct = 0.0,
          rationale = "${away.shortName}'s set-piece threat creates high-value chances despite tight open play.",
        ),
      )
    }
  }

  private fun applyMatchEnvironment(
    context: MatchContext,
    factors: MutableList<ExplanationFactor>,
    onHomeDelta: (Double) -> Unit,
    onAwayDelta: (Double) -> Unit,
  ) {
    when (context.stakes) {
      MatchStakes.DERBY_RIVALRY -> {
        onHomeDelta(-0.04)
        onAwayDelta(-0.04)
        factors.add(
          ExplanationFactor(
            title = "Derby Intensity",
            side = FactorSide.BOTH,
            attackDeltaPct = -4.0,
            defenseDeltaPct = 0.0,
            rationale = "Local rivalries feature tighter marking, extra fouls, and higher upset variance.",
          ),
        )
      }
      MatchStakes.RELEGATION_FIGHT -> {
        onHomeDelta(-0.05)
        onAwayDelta(-0.05)
        factors.add(
          ExplanationFactor(
            title = "Relegation Six-Pointer",
            side = FactorSide.BOTH,
            attackDeltaPct = -5.0,
            defenseDeltaPct = 0.0,
            rationale = "Risk-averse tactical setup suppresses early chances in survival battles.",
          ),
        )
      }
      MatchStakes.DEAD_RUBBER -> {
        onHomeDelta(0.05)
        onAwayDelta(0.05)
        factors.add(
          ExplanationFactor(
            title = "Dead Rubber / Loose Tempo",
            side = FactorSide.BOTH,
            attackDeltaPct = 5.0,
            defenseDeltaPct = 0.0,
            rationale = "Lower stakes often lead to youth rotation and looser defensive tracking.",
          ),
        )
      }
      MatchStakes.TITLE_RACE -> {
        factors.add(
          ExplanationFactor(
            title = "Title / Top-4 Intensity",
            side = FactorSide.BOTH,
            attackDeltaPct = 0.0,
            defenseDeltaPct = 0.0,
            rationale = "Full-strength lineups expected; minimal rotation risk.",
          ),
        )
      }
      MatchStakes.STANDARD -> Unit
    }

    if (context.isNeutralVenue) {
      factors.add(
        ExplanationFactor(
          title = "Neutral Venue",
          side = FactorSide.BOTH,
          attackDeltaPct = 0.0,
          defenseDeltaPct = 0.0,
          rationale = "Home stadium advantage removed from both Poisson and Elo baselines.",
        ),
      )
    }

    if (context.strictRefereeCardsPenalties) {
      onHomeDelta(0.04)
      onAwayDelta(0.04)
      factors.add(
        ExplanationFactor(
          title = "Strict Referee Profile",
          side = FactorSide.BOTH,
          attackDeltaPct = 4.0,
          defenseDeltaPct = 0.0,
          rationale = "Higher penalty & dangerous free-kick frequency slightly lifts expected goals.",
        ),
      )
    }

    when (context.h2hTrend) {
      H2HTrend.HOME_EDGE -> {
        onHomeDelta(0.05)
        onAwayDelta(-0.03)
        factors.add(
          ExplanationFactor(
            title = "Head-to-Head: Home Dominance",
            side = FactorSide.HOME,
            attackDeltaPct = 5.0,
            defenseDeltaPct = 0.0,
            rationale = "Recent H2H meetings show tactical & psychological edge for the home side.",
          ),
        )
      }
      H2HTrend.AWAY_EDGE -> {
        onAwayDelta(0.05)
        onHomeDelta(-0.03)
        factors.add(
          ExplanationFactor(
            title = "Head-to-Head: Away Dominance",
            side = FactorSide.AWAY,
            attackDeltaPct = 5.0,
            defenseDeltaPct = 0.0,
            rationale = "Away side has consistently outperformed expectations in recent meetings.",
          ),
        )
      }
      H2HTrend.BALANCED -> Unit
    }
  }

  /**
   * Proportional devigging for 3-way 1X2 market.
   * Returns Pair(bookmakerMarginPct, Triple(fairHome, fairDraw, fairAway)).
   */
  fun devigThreeWay(
    homeOdds: Double?,
    drawOdds: Double?,
    awayOdds: Double?,
  ): Pair<Double?, Triple<Double, Double, Double>?> {
    if (homeOdds == null || drawOdds == null || awayOdds == null) return Pair(null, null)
    if (homeOdds <= 1.01 || drawOdds <= 1.01 || awayOdds <= 1.01) return Pair(null, null)
    val rawH = 1.0 / homeOdds
    val rawD = 1.0 / drawOdds
    val rawA = 1.0 / awayOdds
    val sum = rawH + rawD + rawA
    val marginPct = (sum - 1.0) * 100.0
    return Pair(marginPct, Triple(rawH / sum, rawD / sum, rawA / sum))
  }

  /**
   * Proportional devigging for 2-way markets (Over/Under, BTTS).
   */
  fun devigTwoWay(
    oddsA: Double?,
    oddsB: Double?,
  ): Pair<Double?, Pair<Double, Double>?> {
    if (oddsA == null || oddsB == null) return Pair(null, null)
    if (oddsA <= 1.01 || oddsB <= 1.01) return Pair(null, null)
    val rawA = 1.0 / oddsA
    val rawB = 1.0 / oddsB
    val sum = rawA + rawB
    val marginPct = (sum - 1.0) * 100.0
    return Pair(marginPct, Pair(rawA / sum, rawB / sum))
  }

  private fun evaluatePick(
    marketGroup: String,
    selection: String,
    modelProb: Double,
    decimalOdds: Double?,
    deviggedImplied: Double?,
    edgeThresholdPct: Double = 3.0,
  ): MarketPickEvaluation {
    if (decimalOdds == null || decimalOdds <= 1.01) {
      return MarketPickEvaluation(
        marketGroup = marketGroup,
        selection = selection,
        modelProbability = modelProb,
        decimalOdds = null,
        deviggedImpliedProb = null,
        edgePct = null,
        expectedValuePct = null,
        quarterKellyPct = null,
        isValueEdge = false,
      )
    }
    val fairImplied = deviggedImplied ?: (1.0 / decimalOdds)
    val edgePct = (modelProb - fairImplied) * 100.0
    val evPct = ((modelProb * decimalOdds) - 1.0) * 100.0
    val b = decimalOdds - 1.0
    val fullKelly = ((b * modelProb) - (1.0 - modelProb)) / b
    val quarterKellyPct = max(0.0, fullKelly * 0.25) * 100.0

    return MarketPickEvaluation(
      marketGroup = marketGroup,
      selection = selection,
      modelProbability = modelProb,
      decimalOdds = decimalOdds,
      deviggedImpliedProb = fairImplied,
      edgePct = edgePct,
      expectedValuePct = evPct,
      quarterKellyPct = quarterKellyPct,
      isValueEdge = edgePct >= edgeThresholdPct && evPct > 0.0,
    )
  }

  private fun buildLineMovements(
    homeShort: String,
    awayShort: String,
    odds: MarketOddsInput,
  ): List<LineMovementSignal> {
    val signals = mutableListOf<LineMovementSignal>()
    fun check(label: String, open: Double?, curr: Double?) {
      if (open == null || curr == null || open <= 1.01 || curr <= 1.01) return
      val openProb = 1.0 / open
      val currProb = 1.0 / curr
      val shiftPct = (currProb - openProb) * 100.0
      val dir = when {
        shiftPct >= 2.0 -> LineDirection.STEAM
        shiftPct <= -2.0 -> LineDirection.DRIFT
        else -> LineDirection.STABLE
      }
      val summary = when (dir) {
        LineDirection.STEAM -> "Sharp shortening (${formatOdds(open)} → ${formatOdds(curr)}): market backing $label."
        LineDirection.DRIFT -> "Odds drifting (${formatOdds(open)} → ${formatOdds(curr)}): weakening market confidence."
        LineDirection.STABLE -> "Line stable (${formatOdds(open)} → ${formatOdds(curr)})."
      }
      signals.add(LineMovementSignal(label, open, curr, shiftPct, dir, summary))
    }
    check("$homeShort (1)", odds.openingHomeOdds, odds.homeOdds)
    check("Draw (X)", odds.openingDrawOdds, odds.drawOdds)
    check("$awayShort (2)", odds.openingAwayOdds, odds.awayOdds)
    return signals
  }

  private fun assessVolatility(
    homeTeam: TeamProfile,
    awayTeam: TeamProfile,
    context: MatchContext,
    probHome: Double,
    probDraw: Double,
    probAway: Double,
    devig1X2: Triple<Double, Double, Double>?,
    lineMovements: List<LineMovementSignal>,
  ): VolatilityAssessment {
    var score = 88
    val flags = mutableListOf<String>()

    val minMatches = min(homeTeam.matchesPlayed, awayTeam.matchesPlayed)
    if (minMatches < 8) {
      score -= 18
      flags.add("Small sample size ($minMatches matches played)")
    } else if (minMatches < 12) {
      score -= 8
      flags.add("Early-season sample ($minMatches matches)")
    }

    if (context.stakes.volatilityPenalty > 0) {
      score -= context.stakes.volatilityPenalty
      flags.add("${context.stakes.displayName} raises variance")
    }

    val topOutcomeProb = max(probHome, max(probDraw, probAway))
    if (topOutcomeProb < 0.44) {
      score -= 14
      flags.add("Tightly balanced 3-way matchup (coin-flip zone)")
    }

    if (devig1X2 != null) {
      val maxGap = max(
        abs(probHome - devig1X2.first),
        max(abs(probDraw - devig1X2.second), abs(probAway - devig1X2.third)),
      )
      if (maxGap > 0.13) {
        score -= 15
        flags.add("Large model vs market gap (${(maxGap * 100).toInt()}%) — verify late team news")
      }
    }

    val sharpMove = lineMovements.any { abs(it.impliedShiftPct) >= 4.0 }
    if (sharpMove) {
      score -= 8
      flags.add("Sharp odds movement detected since open")
    }

    val clamped = score.coerceIn(22, 95)
    val level = when {
      clamped >= 70 -> VolatilityLevel.LOW
      clamped >= 50 -> VolatilityLevel.MODERATE
      else -> VolatilityLevel.HIGH
    }
    if (flags.isEmpty()) {
      flags.add("Clean statistical setup with stable inputs")
    }
    return VolatilityAssessment(level, clamped, flags)
  }

  private fun computeHalvesForecast(
    lambdaHome: Double,
    lambdaAway: Double,
    rho: Double,
    homeTeam: TeamProfile,
    awayTeam: TeamProfile,
    context: MatchContext,
  ): HalvesForecast {
    // Football empirical split: ~44% of goals in 1st Half, ~56% in 2nd Half
    var firstHalfShare = 0.44
    if (homeTeam.tacticalStyle == TacticalStyle.HIGH_PRESS || awayTeam.tacticalStyle == TacticalStyle.HIGH_PRESS) {
      firstHalfShare += 0.015
    }
    if (context.home.restDays <= 3 || context.away.restDays <= 3) {
      // Fatigue opens up second half more
      firstHalfShare -= 0.02
    }
    if (context.stakes == MatchStakes.DERBY_RIVALRY || context.stakes == MatchStakes.RELEGATION_FIGHT) {
      // Cautious opening halves
      firstHalfShare -= 0.015
    }
    firstHalfShare = firstHalfShare.coerceIn(0.40, 0.47)
    val secondHalfShare = 1.0 - firstHalfShare

    val lam1H = (lambdaHome * firstHalfShare).coerceAtLeast(0.08)
    val lam1A = (lambdaAway * firstHalfShare).coerceAtLeast(0.08)
    val lam2H = (lambdaHome * secondHalfShare).coerceAtLeast(0.10)
    val lam2A = (lambdaAway * secondHalfShare).coerceAtLeast(0.10)

    val m1 = buildHalfMatrix(lam1H, lam1A, rho * 0.7)
    val m2 = buildHalfMatrix(lam2H, lam2A, rho * 0.5)

    var p1HHome = 0.0
    var p1HDraw = 0.0
    var p1HAway = 0.0
    var p1HOver05 = 0.0
    var p1HOver15 = 0.0

    for (h in 0..4) {
      for (a in 0..4) {
        val p = m1[h][a]
        when {
          h > a -> p1HHome += p
          h == a -> p1HDraw += p
          else -> p1HAway += p
        }
        if (h + a >= 1) p1HOver05 += p
        if (h + a >= 2) p1HOver15 += p
      }
    }

    var p2HOver05 = 0.0
    var p2HOver15 = 0.0
    for (h in 0..4) {
      for (a in 0..4) {
        val p = m2[h][a]
        if (h + a >= 1) p2HOver05 += p
        if (h + a >= 2) p2HOver15 += p
      }
    }

    // Joint convolution of 1st Half x 2nd Half for exact HT/FT and Highest Scoring Half
    val htFtMap = mutableMapOf<String, Double>()
    var pHigh1H = 0.0
    var pHighTie = 0.0
    var pHigh2H = 0.0

    for (h1 in 0..4) {
      for (a1 in 0..4) {
        val p1 = m1[h1][a1]
        val htCode = when {
          h1 > a1 -> "1"
          h1 == a1 -> "X"
          else -> "2"
        }
        val g1 = h1 + a1
        for (h2 in 0..4) {
          for (a2 in 0..4) {
            val joint = p1 * m2[h2][a2]
            val fh = h1 + h2
            val fa = a1 + a2
            val ftCode = when {
              fh > fa -> "1"
              fh == fa -> "X"
              else -> "2"
            }
            val key = "$htCode/$ftCode"
            htFtMap[key] = (htFtMap[key] ?: 0.0) + joint

            val g2 = h2 + a2
            when {
              g1 > g2 -> pHigh1H += joint
              g1 == g2 -> pHighTie += joint
              else -> pHigh2H += joint
            }
          }
        }
      }
    }

    val htFtLabels = mapOf(
      "1/1" to "${homeTeam.shortName} / ${homeTeam.shortName}",
      "X/1" to "Draw / ${homeTeam.shortName}",
      "2/1" to "${awayTeam.shortName} / ${homeTeam.shortName}",
      "1/X" to "${homeTeam.shortName} / Draw",
      "X/X" to "Draw / Draw",
      "2/X" to "${awayTeam.shortName} / Draw",
      "1/2" to "${homeTeam.shortName} / ${awayTeam.shortName}",
      "X/2" to "Draw / ${awayTeam.shortName}",
      "2/2" to "${awayTeam.shortName} / ${awayTeam.shortName}",
    )

    val topHtFt = htFtMap.entries
      .sortedByDescending { it.value }
      .take(6)
      .map { (code, prob) -> HtFtOutcome(code, htFtLabels[code] ?: code, prob) }

    return HalvesForecast(
      firstHalfLambdaHome = lam1H,
      firstHalfLambdaAway = lam1A,
      secondHalfLambdaHome = lam2H,
      secondHalfLambdaAway = lam2A,
      prob1HHomeWin = p1HHome,
      prob1HDraw = p1HDraw,
      prob1HAwayWin = p1HAway,
      prob1HOver05 = p1HOver05,
      prob1HUnder05 = 1.0 - p1HOver05,
      prob1HOver15 = p1HOver15,
      prob1HUnder15 = 1.0 - p1HOver15,
      prob2HOver05 = p2HOver05,
      prob2HUnder05 = 1.0 - p2HOver05,
      prob2HOver15 = p2HOver15,
      prob2HUnder15 = 1.0 - p2HOver15,
      probHighestScoring1H = pHigh1H,
      probHighestScoringTie = pHighTie,
      probHighestScoring2H = pHigh2H,
      topHtFtOutcomes = topHtFt,
    )
  }

  private fun buildHalfMatrix(lamH: Double, lamA: Double, rho: Double): List<List<Double>> {
    val maxG = 4
    val hp = DoubleArray(maxG + 1) { k -> poissonPmf(k, lamH) }
    val ap = DoubleArray(maxG + 1) { k -> poissonPmf(k, lamA) }
    val safeRho = rho.coerceIn(-0.18, 0.18)
    val raw = Array(maxG + 1) { DoubleArray(maxG + 1) }
    var sum = 0.0
    for (h in 0..maxG) {
      for (a in 0..maxG) {
        val tau = dixonColesTau(h, a, lamH, lamA, safeRho)
        val p = max(0.0, hp[h] * ap[a] * tau)
        raw[h][a] = p
        sum += p
      }
    }
    val norm = if (sum > 0.0) sum else 1.0
    return List(maxG + 1) { h -> List(maxG + 1) { a -> raw[h][a] / norm } }
  }

  private fun computeCornersForecast(
    homeTeam: TeamProfile,
    awayTeam: TeamProfile,
    league: LeagueParams,
    homeAttackStrength: Double,
    awayAttackStrength: Double,
    context: MatchContext,
  ): CornersForecast {
    val baseTotal = league.avgCornersPerMatch.coerceIn(7.5, 12.0)
    val homeShare = if (context.isNeutralVenue) 0.50 else 0.545
    val awayShare = 1.0 - homeShare

    fun styleCornerMult(teamStyle: TacticalStyle, oppStyle: TacticalStyle): Double {
      var m = when (teamStyle) {
        TacticalStyle.POSSESSION -> 1.12
        TacticalStyle.DIRECT_SET_PIECE -> 1.10
        TacticalStyle.HIGH_PRESS -> 1.08
        TacticalStyle.COUNTER_ATTACK -> 0.94
        TacticalStyle.LOW_BLOCK -> 0.85
      }
      if (oppStyle == TacticalStyle.LOW_BLOCK) m *= 1.09
      return m
    }

    val eloTilt = ((homeTeam.eloRating - awayTeam.eloRating) / 600.0).coerceIn(-0.22, 0.22)
    val hCorners = (baseTotal * homeShare * (0.65 + 0.35 * homeAttackStrength) *
      styleCornerMult(homeTeam.tacticalStyle, awayTeam.tacticalStyle) * (1.0 + eloTilt))
      .coerceIn(2.2, 9.2)
    val aCorners = (baseTotal * awayShare * (0.65 + 0.35 * awayAttackStrength) *
      styleCornerMult(awayTeam.tacticalStyle, homeTeam.tacticalStyle) * (1.0 - eloTilt))
      .coerceIn(1.8, 8.5)

    val maxC = 18
    val hp = DoubleArray(maxC + 1) { k -> poissonPmf(k, hCorners) }
    val ap = DoubleArray(maxC + 1) { k -> poissonPmf(k, aCorners) }

    var norm = 0.0
    var pOver85 = 0.0
    var pOver95 = 0.0
    var pOver105 = 0.0
    var pHomeMost = 0.0
    var pTie = 0.0
    var pAwayMost = 0.0

    for (h in 0..maxC) {
      for (a in 0..maxC) {
        val p = hp[h] * ap[a]
        norm += p
        val tot = h + a
        if (tot >= 9) pOver85 += p
        if (tot >= 10) pOver95 += p
        if (tot >= 11) pOver105 += p
        when {
          h > a -> pHomeMost += p
          h == a -> pTie += p
          else -> pAwayMost += p
        }
      }
    }
    val n = if (norm > 0.0) norm else 1.0
    val o85 = pOver85 / n
    val o95 = pOver95 / n
    val o105 = pOver105 / n

    return CornersForecast(
      expectedHomeCorners = hCorners,
      expectedAwayCorners = aCorners,
      expectedTotalCorners = hCorners + aCorners,
      probOver85 = o85,
      probUnder85 = 1.0 - o85,
      probOver95 = o95,
      probUnder95 = 1.0 - o95,
      probOver105 = o105,
      probUnder105 = 1.0 - o105,
      probHomeMostCorners = pHomeMost / n,
      probTieCorners = pTie / n,
      probAwayMostCorners = pAwayMost / n,
    )
  }

  private fun computeBookingsForecast(
    homeTeam: TeamProfile,
    awayTeam: TeamProfile,
    league: LeagueParams,
    context: MatchContext,
  ): BookingsForecast {
    val baseCards = league.avgCardsPerMatch.coerceIn(2.6, 6.8)
    var stakesMult = when (context.stakes) {
      MatchStakes.DERBY_RIVALRY -> 1.28
      MatchStakes.RELEGATION_FIGHT -> 1.20
      MatchStakes.TITLE_RACE -> 1.10
      MatchStakes.DEAD_RUBBER -> 0.86
      MatchStakes.STANDARD -> 1.0
    }
    if (context.strictRefereeCardsPenalties) stakesMult *= 1.24
    val eloGap = abs(homeTeam.eloRating - awayTeam.eloRating)
    if (eloGap < 70.0) stakesMult *= 1.06

    fun styleCardMult(style: TacticalStyle): Double = when (style) {
      TacticalStyle.HIGH_PRESS -> 1.08
      TacticalStyle.DIRECT_SET_PIECE -> 1.06
      TacticalStyle.LOW_BLOCK -> 1.04
      TacticalStyle.COUNTER_ATTACK -> 0.98
      TacticalStyle.POSSESSION -> 0.92
    }

    val homeShare = if (context.isNeutralVenue) 0.50 else 0.465
    val awayShare = 1.0 - homeShare

    val hCards = (baseCards * homeShare * stakesMult * styleCardMult(homeTeam.tacticalStyle)).coerceIn(0.8, 4.8)
    val aCards = (baseCards * awayShare * stakesMult * styleCardMult(awayTeam.tacticalStyle)).coerceIn(0.9, 5.2)

    val maxK = 10
    val hp = DoubleArray(maxK + 1) { k -> poissonPmf(k, hCards) }
    val ap = DoubleArray(maxK + 1) { k -> poissonPmf(k, aCards) }

    var norm = 0.0
    var pOver35 = 0.0
    var pOver45 = 0.0
    var pOver55 = 0.0
    var pHome2Plus = 0.0
    var pAway2Plus = 0.0
    var pBoth2Plus = 0.0

    for (h in 0..maxK) {
      for (a in 0..maxK) {
        val p = hp[h] * ap[a]
        norm += p
        val tot = h + a
        if (tot >= 4) pOver35 += p
        if (tot >= 5) pOver45 += p
        if (tot >= 6) pOver55 += p
        if (h >= 2) pHome2Plus += p
        if (a >= 2) pAway2Plus += p
        if (h >= 2 && a >= 2) pBoth2Plus += p
      }
    }
    val n = if (norm > 0.0) norm else 1.0
    val o35 = pOver35 / n
    val o45 = pOver45 / n
    val o55 = pOver55 / n

    return BookingsForecast(
      expectedHomeCards = hCards,
      expectedAwayCards = aCards,
      expectedTotalCards = hCards + aCards,
      probOver35 = o35,
      probUnder35 = 1.0 - o35,
      probOver45 = o45,
      probUnder45 = 1.0 - o45,
      probOver55 = o55,
      probUnder55 = 1.0 - o55,
      probHome2PlusCards = pHome2Plus / n,
      probAway2PlusCards = pAway2Plus / n,
      probBothTeams2PlusCards = pBoth2Plus / n,
    )
  }

  private fun formatOdds(v: Double): String = String.format("%.2f", v)
}
