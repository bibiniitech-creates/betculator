package com.bibiniitech.betculator.data.remote

import com.bibiniitech.betculator.data.local.PredictionLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AutoSettleMatcherTest {

  private fun pendingLog(
    fixtureId: String?,
    homeName: String,
    awayName: String,
  ): PredictionLogEntity = PredictionLogEntity(
    id = 1L,
    fixtureId = fixtureId,
    leagueName = "Premier League",
    homeTeamId = "epl_ars",
    awayTeamId = "epl_che",
    homeTeamName = homeName,
    awayTeamName = awayName,
    createdAtMillis = 0L,
    lambdaHome = 1.9,
    lambdaAway = 1.1,
    probHome = 0.58,
    probDraw = 0.23,
    probAway = 0.19,
    probOver25 = 0.56,
    probBttsYes = 0.54,
    recommendedMarket = "1X2",
    recommendedSelection = "ARS Win (1)",
    recommendedProb = 0.58,
    recommendedOdds = 1.85,
    edgePct = 5.0,
    confidenceScore = 76,
    volatilityLabel = "Low Volatility",
    isSettled = false,
  )

  @Test
  fun matchesByExactFixtureIdFirst() {
    val log = pendingLog("fd_PL_999", "Arsenal", "Chelsea")
    val results = listOf(
      FinishedMatchResult("fd_PL_999", "epl", "Arsenal FC", "Chelsea FC", 2, 1),
    )
    val found = AutoSettleMatcher.findMatch(log, results)
    assertNotNull(found)
    assertEquals(2, found!!.homeGoals)
    assertEquals(1, found.awayGoals)
  }

  @Test
  fun matchesByNormalizedTeamNamesWhenFixtureIdDiffers() {
    val log = pendingLog("fix_gpl_1", "Asante Kotoko", "Hearts of Oak")
    val results = listOf(
      FinishedMatchResult("apif_570_4412", "gpl", "Asante Kotoko SC", "Accra Hearts of Oak SC", 2, 0),
    )
    val found = AutoSettleMatcher.findMatch(log, results)
    assertNotNull(found)
    assertEquals(2, found!!.homeGoals)
    assertEquals(0, found.awayGoals)
  }

  @Test
  fun doesNotMatchReversedHomeAndAwayFixtures() {
    val log = pendingLog(null, "Arsenal", "Chelsea")
    val results = listOf(
      FinishedMatchResult("fd_PL_1001", "epl", "Chelsea FC", "Arsenal FC", 1, 1),
    )
    assertNull(AutoSettleMatcher.findMatch(log, results))
  }

  @Test
  fun matchesDiacriticsAndClubPrefixesAndYears() {
    val log = pendingLog(null, "Atlético Madrid", "FC Samartex 1996")
    val results = listOf(
      FinishedMatchResult("fd_PD_444", "laliga", "Club Atletico de Madrid", "Samartex", 2, 0),
    )
    val found = AutoSettleMatcher.findMatch(log, results)
    assertNotNull(found)
    assertEquals(2, found!!.homeGoals)
  }
}
