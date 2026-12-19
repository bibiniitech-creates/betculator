package com.bibiniitech.betculator.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BetculatorDao {

  @Query("SELECT * FROM leagues ORDER BY name ASC")
  fun observeLeagues(): Flow<List<LeagueEntity>>

  @Query("SELECT * FROM leagues")
  suspend fun getLeaguesSnapshot(): List<LeagueEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertLeagues(leagues: List<LeagueEntity>)

  @Query("UPDATE leagues SET avgHomeGoals = :avgHomeGoals, avgAwayGoals = :avgAwayGoals WHERE id = :leagueId")
  suspend fun updateLeagueGoalBaselines(
    leagueId: String,
    avgHomeGoals: Double,
    avgAwayGoals: Double,
  )

  @Query("SELECT * FROM teams ORDER BY eloRating DESC")
  fun observeTeams(): Flow<List<TeamEntity>>

  @Query("SELECT * FROM teams")
  suspend fun getTeamsSnapshot(): List<TeamEntity>

  @Query("SELECT * FROM teams WHERE id = :teamId LIMIT 1")
  suspend fun getTeamById(teamId: String): TeamEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertTeams(teams: List<TeamEntity>)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertTeamsIgnore(teams: List<TeamEntity>)

  @Query("UPDATE teams SET eloRating = :newElo WHERE id = :teamId")
  suspend fun updateTeamElo(teamId: String, newElo: Double)

  @Query(
    """
    UPDATE teams
    SET eloRating = :newElo,
        homeGoalsScoredPerGame = :homeGf,
        homeGoalsConcededPerGame = :homeGa,
        matchesPlayed = matchesPlayed + 1
    WHERE id = :teamId
    """,
  )
  suspend fun updateHomeTeamAfterMatch(
    teamId: String,
    newElo: Double,
    homeGf: Double,
    homeGa: Double,
  )

  @Query(
    """
    UPDATE teams
    SET eloRating = :newElo,
        awayGoalsScoredPerGame = :awayGf,
        awayGoalsConcededPerGame = :awayGa,
        matchesPlayed = matchesPlayed + 1
    WHERE id = :teamId
    """,
  )
  suspend fun updateAwayTeamAfterMatch(
    teamId: String,
    newElo: Double,
    awayGf: Double,
    awayGa: Double,
  )

  @Query(
    """
    SELECT * FROM fixtures
    ORDER BY
      CASE WHEN kickoffEpochMs > 0 THEN 0 ELSE 1 END ASC,
      kickoffEpochMs ASC,
      id ASC
    """,
  )
  fun observeFixtures(): Flow<List<FixtureEntity>>

  @Query("SELECT * FROM fixtures")
  suspend fun getFixturesSnapshot(): List<FixtureEntity>

  @Query("SELECT id FROM fixtures WHERE isWatchlisted = 1")
  suspend fun getWatchlistedFixtureIds(): List<String>

  @Query("DELETE FROM fixtures WHERE isSeeded = 0 AND kickoffEpochMs > 0 AND kickoffEpochMs < :cutoffEpochMs AND isWatchlisted = 0")
  suspend fun deleteExpiredLiveFixtures(cutoffEpochMs: Long)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertFixtures(fixtures: List<FixtureEntity>)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertFixturesIgnore(fixtures: List<FixtureEntity>)

  @Query("UPDATE fixtures SET isWatchlisted = :watchlisted WHERE id = :fixtureId")
  suspend fun setWatchlisted(fixtureId: String, watchlisted: Boolean)

  @Query(
    """
    UPDATE fixtures
    SET openingHomeOdds = COALESCE(openingHomeOdds, homeOdds),
        openingDrawOdds = COALESCE(openingDrawOdds, drawOdds),
        openingAwayOdds = COALESCE(openingAwayOdds, awayOdds),
        homeOdds = :homeOdds,
        drawOdds = :drawOdds,
        awayOdds = :awayOdds
    WHERE id = :fixtureId
    """,
  )
  suspend fun updateFixtureOddsWithOpening(
    fixtureId: String,
    homeOdds: Double,
    drawOdds: Double,
    awayOdds: Double,
  )

  @Query("SELECT * FROM prediction_logs ORDER BY createdAtMillis DESC")
  fun observePredictionLogs(): Flow<List<PredictionLogEntity>>

  @Query("SELECT * FROM prediction_logs ORDER BY createdAtMillis DESC")
  suspend fun getAllPredictionLogsSnapshot(): List<PredictionLogEntity>

  @Query("SELECT * FROM prediction_logs WHERE isSettled = 0")
  suspend fun getPendingPredictionLogs(): List<PredictionLogEntity>

  @Query("SELECT DISTINCT fixtureId FROM prediction_logs WHERE fixtureId IS NOT NULL")
  suspend fun getLoggedFixtureIds(): List<String>

  @Query("SELECT COUNT(*) FROM prediction_logs WHERE isSettled = 1 AND isSeeded = 0")
  suspend fun countRealSettledLogs(): Int

  @Query("DELETE FROM prediction_logs WHERE isSeeded = 1")
  suspend fun deleteSeededPredictionLogs()

  @Query("SELECT COUNT(*) FROM leagues")
  suspend fun countLeagues(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPredictionLog(log: PredictionLogEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPredictionLogs(logs: List<PredictionLogEntity>)

  @Query(
    """
    UPDATE prediction_logs
    SET isSettled = 1,
        actualHomeGoals = :homeGoals,
        actualAwayGoals = :awayGoals,
        recommendedWon = :recommendedWon
    WHERE id = :logId
    """,
  )
  suspend fun settlePredictionLog(
    logId: Long,
    homeGoals: Int,
    awayGoals: Int,
    recommendedWon: Boolean,
  )

  @Query("DELETE FROM prediction_logs WHERE id = :logId")
  suspend fun deletePredictionLog(logId: Long)

  @Query("UPDATE prediction_logs SET closingOdds = :closingOdds WHERE id = :logId")
  suspend fun updateLogClosingOdds(logId: Long, closingOdds: Double)

  @Query("SELECT * FROM slip_legs ORDER BY addedAtMillis ASC")
  fun observeSlipLegs(): Flow<List<SlipLegEntity>>

  @Query("SELECT * FROM slip_legs ORDER BY addedAtMillis ASC")
  suspend fun getSlipLegsSnapshot(): List<SlipLegEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertSlipLeg(leg: SlipLegEntity)

  @Query("DELETE FROM slip_legs WHERE id = :legId")
  suspend fun deleteSlipLeg(legId: String)

  @Query("DELETE FROM slip_legs WHERE matchLabel = :matchLabel")
  suspend fun deleteSlipLegsByMatch(matchLabel: String)

  @Query("DELETE FROM slip_legs")
  suspend fun clearSlipLegs()
}
