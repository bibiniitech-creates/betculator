package com.bibiniitech.betculator.data

import com.bibiniitech.betculator.data.local.FixtureEntity
import com.bibiniitech.betculator.data.local.LeagueEntity
import com.bibiniitech.betculator.data.local.PredictionLogEntity
import com.bibiniitech.betculator.data.local.TeamEntity
import com.bibiniitech.betculator.engine.MatchStakes
import com.bibiniitech.betculator.engine.TacticalStyle

data class SyncCompetitionOption(
  val leagueId: String,
  val displayName: String,
  val region: String,
  val footballDataCode: String? = null,
  val apiFootballId: Int? = null,
  val oddsApiSportKey: String? = null,
)

object SeedDataProvider {

  const val CURRENT_SEED_VERSION = 3

  val syncCompetitions: List<SyncCompetitionOption> = listOf(
    // Africa (9)
    SyncCompetitionOption("gpl", "Ghana Premier League", "Africa", apiFootballId = 570),
    SyncCompetitionOption("caf_cl", "CAF Champions League", "Africa", apiFootballId = 12),
    SyncCompetitionOption("caf_cc", "CAF Confederation Cup", "Africa", apiFootballId = 20),
    SyncCompetitionOption("npfl", "Nigeria NPFL", "Africa", apiFootballId = 332),
    SyncCompetitionOption("psl", "South Africa PSL", "Africa", apiFootballId = 288),
    SyncCompetitionOption("egy_pl", "Egyptian Premier League", "Africa", apiFootballId = 233),
    SyncCompetitionOption("mar_botola", "Moroccan Botola Pro", "Africa", apiFootballId = 200),
    SyncCompetitionOption("tun_l1", "Tunisian Ligue 1", "Africa", apiFootballId = 202),
    SyncCompetitionOption("alg_l1", "Algerian Ligue 1", "Africa", apiFootballId = 186),

    // Europe Domestic & UEFA (26)
    SyncCompetitionOption("epl", "Premier League", "Europe", footballDataCode = "PL", apiFootballId = 39, oddsApiSportKey = "soccer_epl"),
    SyncCompetitionOption("championship", "English Championship", "Europe", footballDataCode = "ELC", apiFootballId = 40, oddsApiSportKey = "soccer_efl_champ"),
    SyncCompetitionOption("league_one", "English League One", "Europe", apiFootballId = 41, oddsApiSportKey = "soccer_england_league1"),
    SyncCompetitionOption("laliga", "LaLiga", "Europe", footballDataCode = "PD", apiFootballId = 140, oddsApiSportKey = "soccer_spain_la_liga"),
    SyncCompetitionOption("laliga2", "LaLiga 2", "Europe", apiFootballId = 141, oddsApiSportKey = "soccer_spain_segunda_division"),
    SyncCompetitionOption("seriea", "Serie A", "Europe", footballDataCode = "SA", apiFootballId = 135, oddsApiSportKey = "soccer_italy_serie_a"),
    SyncCompetitionOption("serieb", "Serie B", "Europe", apiFootballId = 136, oddsApiSportKey = "soccer_italy_serie_b"),
    SyncCompetitionOption("bundesliga", "Bundesliga", "Europe", footballDataCode = "BL1", apiFootballId = 78, oddsApiSportKey = "soccer_germany_bundesliga"),
    SyncCompetitionOption("bundesliga2", "2. Bundesliga", "Europe", apiFootballId = 79, oddsApiSportKey = "soccer_germany_bundesliga2"),
    SyncCompetitionOption("ligue1", "Ligue 1", "Europe", footballDataCode = "FL1", apiFootballId = 61, oddsApiSportKey = "soccer_france_ligue_one"),
    SyncCompetitionOption("ligue2", "Ligue 2", "Europe", apiFootballId = 62, oddsApiSportKey = "soccer_france_ligue_two"),
    SyncCompetitionOption("eredivisie", "Eredivisie", "Europe", footballDataCode = "DED", apiFootballId = 88, oddsApiSportKey = "soccer_netherlands_eredivisie"),
    SyncCompetitionOption("primeira", "Primeira Liga", "Europe", footballDataCode = "PPL", apiFootballId = 94, oddsApiSportKey = "soccer_portugal_primeira_liga"),
    SyncCompetitionOption("bel_pro", "Belgian Pro League", "Europe", apiFootballId = 144, oddsApiSportKey = "soccer_belgium_first_div"),
    SyncCompetitionOption("sco_prem", "Scottish Premiership", "Europe", apiFootballId = 179, oddsApiSportKey = "soccer_spl"),
    SyncCompetitionOption("tur_super", "Turkish Süper Lig", "Europe", apiFootballId = 203, oddsApiSportKey = "soccer_turkey_super_league"),
    SyncCompetitionOption("sui_super", "Swiss Super League", "Europe", apiFootballId = 207, oddsApiSportKey = "soccer_switzerland_superleague"),
    SyncCompetitionOption("aut_bund", "Austrian Bundesliga", "Europe", apiFootballId = 218, oddsApiSportKey = "soccer_austria_bundesliga"),
    SyncCompetitionOption("den_super", "Danish Superliga", "Europe", apiFootballId = 119, oddsApiSportKey = "soccer_denmark_superliga"),
    SyncCompetitionOption("nor_elite", "Norwegian Eliteserien", "Europe", apiFootballId = 103, oddsApiSportKey = "soccer_norway_eliteserien"),
    SyncCompetitionOption("swe_allsv", "Swedish Allsvenskan", "Europe", apiFootballId = 113, oddsApiSportKey = "soccer_sweden_allsvenskan"),
    SyncCompetitionOption("gre_super", "Greek Super League", "Europe", apiFootballId = 197, oddsApiSportKey = "soccer_greece_super_league"),
    SyncCompetitionOption("pol_eks", "Polish Ekstraklasa", "Europe", apiFootballId = 106, oddsApiSportKey = "soccer_poland_ekstraklasa"),
    SyncCompetitionOption("ucl", "UEFA Champions League", "Europe", footballDataCode = "CL", apiFootballId = 2, oddsApiSportKey = "soccer_uefa_champs_league"),
    SyncCompetitionOption("uel", "UEFA Europa League", "Europe", apiFootballId = 3, oddsApiSportKey = "soccer_uefa_europa_league"),
    SyncCompetitionOption("uecl", "UEFA Conference League", "Europe", apiFootballId = 848, oddsApiSportKey = "soccer_uefa_europa_conference_league"),

    // Americas (6)
    SyncCompetitionOption("brasileirao", "Brasileirão Série A", "Americas", footballDataCode = "BSA", apiFootballId = 71, oddsApiSportKey = "soccer_brazil_campeonato"),
    SyncCompetitionOption("arg_primera", "Argentine Primera", "Americas", apiFootballId = 128, oddsApiSportKey = "soccer_argentina_primera_division"),
    SyncCompetitionOption("libertadores", "Copa Libertadores", "Americas", apiFootballId = 13, oddsApiSportKey = "soccer_conmebol_copa_libertadores"),
    SyncCompetitionOption("mls", "MLS", "Americas", apiFootballId = 253, oddsApiSportKey = "soccer_usa_mls"),
    SyncCompetitionOption("ligamx", "Liga MX", "Americas", apiFootballId = 262, oddsApiSportKey = "soccer_mexico_ligamx"),
    SyncCompetitionOption("col_primera", "Colombia Primera A", "Americas", apiFootballId = 239),

    // Asia & Oceania (4)
    SyncCompetitionOption("saudi_pro", "Saudi Pro League", "Asia", apiFootballId = 307),
    SyncCompetitionOption("j1_league", "J1 League", "Asia", apiFootballId = 98, oddsApiSportKey = "soccer_japan_j_league"),
    SyncCompetitionOption("k_league1", "K League 1", "Asia", apiFootballId = 292, oddsApiSportKey = "soccer_korea_kleague1"),
    SyncCompetitionOption("a_league", "A-League Men", "Asia", apiFootballId = 188, oddsApiSportKey = "soccer_australia_aleague"),
  )

  val leagueRegionById: Map<String, String> = syncCompetitions.associate { it.leagueId to it.region }

  val leagues: List<LeagueEntity> = listOf(
    // Africa (9)
    LeagueEntity("gpl", "Ghana Premier League", "Ghana", 1.54, 0.78, 1.18, -0.13, 115.0),
    LeagueEntity("caf_cl", "CAF Champions League", "Africa", 1.62, 0.82, 1.20, -0.13, 125.0),
    LeagueEntity("caf_cc", "CAF Confederation Cup", "Africa", 1.58, 0.80, 1.19, -0.13, 120.0),
    LeagueEntity("npfl", "Nigeria NPFL", "Nigeria", 1.58, 0.70, 1.22, -0.14, 122.0),
    LeagueEntity("psl", "South Africa PSL", "South Africa", 1.38, 0.94, 1.09, -0.12, 82.0),
    LeagueEntity("egy_pl", "Egyptian Premier League", "Egypt", 1.42, 1.02, 1.08, -0.12, 78.0),
    LeagueEntity("mar_botola", "Moroccan Botola Pro", "Morocco", 1.36, 0.88, 1.12, -0.13, 92.0),
    LeagueEntity("tun_l1", "Tunisian Ligue 1", "Tunisia", 1.34, 0.82, 1.14, -0.13, 96.0),
    LeagueEntity("alg_l1", "Algerian Ligue 1", "Algeria", 1.44, 0.76, 1.18, -0.14, 112.0),

    // Europe (26)
    LeagueEntity("epl", "Premier League", "England", 1.62, 1.28, 1.04, -0.10, 62.0),
    LeagueEntity("championship", "English Championship", "England", 1.48, 1.14, 1.07, -0.12, 68.0),
    LeagueEntity("league_one", "English League One", "England", 1.52, 1.18, 1.06, -0.11, 66.0),
    LeagueEntity("laliga", "LaLiga", "Spain", 1.48, 1.08, 1.06, -0.11, 68.0),
    LeagueEntity("laliga2", "LaLiga 2", "Spain", 1.38, 0.96, 1.09, -0.13, 74.0),
    LeagueEntity("seriea", "Serie A", "Italy", 1.46, 1.14, 1.04, -0.11, 60.0),
    LeagueEntity("serieb", "Serie B", "Italy", 1.36, 1.04, 1.07, -0.12, 68.0),
    LeagueEntity("bundesliga", "Bundesliga", "Germany", 1.74, 1.38, 1.04, -0.08, 58.0),
    LeagueEntity("bundesliga2", "2. Bundesliga", "Germany", 1.70, 1.34, 1.06, -0.08, 64.0),
    LeagueEntity("ligue1", "Ligue 1", "France", 1.52, 1.18, 1.05, -0.10, 64.0),
    LeagueEntity("ligue2", "Ligue 2", "France", 1.34, 1.00, 1.08, -0.13, 70.0),
    LeagueEntity("eredivisie", "Eredivisie", "Netherlands", 1.82, 1.34, 1.06, -0.07, 66.0),
    LeagueEntity("primeira", "Primeira Liga", "Portugal", 1.54, 1.12, 1.07, -0.11, 70.0),
    LeagueEntity("bel_pro", "Belgian Pro League", "Belgium", 1.66, 1.24, 1.06, -0.09, 65.0),
    LeagueEntity("sco_prem", "Scottish Premiership", "Scotland", 1.60, 1.22, 1.07, -0.10, 68.0),
    LeagueEntity("tur_super", "Turkish Süper Lig", "Turkey", 1.64, 1.16, 1.10, -0.10, 82.0),
    LeagueEntity("sui_super", "Swiss Super League", "Switzerland", 1.72, 1.28, 1.07, -0.08, 68.0),
    LeagueEntity("aut_bund", "Austrian Bundesliga", "Austria", 1.66, 1.26, 1.06, -0.09, 64.0),
    LeagueEntity("den_super", "Danish Superliga", "Denmark", 1.62, 1.24, 1.06, -0.09, 64.0),
    LeagueEntity("nor_elite", "Norwegian Eliteserien", "Norway", 1.74, 1.26, 1.09, -0.08, 76.0),
    LeagueEntity("swe_allsv", "Swedish Allsvenskan", "Sweden", 1.60, 1.18, 1.08, -0.10, 72.0),
    LeagueEntity("gre_super", "Greek Super League", "Greece", 1.44, 1.00, 1.11, -0.12, 84.0),
    LeagueEntity("pol_eks", "Polish Ekstraklasa", "Poland", 1.50, 1.12, 1.08, -0.11, 72.0),
    LeagueEntity("ucl", "UEFA Champions League", "Europe", 1.68, 1.26, 1.06, -0.09, 70.0),
    LeagueEntity("uel", "UEFA Europa League", "Europe", 1.60, 1.20, 1.07, -0.10, 72.0),
    LeagueEntity("uecl", "UEFA Conference League", "Europe", 1.64, 1.16, 1.09, -0.10, 78.0),

    // Americas (6)
    LeagueEntity("brasileirao", "Brasileirão Série A", "Brazil", 1.48, 0.98, 1.11, -0.12, 88.0),
    LeagueEntity("arg_primera", "Argentine Primera", "Argentina", 1.32, 0.90, 1.12, -0.13, 90.0),
    LeagueEntity("libertadores", "Copa Libertadores", "South America", 1.66, 0.88, 1.18, -0.12, 118.0),
    LeagueEntity("mls", "MLS", "USA & Canada", 1.78, 1.24, 1.10, -0.08, 82.0),
    LeagueEntity("ligamx", "Liga MX", "Mexico", 1.62, 1.14, 1.10, -0.10, 84.0),
    LeagueEntity("col_primera", "Colombia Primera A", "Colombia", 1.44, 0.88, 1.14, -0.13, 98.0),

    // Asia & Oceania (4)
    LeagueEntity("saudi_pro", "Saudi Pro League", "Saudi Arabia", 1.72, 1.26, 1.08, -0.09, 74.0),
    LeagueEntity("j1_league", "J1 League", "Japan", 1.48, 1.16, 1.05, -0.11, 62.0),
    LeagueEntity("k_league1", "K League 1", "South Korea", 1.46, 1.14, 1.06, -0.11, 64.0),
    LeagueEntity("a_league", "A-League Men", "Australia", 1.84, 1.42, 1.06, -0.07, 68.0),
  )

  private fun team(
    id: String,
    name: String,
    shortName: String,
    leagueId: String,
    elo: Double,
    hgf: Double,
    hga: Double,
    agf: Double,
    aga: Double,
    style: TacticalStyle,
    color: Long,
    form: String,
    hasXg: Boolean = false,
    played: Int = 20,
  ): TeamEntity = TeamEntity(
    id = id,
    name = name,
    shortName = shortName,
    leagueId = leagueId,
    eloRating = elo,
    homeGoalsScoredPerGame = hgf,
    homeGoalsConcededPerGame = hga,
    awayGoalsScoredPerGame = agf,
    awayGoalsConcededPerGame = aga,
    homeXgFor = if (hasXg) (hgf * 0.96).coerceAtLeast(0.4) else null,
    homeXgAgainst = if (hasXg) (hga * 1.02).coerceAtLeast(0.4) else null,
    awayXgFor = if (hasXg) (agf * 0.96).coerceAtLeast(0.4) else null,
    awayXgAgainst = if (hasXg) (aga * 1.02).coerceAtLeast(0.4) else null,
    matchesPlayed = played,
    tacticalStyleName = style.name,
    badgeColorHex = color,
    formLast5 = form,
  )

  val teams: List<TeamEntity> = listOf(
    // Ghana Premier League (10 clubs)
    team("gpl_kot", "Asante Kotoko", "KOT", "gpl", 1625.0, 1.88, 0.54, 0.96, 1.12, TacticalStyle.POSSESSION, 0xFFDC2626, "WWDWW"),
    team("gpl_hfo", "Hearts of Oak", "HFO", "gpl", 1585.0, 1.62, 0.68, 0.88, 1.18, TacticalStyle.LOW_BLOCK, 0xFFEAB308, "WDWLD"),
    team("gpl_med", "Medeama SC", "MED", "gpl", 1595.0, 1.78, 0.58, 0.84, 1.22, TacticalStyle.DIRECT_SET_PIECE, 0xFFCA8A04, "WWLWD"),
    team("gpl_sam", "FC Samartex 1996", "SAM", "gpl", 1610.0, 1.82, 0.52, 0.92, 1.14, TacticalStyle.COUNTER_ATTACK, 0xFF16A34A, "WWDWL"),
    team("gpl_nat", "Nations FC", "NAT", "gpl", 1575.0, 1.68, 0.64, 0.82, 1.24, TacticalStyle.HIGH_PRESS, 0xFF2563EB, "WLWDW"),
    team("gpl_drm", "Dreams FC", "DRM", "gpl", 1530.0, 1.48, 0.78, 0.72, 1.38, TacticalStyle.LOW_BLOCK, 0xFF059669, "LDWLD"),
    team("gpl_adu", "Aduana Stars", "ADU", "gpl", 1570.0, 1.76, 0.60, 0.76, 1.30, TacticalStyle.DIRECT_SET_PIECE, 0xFFF59E0B, "WLDWW"),
    team("gpl_gld", "Bibiani Gold Stars", "BGS", "gpl", 1580.0, 1.72, 0.58, 0.86, 1.18, TacticalStyle.HIGH_PRESS, 0xFF10B981, "WWDDW"),
    team("gpl_bec", "Bechem United", "BEC", "gpl", 1550.0, 1.64, 0.66, 0.74, 1.28, TacticalStyle.COUNTER_ATTACK, 0xFF8B5CF6, "WDLWD"),
    team("gpl_acl", "Accra Lions", "ACL", "gpl", 1525.0, 1.46, 0.84, 0.82, 1.34, TacticalStyle.POSSESSION, 0xFF0EA5E9, "LDWDL"),

    // CAF Champions League (6)
    team("caf_ahl", "Al Ahly SC", "AHL", "caf_cl", 1790.0, 2.24, 0.56, 1.26, 0.92, TacticalStyle.POSSESSION, 0xFFDC2626, "WWWDW", played = 18),
    team("caf_sun", "Mamelodi Sundowns", "SUN", "caf_cl", 1775.0, 2.18, 0.58, 1.32, 0.88, TacticalStyle.POSSESSION, 0xFFFACC15, "WWDWW", played = 18),
    team("caf_est", "Espérance de Tunis", "EST", "caf_cl", 1720.0, 1.92, 0.62, 1.04, 1.02, TacticalStyle.LOW_BLOCK, 0xFFEF4444, "WWDLW", played = 18),
    team("caf_pyr", "Pyramids FC", "PYR", "caf_cl", 1710.0, 1.96, 0.74, 1.18, 1.06, TacticalStyle.HIGH_PRESS, 0xFF38BDF8, "WWLWW", played = 18),
    team("caf_wyd", "Wydad AC", "WAC", "caf_cl", 1685.0, 1.84, 0.68, 0.96, 1.12, TacticalStyle.DIRECT_SET_PIECE, 0xFFB91C1C, "WDWLD", played = 18),
    team("caf_tpm", "TP Mazembe", "TPM", "caf_cl", 1670.0, 1.98, 0.64, 0.86, 1.24, TacticalStyle.COUNTER_ATTACK, 0xFF64748B, "WLDWW", played = 18),

    // CAF Confederation Cup (4)
    team("cafcc_ber", "RS Berkane", "RSB", "caf_cc", 1690.0, 1.94, 0.58, 1.02, 1.02, TacticalStyle.DIRECT_SET_PIECE, 0xFFF97316, "WWWDW", played = 16),
    team("cafcc_zam", "Zamalek SC", "ZAM", "caf_cc", 1685.0, 1.88, 0.66, 1.08, 1.08, TacticalStyle.POSSESSION, 0xFFE2E8F0, "WWDLW", played = 16),
    team("cafcc_sim", "Simba SC", "SIM", "caf_cc", 1640.0, 1.92, 0.68, 0.94, 1.18, TacticalStyle.HIGH_PRESS, 0xFFDC2626, "WLWDW", played = 16),
    team("cafcc_ase", "ASEC Mimosas", "ASE", "caf_cc", 1635.0, 1.76, 0.62, 0.96, 1.10, TacticalStyle.POSSESSION, 0xFFEAB308, "WDWWL", played = 16),

    // Nigeria NPFL (4)
    team("npfl_eny", "Enyimba FC", "ENY", "npfl", 1595.0, 1.84, 0.52, 0.82, 1.18, TacticalStyle.POSSESSION, 0xFF2563EB, "WWDWL"),
    team("npfl_rem", "Remo Stars", "REM", "npfl", 1605.0, 1.90, 0.54, 0.88, 1.16, TacticalStyle.HIGH_PRESS, 0xFF38BDF8, "WWWDL"),
    team("npfl_ran", "Rangers International", "RNG", "npfl", 1585.0, 1.78, 0.58, 0.80, 1.20, TacticalStyle.COUNTER_ATTACK, 0xFFDC2626, "WDWWL"),
    team("npfl_riv", "Rivers United", "RIV", "npfl", 1580.0, 1.80, 0.56, 0.76, 1.22, TacticalStyle.DIRECT_SET_PIECE, 0xFF1D4ED8, "WLWDW"),

    // South Africa PSL (4)
    team("psl_pir", "Orlando Pirates", "PIR", "psl", 1685.0, 1.88, 0.66, 1.24, 0.92, TacticalStyle.HIGH_PRESS, 0xFF475569, "WWLWW"),
    team("psl_kai", "Kaizer Chiefs", "KAI", "psl", 1610.0, 1.52, 0.94, 1.02, 1.14, TacticalStyle.COUNTER_ATTACK, 0xFFF59E0B, "WDLDW"),
    team("psl_ste", "Stellenbosch FC", "STE", "psl", 1640.0, 1.66, 0.78, 1.14, 1.02, TacticalStyle.COUNTER_ATTACK, 0xFF7F1D1D, "WWDLD"),
    team("psl_sek", "Sekhukhune United", "SEK", "psl", 1595.0, 1.44, 0.82, 0.96, 1.10, TacticalStyle.LOW_BLOCK, 0xFF16A34A, "DWLWD"),

    // Egyptian Premier League (4)
    team("egy_mas", "Al Masry SC", "MAS", "egy_pl", 1630.0, 1.64, 0.84, 1.12, 1.08, TacticalStyle.HIGH_PRESS, 0xFF16A34A, "WWDLW"),
    team("egy_cer", "Ceramica Cleopatra", "CER", "egy_pl", 1615.0, 1.58, 0.92, 1.08, 1.14, TacticalStyle.COUNTER_ATTACK, 0xFFD97706, "WLWDW"),
    team("egy_fut", "Modern Sport FC", "MOD", "egy_pl", 1590.0, 1.46, 0.90, 0.98, 1.12, TacticalStyle.LOW_BLOCK, 0xFFDC2626, "DDWLW"),
    team("egy_ism", "Ismaily SC", "ISM", "egy_pl", 1565.0, 1.38, 0.98, 0.88, 1.24, TacticalStyle.POSSESSION, 0xFFEAB308, "LDWDL"),

    // Moroccan Botola Pro (4)
    team("mar_raj", "Raja CA", "RAJ", "mar_botola", 1695.0, 1.84, 0.60, 1.14, 0.94, TacticalStyle.POSSESSION, 0xFF16A34A, "WWWDW"),
    team("mar_far", "AS FAR Rabat", "FAR", "mar_botola", 1700.0, 1.90, 0.62, 1.18, 0.92, TacticalStyle.HIGH_PRESS, 0xFFDC2626, "WWDWW"),
    team("mar_fus", "FUS Rabat", "FUS", "mar_botola", 1620.0, 1.48, 0.78, 0.94, 1.06, TacticalStyle.LOW_BLOCK, 0xFFEF4444, "WDLWD"),
    team("mar_mas", "MAS Fès", "MASF", "mar_botola", 1600.0, 1.42, 0.82, 0.88, 1.12, TacticalStyle.COUNTER_ATTACK, 0xFFFACC15, "DWLDW"),

    // Tunisian Ligue 1 (4)
    team("tun_css", "CS Sfaxien", "CSS", "tun_l1", 1630.0, 1.54, 0.68, 0.94, 1.04, TacticalStyle.LOW_BLOCK, 0xFF64748B, "WDWLD"),
    team("tun_ca", "Club Africain", "CAF", "tun_l1", 1655.0, 1.66, 0.64, 1.02, 0.98, TacticalStyle.HIGH_PRESS, 0xFFDC2626, "WWLWW"),
    team("tun_ess", "Étoile du Sahel", "ESS", "tun_l1", 1660.0, 1.68, 0.66, 0.98, 1.02, TacticalStyle.DIRECT_SET_PIECE, 0xFFEF4444, "WWDWL"),
    team("tun_usm", "US Monastir", "USM", "tun_l1", 1645.0, 1.62, 0.60, 0.96, 0.96, TacticalStyle.COUNTER_ATTACK, 0xFF2563EB, "WDDWW"),

    // Algerian Ligue 1 (4)
    team("alg_mca", "MC Alger", "MCA", "alg_l1", 1665.0, 1.88, 0.56, 1.04, 1.02, TacticalStyle.POSSESSION, 0xFF16A34A, "WWWDW"),
    team("alg_crb", "CR Belouizdad", "CRB", "alg_l1", 1655.0, 1.78, 0.58, 0.98, 1.04, TacticalStyle.LOW_BLOCK, 0xFFDC2626, "WWDWW"),
    team("alg_usm", "USM Alger", "USMA", "alg_l1", 1640.0, 1.72, 0.62, 0.94, 1.08, TacticalStyle.HIGH_PRESS, 0xFFB91C1C, "WLWDW"),
    team("alg_jsk", "JS Kabylie", "JSK", "alg_l1", 1620.0, 1.68, 0.68, 0.86, 1.14, TacticalStyle.COUNTER_ATTACK, 0xFFEAB308, "WDLWW"),

    // English Premier League (8)
    team("epl_ars", "Arsenal", "ARS", "epl", 1965.0, 2.25, 0.78, 1.72, 0.96, TacticalStyle.POSSESSION, 0xFFDC2626, "WWDWW", hasXg = true, played = 22),
    team("epl_liv", "Liverpool", "LIV", "epl", 1985.0, 2.38, 0.85, 1.92, 1.04, TacticalStyle.HIGH_PRESS, 0xFFB91C1C, "WWWDW", hasXg = true, played = 22),
    team("epl_mci", "Manchester City", "MCI", "epl", 1945.0, 2.30, 1.02, 1.78, 1.18, TacticalStyle.POSSESSION, 0xFF38BDF8, "WDWLW", hasXg = true, played = 22),
    team("epl_che", "Chelsea", "CHE", "epl", 1840.0, 1.94, 1.12, 1.62, 1.24, TacticalStyle.HIGH_PRESS, 0xFF2563EB, "WLDWW", hasXg = true, played = 22),
    team("epl_avl", "Aston Villa", "AVL", "epl", 1820.0, 1.86, 1.06, 1.38, 1.42, TacticalStyle.COUNTER_ATTACK, 0xFF7C3AED, "WDDLW", hasXg = true, played = 22),
    team("epl_new", "Newcastle United", "NEW", "epl", 1830.0, 1.98, 0.96, 1.44, 1.28, TacticalStyle.DIRECT_SET_PIECE, 0xFF475569, "WWLWD", hasXg = true, played = 22),
    team("epl_tot", "Tottenham Hotspur", "TOT", "epl", 1785.0, 2.04, 1.38, 1.56, 1.54, TacticalStyle.HIGH_PRESS, 0xFF94A3B8, "LWLWD", hasXg = true, played = 22),
    team("epl_mun", "Manchester United", "MUN", "epl", 1765.0, 1.52, 1.18, 1.22, 1.34, TacticalStyle.COUNTER_ATTACK, 0xFFEF4444, "DLWDL", hasXg = true, played = 22),

    // English Championship (4)
    team("chp_lee", "Leeds United", "LEE", "championship", 1745.0, 2.18, 0.72, 1.54, 0.96, TacticalStyle.HIGH_PRESS, 0xFFEAB308, "WWWDW", hasXg = true, played = 24),
    team("chp_bur", "Burnley", "BUR", "championship", 1730.0, 1.62, 0.56, 1.22, 0.68, TacticalStyle.LOW_BLOCK, 0xFF7C3AED, "WDWWD", hasXg = true, played = 24),
    team("chp_shu", "Sheffield United", "SHU", "championship", 1720.0, 1.78, 0.74, 1.34, 0.98, TacticalStyle.DIRECT_SET_PIECE, 0xFFDC2626, "WWLWW", hasXg = true, played = 24),
    team("chp_sun", "Sunderland", "SUN", "championship", 1695.0, 1.74, 0.86, 1.30, 1.04, TacticalStyle.COUNTER_ATTACK, 0xFFEF4444, "WDDWL", hasXg = true, played = 24),

    // English League One (4)
    team("lg1_bir", "Birmingham City", "BIR", "league_one", 1650.0, 2.10, 0.76, 1.56, 0.94, TacticalStyle.POSSESSION, 0xFF2563EB, "WWWDW", played = 24),
    team("lg1_wrex", "Wrexham AFC", "WRX", "league_one", 1620.0, 1.94, 0.82, 1.28, 1.14, TacticalStyle.DIRECT_SET_PIECE, 0xFFDC2626, "WWDLW", played = 24),
    team("lg1_wyc", "Wycombe Wanderers", "WYC", "league_one", 1615.0, 1.88, 0.92, 1.46, 1.06, TacticalStyle.COUNTER_ATTACK, 0xFF0284C7, "WWLWW", played = 24),
    team("lg1_hud", "Huddersfield Town", "HUD", "league_one", 1600.0, 1.68, 0.88, 1.22, 1.08, TacticalStyle.LOW_BLOCK, 0xFF38BDF8, "WDWWL", played = 24),

    // LaLiga (5)
    team("esp_rma", "Real Madrid", "RMA", "laliga", 1975.0, 2.34, 0.84, 1.78, 0.98, TacticalStyle.COUNTER_ATTACK, 0xFFE2E8F0, "WWWDW", hasXg = true, played = 21),
    team("esp_bar", "FC Barcelona", "BAR", "laliga", 1955.0, 2.48, 0.94, 2.02, 1.16, TacticalStyle.HIGH_PRESS, 0xFF1D4ED8, "WWLWW", hasXg = true, played = 21),
    team("esp_atm", "Atlético Madrid", "ATM", "laliga", 1895.0, 2.02, 0.72, 1.42, 0.94, TacticalStyle.LOW_BLOCK, 0xFFEF4444, "WWDWW", hasXg = true, played = 21),
    team("esp_ath", "Athletic Club", "ATH", "laliga", 1835.0, 1.84, 0.82, 1.34, 1.08, TacticalStyle.DIRECT_SET_PIECE, 0xFFDC2626, "WDWWL", hasXg = true, played = 21),
    team("esp_vil", "Villarreal CF", "VIL", "laliga", 1805.0, 1.92, 1.16, 1.48, 1.28, TacticalStyle.COUNTER_ATTACK, 0xFFFACC15, "WLWDW", hasXg = true, played = 21),

    // LaLiga 2 (4)
    team("es2_alm", "UD Almería", "ALM", "laliga2", 1680.0, 1.92, 0.94, 1.38, 1.12, TacticalStyle.HIGH_PRESS, 0xFFDC2626, "WWLWW", played = 22),
    team("es2_rac", "Racing Santander", "RAC", "laliga2", 1665.0, 1.74, 0.88, 1.34, 1.04, TacticalStyle.COUNTER_ATTACK, 0xFF16A34A, "WWDLW", played = 22),
    team("es2_lev", "Levante UD", "LUD", "laliga2", 1660.0, 1.68, 0.84, 1.22, 1.02, TacticalStyle.POSSESSION, 0xFF1D4ED8, "WDWWL", played = 22),
    team("es2_gra", "Granada CF", "GRA", "laliga2", 1650.0, 1.64, 0.92, 1.18, 1.10, TacticalStyle.DIRECT_SET_PIECE, 0xFFEF4444, "WLWDW", played = 22),

    // Serie A (5)
    team("ita_int", "Inter Milan", "INT", "seriea", 1950.0, 2.24, 0.74, 1.86, 0.92, TacticalStyle.POSSESSION, 0xFF1D4ED8, "WWWDW", hasXg = true, played = 21),
    team("ita_nap", "Napoli", "NAP", "seriea", 1885.0, 1.88, 0.76, 1.48, 0.88, TacticalStyle.LOW_BLOCK, 0xFF0EA5E9, "WWWDW", hasXg = true, played = 21),
    team("ita_acm", "AC Milan", "ACM", "seriea", 1835.0, 1.82, 1.04, 1.46, 1.24, TacticalStyle.COUNTER_ATTACK, 0xFFB91C1C, "WDLWW", hasXg = true, played = 21),
    team("ita_ata", "Atalanta", "ATA", "seriea", 1890.0, 2.18, 1.02, 1.84, 1.08, TacticalStyle.HIGH_PRESS, 0xFF0284C7, "WWDWL", hasXg = true, played = 21),
    team("ita_juv", "Juventus", "JUV", "seriea", 1845.0, 1.62, 0.72, 1.26, 0.84, TacticalStyle.LOW_BLOCK, 0xFF94A3B8, "DDWWD", hasXg = true, played = 21),

    // Serie B (4)
    team("it2_sas", "Sassuolo", "SAS", "serieb", 1690.0, 2.08, 0.82, 1.56, 0.98, TacticalStyle.POSSESSION, 0xFF16A34A, "WWWDW", played = 22),
    team("it2_pis", "Pisa SC", "PIS", "serieb", 1665.0, 1.78, 0.84, 1.32, 1.02, TacticalStyle.HIGH_PRESS, 0xFF2563EB, "WWDWL", played = 22),
    team("it2_spe", "Spezia", "SPE", "serieb", 1655.0, 1.64, 0.72, 1.18, 0.90, TacticalStyle.LOW_BLOCK, 0xFFE2E8F0, "WDWWD", played = 22),
    team("it2_cre", "Cremonese", "CRE", "serieb", 1640.0, 1.58, 0.88, 1.24, 1.04, TacticalStyle.COUNTER_ATTACK, 0xFFDC2626, "WLDWW", played = 22),

    // Bundesliga (5)
    team("ger_bay", "Bayern Munich", "BAY", "bundesliga", 1960.0, 2.74, 0.88, 2.14, 1.12, TacticalStyle.HIGH_PRESS, 0xFFDC2626, "WWWDW", hasXg = true),
    team("ger_lev", "Bayer Leverkusen", "LEV", "bundesliga", 1910.0, 2.32, 0.98, 1.86, 1.14, TacticalStyle.POSSESSION, 0xFFEF4444, "WWDWW", hasXg = true),
    team("ger_bvb", "Borussia Dortmund", "BVB", "bundesliga", 1825.0, 2.16, 1.06, 1.38, 1.58, TacticalStyle.COUNTER_ATTACK, 0xFFFACC15, "WLWDL", hasXg = true),
    team("ger_rbl", "RB Leipzig", "RBL", "bundesliga", 1840.0, 1.96, 1.04, 1.54, 1.32, TacticalStyle.HIGH_PRESS, 0xFFF43F5E, "WDLWW", hasXg = true),
    team("ger_fra", "Eintracht Frankfurt", "SGE", "bundesliga", 1815.0, 2.14, 1.16, 1.64, 1.38, TacticalStyle.COUNTER_ATTACK, 0xFF64748B, "WWDLW", hasXg = true),

    // 2. Bundesliga (4)
    team("de2_hsv", "Hamburger SV", "HSV", "bundesliga2", 1690.0, 2.24, 1.08, 1.58, 1.28, TacticalStyle.POSSESSION, 0xFF2563EB, "WWDWL"),
    team("de2_kol", "1. FC Köln", "KOE", "bundesliga2", 1685.0, 2.02, 1.04, 1.48, 1.22, TacticalStyle.HIGH_PRESS, 0xFFDC2626, "WWLWW"),
    team("de2_han", "Hannover 96", "H96", "bundesliga2", 1655.0, 1.84, 0.96, 1.24, 1.18, TacticalStyle.COUNTER_ATTACK, 0xFF16A34A, "WDLWW"),
    team("de2_dus", "Fortuna Düsseldorf", "F95", "bundesliga2", 1660.0, 1.78, 1.02, 1.46, 1.16, TacticalStyle.DIRECT_SET_PIECE, 0xFFEF4444, "WDDWL"),

    // Ligue 1 (4)
    team("fra_psg", "Paris Saint-Germain", "PSG", "ligue1", 1945.0, 2.54, 0.82, 2.08, 0.96, TacticalStyle.POSSESSION, 0xFF1D4ED8, "WWWDW", hasXg = true, played = 21),
    team("fra_mar", "Olympique Marseille", "OM", "ligue1", 1815.0, 1.94, 1.06, 1.72, 1.14, TacticalStyle.HIGH_PRESS, 0xFF38BDF8, "WWDLW", hasXg = true, played = 21),
    team("fra_mon", "AS Monaco", "MON", "ligue1", 1820.0, 2.04, 0.98, 1.56, 1.18, TacticalStyle.HIGH_PRESS, 0xFFEF4444, "WDLWW", hasXg = true, played = 21),
    team("fra_lil", "LOSC Lille", "LIL", "ligue1", 1810.0, 1.86, 0.86, 1.36, 1.02, TacticalStyle.POSSESSION, 0xFFDC2626, "WDDWW", hasXg = true, played = 21),

    // Ligue 2 (4)
    team("fr2_lor", "FC Lorient", "LOR", "ligue2", 1655.0, 1.86, 0.82, 1.32, 1.02, TacticalStyle.POSSESSION, 0xFFF97316, "WWWDL"),
    team("fr2_pfc", "Paris FC", "PFC", "ligue2", 1650.0, 1.74, 0.84, 1.28, 0.98, TacticalStyle.HIGH_PRESS, 0xFF1D4ED8, "WWDWW"),
    team("fr2_met", "FC Metz", "MET", "ligue2", 1645.0, 1.72, 0.88, 1.24, 1.04, TacticalStyle.COUNTER_ATTACK, 0xFF7F1D1D, "WDWLW"),
    team("fr2_dun", "USL Dunkerque", "DUN", "ligue2", 1610.0, 1.56, 0.92, 1.14, 1.08, TacticalStyle.LOW_BLOCK, 0xFF38BDF8, "WLWDW"),

    // Eredivisie (4)
    team("ned_psv", "PSV Eindhoven", "PSV", "eredivisie", 1865.0, 2.86, 0.84, 2.24, 1.06, TacticalStyle.HIGH_PRESS, 0xFFDC2626, "WWWDW", hasXg = true, played = 21),
    team("ned_aja", "Ajax", "AJA", "eredivisie", 1805.0, 2.18, 0.88, 1.66, 1.02, TacticalStyle.POSSESSION, 0xFFEF4444, "WWDWW", hasXg = true, played = 21),
    team("ned_fey", "Feyenoord", "FEY", "eredivisie", 1820.0, 2.24, 0.98, 1.78, 1.12, TacticalStyle.HIGH_PRESS, 0xFFB91C1C, "WLWDW", hasXg = true, played = 21),
    team("ned_az", "AZ Alkmaar", "AZ", "eredivisie", 1745.0, 1.92, 0.96, 1.44, 1.16, TacticalStyle.COUNTER_ATTACK, 0xFFDC2626, "WDLWD", hasXg = true, played = 21),

    // Primeira Liga (4)
    team("por_scp", "Sporting CP", "SCP", "primeira", 1880.0, 2.58, 0.72, 2.04, 0.88, TacticalStyle.HIGH_PRESS, 0xFF16A34A, "WWWDW", hasXg = true, played = 21),
    team("por_ben", "SL Benfica", "BEN", "primeira", 1865.0, 2.42, 0.76, 1.82, 0.92, TacticalStyle.POSSESSION, 0xFFDC2626, "WWDWW", hasXg = true, played = 21),
    team("por_por", "FC Porto", "POR", "primeira", 1840.0, 2.18, 0.78, 1.62, 0.98, TacticalStyle.DIRECT_SET_PIECE, 0xFF2563EB, "WLWWD", hasXg = true, played = 21),
    team("por_bra", "SC Braga", "BRA", "primeira", 1755.0, 1.86, 0.96, 1.42, 1.14, TacticalStyle.COUNTER_ATTACK, 0xFFEF4444, "WDWLW", hasXg = true, played = 21),

    // Belgian Pro League (4)
    team("bel_bru", "Club Brugge", "BRU", "bel_pro", 1795.0, 2.22, 0.88, 1.64, 1.06, TacticalStyle.POSSESSION, 0xFF2563EB, "WWWDW"),
    team("bel_gnk", "KRC Genk", "GNK", "bel_pro", 1775.0, 2.14, 0.94, 1.56, 1.12, TacticalStyle.HIGH_PRESS, 0xFF0284C7, "WWDWW"),
    team("bel_usg", "Union SG", "USG", "bel_pro", 1765.0, 2.02, 0.84, 1.48, 1.04, TacticalStyle.DIRECT_SET_PIECE, 0xFFFACC15, "WDWLW"),
    team("bel_and", "RSC Anderlecht", "AND", "bel_pro", 1745.0, 1.88, 0.92, 1.38, 1.10, TacticalStyle.COUNTER_ATTACK, 0xFF7C3AED, "WLWDW"),

    // Scottish Premiership (4)
    team("sco_cel", "Celtic FC", "CEL", "sco_prem", 1795.0, 2.72, 0.64, 2.18, 0.82, TacticalStyle.HIGH_PRESS, 0xFF16A34A, "WWWWW"),
    team("sco_ran", "Rangers FC", "RAN", "sco_prem", 1735.0, 2.18, 0.78, 1.54, 1.04, TacticalStyle.POSSESSION, 0xFF1D4ED8, "WWDLW"),
    team("sco_abe", "Aberdeen FC", "ABE", "sco_prem", 1630.0, 1.72, 1.04, 1.24, 1.28, TacticalStyle.COUNTER_ATTACK, 0xFFDC2626, "WLWDL"),
    team("sco_hea", "Heart of Midlothian", "HRT", "sco_prem", 1620.0, 1.58, 1.06, 1.18, 1.24, TacticalStyle.DIRECT_SET_PIECE, 0xFF7F1D1D, "DWLWD"),

    // Turkish Süper Lig (4)
    team("tur_gal", "Galatasaray", "GAL", "tur_super", 1845.0, 2.58, 0.86, 2.04, 1.04, TacticalStyle.HIGH_PRESS, 0xFFDC2626, "WWWDW"),
    team("tur_fen", "Fenerbahçe", "FEN", "tur_super", 1835.0, 2.42, 0.82, 1.92, 0.98, TacticalStyle.POSSESSION, 0xFFFACC15, "WWDWW"),
    team("tur_bes", "Beşiktaş", "BES", "tur_super", 1740.0, 1.94, 0.98, 1.44, 1.16, TacticalStyle.COUNTER_ATTACK, 0xFF94A3B8, "WDLWW"),
    team("tur_tra", "Trabzonspor", "TRA", "tur_super", 1695.0, 1.82, 1.02, 1.26, 1.24, TacticalStyle.DIRECT_SET_PIECE, 0xFF7C3AED, "WLWDL"),

    // Swiss Super League (4)
    team("sui_bas", "FC Basel", "BAS", "sui_super", 1685.0, 2.14, 0.96, 1.56, 1.14, TacticalStyle.POSSESSION, 0xFFDC2626, "WWDWW"),
    team("sui_yb", "BSC Young Boys", "YBB", "sui_super", 1690.0, 2.04, 1.02, 1.48, 1.22, TacticalStyle.HIGH_PRESS, 0xFFFACC15, "WLWDW"),
    team("sui_lug", "FC Lugano", "LUG", "sui_super", 1675.0, 1.86, 0.98, 1.44, 1.16, TacticalStyle.COUNTER_ATTACK, 0xFF64748B, "WWDLW"),
    team("sui_ser", "Servette FC", "SER", "sui_super", 1665.0, 1.82, 1.04, 1.38, 1.18, TacticalStyle.DIRECT_SET_PIECE, 0xFF7F1D1D, "WDLWW"),

    // Austrian Bundesliga (4)
    team("aut_stu", "Sturm Graz", "STU", "aut_bund", 1735.0, 2.18, 0.86, 1.62, 1.04, TacticalStyle.HIGH_PRESS, 0xFF94A3B8, "WWWDL"),
    team("aut_sal", "RB Salzburg", "SAL", "aut_bund", 1740.0, 2.12, 0.94, 1.66, 1.08, TacticalStyle.HIGH_PRESS, 0xFFDC2626, "WWDWL"),
    team("aut_rap", "Rapid Wien", "RAP", "aut_bund", 1690.0, 1.86, 0.88, 1.36, 1.06, TacticalStyle.POSSESSION, 0xFF16A34A, "WDWWL"),
    team("aut_las", "LASK Linz", "LAS", "aut_bund", 1660.0, 1.72, 1.04, 1.28, 1.18, TacticalStyle.COUNTER_ATTACK, 0xFF475569, "WLWDW"),

    // Danish Superliga (4)
    team("den_fck", "FC Copenhagen", "FCK", "den_super", 1745.0, 2.16, 0.86, 1.62, 1.04, TacticalStyle.POSSESSION, 0xFFE2E8F0, "WWDWW"),
    team("den_fcm", "FC Midtjylland", "FCM", "den_super", 1735.0, 2.08, 0.94, 1.56, 1.12, TacticalStyle.DIRECT_SET_PIECE, 0xFFDC2626, "WWLWW"),
    team("den_bro", "Brøndby IF", "BRO", "den_super", 1690.0, 1.92, 0.98, 1.44, 1.14, TacticalStyle.HIGH_PRESS, 0xFFFACC15, "WDWLW"),
    team("den_agf", "AGF Aarhus", "AGF", "den_super", 1670.0, 1.78, 0.92, 1.34, 1.08, TacticalStyle.LOW_BLOCK, 0xFF64748B, "WDDWL"),

    // Norwegian Eliteserien (4)
    team("nor_bod", "Bodø/Glimt", "BOD", "nor_elite", 1765.0, 2.54, 0.78, 1.86, 1.02, TacticalStyle.HIGH_PRESS, 0xFFFACC15, "WWWDW"),
    team("nor_bra", "SK Brann", "BRN", "nor_elite", 1705.0, 2.14, 0.94, 1.52, 1.12, TacticalStyle.POSSESSION, 0xFFDC2626, "WWDWW"),
    team("nor_mol", "Molde FK", "MOL", "nor_elite", 1700.0, 2.18, 1.02, 1.56, 1.16, TacticalStyle.COUNTER_ATTACK, 0xFF2563EB, "WLWDW"),
    team("nor_vik", "Viking FK", "VIK", "nor_elite", 1685.0, 2.08, 1.04, 1.48, 1.18, TacticalStyle.DIRECT_SET_PIECE, 0xFF1D4ED8, "WWDLW"),

    // Swedish Allsvenskan (4)
    team("swe_mal", "Malmö FF", "MFF", "swe_allsv", 1725.0, 2.34, 0.76, 1.66, 0.96, TacticalStyle.POSSESSION, 0xFF38BDF8, "WWWDW"),
    team("swe_ham", "Hammarby IF", "HAM", "swe_allsv", 1665.0, 1.96, 0.88, 1.38, 1.08, TacticalStyle.HIGH_PRESS, 0xFF16A34A, "WWDWL"),
    team("swe_aik", "AIK Stockholm", "AIK", "swe_allsv", 1655.0, 1.72, 0.84, 1.24, 1.06, TacticalStyle.LOW_BLOCK, 0xFFFACC15, "WDWWL"),
    team("swe_dju", "Djurgårdens IF", "DIF", "swe_allsv", 1660.0, 1.84, 0.92, 1.32, 1.10, TacticalStyle.COUNTER_ATTACK, 0xFF2563EB, "WLWDW"),

    // Greek Super League (4)
    team("gre_oly", "Olympiacos", "OLY", "gre_super", 1795.0, 2.18, 0.68, 1.56, 0.88, TacticalStyle.HIGH_PRESS, 0xFFDC2626, "WWWDW"),
    team("gre_pao", "PAOK", "PAOK", "gre_super", 1770.0, 2.06, 0.78, 1.52, 0.96, TacticalStyle.POSSESSION, 0xFF64748B, "WWDLW"),
    team("gre_aek", "AEK Athens", "AEK", "gre_super", 1765.0, 2.04, 0.74, 1.44, 0.94, TacticalStyle.HIGH_PRESS, 0xFFFACC15, "WWDWW"),
    team("gre_pan", "Panathinaikos", "PAO", "gre_super", 1750.0, 1.82, 0.72, 1.32, 0.92, TacticalStyle.LOW_BLOCK, 0xFF16A34A, "WDWWL"),

    // Polish Ekstraklasa (4)
    team("pol_lec", "Lech Poznań", "LEC", "pol_eks", 1690.0, 2.14, 0.76, 1.48, 0.96, TacticalStyle.POSSESSION, 0xFF2563EB, "WWWDW"),
    team("pol_rak", "Raków Częstochowa", "RAK", "pol_eks", 1680.0, 1.74, 0.62, 1.24, 0.78, TacticalStyle.LOW_BLOCK, 0xFFDC2626, "WWDWD"),
    team("pol_jag", "Jagiellonia Białystok", "JAG", "pol_eks", 1675.0, 2.02, 0.98, 1.52, 1.14, TacticalStyle.HIGH_PRESS, 0xFFFACC15, "WWLWW"),
    team("pol_leg", "Legia Warsaw", "LEG", "pol_eks", 1670.0, 1.96, 0.92, 1.38, 1.08, TacticalStyle.COUNTER_ATTACK, 0xFF16A34A, "WDLWW"),

    // Brasileirão Série A (4)
    team("bra_fla", "Flamengo", "FLA", "brasileirao", 1815.0, 2.04, 0.84, 1.38, 1.06, TacticalStyle.POSSESSION, 0xFFDC2626, "WWDWW", hasXg = true, played = 22),
    team("bra_pal", "Palmeiras", "PAL", "brasileirao", 1825.0, 1.98, 0.72, 1.34, 0.92, TacticalStyle.HIGH_PRESS, 0xFF16A34A, "WWWDW", hasXg = true, played = 22),
    team("bra_bot", "Botafogo", "BOT", "brasileirao", 1805.0, 1.92, 0.82, 1.42, 0.98, TacticalStyle.COUNTER_ATTACK, 0xFF475569, "WDWWL", hasXg = true, played = 22),
    team("bra_sao", "São Paulo", "SAO", "brasileirao", 1755.0, 1.66, 0.78, 1.08, 1.04, TacticalStyle.LOW_BLOCK, 0xFFEF4444, "WLDWD", hasXg = true, played = 22),

    // Argentine Primera (4)
    team("arg_riv", "River Plate", "RIV", "arg_primera", 1795.0, 1.94, 0.68, 1.24, 0.96, TacticalStyle.POSSESSION, 0xFFDC2626, "WWDWW"),
    team("arg_boc", "Boca Juniors", "BOC", "arg_primera", 1765.0, 1.76, 0.72, 1.12, 1.02, TacticalStyle.DIRECT_SET_PIECE, 0xFF1D4ED8, "WDWLW"),
    team("arg_rac", "Racing Club", "RAC", "arg_primera", 1775.0, 1.88, 0.76, 1.28, 1.00, TacticalStyle.HIGH_PRESS, 0xFF38BDF8, "WWLWW"),
    team("arg_vel", "Vélez Sarsfield", "VEL", "arg_primera", 1760.0, 1.74, 0.70, 1.18, 0.96, TacticalStyle.COUNTER_ATTACK, 0xFF0284C7, "WWDLW"),

    // Copa Libertadores Showcase Clubs (4)
    team("lib_pen", "Peñarol", "PEN", "libertadores", 1715.0, 1.96, 0.68, 1.06, 1.14, TacticalStyle.DIRECT_SET_PIECE, 0xFFFACC15, "WWDLW", played = 16),
    team("lib_col", "Colo-Colo", "COL", "libertadores", 1705.0, 1.84, 0.74, 1.02, 1.12, TacticalStyle.HIGH_PRESS, 0xFFE2E8F0, "WDWWL", played = 16),
    team("lib_ldu", "LDU Quito", "LDU", "libertadores", 1710.0, 2.08, 0.66, 0.96, 1.22, TacticalStyle.HIGH_PRESS, 0xFF94A3B8, "WWLWD", played = 16),
    team("lib_oli", "Club Olimpia", "OLI", "libertadores", 1690.0, 1.82, 0.76, 0.98, 1.16, TacticalStyle.LOW_BLOCK, 0xFF64748B, "WDLWW", played = 16),

    // MLS (4)
    team("mls_mia", "Inter Miami CF", "MIA", "mls", 1740.0, 2.38, 1.24, 1.86, 1.42, TacticalStyle.POSSESSION, 0xFFEC4899, "WWLWW", hasXg = true, played = 22),
    team("mls_laf", "LAFC", "LAF", "mls", 1735.0, 2.18, 1.02, 1.56, 1.28, TacticalStyle.COUNTER_ATTACK, 0xFFF59E0B, "WWDLW", hasXg = true, played = 22),
    team("mls_clb", "Columbus Crew", "CLB", "mls", 1745.0, 2.24, 0.98, 1.64, 1.18, TacticalStyle.POSSESSION, 0xFFFACC15, "WWWDL", hasXg = true, played = 22),
    team("mls_cin", "FC Cincinnati", "CIN", "mls", 1720.0, 1.96, 1.08, 1.48, 1.24, TacticalStyle.HIGH_PRESS, 0xFF2563EB, "WLWDW", hasXg = true, played = 22),

    // Liga MX (4)
    team("mex_ame", "Club América", "AME", "ligamx", 1765.0, 2.14, 0.86, 1.52, 1.04, TacticalStyle.POSSESSION, 0xFFFACC15, "WWWDW"),
    team("mex_caz", "Cruz Azul", "CAZ", "ligamx", 1755.0, 2.08, 0.82, 1.48, 1.00, TacticalStyle.HIGH_PRESS, 0xFF2563EB, "WWDWW"),
    team("mex_tig", "Tigres UANL", "TIG", "ligamx", 1745.0, 1.98, 0.84, 1.36, 1.06, TacticalStyle.LOW_BLOCK, 0xFFF59E0B, "WDWLW"),
    team("mex_mty", "CF Monterrey", "MTY", "ligamx", 1750.0, 2.02, 0.92, 1.42, 1.10, TacticalStyle.COUNTER_ATTACK, 0xFF1D4ED8, "WLWDW"),

    // Colombia Primera A (4)
    team("col_nac", "Atlético Nacional", "NAC", "col_primera", 1685.0, 1.86, 0.68, 1.12, 1.02, TacticalStyle.POSSESSION, 0xFF16A34A, "WWWDL"),
    team("col_mil", "Millonarios FC", "MIL", "col_primera", 1675.0, 1.76, 0.64, 1.06, 0.98, TacticalStyle.HIGH_PRESS, 0xFF2563EB, "WWDWW"),
    team("col_ame", "América de Cali", "AMC", "col_primera", 1665.0, 1.72, 0.72, 1.04, 1.06, TacticalStyle.COUNTER_ATTACK, 0xFFDC2626, "WDWLW"),
    team("col_jun", "Junior FC", "JUN", "col_primera", 1660.0, 1.78, 0.78, 0.98, 1.14, TacticalStyle.DIRECT_SET_PIECE, 0xFFEF4444, "WLWDW"),

    // Saudi Pro League (4)
    team("sau_hil", "Al Hilal SFC", "HIL", "saudi_pro", 1835.0, 2.74, 0.76, 2.18, 0.94, TacticalStyle.POSSESSION, 0xFF2563EB, "WWWWW"),
    team("sau_itt", "Al Ittihad", "ITT", "saudi_pro", 1785.0, 2.28, 0.88, 1.76, 1.08, TacticalStyle.COUNTER_ATTACK, 0xFFFACC15, "WWWDW"),
    team("sau_nas", "Al Nassr FC", "NAS", "saudi_pro", 1790.0, 2.34, 0.94, 1.84, 1.12, TacticalStyle.HIGH_PRESS, 0xFFEAB308, "WWDLW"),
    team("sau_ahl", "Al Ahli Saudi", "AHS", "saudi_pro", 1745.0, 2.02, 0.96, 1.54, 1.14, TacticalStyle.HIGH_PRESS, 0xFF16A34A, "WDLWW"),

    // J1 League (4)
    team("jpn_vis", "Vissel Kobe", "KOB", "j1_league", 1715.0, 1.88, 0.84, 1.46, 0.98, TacticalStyle.HIGH_PRESS, 0xFF991B1B, "WWWDW"),
    team("jpn_hir", "Sanfrecce Hiroshima", "HIR", "j1_league", 1710.0, 1.94, 0.86, 1.48, 1.02, TacticalStyle.HIGH_PRESS, 0xFF7C3AED, "WWDLW"),
    team("jpn_mac", "FC Machida Zelvia", "MAC", "j1_league", 1685.0, 1.66, 0.76, 1.32, 0.92, TacticalStyle.DIRECT_SET_PIECE, 0xFF2563EB, "WDWWL"),
    team("jpn_kaw", "Kawasaki Frontale", "KAW", "j1_league", 1670.0, 1.82, 1.08, 1.42, 1.18, TacticalStyle.POSSESSION, 0xFF38BDF8, "WLWDW"),

    // K League 1 (4)
    team("kor_uls", "Ulsan HD", "ULS", "k_league1", 1700.0, 1.88, 0.86, 1.44, 1.02, TacticalStyle.POSSESSION, 0xFF1D4ED8, "WWWDL"),
    team("kor_poh", "Pohang Steelers", "POH", "k_league1", 1670.0, 1.68, 0.88, 1.30, 1.04, TacticalStyle.COUNTER_ATTACK, 0xFFDC2626, "WWDLW"),
    team("kor_seo", "FC Seoul", "SEO", "k_league1", 1660.0, 1.66, 0.92, 1.24, 1.06, TacticalStyle.HIGH_PRESS, 0xFFB91C1C, "WDWLW"),
    team("kor_jeo", "Jeonbuk Hyundai", "JEO", "k_league1", 1645.0, 1.62, 0.98, 1.22, 1.12, TacticalStyle.DIRECT_SET_PIECE, 0xFF16A34A, "WLWDL"),

    // A-League Men (4)
    team("aus_mel", "Melbourne Victory", "MVC", "a_league", 1630.0, 2.04, 1.08, 1.56, 1.24, TacticalStyle.HIGH_PRESS, 0xFF1D4ED8, "WWDLW"),
    team("aus_syd", "Sydney FC", "SYD", "a_league", 1625.0, 2.12, 1.16, 1.62, 1.32, TacticalStyle.POSSESSION, 0xFF38BDF8, "WLWDW"),
    team("aus_auc", "Auckland FC", "AUC", "a_league", 1635.0, 1.96, 0.88, 1.48, 1.06, TacticalStyle.COUNTER_ATTACK, 0xFF2563EB, "WWWDW"),
    team("aus_ade", "Adelaide United", "ADE", "a_league", 1615.0, 2.08, 1.28, 1.66, 1.42, TacticalStyle.HIGH_PRESS, 0xFFDC2626, "WWDWL"),
  )

  private fun fix(
    id: String,
    leagueId: String,
    homeId: String,
    awayId: String,
    kickoff: String,
    matchday: String,
    hOdds: Double,
    dOdds: Double,
    aOdds: Double,
    o25: Double,
    u25: Double,
    bttsY: Double,
    bttsN: Double,
    openH: Double? = null,
    openD: Double? = null,
    openA: Double? = null,
    watchlisted: Boolean = false,
    stakes: MatchStakes = MatchStakes.STANDARD,
    hRest: Int = 6,
    aRest: Int = 6,
    awayTravel: Boolean = false,
    note: String = "",
  ): FixtureEntity = FixtureEntity(
    id = id,
    leagueId = leagueId,
    homeTeamId = homeId,
    awayTeamId = awayId,
    kickoffLabel = kickoff,
    matchdayLabel = matchday,
    homeOdds = hOdds,
    drawOdds = dOdds,
    awayOdds = aOdds,
    over25Odds = o25,
    under25Odds = u25,
    bttsYesOdds = bttsY,
    bttsNoOdds = bttsN,
    openingHomeOdds = openH,
    openingDrawOdds = openD,
    openingAwayOdds = openA,
    isWatchlisted = watchlisted,
    stakesName = stakes.name,
    homeRestDays = hRest,
    awayRestDays = aRest,
    awayLongTravel = awayTravel,
    researchNote = note,
    kickoffEpochMs = 0L,
    isSeeded = true,
  )

  /**
   * 52 upcoming fixtures spanning ALL 45 leagues and EVERY day of the week (Fri..Thu)
   * so day filtering and league browsing both feel rich immediately offline.
   */
  val fixtures: List<FixtureEntity> = listOf(
    // Ghana Premier League
    fix("fix_gpl_1", "gpl", "gpl_kot", "gpl_hfo", "Sun • 15:00 GMT", "Super Clash • MD 21", 1.92, 3.10, 4.30, 2.28, 1.62, 2.15, 1.68, 2.08, 3.05, 3.95, true, MatchStakes.DERBY_RIVALRY, note = "Baba Yara fortress factor; steam moving toward Kotoko."),
    fix("fix_gpl_2", "gpl", "gpl_med", "gpl_sam", "Sat • 15:00 GMT", "Ghana PL • MD 21", 2.05, 3.00, 3.85, 2.38, 1.56, 2.25, 1.62, 2.10, 3.00, 3.75, true, MatchStakes.TITLE_RACE, 7, 4, note = "TNA Park home edge vs Samartex's fast counter threat."),
    fix("fix_gpl_3", "gpl", "gpl_nat", "gpl_drm", "Sun • 15:00 GMT", "Ghana PL • MD 21", 1.72, 3.30, 5.10, 2.18, 1.66, 2.20, 1.65, 1.80, 3.25, 4.70, note = "Nations FC high press at Abrankese vs Dreams FC low block."),
    fix("fix_gpl_4", "gpl", "gpl_gld", "gpl_adu", "Sat • 15:00 GMT", "Ghana PL • MD 21", 1.84, 3.15, 4.45, 2.32, 1.58, 2.24, 1.63, 1.92, 3.10, 4.20, note = "Bibiani unbeaten home record vs Aduana set-pieces."),

    // Africa Leagues & CAF
    fix("fix_caf_1", "caf_cl", "caf_ahl", "caf_sun", "Sat • 19:00 GMT", "CAF CL • QF", 1.98, 3.20, 3.90, 2.15, 1.68, 1.98, 1.80, 2.06, 3.15, 3.70, true, MatchStakes.TITLE_RACE, 5, 4, true, "Cairo International Stadium edge + long travel for Sundowns."),
    fix("fix_caf_2", "caf_cl", "caf_est", "caf_pyr", "Fri • 19:00 GMT", "CAF CL • Group", 2.02, 3.05, 3.85, 2.26, 1.62, 2.08, 1.72, 2.12, 3.00, 3.65, awayTravel = true, note = "Radès fortress low block against Pyramids press."),
    fix("fix_cafcc_1", "caf_cc", "cafcc_ber", "cafcc_zam", "Sun • 18:00 GMT", "CAF Confed • QF", 1.94, 3.15, 4.10, 2.24, 1.64, 2.05, 1.75, 2.02, 3.10, 3.85, stakes = MatchStakes.TITLE_RACE, awayTravel = true, note = "RS Berkane dead-ball dominance at Municipal Stadium."),
    fix("fix_npfl_1", "npfl", "npfl_rem", "npfl_eny", "Sun • 15:00 GMT", "NPFL • MD 20", 1.78, 3.20, 4.65, 2.34, 1.58, 2.22, 1.64, 1.86, 3.15, 4.30, stakes = MatchStakes.TITLE_RACE, note = "Ikenne home fortress favors Remo Stars in NPFL calibration."),
    fix("fix_psl_1", "psl", "psl_pir", "psl_kai", "Sat • 13:30 GMT", "Soweto Derby • PSL", 1.86, 3.30, 4.20, 2.08, 1.74, 1.94, 1.84, 1.94, 3.25, 3.95, stakes = MatchStakes.DERBY_RIVALRY, note = "Soweto Derby tension compresses scoring; Pirates Elo edge."),
    fix("fix_egy_1", "egy_pl", "egy_mas", "egy_cer", "Mon • 17:00 GMT", "Egypt PL • MD 19", 2.15, 3.10, 3.45, 2.12, 1.70, 1.92, 1.84, 2.24, 3.05, 3.25, note = "Port Said clash between two top-4 chasing Egyptian sides."),
    fix("fix_mar_1", "mar_botola", "mar_raj", "mar_far", "Wed • 19:00 GMT", "Botola Pro • MD 20", 2.22, 3.05, 3.35, 2.20, 1.66, 2.02, 1.78, 2.30, 3.00, 3.20, stakes = MatchStakes.DERBY_RIVALRY, note = "Casablanca Classico; strong Botola home advantage."),
    fix("fix_tun_1", "tun_l1", "tun_ca", "tun_ess", "Sun • 14:30 GMT", "Tunisia L1 • MD 18", 2.04, 3.00, 3.80, 2.32, 1.58, 2.18, 1.66, note = "High-intensity Tunisian rivalry with tight defensive metrics."),
    fix("fix_alg_1", "alg_l1", "alg_mca", "alg_crb", "Fri • 17:00 GMT", "Algiers Derby", 2.05, 2.95, 3.95, 2.36, 1.56, 2.20, 1.65, 2.16, 2.90, 3.70, stakes = MatchStakes.DERBY_RIVALRY, note = "Algiers title derby; strong Under 2.5 historical profile."),

    // England (EPL, Championship, League One)
    fix("fix_epl_1", "epl", "epl_ars", "epl_che", "Sat • 17:30 GMT", "Premier League • MD 23", 1.78, 3.85, 4.45, 1.74, 2.12, 1.70, 2.15, 1.86, 3.75, 4.15, true, MatchStakes.DERBY_RIVALRY, 6, 3, note = "London derby; Chelsea on short 3-day turnaround."),
    fix("fix_epl_2", "epl", "epl_liv", "epl_avl", "Sun • 16:30 GMT", "Premier League • MD 23", 1.48, 4.65, 6.20, 1.54, 2.48, 1.68, 2.18, 1.52, 4.55, 5.80, stakes = MatchStakes.TITLE_RACE, hRest = 5, aRest = 4, note = "Anfield high press against Villa's transition setup."),
    fix("fix_epl_3", "epl", "epl_new", "epl_tot", "Mon • 20:00 GMT", "Monday Night Football", 2.02, 3.70, 3.45, 1.52, 2.52, 1.48, 2.60, 2.16, 3.65, 3.20, hRest = 7, aRest = 3, note = "St James' Park set-piece power vs Spurs' high-scoring press."),
    fix("fix_chp_1", "championship", "chp_lee", "chp_bur", "Sat • 12:30 GMT", "Championship • MD 25", 1.94, 3.35, 4.05, 2.10, 1.72, 1.98, 1.80, 2.02, 3.30, 3.80, stakes = MatchStakes.TITLE_RACE, note = "Promotion six-pointer: Leeds press vs Burnley low block."),
    fix("fix_lg1_1", "league_one", "lg1_bir", "lg1_wrex", "Mon • 19:45 GMT", "League One • MD 25", 1.74, 3.60, 4.60, 1.82, 1.98, 1.78, 2.02, 1.82, 3.55, 4.30, stakes = MatchStakes.TITLE_RACE, note = "St Andrew's showdown between top promotion contenders."),

    // Spain, Italy, Germany, France (Top & 2nd Tiers)
    fix("fix_esp_1", "laliga", "esp_bar", "esp_atm", "Sun • 20:00 GMT", "LaLiga • MD 22", 1.90, 3.65, 3.95, 1.78, 2.04, 1.72, 2.12, 1.96, 3.60, 3.80, true, MatchStakes.TITLE_RACE, note = "Barca high press vs Atleti compact low block."),
    fix("fix_es2_1", "laliga2", "es2_alm", "es2_rac", "Fri • 19:30 GMT", "LaLiga 2 • MD 23", 2.02, 3.30, 3.75, 1.92, 1.88, 1.80, 1.98, note = "Promotion battle with contrasting press vs counter styles."),
    fix("fix_ita_1", "seriea", "ita_int", "ita_nap", "Sun • 19:45 GMT", "Serie A • MD 22", 1.88, 3.45, 4.30, 2.05, 1.78, 1.92, 1.86, 1.95, 3.40, 4.05, stakes = MatchStakes.TITLE_RACE, note = "Scudetto clash; Napoli defense keeps totals tight."),
    fix("fix_it2_1", "serieb", "it2_sas", "it2_pis", "Sat • 14:00 GMT", "Serie B • MD 23", 1.92, 3.35, 4.00, 1.94, 1.86, 1.82, 1.96, stakes = MatchStakes.TITLE_RACE, note = "Top-of-table Serie B promotion duel."),
    fix("fix_ger_1", "bundesliga", "ger_bay", "ger_lev", "Sat • 17:30 GMT", "Bundesliga • MD 21", 1.76, 4.10, 4.20, 1.48, 2.62, 1.50, 2.55, 1.84, 3.95, 4.00, stakes = MatchStakes.TITLE_RACE, note = "High-tempo German title clash; strong Over 2.5 profile."),
    fix("fix_de2_1", "bundesliga2", "de2_hsv", "de2_kol", "Fri • 17:30 GMT", "2. Bundesliga • MD 21", 2.12, 3.55, 3.20, 1.58, 2.38, 1.54, 2.45, 2.22, 3.50, 3.05, stakes = MatchStakes.TITLE_RACE, note = "Friday night Volksparkstadion clash — high goal expectancy."),
    fix("fix_fra_1", "ligue1", "fra_psg", "fra_mar", "Sun • 19:45 GMT", "Le Classique • Ligue 1", 1.54, 4.40, 5.40, 1.56, 2.42, 1.64, 2.22, 1.60, 4.25, 5.10, stakes = MatchStakes.DERBY_RIVALRY, note = "Parc des Princes dominance vs Marseille press."),
    fix("fix_fr2_1", "ligue2", "fr2_lor", "fr2_pfc", "Sat • 13:00 GMT", "Ligue 2 • MD 21", 2.10, 3.20, 3.55, 2.04, 1.78, 1.90, 1.88, stakes = MatchStakes.TITLE_RACE, note = "Tight Ligue 2 promotion six-pointer."),

    // Rest of Europe (12 leagues)
    fix("fix_ned_1", "eredivisie", "ned_psv", "ned_fey", "Sun • 13:30 GMT", "Eredivisie • MD 22", 1.68, 4.05, 4.50, 1.48, 2.60, 1.52, 2.48, 1.74, 3.95, 4.25, stakes = MatchStakes.TITLE_RACE, note = "High-press vs high-press in Europe's highest-scoring league."),
    fix("fix_por_1", "primeira", "por_scp", "por_ben", "Sat • 20:30 GMT", "Derby de Lisboa", 2.18, 3.45, 3.20, 1.76, 2.06, 1.68, 2.15, 2.28, 3.40, 3.05, stakes = MatchStakes.DERBY_RIVALRY, note = "Alvalade title derby; razor-thin Elo separation."),
    fix("fix_bel_1", "bel_pro", "bel_bru", "bel_gnk", "Sun • 12:30 GMT", "Belgian Pro • MD 22", 1.96, 3.60, 3.65, 1.66, 2.22, 1.60, 2.30, stakes = MatchStakes.TITLE_RACE, note = "Jan Breydel title clash; open attacking metrics."),
    fix("fix_sco_1", "sco_prem", "sco_cel", "sco_ran", "Sun • 12:00 GMT", "Old Firm Derby", 1.72, 3.95, 4.40, 1.56, 2.42, 1.58, 2.36, 1.80, 3.85, 4.10, stakes = MatchStakes.DERBY_RIVALRY, note = "Celtic Park fortress meets fierce Old Firm variance."),
    fix("fix_tur_1", "tur_super", "tur_gal", "tur_fen", "Mon • 17:00 GMT", "Intercontinental Derby", 2.10, 3.55, 3.30, 1.68, 2.18, 1.60, 2.32, 2.20, 3.50, 3.15, stakes = MatchStakes.DERBY_RIVALRY, note = "RAMS Park atmosphere; watch for strict referee card risk."),
    fix("fix_sui_1", "sui_super", "sui_bas", "sui_yb", "Sat • 19:30 GMT", "Swiss Super • MD 21", 2.25, 3.50, 3.05, 1.66, 2.22, 1.58, 2.35, note = "St. Jakob-Park classic between Swiss powerhouses."),
    fix("fix_aut_1", "aut_bund", "aut_stu", "aut_sal", "Sun • 16:00 GMT", "Austrian BL • MD 20", 2.32, 3.45, 2.95, 1.70, 2.14, 1.62, 2.26, stakes = MatchStakes.TITLE_RACE, note = "Press-heavy Austrian title decider."),
    fix("fix_den_1", "den_super", "den_fck", "den_fcm", "Sun • 17:00 GMT", "Superliga • MD 20", 1.98, 3.55, 3.65, 1.74, 2.10, 1.66, 2.20, stakes = MatchStakes.TITLE_RACE, note = "Parken Stadium possession vs Midtjylland set-piece threat."),
    fix("fix_nor_1", "nor_elite", "nor_bod", "nor_bra", "Sat • 17:00 GMT", "Eliteserien • MD 20", 1.64, 4.15, 4.75, 1.52, 2.52, 1.58, 2.36, 1.72, 4.00, 4.45, stakes = MatchStakes.TITLE_RACE, note = "Aspmyra artificial-turf home boost heavily favors Bodø/Glimt."),
    fix("fix_swe_1", "swe_allsv", "swe_mal", "swe_ham", "Sun • 14:00 GMT", "Allsvenskan • MD 20", 1.66, 3.85, 4.85, 1.74, 2.08, 1.72, 2.10, note = "Malmö Eleda Stadion home strength vs Hammarby press."),
    fix("fix_gre_1", "gre_super", "gre_oly", "gre_aek", "Sun • 18:30 GMT", "Greek Super • MD 21", 2.02, 3.30, 3.80, 2.04, 1.78, 1.90, 1.88, stakes = MatchStakes.DERBY_RIVALRY, note = "Karaiskakis fortress in tight Greek title race."),
    fix("fix_pol_1", "pol_eks", "pol_lec", "pol_leg", "Sat • 16:30 GMT", "Ekstraklasa • MD 20", 2.06, 3.40, 3.55, 1.86, 1.94, 1.76, 2.04, stakes = MatchStakes.DERBY_RIVALRY, note = "Polish classic; Lech Poznań holds home defensive edge."),

    // UEFA Continental (Midweek Tue/Wed/Thu!)
    fix("fix_ucl_1", "ucl", "esp_rma", "epl_liv", "Tue • 20:00 GMT", "Champions League • KO", 2.28, 3.60, 2.95, 1.62, 2.30, 1.58, 2.35, 2.38, 3.55, 2.82, true, MatchStakes.TITLE_RACE, 4, 3, true, "Real Madrid transition pace vs Liverpool press."),
    fix("fix_ucl_2", "ucl", "epl_ars", "ita_int", "Wed • 20:00 GMT", "Champions League • KO", 2.06, 3.35, 3.65, 1.96, 1.84, 1.82, 1.96, 2.14, 3.30, 3.45, stakes = MatchStakes.TITLE_RACE, note = "Two elite defensive units clash at the Emirates."),
    fix("fix_uel_1", "uel", "ger_fra", "epl_tot", "Thu • 20:00 GMT", "Europa League • KO", 2.35, 3.65, 2.80, 1.56, 2.40, 1.50, 2.52, 2.48, 3.60, 2.65, stakes = MatchStakes.TITLE_RACE, note = "Frankfurt counter pace vs Spurs high line."),
    fix("fix_uecl_1", "uecl", "epl_che", "gre_pan", "Thu • 17:45 GMT", "Conference League • KO", 1.44, 4.65, 6.80, 1.66, 2.22, 1.88, 1.90, note = "Chelsea squad depth edge at Stamford Bridge."),

    // Americas
    fix("fix_bra_1", "brasileirao", "bra_fla", "bra_pal", "Sun • 20:00 GMT", "Brasileirão • MD 23", 2.12, 3.25, 3.55, 2.02, 1.78, 1.88, 1.90, 2.22, 3.20, 3.35, stakes = MatchStakes.TITLE_RACE, note = "Maracanã boost vs Palmeiras defensive structure."),
    fix("fix_arg_1", "arg_primera", "arg_riv", "arg_boc", "Sun • 20:30 GMT", "Superclásico", 1.98, 3.20, 4.05, 2.24, 1.64, 2.04, 1.76, 2.08, 3.15, 3.80, stakes = MatchStakes.DERBY_RIVALRY, note = "Monumental Superclásico; tight low-scoring profile."),
    fix("fix_lib_1", "libertadores", "lib_ldu", "lib_pen", "Wed • 23:00 GMT", "Libertadores • QF", 1.78, 3.45, 4.65, 2.02, 1.78, 1.94, 1.84, 1.88, 3.40, 4.30, stakes = MatchStakes.TITLE_RACE, awayTravel = true, note = "Quito altitude + continental travel strongly favors LDU."),
    fix("fix_mls_1", "mls", "mls_mia", "mls_clb", "Sun • 00:30 GMT", "MLS • Eastern Clash", 2.04, 3.80, 3.20, 1.48, 2.62, 1.46, 2.65, 2.14, 3.70, 3.05, note = "Two elite MLS attacks — high Over 2.5 & BTTS projection."),
    fix("fix_mex_1", "ligamx", "mex_ame", "mex_caz", "Sat • 03:00 GMT", "Clásico Joven • Liga MX", 2.14, 3.40, 3.30, 1.78, 2.04, 1.68, 2.15, stakes = MatchStakes.DERBY_RIVALRY, note = "High-tempo Mexico City derby."),
    fix("fix_col_1", "col_primera", "col_nac", "col_mil", "Tue • 01:00 GMT", "Colombia Primera A", 2.02, 3.15, 3.85, 2.18, 1.68, 2.00, 1.78, stakes = MatchStakes.DERBY_RIVALRY, note = "Medellín home edge in Colombian classic."),

    // Asia & Oceania
    fix("fix_sau_1", "saudi_pro", "sau_hil", "sau_nas", "Fri • 18:00 GMT", "Riyadh Derby • SPL", 1.74, 4.05, 4.15, 1.50, 2.58, 1.52, 2.48, 1.82, 3.95, 3.90, true, MatchStakes.DERBY_RIVALRY, note = "Al Hilal possession dominance vs Al Nassr firepower."),
    fix("fix_jpn_1", "j1_league", "jpn_vis", "jpn_hir", "Sat • 06:00 GMT", "J1 League • MD 22", 2.24, 3.25, 3.25, 1.94, 1.86, 1.78, 2.02, stakes = MatchStakes.TITLE_RACE, note = "Top-of-table J1 high-press matchup."),
    fix("fix_kor_1", "k_league1", "kor_uls", "kor_poh", "Wed • 10:30 GMT", "East Coast Derby", 1.96, 3.35, 3.85, 1.92, 1.88, 1.78, 2.00, stakes = MatchStakes.DERBY_RIVALRY, note = "Ulsan possession edge in Korean East Coast Derby."),
    fix("fix_aus_1", "a_league", "aus_auc", "aus_syd", "Sat • 04:00 GMT", "A-League Men • MD 18", 2.10, 3.60, 3.20, 1.54, 2.46, 1.50, 2.52, note = "A-League open transition game; strong Over 2.5 & BTTS."),
  )

  fun initialPredictionLogs(nowMillis: Long): List<PredictionLogEntity> {
    val dayMs = 86_400_000L
    return listOf(
      PredictionLogEntity(
        fixtureId = "fix_gpl_1",
        leagueName = "Ghana Premier League",
        homeTeamId = "gpl_kot",
        awayTeamId = "gpl_hfo",
        homeTeamName = "Asante Kotoko",
        awayTeamName = "Hearts of Oak",
        createdAtMillis = nowMillis - 1 * dayMs,
        lambdaHome = 1.62,
        lambdaAway = 0.68,
        probHome = 0.59,
        probDraw = 0.26,
        probAway = 0.15,
        probOver25 = 0.40,
        probBttsYes = 0.39,
        recommendedMarket = "1X2",
        recommendedSelection = "KOT Win (1)",
        recommendedProb = 0.59,
        recommendedOdds = 1.92,
        edgePct = 9.5,
        confidenceScore = 71,
        volatilityLabel = "Low Volatility",
        isSettled = false,
        isSeeded = true,
      ),
      settled(nowMillis - 3 * dayMs, "Premier League", "epl_ars", "epl_tot", "Arsenal", "Tottenham Hotspur", 2.15, 0.92, 0.66, 0.20, 0.14, 0.61, 0.52, "1X2", "ARS Win (1)", 0.66, 1.62, 6.2, 76, "Low Volatility", 2, 1, true),
      settled(nowMillis - 4 * dayMs, "Ghana Premier League", "gpl_sam", "gpl_drm", "FC Samartex 1996", "Dreams FC", 1.72, 0.56, 0.64, 0.24, 0.12, 0.38, 0.34, "1X2", "SAM Win (1)", 0.64, 1.70, 7.1, 79, "Low Volatility", 2, 0, true),
      settled(nowMillis - 5 * dayMs, "CAF Champions League", "caf_ahl", "caf_wyd", "Al Ahly SC", "Wydad AC", 1.92, 0.66, 0.67, 0.21, 0.12, 0.48, 0.41, "1X2", "AHL Win (1)", 0.67, 1.58, 5.9, 78, "Low Volatility", 2, 0, true),
      settled(nowMillis - 5 * dayMs, "LaLiga", "esp_atm", "esp_ath", "Atlético Madrid", "Athletic Club", 1.48, 0.86, 0.52, 0.28, 0.20, 0.42, 0.44, "Goals", "Under 2.5 Goals", 0.58, 1.84, 5.4, 72, "Low Volatility", 1, 0, true),
      settled(nowMillis - 6 * dayMs, "Bundesliga", "ger_bay", "ger_bvb", "Bayern Munich", "Borussia Dortmund", 2.52, 1.24, 0.68, 0.17, 0.15, 0.74, 0.64, "Goals", "Over 2.5 Goals", 0.74, 1.46, 7.6, 78, "Low Volatility", 3, 2, true),
      settled(nowMillis - 7 * dayMs, "Serie A", "ita_int", "ita_acm", "Inter Milan", "AC Milan", 1.84, 1.08, 0.55, 0.24, 0.21, 0.57, 0.56, "1X2", "INT Win (1)", 0.55, 1.94, 5.1, 61, "Moderate Volatility", 1, 1, false),
      settled(nowMillis - 8 * dayMs, "Ligue 1", "fra_psg", "fra_lil", "Paris Saint-Germain", "LOSC Lille", 2.34, 0.86, 0.70, 0.18, 0.12, 0.64, 0.51, "1X2", "PSG Win (1)", 0.70, 1.48, 5.1, 80, "Low Volatility", 3, 1, true),
      settled(nowMillis - 9 * dayMs, "Premier League", "epl_liv", "epl_mun", "Liverpool", "Manchester United", 2.40, 0.88, 0.72, 0.17, 0.11, 0.66, 0.50, "1X2", "LIV Win (1)", 0.72, 1.45, 5.3, 82, "Low Volatility", 3, 0, true),
      settled(nowMillis - 10 * dayMs, "Ghana Premier League", "gpl_med", "gpl_nat", "Medeama SC", "Nations FC", 1.54, 0.78, 0.56, 0.27, 0.17, 0.41, 0.40, "1X2", "MED Win (1)", 0.56, 1.96, 6.8, 73, "Low Volatility", 1, 0, true),
      settled(nowMillis - 11 * dayMs, "Premier League", "epl_che", "epl_new", "Chelsea", "Newcastle United", 1.66, 1.38, 0.44, 0.25, 0.31, 0.60, 0.62, "BTTS", "BTTS — Yes", 0.62, 1.66, 4.0, 62, "Moderate Volatility", 2, 1, true),
      settled(nowMillis - 12 * dayMs, "LaLiga", "esp_bar", "esp_rma", "FC Barcelona", "Real Madrid", 1.78, 1.64, 0.41, 0.24, 0.35, 0.68, 0.68, "Goals", "Over 2.5 Goals", 0.68, 1.58, 6.3, 56, "Moderate Volatility", 2, 2, true),
      settled(nowMillis - 14 * dayMs, "Serie A", "ita_nap", "ita_ata", "Napoli", "Atalanta", 1.44, 1.28, 0.42, 0.27, 0.31, 0.52, 0.55, "1X2", "NAP Win (1)", 0.42, 2.55, 4.1, 52, "Moderate Volatility", 0, 2, false),
      settled(nowMillis - 16 * dayMs, "Bundesliga", "ger_lev", "ger_rbl", "Bayer Leverkusen", "RB Leipzig", 2.08, 1.32, 0.56, 0.22, 0.22, 0.68, 0.63, "BTTS", "BTTS — Yes", 0.63, 1.64, 3.8, 70, "Low Volatility", 3, 1, true),
      settled(nowMillis - 18 * dayMs, "Ghana Premier League", "gpl_hfo", "gpl_drm", "Hearts of Oak", "Dreams FC", 1.48, 0.64, 0.57, 0.28, 0.15, 0.36, 0.34, "Goals", "Under 2.5 Goals", 0.64, 1.62, 4.2, 75, "Low Volatility", 1, 1, true),
      settled(nowMillis - 20 * dayMs, "Premier League", "epl_mci", "epl_avl", "Manchester City", "Aston Villa", 2.26, 0.96, 0.68, 0.19, 0.13, 0.64, 0.53, "1X2", "MCI Win (1)", 0.68, 1.52, 4.6, 77, "Low Volatility", 1, 2, false),
      settled(nowMillis - 22 * dayMs, "UEFA Champions League", "esp_rma", "ger_bay", "Real Madrid", "Bayern Munich", 1.82, 1.48, 0.46, 0.24, 0.30, 0.65, 0.64, "BTTS", "BTTS — Yes", 0.64, 1.56, 3.1, 64, "Moderate Volatility", 2, 1, true),
    )
  }

  private fun settled(
    createdAtMillis: Long,
    leagueName: String,
    homeId: String,
    awayId: String,
    homeName: String,
    awayName: String,
    lambdaH: Double,
    lambdaA: Double,
    pH: Double,
    pD: Double,
    pA: Double,
    pO25: Double,
    pBtts: Double,
    recMarket: String,
    recSelection: String,
    recProb: Double,
    recOdds: Double,
    edgePct: Double,
    confidence: Int,
    volatility: String,
    actH: Int,
    actA: Int,
    won: Boolean,
  ): PredictionLogEntity = PredictionLogEntity(
    fixtureId = null,
    leagueName = leagueName,
    homeTeamId = homeId,
    awayTeamId = awayId,
    homeTeamName = homeName,
    awayTeamName = awayName,
    createdAtMillis = createdAtMillis,
    lambdaHome = lambdaH,
    lambdaAway = lambdaA,
    probHome = pH,
    probDraw = pD,
    probAway = pA,
    probOver25 = pO25,
    probBttsYes = pBtts,
    recommendedMarket = recMarket,
    recommendedSelection = recSelection,
    recommendedProb = recProb,
    recommendedOdds = recOdds,
    edgePct = edgePct,
    confidenceScore = confidence,
    volatilityLabel = volatility,
    isSettled = true,
    actualHomeGoals = actH,
    actualAwayGoals = actA,
    recommendedWon = won,
    isSeeded = true,
  )
}
