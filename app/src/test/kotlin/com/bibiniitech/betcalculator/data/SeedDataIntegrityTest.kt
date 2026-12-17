package com.bibiniitech.betcalculator.data

import com.bibiniitech.betcalculator.engine.DixonColesEngine
import com.bibiniitech.betcalculator.ui.extractFixtureDayKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeedDataIntegrityTest {

  @Test
  fun allSeededLeaguesTeamsAndFixturesAreReferentiallyValidAndForecastCleanly() {
    val leagueMap = SeedDataProvider.leagues.associateBy { it.id }
    val teamMap = SeedDataProvider.teams.associateBy { it.id }

    assertEquals(45, leagueMap.size)
    assertTrue("Expected at least 180 seeded clubs, got ${teamMap.size}", teamMap.size >= 180)
    assertTrue("Expected at least 45 seeded fixtures, got ${SeedDataProvider.fixtures.size}", SeedDataProvider.fixtures.size >= 45)

    SeedDataProvider.teams.forEach { team ->
      assertNotNull("Team ${team.id} references unknown league ${team.leagueId}", leagueMap[team.leagueId])
    }

    val coveredDays = mutableSetOf<String>()
    val coveredLeagues = mutableSetOf<String>()

    SeedDataProvider.fixtures.forEach { fix ->
      val league = leagueMap[fix.leagueId]
      val home = teamMap[fix.homeTeamId]
      val away = teamMap[fix.awayTeamId]
      assertNotNull("Fixture ${fix.id} missing league ${fix.leagueId}", league)
      assertNotNull("Fixture ${fix.id} missing home team ${fix.homeTeamId}", home)
      assertNotNull("Fixture ${fix.id} missing away team ${fix.awayTeamId}", away)

      coveredLeagues.add(fix.leagueId)
      coveredDays.add(extractFixtureDayKey(fix.kickoffLabel))

      val forecast = DixonColesEngine.forecastMatch(
        homeTeam = home!!.toDomain(),
        awayTeam = away!!.toDomain(),
        league = league!!.toDomain(),
        context = fix.toDefaultContext(),
        odds = fix.toOddsInput(),
      )
      assertEquals(1.0, forecast.probHomeWin + forecast.probDraw + forecast.probAwayWin, 1e-5)
    }

    // Verify all 7 match days are represented for the Day Filter chips
    val expectedDays = setOf("FRI", "SAT", "SUN", "MON", "TUE", "WED", "THU")
    assertTrue("Expected all 7 match days covered, got $coveredDays", coveredDays.containsAll(expectedDays))
    assertEquals("Every league should have at least one upcoming fixture", 45, coveredLeagues.size)

    SeedDataProvider.syncCompetitions.forEach { comp ->
      assertNotNull("Sync option ${comp.leagueId} missing from leagues", leagueMap[comp.leagueId])
    }
  }
}
