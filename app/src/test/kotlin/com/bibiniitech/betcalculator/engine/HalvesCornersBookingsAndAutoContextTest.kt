package com.bibiniitech.betcalculator.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HalvesCornersBookingsAndAutoContextTest {

  private val epl = LeagueParams(
    id = "epl",
    name = "Premier League",
    country = "England",
    avgHomeGoals = 1.62,
    avgAwayGoals = 1.28,
    avgCornersPerMatch = 10.6,
    avgCardsPerMatch = 4.2,
  )

  private val kotoko = TeamProfile("kot", "Asante Kotoko", "KOT", "gpl", 1625.0, 1.88, 0.54, 0.96, 1.12, tacticalStyle = TacticalStyle.POSSESSION)
  private val hearts = TeamProfile("hfo", "Hearts of Oak", "HFO", "gpl", 1585.0, 1.62, 0.68, 0.88, 1.18, tacticalStyle = TacticalStyle.LOW_BLOCK)

  @Test
  fun halvesProbabilitiesAndHtFtAreNormalizedAndSecondHalfOutscoresFirst() {
    val forecast = DixonColesEngine.forecastMatch(kotoko, hearts, epl)
    val h = forecast.halves
    assertEquals(1.0, h.prob1HHomeWin + h.prob1HDraw + h.prob1HAwayWin, 1e-5)
    assertEquals(1.0, h.prob1HOver05 + h.prob1HUnder05, 1e-6)
    assertEquals(1.0, h.probHighestScoring1H + h.probHighestScoringTie + h.probHighestScoring2H, 1e-5)
    assertTrue("Second half expected goals should exceed first half", h.probHighestScoring2H > h.probHighestScoring1H)
    assertEquals(6, h.topHtFtOutcomes.size)
    assertTrue("Top HT/FT outcomes should be sorted descending", h.topHtFtOutcomes[0].probability >= h.topHtFtOutcomes[1].probability)
  }

  @Test
  fun cornersForecastNormalizesAndPossessionVsLowBlockLiftsHomeCorners() {
    val forecast = DixonColesEngine.forecastMatch(kotoko, hearts, epl)
    val c = forecast.corners
    assertEquals(1.0, c.probHomeMostCorners + c.probTieCorners + c.probAwayMostCorners, 1e-5)
    assertEquals(1.0, c.probOver95 + c.probUnder95, 1e-6)
    assertTrue("Possession home side vs Low Block should dominate corners", c.expectedHomeCorners > c.expectedAwayCorners)
    assertTrue("Over 8.5 corners must be >= Over 10.5 corners", c.probOver85 >= c.probOver105)
  }

  @Test
  fun bookingsForecastIncreasesInDerbiesAndWithStrictReferee() {
    val calm = DixonColesEngine.forecastMatch(
      homeTeam = kotoko,
      awayTeam = hearts,
      league = epl,
      context = MatchContext(stakes = MatchStakes.STANDARD, strictRefereeCardsPenalties = false),
    )
    val heatedDerby = DixonColesEngine.forecastMatch(
      homeTeam = kotoko,
      awayTeam = hearts,
      league = epl,
      context = MatchContext(stakes = MatchStakes.DERBY_RIVALRY, strictRefereeCardsPenalties = true),
    )
    assertTrue("Heated derby with strict ref must project significantly more cards", heatedDerby.bookings.expectedTotalCards > calm.bookings.expectedTotalCards + 1.5)
    assertTrue("Over 4.5 cards probability must jump in derby", heatedDerby.bookings.probOver45 > calm.bookings.probOver45)
    assertEquals(1.0, heatedDerby.bookings.probOver45 + heatedDerby.bookings.probUnder45, 1e-6)
  }

  @Test
  fun autoContextResolverDetectsKnownDerbiesAndContinentalTravel() {
    val gpl = LeagueParams("gpl", "Ghana Premier League", "Ghana", avgCornersPerMatch = 8.8, avgCardsPerMatch = 4.5)
    val resolvedDerby = AutoContextResolver.resolveForCustomPair(kotoko, hearts, gpl)
    assertEquals(MatchStakes.DERBY_RIVALRY, resolvedDerby.context.stakes)
    assertTrue(resolvedDerby.summaryTags.any { it.contains("Derby") })

    val rma = TeamProfile("rma", "Real Madrid", "RMA", "laliga", 1975.0, 2.3, 0.8, 1.8, 1.0)
    val liv = TeamProfile("liv", "Liverpool", "LIV", "epl", 1985.0, 2.4, 0.85, 1.9, 1.0)
    val ucl = LeagueParams("ucl", "UEFA Champions League", "Europe")
    val resolvedUcl = AutoContextResolver.resolveForCustomPair(rma, liv, ucl)
    assertTrue("Cross-league UCL matchup should auto-enable away continental travel", resolvedUcl.context.away.longTravelOrContinental)
    assertEquals(MatchStakes.TITLE_RACE, resolvedUcl.context.stakes)
  }
}
