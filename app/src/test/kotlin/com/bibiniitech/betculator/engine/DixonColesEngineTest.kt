package com.bibiniitech.betculator.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DixonColesEngineTest {

  private val epl = LeagueParams(
    id = "epl",
    name = "Premier League",
    country = "England",
    avgHomeGoals = 1.62,
    avgAwayGoals = 1.28,
    homeAdvantageFactor = 1.04,
    dixonColesRho = -0.10,
    eloHomeAdvantage = 62.0,
  )

  private val gpl = LeagueParams(
    id = "gpl",
    name = "Ghana Premier League",
    country = "Ghana",
    avgHomeGoals = 1.54,
    avgAwayGoals = 0.78,
    homeAdvantageFactor = 1.18,
    dixonColesRho = -0.13,
    eloHomeAdvantage = 115.0,
  )

  private val strongHome = TeamProfile(
    id = "t1",
    name = "Home United",
    shortName = "HOM",
    leagueId = "epl",
    eloRating = 1900.0,
    homeGoalsScoredPerGame = 2.1,
    homeGoalsConcededPerGame = 0.85,
    awayGoalsScoredPerGame = 1.5,
    awayGoalsConcededPerGame = 1.1,
    homeXgFor = 2.05,
    homeXgAgainst = 0.90,
    awayXgFor = 1.45,
    awayXgAgainst = 1.15,
    matchesPlayed = 20,
    tacticalStyle = TacticalStyle.POSSESSION,
  )

  private val midAway = TeamProfile(
    id = "t2",
    name = "Away Athletic",
    shortName = "AWY",
    leagueId = "epl",
    eloRating = 1780.0,
    homeGoalsScoredPerGame = 1.55,
    homeGoalsConcededPerGame = 1.25,
    awayGoalsScoredPerGame = 1.15,
    awayGoalsConcededPerGame = 1.45,
    homeXgFor = 1.50,
    homeXgAgainst = 1.30,
    awayXgFor = 1.10,
    awayXgAgainst = 1.40,
    matchesPlayed = 20,
    tacticalStyle = TacticalStyle.COUNTER_ATTACK,
  )

  @Test
  fun scoreMatrixNormalizesToOneAndDerivesConsistentMarkets() {
    val forecast = DixonColesEngine.forecastMatch(strongHome, midAway, epl)
    val matrixSum = forecast.scoreMatrix.sumOf { row -> row.sum() }
    assertEquals(1.0, matrixSum, 1e-6)
    assertEquals(1.0, forecast.probHomeWin + forecast.probDraw + forecast.probAwayWin, 1e-6)
    assertEquals(1.0, forecast.probOver25 + forecast.probUnder25, 1e-6)
    assertEquals(1.0, forecast.probBttsYes + forecast.probBttsNo, 1e-6)
    assertEquals(forecast.probHomeWin + forecast.probDraw, forecast.probDoubleChance1X, 1e-6)
    assertTrue("Home favorite should have higher win prob than away", forecast.probHomeWin > forecast.probAwayWin)
  }

  @Test
  fun dixonColesNegativeRhoBoostsLowScoringDraws() {
    val indep = DixonColesEngine.buildDixonColesMatrix(1.30, 1.05, rho = 0.0)
    val dc = DixonColesEngine.buildDixonColesMatrix(1.30, 1.05, rho = -0.12)
    assertTrue("Negative rho should boost 0-0 probability", dc[0][0] > indep[0][0])
    assertTrue("Negative rho should boost 1-1 probability", dc[1][1] > indep[1][1])
  }

  @Test
  fun strikerAbsenceAndFatigueLowerExpectedGoalsAndEmitExplanations() {
    val baseline = DixonColesEngine.forecastMatch(strongHome, midAway, epl)
    val modified = DixonColesEngine.forecastMatch(
      homeTeam = strongHome,
      awayTeam = midAway,
      league = epl,
      context = MatchContext(
        home = TeamContextModifiers(keyStrikerOut = true, restDays = 2),
      ),
    )
    assertTrue("Home lambda must drop when striker is out and rest is 2 days", modified.lambdaHome < baseline.lambdaHome)
    assertTrue("Away lambda must increase slightly from home fatigue", modified.lambdaAway > baseline.lambdaAway)
    assertTrue(modified.explanationFactors.any { it.title.contains("Goalscorer Out") })
    assertTrue(modified.explanationFactors.any { it.title.contains("Short Turnaround") })
  }

  @Test
  fun dynamicEloUpdatesIncreaseWinnerAndDecreaseLoserSymmetrically() {
    val (newHome, newAway) = DixonColesEngine.updateEloRatings(
      homeElo = 1750.0,
      awayElo = 1850.0,
      homeGoals = 3,
      awayGoals = 0,
      homeAdvantage = 65.0,
    )
    assertTrue("Upset winner should gain significant Elo", newHome > 1770.0)
    assertEquals(1750.0 + 1850.0, newHome + newAway, 1e-6)
  }

  @Test
  fun deviggingRemovesOverroundAndDetectsPositiveEdgeAndSteam() {
    val (margin, fair) = DixonColesEngine.devigThreeWay(1.80, 3.60, 4.50)
    assertNotNull(margin)
    assertNotNull(fair)
    assertTrue("Margin should be positive ~5.5%", margin!! > 5.0)
    assertEquals(1.0, fair!!.first + fair.second + fair.third, 1e-6)

    val forecast = DixonColesEngine.forecastMatch(
      homeTeam = strongHome,
      awayTeam = midAway,
      league = epl,
      odds = MarketOddsInput(
        homeOdds = 2.40, // generously priced relative to model's strong home win prob
        drawOdds = 3.50,
        awayOdds = 3.00,
        openingHomeOdds = 2.65,
        openingDrawOdds = 3.40,
        openingAwayOdds = 2.75,
      ),
    )
    val homeEval = forecast.marketEvaluations.first { it.selection.contains("(1)") }
    assertTrue("Generous home odds should register positive value edge", homeEval.isValueEdge)
    assertTrue("Shortening from 2.65 to 2.40 should register STEAM", forecast.lineMovements.any { it.direction == LineDirection.STEAM })
  }

  @Test
  fun timeDecayedRatesWeightRecentMatchesHigherThanOldOnes() {
    val samples = listOf(
      HistoricalMatchSample(goalsFor = 3.0, goalsAgainst = 0.0, daysAgo = 3),
      HistoricalMatchSample(goalsFor = 0.0, goalsAgainst = 3.0, daysAgo = 240),
    )
    val decayed = DixonColesEngine.computeTimeDecayedRates(samples, halfLifeDays = 120.0)
    assertTrue("Recent 3-0 should dominate older 0-3", decayed.weightedGoalsFor > 2.2)
    assertTrue("Recent clean sheet should lower weighted conceded", decayed.weightedGoalsAgainst < 0.8)
  }

  @Test
  fun ghanaPremierLeagueHasStrongerHomeAdvantageThanEplForEqualTeams() {
    val equalTeamA = strongHome.copy(id = "a", eloRating = 1600.0, homeGoalsScoredPerGame = 1.5, homeGoalsConcededPerGame = 1.0, awayGoalsScoredPerGame = 1.0, awayGoalsConcededPerGame = 1.5, homeXgFor = null, homeXgAgainst = null, awayXgFor = null, awayXgAgainst = null, tacticalStyle = TacticalStyle.POSSESSION)
    val equalTeamB = equalTeamA.copy(id = "b")

    val eplForecast = DixonColesEngine.forecastMatch(equalTeamA, equalTeamB, epl)
    val gplForecast = DixonColesEngine.forecastMatch(equalTeamA, equalTeamB, gpl)

    assertTrue(
      "Ghana PL home calibration should yield higher home win probability than EPL for identical teams",
      gplForecast.probHomeWin > eplForecast.probHomeWin,
    )
  }

  @Test
  fun marketAnchorBlendPullsProbabilitiesTowardDeviggedMarketAndRespectsEdgeThreshold() {
    val odds = MarketOddsInput(homeOdds = 1.85, drawOdds = 3.70, awayOdds = 4.20)
    val pureModel = DixonColesEngine.forecastMatch(
      homeTeam = strongHome,
      awayTeam = midAway,
      league = epl,
      odds = odds,
      config = ModelAccuracyConfig(marketCalibrationBlend = 0.0, strictValueThresholdPct = 3.0),
    )
    val blended = DixonColesEngine.forecastMatch(
      homeTeam = strongHome,
      awayTeam = midAway,
      league = epl,
      odds = odds,
      config = ModelAccuracyConfig(marketCalibrationBlend = 0.30, strictValueThresholdPct = 10.0),
    )
    // Pure model favors Home more strongly than 1.85 implies, so blending moderates Home prob toward market
    assertTrue("Market anchor blend should moderate extreme gap toward market", blended.probHomeWin < pureModel.probHomeWin)
    assertEquals(1.0, blended.probHomeWin + blended.probDraw + blended.probAwayWin, 1e-6)
    assertTrue("Market anchor explanation should be listed", blended.explanationFactors.any { it.title.contains("Market Anchor Blend") })
    val homeEvalStrict = blended.marketEvaluations.first { it.selection.contains("(1)") }
    assertTrue("With 10% strict edge threshold, moderate edge should not trigger value flag", !homeEvalStrict.isValueEdge)
  }

  @Test
  fun equalLeagueAverageTeamsDoNotTripleCountHomeAdvantage() {
    val avgHome = TeamProfile(
      id = "avg_h",
      name = "Average Home",
      shortName = "AVH",
      leagueId = "epl",
      eloRating = 1750.0,
      homeGoalsScoredPerGame = epl.avgHomeGoals,
      homeGoalsConcededPerGame = epl.avgAwayGoals,
      awayGoalsScoredPerGame = epl.avgAwayGoals,
      awayGoalsConcededPerGame = epl.avgHomeGoals,
      matchesPlayed = 24,
      tacticalStyle = TacticalStyle.POSSESSION,
      formLast5 = "WDLWD",
    )
    val avgAway = avgHome.copy(id = "avg_a", name = "Average Away", shortName = "AVA")
    val fc = DixonColesEngine.forecastMatch(avgHome, avgAway, epl)

    assertEquals("Home lambda should stay anchored near league avgHomeGoals", epl.avgHomeGoals, fc.baseLambdaHome, 0.05)
    assertEquals("Away lambda should stay anchored near league avgAwayGoals", epl.avgAwayGoals, fc.baseLambdaAway, 0.05)
  }

  @Test
  fun powerDeviggingAdjustsLongshotsMoreThanProportionalDevigging() {
    val (_, fair) = DixonColesEngine.devigThreeWay(1.40, 4.80, 9.00)
    assertNotNull(fair)
    val sum = (1.0 / 1.40) + (1.0 / 4.80) + (1.0 / 9.00)
    val proportionalFav = (1.0 / 1.40) / sum
    val proportionalDog = (1.0 / 9.00) / sum

    assertTrue("Power devigging should keep strong favorite slightly above proportional", fair!!.first > proportionalFav)
    assertTrue("Power devigging should trim longshot probability more than proportional", fair.third < proportionalDog)
    assertEquals(1.0, fair.first + fair.second + fair.third, 1e-6)
  }

  @Test
  fun temperatureScalingSoftensOrSharpensProbabilitiesAndKeepsSumOne() {
    val base = DixonColesEngine.forecastMatch(strongHome, midAway, epl, config = ModelAccuracyConfig(calibrationTemperature = 1.0))
    val soft = DixonColesEngine.forecastMatch(strongHome, midAway, epl, config = ModelAccuracyConfig(calibrationTemperature = 0.80))
    val sharp = DixonColesEngine.forecastMatch(strongHome, midAway, epl, config = ModelAccuracyConfig(calibrationTemperature = 1.20))

    assertTrue("Temperature < 1.0 should soften favorite probability", soft.probHomeWin < base.probHomeWin)
    assertTrue("Temperature > 1.0 should sharpen favorite probability", sharp.probHomeWin > base.probHomeWin)
    assertEquals(1.0, soft.probHomeWin + soft.probDraw + soft.probAwayWin, 1e-6)
    assertEquals(1.0, sharp.probHomeWin + sharp.probDraw + sharp.probAwayWin, 1e-6)
  }

  @Test
  fun formMomentumBoostsHotStreakAndTempersColdSpell() {
    val neutral = strongHome.copy(formLast5 = "WDLWD")
    val hot = strongHome.copy(formLast5 = "WWWWW")
    val cold = midAway.copy(formLast5 = "LLLLL")
    val neutralAway = midAway.copy(formLast5 = "WDLWD")

    val baseFc = DixonColesEngine.forecastMatch(neutral, neutralAway, epl)
    val streakFc = DixonColesEngine.forecastMatch(hot, cold, epl)

    assertTrue("Hot home vs cold away should lift home lambda", streakFc.lambdaHome > baseFc.lambdaHome)
    assertTrue("Hot home vs cold away should reduce away lambda", streakFc.lambdaAway < baseFc.lambdaAway)
    assertTrue(streakFc.explanationFactors.any { it.title.contains("Recent Form") })
  }

  @Test
  fun coinFlipMatchSelectsHighConvictionSafetyHighlight() {
    val evenA = TeamProfile("ea", "Even A", "EVA", "epl", 1720.0, 1.35, 1.15, 1.10, 1.35, matchesPlayed = 20, formLast5 = "WDLWD")
    val evenB = TeamProfile("eb", "Even B", "EVB", "epl", 1740.0, 1.38, 1.12, 1.18, 1.30, matchesPlayed = 20, formLast5 = "WDLWD")
    val fc = DixonColesEngine.forecastMatch(evenA, evenB, epl)

    assertTrue(
      "Tight coin-flip matchup should elevate to a calibrated high-probability highlight (>= 64%), got ${fc.topRecommendation.selection} (${fc.topRecommendation.modelProbability})",
      fc.topRecommendation.modelProbability >= 0.64,
    )
  }

  @Test
  fun marketAnchorBlendAlignsDerivedMarketsAndLambdasWithSharpOdds() {
    // Market strongly favors Away + low-scoring Under 2.5 despite strongHome's season stats (e.g. major rotation news)
    val sharpOdds = MarketOddsInput(
      homeOdds = 3.80,
      drawOdds = 3.20,
      awayOdds = 2.05,
      over25Odds = 2.40,
      under25Odds = 1.60,
    )
    val pure = DixonColesEngine.forecastMatch(
      homeTeam = strongHome,
      awayTeam = midAway,
      league = epl,
      odds = sharpOdds,
      config = ModelAccuracyConfig(marketCalibrationBlend = 0.0),
    )
    val aligned = DixonColesEngine.forecastMatch(
      homeTeam = strongHome,
      awayTeam = midAway,
      league = epl,
      odds = sharpOdds,
      config = ModelAccuracyConfig(marketCalibrationBlend = 0.30),
    )

    assertTrue("Market alignment should lower home lambda when market backs away", aligned.lambdaHome < pure.lambdaHome)
    assertTrue("Market alignment should lower Over 2.5 prob when market prices Under 2.5 at 1.60", aligned.probOver25 < pure.probOver25)
    assertTrue("Derived Asian Handicap should shift consistently with sharp odds", aligned.extendedMarkets.awayAhMinus05 > pure.extendedMarkets.awayAhMinus05)
    assertEquals(1.0, aligned.scoreMatrix.sumOf { it.sum() }, 1e-6)
  }
}
