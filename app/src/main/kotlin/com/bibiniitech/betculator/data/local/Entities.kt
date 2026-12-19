package com.bibiniitech.betculator.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.bibiniitech.betculator.engine.AutoContextResolver
import com.bibiniitech.betculator.engine.H2HTrend
import com.bibiniitech.betculator.engine.LeagueParams
import com.bibiniitech.betculator.engine.MarketOddsInput
import com.bibiniitech.betculator.engine.MatchContext
import com.bibiniitech.betculator.engine.MatchStakes
import com.bibiniitech.betculator.engine.TacticalStyle
import com.bibiniitech.betculator.engine.TeamContextModifiers
import com.bibiniitech.betculator.engine.TeamProfile

@Entity(tableName = "leagues")
data class LeagueEntity(
  @PrimaryKey val id: String,
  val name: String,
  val country: String,
  val avgHomeGoals: Double,
  val avgAwayGoals: Double,
  val homeAdvantageFactor: Double,
  val dixonColesRho: Double,
  val eloHomeAdvantage: Double,
) {
  fun toDomain(): LeagueParams {
    val (corners, cards) = AutoContextResolver.leagueMarketBaselines(id)
    return LeagueParams(
      id = id,
      name = name,
      country = country,
      avgHomeGoals = avgHomeGoals,
      avgAwayGoals = avgAwayGoals,
      homeAdvantageFactor = homeAdvantageFactor,
      dixonColesRho = dixonColesRho,
      eloHomeAdvantage = eloHomeAdvantage,
      avgCornersPerMatch = corners,
      avgCardsPerMatch = cards,
    )
  }
}

@Entity(tableName = "teams")
data class TeamEntity(
  @PrimaryKey val id: String,
  val name: String,
  val shortName: String,
  val leagueId: String,
  val eloRating: Double,
  val homeGoalsScoredPerGame: Double,
  val homeGoalsConcededPerGame: Double,
  val awayGoalsScoredPerGame: Double,
  val awayGoalsConcededPerGame: Double,
  val homeXgFor: Double?,
  val homeXgAgainst: Double?,
  val awayXgFor: Double?,
  val awayXgAgainst: Double?,
  val matchesPlayed: Int,
  val tacticalStyleName: String,
  val badgeColorHex: Long,
  val formLast5: String,
) {
  fun toDomain(): TeamProfile = TeamProfile(
    id = id,
    name = name,
    shortName = shortName,
    leagueId = leagueId,
    eloRating = eloRating,
    homeGoalsScoredPerGame = homeGoalsScoredPerGame,
    homeGoalsConcededPerGame = homeGoalsConcededPerGame,
    awayGoalsScoredPerGame = awayGoalsScoredPerGame,
    awayGoalsConcededPerGame = awayGoalsConcededPerGame,
    homeXgFor = homeXgFor,
    homeXgAgainst = homeXgAgainst,
    awayXgFor = awayXgFor,
    awayXgAgainst = awayXgAgainst,
    matchesPlayed = matchesPlayed,
    tacticalStyle = runCatching { TacticalStyle.valueOf(tacticalStyleName) }.getOrDefault(TacticalStyle.POSSESSION),
    badgeColorHex = badgeColorHex,
    formLast5 = formLast5,
  )
}

@Entity(tableName = "fixtures")
data class FixtureEntity(
  @PrimaryKey val id: String,
  val leagueId: String,
  val homeTeamId: String,
  val awayTeamId: String,
  val kickoffLabel: String,
  val matchdayLabel: String,
  val homeOdds: Double?,
  val drawOdds: Double?,
  val awayOdds: Double?,
  val over25Odds: Double?,
  val under25Odds: Double?,
  val bttsYesOdds: Double?,
  val bttsNoOdds: Double?,
  val openingHomeOdds: Double?,
  val openingDrawOdds: Double?,
  val openingAwayOdds: Double?,
  val isWatchlisted: Boolean = false,
  val stakesName: String = MatchStakes.STANDARD.name,
  val homeStrikerOut: Boolean = false,
  val homePlaymakerOut: Boolean = false,
  val homeDefenderOrGkOut: Boolean = false,
  val awayStrikerOut: Boolean = false,
  val awayPlaymakerOut: Boolean = false,
  val awayDefenderOrGkOut: Boolean = false,
  val homeRestDays: Int = 6,
  val awayRestDays: Int = 6,
  val homeFixtureSandwich: Boolean = false,
  val awayFixtureSandwich: Boolean = false,
  val awayLongTravel: Boolean = false,
  val h2hTrendName: String = H2HTrend.BALANCED.name,
  val strictReferee: Boolean = false,
  val researchNote: String = "",
  val kickoffEpochMs: Long = 0L,
  val isSeeded: Boolean = false,
) {
  fun toOddsInput(): MarketOddsInput = MarketOddsInput(
    homeOdds = homeOdds,
    drawOdds = drawOdds,
    awayOdds = awayOdds,
    over25Odds = over25Odds,
    under25Odds = under25Odds,
    bttsYesOdds = bttsYesOdds,
    bttsNoOdds = bttsNoOdds,
    openingHomeOdds = openingHomeOdds,
    openingDrawOdds = openingDrawOdds,
    openingAwayOdds = openingAwayOdds,
  )

  fun toDefaultContext(): MatchContext = MatchContext(
    home = TeamContextModifiers(
      keyStrikerOut = homeStrikerOut,
      keyPlaymakerOut = homePlaymakerOut,
      keyDefenderOrGkOut = homeDefenderOrGkOut,
      restDays = homeRestDays,
      fixtureSandwich = homeFixtureSandwich,
    ),
    away = TeamContextModifiers(
      keyStrikerOut = awayStrikerOut,
      keyPlaymakerOut = awayPlaymakerOut,
      keyDefenderOrGkOut = awayDefenderOrGkOut,
      restDays = awayRestDays,
      longTravelOrContinental = awayLongTravel,
      fixtureSandwich = awayFixtureSandwich,
    ),
    stakes = runCatching { MatchStakes.valueOf(stakesName) }.getOrDefault(MatchStakes.STANDARD),
    h2hTrend = runCatching { H2HTrend.valueOf(h2hTrendName) }.getOrDefault(H2HTrend.BALANCED),
    strictRefereeCardsPenalties = strictReferee,
  )
}

@Entity(tableName = "prediction_logs")
data class PredictionLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val fixtureId: String?,
  val leagueName: String,
  val homeTeamId: String,
  val awayTeamId: String,
  val homeTeamName: String,
  val awayTeamName: String,
  val createdAtMillis: Long,
  val lambdaHome: Double,
  val lambdaAway: Double,
  val probHome: Double,
  val probDraw: Double,
  val probAway: Double,
  val probOver25: Double,
  val probBttsYes: Double,
  val recommendedMarket: String,
  val recommendedSelection: String,
  val recommendedProb: Double,
  val recommendedOdds: Double?,
  val edgePct: Double?,
  val confidenceScore: Int,
  val volatilityLabel: String,
  val isSettled: Boolean = false,
  val actualHomeGoals: Int? = null,
  val actualAwayGoals: Int? = null,
  val recommendedWon: Boolean? = null,
  val closingOdds: Double? = null,
  val isSeeded: Boolean = false,
)

@Entity(tableName = "slip_legs")
data class SlipLegEntity(
  @PrimaryKey val id: String,
  val matchLabel: String,
  val leagueName: String,
  val selection: String,
  val modelProbability: Double,
  val decimalOdds: Double?,
  val addedAtMillis: Long = System.currentTimeMillis(),
)
