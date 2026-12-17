package com.bibiniitech.betcalculator.engine

import kotlin.math.abs

data class AutoResolvedContext(
  val context: MatchContext,
  val summaryTags: List<String>,
  val sourceLabel: String,
)

/**
 * Automatically derives real-life match context (derbies, continental travel,
 * title/relegation stakes, H2H momentum, and per-league corner/card baselines)
 * whenever a fixture or custom pair of teams is selected in Betculator.
 */
object AutoContextResolver {

  private val derbyKeywords: List<Pair<String, String>> = listOf(
    "kotoko" to "hearts",
    "arsenal" to "chelsea",
    "arsenal" to "tottenham",
    "chelsea" to "tottenham",
    "manchester city" to "manchester united",
    "liverpool" to "manchester united",
    "barcelona" to "real madrid",
    "real madrid" to "atlético",
    "inter" to "ac milan",
    "inter" to "juventus",
    "bayern" to "dortmund",
    "paris saint-germain" to "marseille",
    "psv" to "ajax",
    "ajax" to "feyenoord",
    "sporting" to "benfica",
    "benfica" to "porto",
    "celtic" to "rangers",
    "galatasaray" to "fenerbahçe",
    "galatasaray" to "beşiktaş",
    "fenerbahçe" to "beşiktaş",
    "olympiacos" to "panathinaikos",
    "olympiacos" to "aek",
    "al ahly" to "zamalek",
    "raja" to "wydad",
    "raja" to "far",
    "pirates" to "chiefs",
    "mc alger" to "belouizdad",
    "club africain" to "espérance",
    "river plate" to "boca juniors",
    "flamengo" to "botafogo",
    "flamengo" to "palmeiras",
    "américa" to "cruz azul",
    "nacional" to "millonarios",
    "al hilal" to "al nassr",
    "al hilal" to "al ittihad",
    "ulsan" to "pohang",
    "melbourne" to "sydney",
  )

  private val continentalLeagues = setOf("caf_cl", "caf_cc", "ucl", "uel", "uecl", "libertadores")

  /**
   * Returns realistic per-league (avgCornersPerMatch, avgCardsPerMatch) baselines
   * calibrated across all 45 global competitions.
   */
  fun leagueMarketBaselines(leagueId: String): Pair<Double, Double> = when (leagueId) {
    // Africa (physical, moderate corners, higher tactical cards)
    "gpl" -> 8.8 to 4.5
    "caf_cl" -> 9.0 to 5.0
    "caf_cc" -> 8.9 to 4.9
    "npfl" -> 8.6 to 4.4
    "psl" -> 9.4 to 4.3
    "egy_pl" -> 9.3 to 4.6
    "mar_botola" -> 9.1 to 4.8
    "tun_l1" -> 8.9 to 5.0
    "alg_l1" -> 8.8 to 5.1

    // Top Europe & 2nd tiers
    "epl" -> 10.6 to 4.2
    "championship" -> 10.3 to 4.3
    "league_one" -> 10.1 to 4.2
    "laliga" -> 9.5 to 5.1
    "laliga2" -> 9.2 to 5.3
    "seriea" -> 9.6 to 4.7
    "serieb" -> 9.4 to 5.1
    "bundesliga" -> 10.1 to 4.1
    "bundesliga2" -> 10.2 to 4.5
    "ligue1" -> 9.7 to 4.2
    "ligue2" -> 9.3 to 4.4
    "eredivisie" -> 10.4 to 3.4
    "primeira" -> 9.8 to 5.2
    "bel_pro" -> 10.1 to 4.3
    "sco_prem" -> 10.5 to 4.3
    "tur_super" -> 9.7 to 5.1
    "sui_super" -> 10.2 to 4.5
    "aut_bund" -> 10.0 to 4.3
    "den_super" -> 10.2 to 3.9
    "nor_elite" -> 10.5 to 3.6
    "swe_allsv" -> 10.4 to 3.7
    "gre_super" -> 9.3 to 5.2
    "pol_eks" -> 10.0 to 4.6
    "ucl" -> 10.0 to 4.3
    "uel" -> 9.9 to 4.5
    "uecl" -> 9.8 to 4.6

    // Americas (high cards in South America, high corners in Brazil/MLS)
    "brasileirao" -> 10.4 to 5.3
    "arg_primera" -> 9.3 to 5.5
    "libertadores" -> 9.5 to 5.8
    "mls" -> 10.1 to 4.2
    "ligamx" -> 9.8 to 4.9
    "col_primera" -> 9.2 to 5.6

    // Asia & Oceania
    "saudi_pro" -> 9.9 to 4.5
    "j1_league" -> 9.8 to 3.1
    "k_league1" -> 9.5 to 3.6
    "a_league" -> 10.8 to 4.1
    else -> 9.8 to 4.4
  }

  fun isKnownDerby(homeName: String, awayName: String): Boolean {
    val h = homeName.lowercase()
    val a = awayName.lowercase()
    return derbyKeywords.any { (k1, k2) ->
      (h.contains(k1) && a.contains(k2)) || (h.contains(k2) && a.contains(k1))
    }
  }

  /**
   * Automatically resolves context for a custom team pair (no fixture row)
   * using rivalry detection, continental travel, form/Elo momentum, and stakes.
   */
  fun resolveForCustomPair(
    home: TeamProfile,
    away: TeamProfile,
    league: LeagueParams,
  ): AutoResolvedContext {
    val tags = mutableListOf<String>()

    val isDerby = isKnownDerby(home.name, away.name)
    val isContinental = league.id in continentalLeagues || home.leagueId != away.leagueId
    val stakes = when {
      isDerby -> {
        tags.add("Derby Rivalry")
        MatchStakes.DERBY_RIVALRY
      }
      home.eloRating >= 1800.0 && away.eloRating >= 1800.0 -> {
        tags.add("High-Stakes Clash")
        MatchStakes.TITLE_RACE
      }
      else -> MatchStakes.STANDARD
    }

    val awayTravel = isContinental && home.leagueId != away.leagueId
    if (awayTravel) {
      tags.add("Continental Travel (${away.shortName})")
    }

    // Infer H2H / recent dominance trend from form points & Elo separation
    val homeFormPts = formScore(home.formLast5)
    val awayFormPts = formScore(away.formLast5)
    val eloDiff = home.eloRating - away.eloRating
    val h2h = when {
      eloDiff >= 110.0 && homeFormPts >= awayFormPts -> {
        tags.add("Home H2H/Form Edge")
        H2HTrend.HOME_EDGE
      }
      eloDiff <= -110.0 && awayFormPts >= homeFormPts -> {
        tags.add("Away H2H/Form Edge")
        H2HTrend.AWAY_EDGE
      }
      else -> H2HTrend.BALANCED
    }

    val strictRef = isDerby && league.avgCardsPerMatch >= 4.7
    if (strictRef) {
      tags.add("High-Card Rivalry Ref")
    }

    if (tags.isEmpty()) {
      tags.add("Clean Baseline • Tactics Auto-Applied")
    }

    val ctx = MatchContext(
      home = TeamContextModifiers(restDays = 6),
      away = TeamContextModifiers(restDays = 6, longTravelOrContinental = awayTravel),
      stakes = stakes,
      h2hTrend = h2h,
      isNeutralVenue = false,
      strictRefereeCardsPenalties = strictRef,
    )
    return AutoResolvedContext(
      context = ctx,
      summaryTags = tags,
      sourceLabel = "Auto-Calculated (Team Form, Elo & Rivalry Data)",
    )
  }

  /**
   * Builds human-readable summary tags from a persisted FixtureEntity's real-life context.
   */
  fun summarizeContextTags(
    homeShort: String,
    awayShort: String,
    ctx: MatchContext,
  ): List<String> {
    val tags = mutableListOf<String>()
    if (ctx.stakes != MatchStakes.STANDARD) tags.add(ctx.stakes.displayName)
    if (ctx.home.restDays <= 3) tags.add("$homeShort ${ctx.home.restDays}d rest")
    if (ctx.away.restDays <= 3) tags.add("$awayShort ${ctx.away.restDays}d rest")
    if (ctx.home.keyStrikerOut) tags.add("$homeShort Striker Out")
    if (ctx.home.keyPlaymakerOut) tags.add("$homeShort Playmaker Out")
    if (ctx.home.keyDefenderOrGkOut) tags.add("$homeShort GK/CB Out")
    if (ctx.away.keyStrikerOut) tags.add("$awayShort Striker Out")
    if (ctx.away.keyPlaymakerOut) tags.add("$awayShort Playmaker Out")
    if (ctx.away.keyDefenderOrGkOut) tags.add("$awayShort GK/CB Out")
    if (ctx.home.fixtureSandwich) tags.add("$homeShort Sandwich Tie")
    if (ctx.away.fixtureSandwich) tags.add("$awayShort Sandwich Tie")
    if (ctx.away.longTravelOrContinental) tags.add("$awayShort Travel")
    if (ctx.h2hTrend != H2HTrend.BALANCED) tags.add(ctx.h2hTrend.label)
    if (ctx.strictRefereeCardsPenalties) tags.add("Strict Ref")
    if (tags.isEmpty()) tags.add("Full Squads • Normal Rest • Tactics Auto")
    return tags
  }

  private fun formScore(form: String): Int = form.uppercase().sumOf { ch ->
    when (ch) {
      'W' -> 3
      'D' -> 1
      else -> 0
    }
  }
}
