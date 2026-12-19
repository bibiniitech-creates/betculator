#!/usr/bin/env python3
"""
Betculator Shared Feed Builder (Free-Tier Multi-User Cache + Auto-Calculated Real-Life Factors)
Runs via GitHub Actions on a schedule so thousands of Betculator Android users download
ONE cached JSON file instead of hitting third-party sports APIs from user devices.

Covers ALL 45 leagues in SeedDataProvider.kt while staying safely within free API tiers:
  1. football-data.org v4 (10 req/min, unlimited/day):
       10 flagship competitions (standings, finished results, scheduled fixtures).
  2. API-Football v3 (100 req/day, 10 req/min):
       Uses global date-based queries (/fixtures?date=YYYY-MM-DD and /injuries?date=YYYY-MM-DD)
       filtered locally across all 35 remaining leagues (and fallback for all 45 if FD key is unset),
       plus rotating /standings refreshes so ALL 45+ leagues take ~10-16 calls/run (~30-48/day max).
  3. The Odds API v4 (500 credits/month, cost = markets x regions):
       Uses regions=eu & markets=h2h (1 credit/call), fixture-gated to leagues with kickoffs in
       the next 48 hours, with per-tier cooldowns and x-requests-remaining safety guards across
       all 34 mapped leagues (~280-380 credits/month).
"""

import json
import math
import os
import time
import urllib.request
from datetime import datetime, timedelta, timezone
from pathlib import Path

OUT_FILE = Path("feed/betculator_feed.json")

# ---------------------------------------------------------------------------
# Complete 45-League Registry (1:1 parity with SeedDataProvider.kt)
# ---------------------------------------------------------------------------

# 1. football-data.org free tier (10 club leagues)
FOOTBALL_DATA_LEAGUES: list[tuple[str, str]] = [
    ("PL", "epl"),
    ("ELC", "championship"),
    ("PD", "laliga"),
    ("SA", "seriea"),
    ("BL1", "bundesliga"),
    ("FL1", "ligue1"),
    ("DED", "eredivisie"),
    ("PPL", "primeira"),
    ("CL", "ucl"),
    ("BSA", "brasileirao"),
]

# 2. API-Football IDs for the 35 leagues NOT on football-data.org free tier
API_FOOTBALL_PRIMARY_LEAGUES: dict[int, str] = {
    # Africa (9)
    570: "gpl",          # Ghana Premier League
    12: "caf_cl",        # CAF Champions League
    20: "caf_cc",        # CAF Confederation Cup
    332: "npfl",         # Nigeria NPFL
    288: "psl",          # South Africa PSL
    233: "egy_pl",       # Egyptian Premier League
    200: "mar_botola",   # Moroccan Botola Pro
    202: "tun_l1",       # Tunisian Ligue 1
    186: "alg_l1",       # Algerian Ligue 1
    # Europe not on football-data.org (17)
    41: "league_one",    # English League One
    141: "laliga2",      # LaLiga 2
    136: "serieb",       # Serie B
    79: "bundesliga2",   # 2. Bundesliga
    62: "ligue2",        # Ligue 2
    144: "bel_pro",      # Belgian Pro League
    179: "sco_prem",     # Scottish Premiership
    203: "tur_super",    # Turkish Super Lig
    207: "sui_super",    # Swiss Super League
    218: "aut_bund",     # Austrian Bundesliga
    119: "den_super",    # Danish Superliga
    103: "nor_elite",    # Norwegian Eliteserien
    113: "swe_allsv",    # Swedish Allsvenskan
    197: "gre_super",    # Greek Super League
    106: "pol_eks",      # Polish Ekstraklasa
    3: "uel",            # UEFA Europa League
    848: "uecl",         # UEFA Conference League
    # Americas not on football-data.org (5)
    128: "arg_primera",  # Argentine Primera
    13: "libertadores",  # Copa Libertadores
    253: "mls",          # MLS
    262: "ligamx",       # Liga MX
    239: "col_primera",  # Colombia Primera A
    # Asia & Oceania (4)
    307: "saudi_pro",    # Saudi Pro League
    98: "j1_league",     # J1 League
    292: "k_league1",    # K League 1
    188: "a_league",     # A-League Men
}

# Fallback API-Football IDs for the 10 football-data.org leagues (used if FOOTBALL_DATA_API_KEY is unset)
API_FOOTBALL_FD_FALLBACK_LEAGUES: dict[int, str] = {
    39: "epl",
    40: "championship",
    140: "laliga",
    135: "seriea",
    78: "bundesliga",
    61: "ligue1",
    88: "eredivisie",
    94: "primeira",
    2: "ucl",
    71: "brasileirao",
}

# Calendar-year leagues (season == current UTC year; others use Europe/Africa split year)
CALENDAR_YEAR_LEAGUES = {
    "brasileirao",
    "arg_primera",
    "libertadores",
    "mls",
    "col_primera",
    "nor_elite",
    "swe_allsv",
    "j1_league",
    "k_league1",
}

CONTINENTAL_LEAGUES = {"caf_cl", "caf_cc", "ucl", "uel", "uecl", "libertadores"}

# Default Elo / goal baselines for newly seen API-Football clubs before their league's standings rotate in
LEAGUE_BASELINE_DEFAULTS: dict[str, tuple[float, float, float, float, float]] = {
    # league_id: (base_elo, home_gf, home_ga, away_gf, away_ga)
    "gpl": (1570.0, 1.54, 0.78, 0.85, 1.24),
    "npfl": (1575.0, 1.58, 0.70, 0.80, 1.24),
    "caf_cl": (1700.0, 1.62, 0.82, 0.96, 1.20),
    "caf_cc": (1650.0, 1.58, 0.80, 0.94, 1.18),
    "psl": (1625.0, 1.38, 0.94, 0.96, 1.18),
    "egy_pl": (1630.0, 1.42, 1.02, 0.98, 1.22),
    "mar_botola": (1635.0, 1.36, 0.88, 0.92, 1.16),
    "tun_l1": (1630.0, 1.34, 0.82, 0.88, 1.12),
    "alg_l1": (1630.0, 1.44, 0.76, 0.86, 1.14),
    "saudi_pro": (1735.0, 1.72, 1.26, 1.28, 1.50),
    "uel": (1760.0, 1.60, 1.20, 1.22, 1.44),
    "uecl": (1685.0, 1.64, 1.16, 1.18, 1.42),
    "libertadores": (1715.0, 1.66, 0.88, 0.98, 1.32),
    "mls": (1700.0, 1.78, 1.24, 1.28, 1.58),
    "ligamx": (1710.0, 1.62, 1.14, 1.16, 1.44),
    "arg_primera": (1710.0, 1.32, 0.90, 0.92, 1.18),
    "col_primera": (1650.0, 1.44, 0.88, 0.92, 1.22),
    "a_league": (1620.0, 1.84, 1.42, 1.44, 1.70),
}

# 3. The Odds API (all 34 mapped leagues, tiered for 500 credits/month budget)
# Tuple: (sport_key, league_id, tier) -> tier 1 refreshes every 11h on matchdays, tier 2 every 22h
ODDS_API_SPORTS: list[tuple[str, str, int]] = [
    # Tier 1 (8 flagship leagues)
    ("soccer_epl", "epl", 1),
    ("soccer_spain_la_liga", "laliga", 1),
    ("soccer_italy_serie_a", "seriea", 1),
    ("soccer_germany_bundesliga", "bundesliga", 1),
    ("soccer_france_ligue_one", "ligue1", 1),
    ("soccer_uefa_champs_league", "ucl", 1),
    ("soccer_uefa_europa_league", "uel", 1),
    ("soccer_efl_champ", "championship", 1),
    # Tier 2 (26 remaining mapped leagues)
    ("soccer_uefa_europa_conference_league", "uecl", 2),
    ("soccer_netherlands_eredivisie", "eredivisie", 2),
    ("soccer_portugal_primeira_liga", "primeira", 2),
    ("soccer_england_league1", "league_one", 2),
    ("soccer_spain_segunda_division", "laliga2", 2),
    ("soccer_italy_serie_b", "serieb", 2),
    ("soccer_germany_bundesliga2", "bundesliga2", 2),
    ("soccer_france_ligue_two", "ligue2", 2),
    ("soccer_belgium_first_div", "bel_pro", 2),
    ("soccer_spl", "sco_prem", 2),
    ("soccer_turkey_super_league", "tur_super", 2),
    ("soccer_switzerland_superleague", "sui_super", 2),
    ("soccer_austria_bundesliga", "aut_bund", 2),
    ("soccer_denmark_superliga", "den_super", 2),
    ("soccer_norway_eliteserien", "nor_elite", 2),
    ("soccer_sweden_allsvenskan", "swe_allsv", 2),
    ("soccer_greece_super_league", "gre_super", 2),
    ("soccer_poland_ekstraklasa", "pol_eks", 2),
    ("soccer_brazil_campeonato", "brasileirao", 2),
    ("soccer_argentina_primera_division", "arg_primera", 2),
    ("soccer_conmebol_copa_libertadores", "libertadores", 2),
    ("soccer_usa_mls", "mls", 2),
    ("soccer_mexico_ligamx", "ligamx", 2),
    ("soccer_japan_j_league", "j1_league", 2),
    ("soccer_korea_kleague1", "k_league1", 2),
    ("soccer_australia_aleague", "a_league", 2),
]

# Rivalry pairs aligned with AutoContextResolver.kt
DERBY_PAIRS: list[tuple[str, str]] = [
    ("kotoko", "hearts"),
    ("arsenal", "chelsea"),
    ("arsenal", "tottenham"),
    ("chelsea", "tottenham"),
    ("manchester city", "manchester united"),
    ("liverpool", "manchester united"),
    ("barcelona", "real madrid"),
    ("real madrid", "atlético"),
    ("real madrid", "atletico"),
    ("inter", "milan"),
    ("inter", "juventus"),
    ("bayern", "dortmund"),
    ("paris saint-germain", "marseille"),
    ("psv", "ajax"),
    ("ajax", "feyenoord"),
    ("sporting", "benfica"),
    ("benfica", "porto"),
    ("celtic", "rangers"),
    ("galatasaray", "fenerbahçe"),
    ("galatasaray", "fenerbahce"),
    ("galatasaray", "beşiktaş"),
    ("galatasaray", "besiktas"),
    ("fenerbahçe", "beşiktaş"),
    ("fenerbahce", "besiktas"),
    ("olympiacos", "panathinaikos"),
    ("olympiacos", "aek"),
    ("al ahly", "zamalek"),
    ("raja", "wydad"),
    ("raja", "far"),
    ("pirates", "chiefs"),
    ("mc alger", "belouizdad"),
    ("club africain", "espérance"),
    ("club africain", "esperance"),
    ("river plate", "boca juniors"),
    ("flamengo", "botafogo"),
    ("flamengo", "palmeiras"),
    ("américa", "cruz azul"),
    ("america", "cruz azul"),
    ("nacional", "millonarios"),
    ("hilal", "nassr"),
    ("hilal", "ittihad"),
    ("ulsan", "pohang"),
    ("melbourne", "sydney"),
]

# Quota & pacing knobs
FD_BATCH_SLEEP_SECONDS = 18.5        # 3 calls / 18.5s = 9.7 req/min (< 10 req/min limit)
APIF_CALL_SLEEP_SECONDS = 6.3        # 1 call / 6.3s = 9.5 req/min (< 10 req/min limit)
APIF_UPCOMING_DAYS = 7               # today .. today+6 (7 calls across ALL leagues)
APIF_STANDINGS_BATCH_SIZE = 6        # Rotate 6 leagues/run -> all 35 refreshed every ~2-3 days
APIF_MIN_REMAINING_FOR_EXTRAS = 25   # Reserve buffer out of 100/day for core fixtures
MAX_FIXTURES_PER_LEAGUE = 12         # Keep shared JSON compact for mobile clients
ODDS_LOOKAHEAD_HOURS = 48            # Only pull odds if league has a match within 48h
ODDS_TIER1_COOLDOWN_HOURS = 11       # Tier 1 refreshed up to ~2x/matchday
ODDS_TIER2_COOLDOWN_HOURS = 22       # Tier 2 refreshed at most 1x/matchday
ODDS_TIER2_MIN_REMAINING = 60        # Pause Tier 2 if monthly remaining <= 60 credits
ODDS_HARD_STOP_REMAINING = 15        # Stop all Odds API calls if monthly remaining <= 15
RECENT_RESULTS_RETENTION_DAYS = 10   # Keep finished results for 10 days for auto-settle & Stats 10d view


def http_get_json_with_headers(url: str, headers: dict | None = None) -> tuple[object, dict[str, str]]:
    req = urllib.request.Request(url, headers={"Accept": "application/json", **(headers or {})})
    with urllib.request.urlopen(req, timeout=20) as resp:
        resp_headers = {k.lower(): v for k, v in resp.headers.items()}
        payload = json.loads(resp.read().decode("utf-8"))
        return payload, resp_headers


def http_get_json(url: str, headers: dict | None = None):
    payload, _ = http_get_json_with_headers(url, headers)
    return payload


def load_previous_feed() -> dict:
    if OUT_FILE.exists():
        try:
            return json.loads(OUT_FILE.read_text(encoding="utf-8"))
        except Exception:
            pass
    return {"teams": [], "fixtures": [], "recentResults": [], "meta": {}}


def normalize_name(name: str) -> str:
    cleaned = name.lower()
    for token in (" fc", " cf", " sc", " ac", " afc", " sfc", " fk", " sk", " if", " bk", " ud", " cd", " ca"):
        cleaned = cleaned.replace(token, "")
    return " ".join(cleaned.replace("-", " ").split()).strip()


def parse_iso_utc(date_str: str) -> datetime | None:
    if not date_str:
        return None
    try:
        dt = datetime.fromisoformat(date_str.replace("Z", "+00:00"))
        return dt if dt.tzinfo else dt.replace(tzinfo=timezone.utc)
    except Exception:
        return None


def parse_int_header(headers: dict[str, str], *keys: str) -> int | None:
    for key in keys:
        raw = headers.get(key.lower())
        if raw is not None:
            try:
                return int(float(raw))
            except ValueError:
                continue
    return None


def is_derby(home_name: str, away_name: str) -> bool:
    h, a = home_name.lower(), away_name.lower()
    return any((k1 in h and k2 in a) or (k2 in h and k1 in a) for k1, k2 in DERBY_PAIRS)


def infer_stakes(home_name: str, away_name: str, h_pos: int | None, a_pos: int | None, table_size: int) -> str:
    if is_derby(home_name, away_name):
        return "DERBY_RIVALRY"
    if h_pos is not None and a_pos is not None and table_size >= 12:
        if h_pos <= 5 and a_pos <= 5:
            return "TITLE_RACE"
        if h_pos >= table_size - 4 and a_pos >= table_size - 4:
            return "RELEGATION_FIGHT"
    return "STANDARD"


def compute_rest_days(team_id: str, kickoff_dt: datetime | None, last_played_map: dict[str, datetime]) -> int:
    if not kickoff_dt or team_id not in last_played_map:
        return 6
    delta = int((kickoff_dt - last_played_map[team_id]).total_seconds() // 86400)
    return max(2, min(10, delta))


def season_for_league(league_id: str, now_utc: datetime) -> int:
    if league_id in CALENDAR_YEAR_LEAGUES:
        return now_utc.year
    # Most European & African leagues run Aug -> May (e.g. 2026-27 season uses season=2026)
    return now_utc.year if now_utc.month >= 7 else now_utc.year - 1


SHARP_BOOKMAKER_WEIGHTS: dict[str, float] = {
    "pinnacle": 4.0,
    "betfair_ex_eu": 3.5,
    "matchbook": 3.0,
    "betonlineag": 2.0,
    "marathonbet": 1.8,
}

# Time-decay half-life (days) for opponent-adjusted venue goal rates
TIME_DECAY_HALF_LIFE_DAYS = 75.0


def infer_tactical_style(
    home_gf: float,
    home_ga: float,
    away_gf: float,
    away_ga: float,
    elo_rating: float,
    base_elo: float = 1700.0,
) -> str:
    avg_gf = 0.5 * (home_gf + away_gf)
    avg_ga = 0.5 * (home_ga + away_ga)
    away_to_home = away_gf / max(0.45, home_gf)
    if avg_gf >= 1.65 and avg_ga >= 1.35:
        return "HIGH_PRESS"
    if avg_gf <= 1.15 and avg_ga <= 1.15:
        return "LOW_BLOCK"
    if away_to_home >= 0.88 and elo_rating < base_elo + 120.0:
        return "COUNTER_ATTACK"
    if home_gf >= 1.65 and home_ga <= 0.95 and elo_rating < base_elo + 150.0:
        return "DIRECT_SET_PIECE"
    if elo_rating >= base_elo + 80.0 and avg_gf >= 1.50:
        return "POSSESSION"
    if avg_ga <= 1.10:
        return "LOW_BLOCK"
    return "COUNTER_ATTACK"


def enrich_league_teams_from_finished_matches(
    league_id: str,
    finished_matches: list[dict],
    teams_by_id: dict[str, dict],
    now_utc: datetime,
) -> None:
    """
    Computes sequential goal-margin Elo AND true venue-split, exponentially time-decayed,
    opponent-adjusted home/away GF & GA directly from the full season's finished matches
    (zero extra API calls for football-data.org leagues!).
    """
    parsed: list[tuple[datetime, str, str, int, int]] = []
    for fm in finished_matches:
        ft = (fm.get("score") or {}).get("fullTime") or {}
        hg, ag = ft.get("home"), ft.get("away")
        h_id_raw = (fm.get("homeTeam") or {}).get("id")
        a_id_raw = (fm.get("awayTeam") or {}).get("id")
        if hg is None or ag is None or h_id_raw is None or a_id_raw is None:
            continue
        fdt = parse_iso_utc(fm.get("utcDate", "")) or now_utc
        hid = f"{league_id}_fd_{h_id_raw}"
        aid = f"{league_id}_fd_{a_id_raw}"
        if hid in teams_by_id and aid in teams_by_id:
            parsed.append((fdt, hid, aid, int(hg), int(ag)))

    if len(parsed) < 10:
        return

    parsed.sort(key=lambda x: x[0])

    base_elo, def_hgf, _, def_agf, _ = LEAGUE_BASELINE_DEFAULTS.get(
        league_id, (1700.0, 1.54, 1.05, 1.15, 1.35)
    )
    league_home_mean = max(0.75, sum(m[3] for m in parsed) / len(parsed))
    league_away_mean = max(0.55, sum(m[4] for m in parsed) / len(parsed))
    # Empirical-Bayes shrunk live seasonal league baseline (prior = 25 matches)
    n_m = len(parsed)
    prior_m = 25.0
    shrunk_home_mean = round((n_m * league_home_mean + prior_m * def_hgf) / (n_m + prior_m), 2)
    shrunk_away_mean = round((n_m * league_away_mean + prior_m * def_agf) / (n_m + prior_m), 2)

    # Pass 1: Sequential Goal-Margin Elo + raw venue aggregates for opponent adjustment
    seq_elo: dict[str, float] = {}
    games_cnt: dict[str, int] = {}
    form_hist: dict[str, list[str]] = {}
    raw_h_gf: dict[str, list[int]] = {}
    raw_h_ga: dict[str, list[int]] = {}
    raw_a_gf: dict[str, list[int]] = {}
    raw_a_ga: dict[str, list[int]] = {}

    home_adv_elo = 65.0
    k_factor = 22.0

    for _, hid, aid, hg, ag in parsed:
        eh = seq_elo.get(hid, base_elo)
        ea = seq_elo.get(aid, base_elo)
        exp_h = 1.0 / (1.0 + 10.0 ** (-((eh + home_adv_elo) - ea) / 400.0))
        act_h = 1.0 if hg > ag else (0.5 if hg == ag else 0.0)
        gd = abs(hg - ag)
        margin_mult = 1.0 if gd <= 1 else (1.5 if gd == 2 else (11.0 + gd) / 8.0)
        delta = k_factor * margin_mult * (act_h - exp_h)
        seq_elo[hid] = eh + delta
        seq_elo[aid] = ea - delta
        games_cnt[hid] = games_cnt.get(hid, 0) + 1
        games_cnt[aid] = games_cnt.get(aid, 0) + 1

        form_hist.setdefault(hid, []).append("W" if hg > ag else ("D" if hg == ag else "L"))
        form_hist.setdefault(aid, []).append("W" if ag > hg else ("D" if hg == ag else "L"))

        raw_h_gf.setdefault(hid, []).append(hg)
        raw_h_ga.setdefault(hid, []).append(ag)
        raw_a_gf.setdefault(aid, []).append(ag)
        raw_a_ga.setdefault(aid, []).append(hg)

    # Shrunk team offensive/defensive ratios for opponent-strength adjustment in Pass 2
    opp_prior = 4.0
    h_att_ratio = {
        tid: (sum(vals) + opp_prior * league_home_mean) / ((len(vals) + opp_prior) * league_home_mean)
        for tid, vals in raw_h_gf.items()
    }
    h_def_ratio = {
        tid: (sum(vals) + opp_prior * league_away_mean) / ((len(vals) + opp_prior) * league_away_mean)
        for tid, vals in raw_h_ga.items()
    }
    a_att_ratio = {
        tid: (sum(vals) + opp_prior * league_away_mean) / ((len(vals) + opp_prior) * league_away_mean)
        for tid, vals in raw_a_gf.items()
    }
    a_def_ratio = {
        tid: (sum(vals) + opp_prior * league_home_mean) / ((len(vals) + opp_prior) * league_home_mean)
        for tid, vals in raw_a_ga.items()
    }

    # Pass 2: Exponentially time-decayed, opponent-adjusted venue-split rates
    decay_rate = math.log(2.0) / TIME_DECAY_HALF_LIFE_DAYS
    w_hgf: dict[str, float] = {}
    w_hga: dict[str, float] = {}
    w_h_sum: dict[str, float] = {}
    w_agf: dict[str, float] = {}
    w_aga: dict[str, float] = {}
    w_a_sum: dict[str, float] = {}

    for fdt, hid, aid, hg, ag in parsed:
        days_ago = max(0.0, (now_utc - fdt).total_seconds() / 86400.0)
        w = math.exp(-decay_rate * days_ago)

        # Damped opponent adjustment (exponent 0.5 prevents over-correcting on small samples)
        opp_a_def = max(0.60, min(1.65, a_def_ratio.get(aid, 1.0))) ** 0.5
        opp_a_att = max(0.60, min(1.65, a_att_ratio.get(aid, 1.0))) ** 0.5
        opp_h_def = max(0.60, min(1.65, h_def_ratio.get(hid, 1.0))) ** 0.5
        opp_h_att = max(0.60, min(1.65, h_att_ratio.get(hid, 1.0))) ** 0.5

        w_hgf[hid] = w_hgf.get(hid, 0.0) + w * (hg / opp_a_def)
        w_hga[hid] = w_hga.get(hid, 0.0) + w * (ag / opp_a_att)
        w_h_sum[hid] = w_h_sum.get(hid, 0.0) + w

        w_agf[aid] = w_agf.get(aid, 0.0) + w * (ag / opp_h_def)
        w_aga[aid] = w_aga.get(aid, 0.0) + w * (hg / opp_h_att)
        w_a_sum[aid] = w_a_sum.get(aid, 0.0) + w

    venue_prior = 2.5
    for tid, elo_val in seq_elo.items():
        team = teams_by_id.get(tid)
        if not team:
            continue
        g = games_cnt.get(tid, 0)
        # Blend sequential Elo with standings PPG Elo early in season
        seq_weight = min(0.85, g / 10.0)
        blended_elo = seq_weight * elo_val + (1.0 - seq_weight) * float(team["eloRating"])
        team["eloRating"] = round(max(1420.0, min(2040.0, blended_elo)), 1)

        wh = w_h_sum.get(tid, 0.0)
        if wh > 0.5:
            team["homeGf"] = round(
                max(0.35, min(3.60, (w_hgf[tid] + venue_prior * league_home_mean) / (wh + venue_prior))),
                2,
            )
            team["homeGa"] = round(
                max(0.30, min(3.40, (w_hga[tid] + venue_prior * league_away_mean) / (wh + venue_prior))),
                2,
            )
        wa = w_a_sum.get(tid, 0.0)
        if wa > 0.5:
            team["awayGf"] = round(
                max(0.30, min(3.40, (w_agf[tid] + venue_prior * league_away_mean) / (wa + venue_prior))),
                2,
            )
            team["awayGa"] = round(
                max(0.35, min(3.60, (w_aga[tid] + venue_prior * league_home_mean) / (wa + venue_prior))),
                2,
            )
        if tid in form_hist and form_hist[tid]:
            team["formLast5"] = "".join(form_hist[tid][-5:])
        team["tacticalStyle"] = infer_tactical_style(
            team["homeGf"], team["homeGa"], team["awayGf"], team["awayGa"], team["eloRating"], base_elo
        )

    return {
        "avgHomeGoals": shrunk_home_mean,
        "avgAwayGoals": shrunk_away_mean,
        "sampleMatches": n_m,
    }


def apply_incremental_apif_elo(
    recent_results: dict[str, dict],
    teams_by_id: dict[str, dict],
    processed_elo_ids: list[str],
) -> list[str]:
    """
    Applies sequential goal-margin Elo & form updates for finished API-Football results
    so the 35 non-football-data.org leagues also build real opponent-adjusted ratings over time.
    """
    seen = set(processed_elo_ids)
    # Build (league_id, norm_name) -> team_id lookup for apif teams
    lookup: dict[tuple[str, str], str] = {}
    for tid, t in teams_by_id.items():
        if "_apif_" in tid:
            n = normalize_name(t.get("name", ""))
            if n:
                lookup[(t.get("leagueId", ""), n)] = tid

    candidates: list[tuple[str, dict]] = []
    for rfid, r in recent_results.items():
        if not rfid.startswith("apif_") or rfid in seen:
            continue
        candidates.append((rfid, r))
    candidates.sort(key=lambda x: x[1].get("utcDate", ""))

    high_home_adv_leagues = {"gpl", "npfl", "caf_cl", "caf_cc", "alg_l1", "tun_l1", "mar_botola"}
    k_factor = 22.0

    for rfid, r in candidates:
        lid = r.get("leagueId", "")
        hn = normalize_name(r.get("homeTeamName", ""))
        an = normalize_name(r.get("awayTeamName", ""))
        hid = lookup.get((lid, hn))
        aid = lookup.get((lid, an))
        if not hid or not aid or hid == aid:
            continue
        ht = teams_by_id[hid]
        at = teams_by_id[aid]
        hg = int(r.get("homeGoals", 0))
        ag = int(r.get("awayGoals", 0))
        home_adv = 95.0 if lid in high_home_adv_leagues else 65.0

        eh = float(ht.get("eloRating", 1650.0))
        ea = float(at.get("eloRating", 1650.0))
        exp_h = 1.0 / (1.0 + 10.0 ** (-((eh + home_adv) - ea) / 400.0))
        act_h = 1.0 if hg > ag else (0.5 if hg == ag else 0.0)
        gd = abs(hg - ag)
        margin_mult = 1.0 if gd <= 1 else (1.5 if gd == 2 else (11.0 + gd) / 8.0)
        delta = k_factor * margin_mult * (act_h - exp_h)

        ht["eloRating"] = round(max(1380.0, min(2040.0, eh + delta)), 1)
        at["eloRating"] = round(max(1380.0, min(2040.0, ea - delta)), 1)

        # Gentle EMA update on venue goal rates (alpha = 0.12)
        alpha = 0.12
        ht["homeGf"] = round(max(0.3, min(3.8, (1.0 - alpha) * float(ht.get("homeGf", 1.5)) + alpha * hg)), 2)
        ht["homeGa"] = round(max(0.3, min(3.5, (1.0 - alpha) * float(ht.get("homeGa", 1.0)) + alpha * ag)), 2)
        at["awayGf"] = round(max(0.3, min(3.5, (1.0 - alpha) * float(at.get("awayGf", 1.0)) + alpha * ag)), 2)
        at["awayGa"] = round(max(0.3, min(3.8, (1.0 - alpha) * float(at.get("awayGa", 1.3)) + alpha * hg)), 2)

        h_res = "W" if hg > ag else ("D" if hg == ag else "L")
        a_res = "W" if ag > hg else ("D" if ag == hg else "L")
        ht["formLast5"] = (str(ht.get("formLast5", "WDLWD")) + h_res)[-5:]
        at["formLast5"] = (str(at.get("formLast5", "WDLWD")) + a_res)[-5:]

        base_elo = LEAGUE_BASELINE_DEFAULTS.get(lid, (1650.0, 1.5, 1.0, 1.0, 1.3))[0]
        ht["tacticalStyle"] = infer_tactical_style(ht["homeGf"], ht["homeGa"], ht["awayGf"], ht["awayGa"], ht["eloRating"], base_elo)
        at["tacticalStyle"] = infer_tactical_style(at["homeGf"], at["homeGa"], at["awayGf"], at["awayGa"], at["eloRating"], base_elo)

        seen.add(rfid)
        processed_elo_ids.append(rfid)

    return processed_elo_ids[-1500:]


def apply_injury_burden(
    fx_entry: dict,
    side: str,
    entries: list[tuple[str, float, str]],
) -> None:
    """
    Maps real API-Football missing/questionable player lists onto Betculator's injury flags.
    API-Football v3 /injuries omits player.position, so we combine any available position hint
    with confirmed squad absence burden (deduplicated by player name).
    """
    dedup: dict[str, tuple[float, str]] = {}
    for pname, weight, pos in entries:
        key = pname.strip().lower() or f"anon_{len(dedup)}"
        prev_w, prev_pos = dedup.get(key, (0.0, ""))
        dedup[key] = (max(prev_w, weight), pos or prev_pos)

    if not dedup:
        return

    # 1. Apply explicit position hints when available
    for _, (_, pos) in dedup.items():
        if pos:
            apply_injury_role(fx_entry, side, pos)

    # 2. Apply squad absence burden thresholds (missing = 1.0, questionable = 0.5)
    total_burden = sum(w for w, _ in dedup.values())
    if total_burden >= 4.0:
        fx_entry[f"{side}StrikerOut"] = True
        fx_entry[f"{side}PlaymakerOut"] = True
        fx_entry[f"{side}DefenderOrGkOut"] = True
    elif total_burden >= 2.0:
        fx_entry[f"{side}StrikerOut"] = True
        fx_entry[f"{side}DefenderOrGkOut"] = True
    elif total_burden >= 1.0:
        if not (
            fx_entry.get(f"{side}StrikerOut")
            or fx_entry.get(f"{side}PlaymakerOut")
            or fx_entry.get(f"{side}DefenderOrGkOut")
        ):
            fx_entry[f"{side}PlaymakerOut"] = True

    # 3. Append missing player summary to researchNote for transparency in Match Lab
    confirmed_names = [
        name for name, (w, _) in (
            (orig_name, dedup[orig_name.strip().lower()])
            for orig_name, _, _ in entries
            if orig_name.strip() and orig_name.strip().lower() in dedup
        )
        if w >= 0.5
    ]
    unique_names = list(dict.fromkeys(confirmed_names))[:3]
    if unique_names:
        tag = "H" if side == "home" else "A"
        extra = f"+{len(dedup) - len(unique_names)}" if len(dedup) > len(unique_names) else ""
        note_part = f"Missing {tag}: {', '.join(unique_names)}{extra}"
        existing = fx_entry.get("researchNote", "")
        if note_part not in existing:
            fx_entry["researchNote"] = f"{existing} • {note_part}".strip(" •")


def weighted_harmonic_odds(weighted_prices: list[tuple[float, float]]) -> float:
    """Aggregates decimal odds via weighted mean of implied probabilities (avoids Jensen upward bias)."""
    total_w = sum(w for _, w in weighted_prices)
    if total_w <= 0.0:
        return 2.0
    avg_implied = sum((1.0 / price) * w for price, w in weighted_prices) / total_w
    return round(1.0 / max(1e-4, avg_implied), 2)


def default_team_profile(team_id: str, name: str, league_id: str) -> dict:
    base_elo, hgf, hga, agf, aga = LEAGUE_BASELINE_DEFAULTS.get(
        league_id, (1650.0, 1.52, 1.05, 1.08, 1.32)
    )
    short_name = "".join(c for c in name if c.isalpha())[:3].upper() or "CLB"
    return {
        "id": team_id,
        "name": name,
        "shortName": short_name,
        "leagueId": league_id,
        "eloRating": base_elo,
        "homeGf": hgf,
        "homeGa": hga,
        "awayGf": agf,
        "awayGa": aga,
        "matchesPlayed": 12,
        "tacticalStyle": infer_tactical_style(hgf, hga, agf, aga, base_elo, base_elo),
        "formLast5": "WDWLD",
    }


def apply_injury_role(flags: dict[str, bool], prefix: str, position: str) -> None:
    pos = position.lower()
    if "attack" in pos or "forward" in pos or "striker" in pos or "wing" in pos:
        flags[f"{prefix}StrikerOut"] = True
    elif "midfield" in pos:
        flags[f"{prefix}PlaymakerOut"] = True
    elif "defend" in pos or "goal" in pos:
        flags[f"{prefix}DefenderOrGkOut"] = True


def empty_injury_flags() -> dict[str, bool]:
    return {
        "homeStrikerOut": False,
        "homePlaymakerOut": False,
        "homeDefenderOrGkOut": False,
        "awayStrikerOut": False,
        "awayPlaymakerOut": False,
        "awayDefenderOrGkOut": False,
    }


def merge_prev_odds(prev_f: dict) -> dict:
    return {
        "homeOdds": prev_f.get("homeOdds"),
        "drawOdds": prev_f.get("drawOdds"),
        "awayOdds": prev_f.get("awayOdds"),
        "over25Odds": prev_f.get("over25Odds"),
        "under25Odds": prev_f.get("under25Odds"),
        "bttsYesOdds": prev_f.get("bttsYesOdds"),
        "bttsNoOdds": prev_f.get("bttsNoOdds"),
        "openingHomeOdds": prev_f.get("openingHomeOdds"),
        "openingDrawOdds": prev_f.get("openingDrawOdds"),
        "openingAwayOdds": prev_f.get("openingAwayOdds"),
    }


def extract_apif_error(resp: object) -> str | None:
    if not isinstance(resp, dict):
        return "Unexpected non-object payload"
    errors = resp.get("errors")
    if not errors:
        return None
    if isinstance(errors, dict):
        return "; ".join(f"{k}: {v}" for k, v in errors.items())
    if isinstance(errors, list):
        return "; ".join(str(e) for e in errors)
    return str(errors)


def fetch_apif_standings_batch(
    apif_key: str,
    headers: dict[str, str],
    league_entries: list[tuple[int, str]],
    now_utc: datetime,
    teams_by_id: dict[str, dict],
    pos_by_team: dict[str, int],
    table_size_by_league: dict[str, int],
    apif_state: dict,
) -> None:
    """Refreshes standings for a rotating slice of API-Football leagues to keep Elo & GF/GA real."""
    for api_id, league_id in league_entries:
        if apif_state["remaining"] is not None and apif_state["remaining"] <= APIF_MIN_REMAINING_FOR_EXTRAS:
            print(f"[INFO] API-Football daily buffer reached ({apif_state['remaining']} left); stopping standings rotation.")
            break
        season = season_for_league(league_id, now_utc)
        try:
            resp, rheaders = http_get_json_with_headers(
                f"https://v3.football.api-sports.io/standings?league={api_id}&season={season}",
                headers,
            )
            apif_state["calls"] += 1
            rem = parse_int_header(rheaders, "x-ratelimit-requests-remaining")
            if rem is not None:
                apif_state["remaining"] = rem
            err = extract_apif_error(resp)
            if err:
                print(f"[WARN] API-Football standings league={api_id} ({league_id}) error: {err}")
                time.sleep(APIF_CALL_SLEEP_SECONDS)
                continue

            blocks = resp.get("response", []) if isinstance(resp, dict) else []
            if not blocks:
                time.sleep(APIF_CALL_SLEEP_SECONDS)
                continue
            groups = blocks[0].get("league", {}).get("standings", [])
            # Flatten tables (handles single-table leagues and multi-group cups like CAF CL / MLS)
            rows = [row for group in groups if isinstance(group, list) for row in group]
            if not rows:
                time.sleep(APIF_CALL_SLEEP_SECONDS)
                continue

            table_size = max(len(g) for g in groups if isinstance(g, list))
            table_size_by_league[league_id] = table_size
            for row in rows:
                t = row.get("team", {})
                rid = t.get("id")
                if rid is None:
                    continue
                all_s = row.get("all", {}) or {}
                home_s = row.get("home", {}) or {}
                away_s = row.get("away", {}) or {}

                played = max(1, int(all_s.get("played") or 1))
                points = int(row.get("points") or played)
                ppg = points / played

                tot_gf = float((all_s.get("goals") or {}).get("for") or played) / played
                tot_ga = float((all_s.get("goals") or {}).get("against") or played) / played

                hp = int(home_s.get("played") or 0)
                ap = int(away_s.get("played") or 0)
                hgf = (float((home_s.get("goals") or {}).get("for") or 0) / hp) if hp > 0 else (tot_gf * 1.12)
                hga = (float((home_s.get("goals") or {}).get("against") or 0) / hp) if hp > 0 else (tot_ga * 0.90)
                agf = (float((away_s.get("goals") or {}).get("for") or 0) / ap) if ap > 0 else (tot_gf * 0.88)
                aga = (float((away_s.get("goals") or {}).get("against") or 0) / ap) if ap > 0 else (tot_ga * 1.10)

                tid = f"{league_id}_apif_{rid}"
                pos_by_team[tid] = int(row.get("rank") or 10)
                base_elo = LEAGUE_BASELINE_DEFAULTS.get(league_id, (1650.0, 1.5, 1.0, 1.0, 1.3))[0]
                # Center Elo around league strength so cross-league ratings stay realistic
                est_elo = round(max(1420.0, min(2020.0, (base_elo - 160.0) + ppg * 155.0)), 1)
                form = (row.get("form") or "WDLWD").replace(",", "")[-5:] or "WDLWD"
                name = t.get("name", f"Team {rid}")
                r_hgf = round(max(0.3, min(3.8, hgf)), 2)
                r_hga = round(max(0.3, min(3.5, hga)), 2)
                r_agf = round(max(0.3, min(3.5, agf)), 2)
                r_aga = round(max(0.3, min(3.8, aga)), 2)
                teams_by_id[tid] = {
                    "id": tid,
                    "name": name,
                    "shortName": "".join(c for c in name if c.isalpha())[:3].upper() or "CLB",
                    "leagueId": league_id,
                    "eloRating": est_elo,
                    "homeGf": r_hgf,
                    "homeGa": r_hga,
                    "awayGf": r_agf,
                    "awayGa": r_aga,
                    "matchesPlayed": played,
                    "tacticalStyle": infer_tactical_style(r_hgf, r_hga, r_agf, r_aga, est_elo, base_elo),
                    "formLast5": form,
                }
            time.sleep(APIF_CALL_SLEEP_SECONDS)
        except Exception as exc:
            print(f"[WARN] API-Football standings {api_id} ({league_id}) skipped: {exc}")
            time.sleep(APIF_CALL_SLEEP_SECONDS)


def main():
    now_utc = datetime.now(timezone.utc)
    fd_key = os.environ.get("FOOTBALL_DATA_API_KEY", "").strip()
    apif_key = os.environ.get("API_FOOTBALL_KEY", "").strip()
    odds_key = os.environ.get("THE_ODDS_API_KEY", "").strip()

    prev = load_previous_feed()
    prev_meta = prev.get("meta", {}) if isinstance(prev.get("meta"), dict) else {}
    prev_teams = {t["id"]: t for t in prev.get("teams", []) if isinstance(t, dict) and "id" in t}
    prev_fixtures = {f["id"]: f for f in prev.get("fixtures", []) if isinstance(f, dict) and "id" in f}

    # Retain recent finished results from previous runs (last 7 days) so auto-settle never misses a match
    retention_cutoff = now_utc - timedelta(days=RECENT_RESULTS_RETENTION_DAYS)
    recent_results_by_id: dict[str, dict] = {}
    for r in prev.get("recentResults", []):
        if not isinstance(r, dict) or "fixtureId" not in r:
            continue
        rdt = parse_iso_utc(r.get("utcDate", ""))
        if rdt is None or rdt >= retention_cutoff:
            recent_results_by_id[r["fixtureId"]] = r

    # Seed teams_by_id with cached API-Football team ratings so rotating standings persist across runs
    teams_by_id: dict[str, dict] = {
        tid: t for tid, t in prev_teams.items() if "_apif_" in tid
    }
    fixtures_by_id: dict[str, dict] = {}
    last_played_by_team: dict[str, datetime] = {}
    pos_by_team: dict[str, int] = {
        k: int(v) for k, v in (prev_meta.get("teamPositions") or {}).items()
    }
    table_size_by_league: dict[str, int] = {
        k: int(v) for k, v in (prev_meta.get("tableSizes") or {}).items()
    }

    league_baselines: dict[str, dict] = {
        k: dict(v)
        for k, v in (prev.get("leagueBaselines") or {}).items()
        if isinstance(v, dict)
    }
    processed_elo_ids: list[str] = list(prev_meta.get("processedEloFixtureIds") or [])

    fd_calls = 0
    apif_state: dict = {"calls": 0, "remaining": None}
    prev_gen_dt = parse_iso_utc(prev.get("generatedAtUtc", ""))
    same_month = (
        prev_gen_dt is not None
        and prev_gen_dt.year == now_utc.year
        and prev_gen_dt.month == now_utc.month
    )
    odds_state: dict = {
        "calls": 0,
        "remaining": prev_meta.get("oddsApiRemaining") if same_month else None,
    }
    fd_synced_leagues: set[str] = set()
    apif_fixture_dates_ok = 0

    # -----------------------------------------------------------------------
    # 1. football-data.org (10 flagship leagues: standings + finished + scheduled)
    # -----------------------------------------------------------------------
    if fd_key:
        headers = {"X-Auth-Token": fd_key}
        for idx, (code, league_id) in enumerate(FOOTBALL_DATA_LEAGUES):
            try:
                standings = http_get_json(
                    f"https://api.football-data.org/v4/competitions/{code}/standings",
                    headers,
                )
                fd_calls += 1
                tables = {s.get("type"): s.get("table", []) for s in standings.get("standings", [])}
                total_table = tables.get("TOTAL", [])
                table_size = len(total_table)
                table_size_by_league[league_id] = table_size

                home_map = {
                    r["team"]["id"]: (
                        r.get("goalsFor", 1) / max(1, r.get("playedGames", 1)),
                        r.get("goalsAgainst", 1) / max(1, r.get("playedGames", 1)),
                    )
                    for r in tables.get("HOME", [])
                }
                away_map = {
                    r["team"]["id"]: (
                        r.get("goalsFor", 1) / max(1, r.get("playedGames", 1)),
                        r.get("goalsAgainst", 1) / max(1, r.get("playedGames", 1)),
                    )
                    for r in tables.get("AWAY", [])
                }
                for row in total_table:
                    t = row["team"]
                    rid = t["id"]
                    played = max(1, row.get("playedGames", 1))
                    ppg = row.get("points", played) / played
                    tot_gf = row.get("goalsFor", played) / played
                    tot_ga = row.get("goalsAgainst", played) / played
                    hgf, hga = home_map.get(rid, (tot_gf * 1.12, tot_ga * 0.90))
                    agf, aga = away_map.get(rid, (tot_gf * 0.88, tot_ga * 1.10))
                    tid = f"{league_id}_fd_{rid}"
                    pos_by_team[tid] = row.get("position", 10)
                    base_elo = LEAGUE_BASELINE_DEFAULTS.get(league_id, (1700.0, 1.5, 1.0, 1.1, 1.3))[0]
                    est_elo = round(max(1450.0, min(2020.0, (base_elo - 160.0) + ppg * 155.0)), 1)
                    r_hgf = round(max(0.3, min(3.8, hgf)), 2)
                    r_hga = round(max(0.3, min(3.5, hga)), 2)
                    r_agf = round(max(0.3, min(3.5, agf)), 2)
                    r_aga = round(max(0.3, min(3.8, aga)), 2)
                    teams_by_id[tid] = {
                        "id": tid,
                        "name": t.get("name", f"Team {rid}"),
                        "shortName": (t.get("tla") or t.get("name", "CLB")[:3]).upper(),
                        "leagueId": league_id,
                        "eloRating": est_elo,
                        "homeGf": r_hgf,
                        "homeGa": r_hga,
                        "awayGf": r_agf,
                        "awayGa": r_aga,
                        "matchesPlayed": played,
                        "tacticalStyle": infer_tactical_style(r_hgf, r_hga, r_agf, r_aga, est_elo, base_elo),
                        "formLast5": (row.get("form") or "WDLWD").replace(",", "")[-5:],
                    }

                finished = http_get_json(
                    f"https://api.football-data.org/v4/competitions/{code}/matches?status=FINISHED",
                    headers,
                )
                fd_calls += 1
                all_finished_matches = finished.get("matches", [])
                fd_baseline = enrich_league_teams_from_finished_matches(
                    league_id=league_id,
                    finished_matches=all_finished_matches,
                    teams_by_id=teams_by_id,
                    now_utc=now_utc,
                )
                if fd_baseline:
                    league_baselines[league_id] = fd_baseline
                for fm in all_finished_matches[-30:]:
                    fdt = parse_iso_utc(fm.get("utcDate", ""))
                    if fdt:
                        for side in ("homeTeam", "awayTeam"):
                            tid = f"{league_id}_fd_{fm[side]['id']}"
                            if tid not in last_played_by_team or fdt > last_played_by_team[tid]:
                                last_played_by_team[tid] = fdt
                    ft = fm.get("score", {}).get("fullTime", {})
                    hg = ft.get("home")
                    ag = ft.get("away")
                    if hg is not None and ag is not None:
                        rfid = f"fd_{code}_{fm['id']}"
                        recent_results_by_id[rfid] = {
                            "fixtureId": rfid,
                            "leagueId": league_id,
                            "homeTeamName": fm.get("homeTeam", {}).get("name", ""),
                            "awayTeamName": fm.get("awayTeam", {}).get("name", ""),
                            "homeGoals": int(hg),
                            "awayGoals": int(ag),
                            "utcDate": fm.get("utcDate", ""),
                        }

                matches = http_get_json(
                    f"https://api.football-data.org/v4/competitions/{code}/matches?status=SCHEDULED",
                    headers,
                )
                fd_calls += 1
                scheduled_list = matches.get("matches", [])[:MAX_FIXTURES_PER_LEAGUE]
                team_sched_dates: dict[str, list[datetime]] = {}
                for m in scheduled_list:
                    mdt = parse_iso_utc(m.get("utcDate", ""))
                    if not mdt:
                        continue
                    for side in ("homeTeam", "awayTeam"):
                        tid = f"{league_id}_fd_{m[side]['id']}"
                        team_sched_dates.setdefault(tid, []).append(mdt)

                for m in scheduled_list:
                    hid = f"{league_id}_fd_{m['homeTeam']['id']}"
                    aid = f"{league_id}_fd_{m['awayTeam']['id']}"
                    if hid not in teams_by_id or aid not in teams_by_id:
                        continue
                    mdt = parse_iso_utc(m.get("utcDate", ""))
                    h_rest = compute_rest_days(hid, mdt, last_played_by_team)
                    a_rest = compute_rest_days(aid, mdt, last_played_by_team)

                    h_sandwich = bool(mdt and any(1 <= (d - mdt).days <= 4 for d in team_sched_dates.get(hid, [])))
                    a_sandwich = bool(mdt and any(1 <= (d - mdt).days <= 4 for d in team_sched_dates.get(aid, [])))

                    h_name = teams_by_id[hid]["name"]
                    a_name = teams_by_id[aid]["name"]
                    stakes = infer_stakes(h_name, a_name, pos_by_team.get(hid), pos_by_team.get(aid), table_size)

                    elo_diff = teams_by_id[hid]["eloRating"] - teams_by_id[aid]["eloRating"]
                    h2h = "HOME_EDGE" if elo_diff >= 120 else ("AWAY_EDGE" if elo_diff <= -120 else "BALANCED")

                    fid = f"fd_{code}_{m['id']}"
                    prev_f = prev_fixtures.get(fid, {})
                    fixtures_by_id[fid] = {
                        "id": fid,
                        "leagueId": league_id,
                        "homeTeamId": hid,
                        "awayTeamId": aid,
                        "utcDate": m.get("utcDate", ""),
                        "matchdayLabel": f"{code} • MD {m.get('matchday', '')}".strip(),
                        **merge_prev_odds(prev_f),
                        "stakesName": stakes,
                        "homeRestDays": h_rest,
                        "awayRestDays": a_rest,
                        "homeFixtureSandwich": h_sandwich,
                        "awayFixtureSandwich": a_sandwich,
                        "awayLongTravel": league_id in CONTINENTAL_LEAGUES,
                        "h2hTrendName": h2h,
                        "strictReferee": stakes == "DERBY_RIVALRY",
                        **empty_injury_flags(),
                        "researchNote": f"Auto factors: Rest {h_rest}d vs {a_rest}d • {stakes.replace('_', ' ').title()}",
                    }
                fd_synced_leagues.add(league_id)
                if idx < len(FOOTBALL_DATA_LEAGUES) - 1:
                    time.sleep(FD_BATCH_SLEEP_SECONDS)
            except Exception as exc:
                print(f"[WARN] football-data.org {code} skipped: {exc}")
                time.sleep(FD_BATCH_SLEEP_SECONDS)

        # Carry forward non-expired fixtures/teams for any FD league that temporarily failed
        fd_failed_leagues = {lid for _, lid in FOOTBALL_DATA_LEAGUES} - fd_synced_leagues
        if fd_failed_leagues:
            for fid, pf in prev_fixtures.items():
                if pf.get("leagueId") in fd_failed_leagues:
                    pdt = parse_iso_utc(pf.get("utcDate", ""))
                    if pdt is None or pdt >= now_utc - timedelta(hours=2):
                        fixtures_by_id[fid] = pf
                        for tid in (pf.get("homeTeamId"), pf.get("awayTeamId")):
                            if tid and tid in prev_teams:
                                teams_by_id.setdefault(tid, prev_teams[tid])

    # -----------------------------------------------------------------------
    # 2. API-Football (date-based global batch across ALL 35 remaining leagues
    #    + global injuries for ALL 45 leagues + rotating standings)
    # -----------------------------------------------------------------------
    apif_rotation_cursor = int(prev_meta.get("apifStandingsCursor", 0) or 0)
    if apif_key:
        headers = {"x-apisports-key": apif_key}
        # Only pull the 35 non-FD leagues when football-data.org is active; otherwise cover all 45
        target_apif_leagues = dict(API_FOOTBALL_PRIMARY_LEAGUES)
        if not fd_key:
            target_apif_leagues.update(API_FOOTBALL_FD_FALLBACK_LEAGUES)

        # 2a. Global fixtures by date: yesterday (for auto-settle & rest days) + next 7 days (8 calls total!)
        apif_raw_upcoming: list[tuple[str, int, dict]] = []
        dates_to_fetch = [
            (now_utc + timedelta(days=offset)).strftime("%Y-%m-%d")
            for offset in range(-1, APIF_UPCOMING_DAYS)
        ]

        for d_idx, date_str in enumerate(dates_to_fetch):
            if apif_state["remaining"] is not None and apif_state["remaining"] <= 2:
                print("[WARN] API-Football daily quota nearly exhausted; stopping fixture date scan.")
                break
            try:
                resp, rheaders = http_get_json_with_headers(
                    f"https://v3.football.api-sports.io/fixtures?date={date_str}",
                    headers,
                )
                apif_state["calls"] += 1
                rem = parse_int_header(rheaders, "x-ratelimit-requests-remaining")
                if rem is not None:
                    apif_state["remaining"] = rem
                err = extract_apif_error(resp)
                if err:
                    print(f"[WARN] API-Football fixtures date={date_str} error: {err}")
                    time.sleep(APIF_CALL_SLEEP_SECONDS)
                    continue

                for item in resp.get("response", []):
                    lg = item.get("league", {})
                    api_id = lg.get("id")
                    league_id = target_apif_leagues.get(api_id)
                    if not league_id:
                        continue
                    fx = item.get("fixture", {})
                    status_short = (fx.get("status") or {}).get("short", "")
                    goals = item.get("goals") or {}
                    teams_obj = item.get("teams") or {}
                    home = teams_obj.get("home") or {}
                    away = teams_obj.get("away") or {}
                    if not home.get("id") or not away.get("id"):
                        continue

                    hid = f"{league_id}_apif_{home['id']}"
                    aid = f"{league_id}_apif_{away['id']}"
                    fdt = parse_iso_utc(fx.get("date", ""))

                    if status_short in ("FT", "AET", "PEN"):
                        if fdt:
                            for tid in (hid, aid):
                                if tid not in last_played_by_team or fdt > last_played_by_team[tid]:
                                    last_played_by_team[tid] = fdt
                        hg, ag = goals.get("home"), goals.get("away")
                        if hg is not None and ag is not None:
                            rfid = f"apif_{api_id}_{fx['id']}"
                            recent_results_by_id[rfid] = {
                                "fixtureId": rfid,
                                "leagueId": league_id,
                                "homeTeamName": home.get("name", ""),
                                "awayTeamName": away.get("name", ""),
                                "homeGoals": int(hg),
                                "awayGoals": int(ag),
                                "utcDate": fx.get("date", ""),
                            }
                    elif status_short in ("NS", "TBD"):
                        apif_raw_upcoming.append((league_id, api_id, item))

                apif_fixture_dates_ok += 1
                if d_idx < len(dates_to_fetch) - 1:
                    time.sleep(APIF_CALL_SLEEP_SECONDS)
            except Exception as exc:
                print(f"[WARN] API-Football date={date_str} skipped: {exc}")
                time.sleep(APIF_CALL_SLEEP_SECONDS)

        # 2b. Rotating standings refresh (~6 leagues per run -> all 35 leagues updated every ~2-3 days)
        ordered_apif_leagues = list(target_apif_leagues.items())
        if ordered_apif_leagues:
            start_i = apif_rotation_cursor % len(ordered_apif_leagues)
            batch = [
                ordered_apif_leagues[(start_i + k) % len(ordered_apif_leagues)]
                for k in range(min(APIF_STANDINGS_BATCH_SIZE, len(ordered_apif_leagues)))
            ]
            fetch_apif_standings_batch(
                apif_key=apif_key,
                headers=headers,
                league_entries=batch,
                now_utc=now_utc,
                teams_by_id=teams_by_id,
                pos_by_team=pos_by_team,
                table_size_by_league=table_size_by_league,
                apif_state=apif_state,
            )
            apif_rotation_cursor = (start_i + len(batch)) % len(ordered_apif_leagues)

        # Build API-Football upcoming fixtures (capped per league, sorted chronologically)
        apif_raw_upcoming.sort(key=lambda x: x[2].get("fixture", {}).get("date", ""))
        apif_per_league_counts: dict[str, int] = {}
        apif_team_sched_dates: dict[str, list[datetime]] = {}
        selected_apif_upcoming: list[tuple[str, int, dict]] = []

        for league_id, api_id, item in apif_raw_upcoming:
            cnt = apif_per_league_counts.get(league_id, 0)
            if cnt >= MAX_FIXTURES_PER_LEAGUE:
                continue
            apif_per_league_counts[league_id] = cnt + 1
            selected_apif_upcoming.append((league_id, api_id, item))
            mdt = parse_iso_utc(item.get("fixture", {}).get("date", ""))
            if mdt:
                for side in ("home", "away"):
                    tid = f"{league_id}_apif_{item['teams'][side]['id']}"
                    apif_team_sched_dates.setdefault(tid, []).append(mdt)

        for league_id, api_id, item in selected_apif_upcoming:
            fx = item["fixture"]
            lg = item["league"]
            home = item["teams"]["home"]
            away = item["teams"]["away"]
            hid = f"{league_id}_apif_{home['id']}"
            aid = f"{league_id}_apif_{away['id']}"

            teams_by_id.setdefault(hid, default_team_profile(hid, home["name"], league_id))
            teams_by_id.setdefault(aid, default_team_profile(aid, away["name"], league_id))

            mdt = parse_iso_utc(fx.get("date", ""))
            h_rest = compute_rest_days(hid, mdt, last_played_by_team)
            a_rest = compute_rest_days(aid, mdt, last_played_by_team)
            h_sandwich = bool(mdt and any(1 <= (d - mdt).days <= 4 for d in apif_team_sched_dates.get(hid, [])))
            a_sandwich = bool(mdt and any(1 <= (d - mdt).days <= 4 for d in apif_team_sched_dates.get(aid, [])))

            table_size = table_size_by_league.get(league_id, 0)
            stakes = infer_stakes(home["name"], away["name"], pos_by_team.get(hid), pos_by_team.get(aid), table_size)
            elo_diff = teams_by_id[hid]["eloRating"] - teams_by_id[aid]["eloRating"]
            h2h = "HOME_EDGE" if elo_diff >= 120 else ("AWAY_EDGE" if elo_diff <= -120 else "BALANCED")

            fid = f"apif_{api_id}_{fx['id']}"
            prev_f = prev_fixtures.get(fid, {})
            fixtures_by_id[fid] = {
                "id": fid,
                "leagueId": league_id,
                "homeTeamId": hid,
                "awayTeamId": aid,
                "utcDate": fx.get("date", ""),
                "matchdayLabel": lg.get("round", "Live Fixture"),
                **merge_prev_odds(prev_f),
                "stakesName": stakes,
                "homeRestDays": h_rest,
                "awayRestDays": a_rest,
                "homeFixtureSandwich": h_sandwich,
                "awayFixtureSandwich": a_sandwich,
                "awayLongTravel": league_id in CONTINENTAL_LEAGUES,
                "h2hTrendName": h2h,
                "strictReferee": stakes == "DERBY_RIVALRY",
                **empty_injury_flags(),
                "researchNote": f"Auto factors: Rest {h_rest}d vs {a_rest}d • {stakes.replace('_', ' ').title()}",
            }

        # If all API-Football date scans failed/errored, preserve non-expired previous API-Football fixtures
        if apif_fixture_dates_ok == 0:
            for fid, pf in prev_fixtures.items():
                if fid.startswith("apif_"):
                    pdt = parse_iso_utc(pf.get("utcDate", ""))
                    if pdt is None or pdt >= now_utc - timedelta(hours=2):
                        fixtures_by_id.setdefault(fid, pf)
                        for tid in (pf.get("homeTeamId"), pf.get("awayTeamId")):
                            if tid and tid in prev_teams:
                                teams_by_id.setdefault(tid, prev_teams[tid])

        # 2c. Global date-based injuries for today & tomorrow (2 calls total, covers ALL 45 leagues!)
        all_known_apif_ids = set(API_FOOTBALL_PRIMARY_LEAGUES.keys()) | set(API_FOOTBALL_FD_FALLBACK_LEAGUES.keys())
        injury_dates = [
            now_utc.strftime("%Y-%m-%d"),
            (now_utc + timedelta(days=1)).strftime("%Y-%m-%d"),
        ]
        if fixtures_by_id and (apif_state["remaining"] is None or apif_state["remaining"] > APIF_MIN_REMAINING_FOR_EXTRAS):
            # Build fast lookup maps for both exact API-Football fixture IDs and normalized team names (for FD fixtures)
            apif_fx_lookup: dict[int, dict] = {}
            team_fixtures_list: list[tuple[str, dict, str, datetime | None]] = []
            for fx_entry in fixtures_by_id.values():
                fid = fx_entry["id"]
                if fid.startswith("apif_"):
                    try:
                        apif_fx_lookup[int(fid.split("_")[-1])] = fx_entry
                    except ValueError:
                        pass
                fdt = parse_iso_utc(fx_entry.get("utcDate", ""))
                h_norm = normalize_name(teams_by_id.get(fx_entry["homeTeamId"], {}).get("name", ""))
                a_norm = normalize_name(teams_by_id.get(fx_entry["awayTeamId"], {}).get("name", ""))
                if h_norm:
                    team_fixtures_list.append((h_norm, fx_entry, "home", fdt))
                if a_norm:
                    team_fixtures_list.append((a_norm, fx_entry, "away", fdt))

            # Collect injury entries per (fixture_id, side) so we aggregate real squad absence burden
            collected_injuries: dict[tuple[str, str], list[tuple[str, float, str]]] = {}

            for inj_date in injury_dates:
                if apif_state["remaining"] is not None and apif_state["remaining"] <= APIF_MIN_REMAINING_FOR_EXTRAS:
                    break
                inj_dt = parse_iso_utc(f"{inj_date}T12:00:00Z")
                try:
                    resp, rheaders = http_get_json_with_headers(
                        f"https://v3.football.api-sports.io/injuries?date={inj_date}",
                        headers,
                    )
                    apif_state["calls"] += 1
                    rem = parse_int_header(rheaders, "x-ratelimit-requests-remaining")
                    if rem is not None:
                        apif_state["remaining"] = rem
                    err = extract_apif_error(resp)
                    if err:
                        print(f"[WARN] API-Football injuries date={inj_date} error: {err}")
                        time.sleep(APIF_CALL_SLEEP_SECONDS)
                        continue

                    for item in resp.get("response", []):
                        lg_id = (item.get("league") or {}).get("id")
                        if lg_id not in all_known_apif_ids:
                            continue
                        player = item.get("player") or {}
                        p_type = (player.get("type") or "").lower()
                        p_reason = (player.get("reason") or "").lower()
                        is_missing = "missing" in p_type or "suspend" in p_reason or "red card" in p_reason
                        is_questionable = "questionable" in p_type or "doubt" in p_type
                        if not (is_missing or is_questionable):
                            continue
                        weight = 1.0 if is_missing else 0.5
                        pname = str(player.get("name") or "").strip()
                        pos = str(player.get("position") or "")
                        team_obj = item.get("team") or {}
                        team_api_id = team_obj.get("id")
                        team_norm = normalize_name(team_obj.get("name") or "")
                        fx_api_id = (item.get("fixture") or {}).get("id")

                        # Exact match for API-Football fixtures
                        matched_fx = apif_fx_lookup.get(fx_api_id) if fx_api_id is not None else None
                        if matched_fx is not None and team_api_id is not None:
                            if matched_fx["homeTeamId"].endswith(f"_{team_api_id}"):
                                collected_injuries.setdefault((matched_fx["id"], "home"), []).append((pname, weight, pos))
                            elif matched_fx["awayTeamId"].endswith(f"_{team_api_id}"):
                                collected_injuries.setdefault((matched_fx["id"], "away"), []).append((pname, weight, pos))
                            continue

                        # Fuzzy normalized team-name + ±1 day window fallback (covers football-data.org fixtures)
                        if team_norm and len(team_norm) >= 3:
                            for cand_norm, candidate_fx, side, fdt in team_fixtures_list:
                                if not (team_norm == cand_norm or team_norm in cand_norm or cand_norm in team_norm):
                                    continue
                                if inj_dt is not None and fdt is not None and abs((fdt - inj_dt).total_seconds()) > 36 * 3600:
                                    continue
                                collected_injuries.setdefault((candidate_fx["id"], side), []).append((pname, weight, pos))
                    time.sleep(APIF_CALL_SLEEP_SECONDS)
                except Exception as exc:
                    print(f"[WARN] API-Football injuries date={inj_date} skipped: {exc}")
                    time.sleep(APIF_CALL_SLEEP_SECONDS)

            for (fid, side), entries in collected_injuries.items():
                fx_entry = fixtures_by_id.get(fid)
                if fx_entry is not None:
                    apply_injury_burden(fx_entry, side, entries)

    # -----------------------------------------------------------------------
    # 3. The Odds API (all 34 mapped leagues, 1 credit/call via regions=eu,
    #    fixture-gated to 48h window + per-tier cooldown + quota safety guard)
    # -----------------------------------------------------------------------
    odds_last_fetched: dict[str, str] = dict(prev_meta.get("oddsLastFetchedUtc") or {})
    if odds_key and fixtures_by_id:
        lookahead_start = now_utc - timedelta(hours=2)
        lookahead_end = now_utc + timedelta(hours=ODDS_LOOKAHEAD_HOURS)

        active_leagues_48h: set[str] = set()
        for fx in fixtures_by_id.values():
            fdt = parse_iso_utc(fx.get("utcDate", ""))
            if fdt is None or (lookahead_start <= fdt <= lookahead_end):
                active_leagues_48h.add(fx["leagueId"])

        for sport_key, league_id, tier in ODDS_API_SPORTS:
            # Skip leagues without imminent fixtures (0 credits spent on off-season/non-matchdays)
            if league_id not in active_leagues_48h:
                continue

            # Respect monthly credit safety buffers
            rem_credits = odds_state["remaining"]
            if rem_credits is not None:
                if rem_credits <= ODDS_HARD_STOP_REMAINING:
                    print(f"[INFO] The Odds API hard buffer reached ({rem_credits} credits left); stopping.")
                    break
                if tier > 1 and rem_credits <= ODDS_TIER2_MIN_REMAINING:
                    continue

            # Respect per-tier refresh cooldowns
            cooldown_h = ODDS_TIER1_COOLDOWN_HOURS if tier == 1 else ODDS_TIER2_COOLDOWN_HOURS
            last_dt = parse_iso_utc(odds_last_fetched.get(league_id, ""))
            if last_dt is not None and (now_utc - last_dt) < timedelta(hours=cooldown_h):
                continue

            try:
                # regions=eu & markets=h2h -> strictly 1 credit per league call!
                events, rheaders = http_get_json_with_headers(
                    f"https://api.the-odds-api.com/v4/sports/{sport_key}/odds/"
                    f"?apiKey={odds_key}&regions=eu&markets=h2h&oddsFormat=decimal"
                )
                odds_state["calls"] += 1
                rem = parse_int_header(rheaders, "x-requests-remaining")
                if rem is not None:
                    odds_state["remaining"] = rem
                odds_last_fetched[league_id] = now_utc.isoformat()

                if not isinstance(events, list):
                    continue
                for ev in events:
                    h_norm = normalize_name(ev.get("home_team", ""))
                    a_norm = normalize_name(ev.get("away_team", ""))
                    if not h_norm or not a_norm:
                        continue
                    h_prices: list[tuple[float, float]] = []
                    d_prices: list[tuple[float, float]] = []
                    a_prices: list[tuple[float, float]] = []
                    for bm in ev.get("bookmakers", []):
                        bm_key = (bm.get("key") or "").lower()
                        bm_weight = SHARP_BOOKMAKER_WEIGHTS.get(bm_key, 1.0)
                        for mk in bm.get("markets", []):
                            if mk.get("key") != "h2h":
                                continue
                            for out in mk.get("outcomes", []):
                                on = normalize_name(out.get("name", ""))
                                price = out.get("price", 0.0)
                                if price <= 1.01:
                                    continue
                                if on == h_norm:
                                    h_prices.append((float(price), bm_weight))
                                elif on == a_norm:
                                    a_prices.append((float(price), bm_weight))
                                elif on == "draw":
                                    d_prices.append((float(price), bm_weight))
                    if not (h_prices and d_prices and a_prices):
                        continue
                    avg_h = weighted_harmonic_odds(h_prices)
                    avg_d = weighted_harmonic_odds(d_prices)
                    avg_a = weighted_harmonic_odds(a_prices)
                    for fx in fixtures_by_id.values():
                        if fx["leagueId"] != league_id:
                            continue
                        ht = normalize_name(teams_by_id.get(fx["homeTeamId"], {}).get("name", ""))
                        at = normalize_name(teams_by_id.get(fx["awayTeamId"], {}).get("name", ""))
                        if ht and at and (ht in h_norm or h_norm in ht) and (at in a_norm or a_norm in at):
                            fx["openingHomeOdds"] = fx.get("openingHomeOdds") or avg_h
                            fx["openingDrawOdds"] = fx.get("openingDrawOdds") or avg_d
                            fx["openingAwayOdds"] = fx.get("openingAwayOdds") or avg_a
                            fx["homeOdds"] = avg_h
                            fx["drawOdds"] = avg_d
                            fx["awayOdds"] = avg_a
            except Exception as exc:
                print(f"[WARN] The Odds API {sport_key} skipped: {exc}")

    # Apply incremental sequential goal-margin Elo to finished API-Football results
    processed_elo_ids = apply_incremental_apif_elo(recent_results_by_id, teams_by_id, processed_elo_ids)

    # Derive live seasonal league goal baselines for API-Football leagues with >= 10 standings teams
    apif_teams_by_lg: dict[str, list[dict]] = {}
    for tid, t in teams_by_id.items():
        if "_apif_" in tid and int(t.get("matchesPlayed", 0)) >= 6:
            apif_teams_by_lg.setdefault(t.get("leagueId", ""), []).append(t)
    for lid, lg_teams in apif_teams_by_lg.items():
        if lid in fd_synced_leagues or len(lg_teams) < 10:
            continue
        _, def_hgf, _, def_agf, _ = LEAGUE_BASELINE_DEFAULTS.get(lid, (1650.0, 1.52, 1.05, 1.08, 1.32))
        emp_h = sum(float(t.get("homeGf", def_hgf)) for t in lg_teams) / len(lg_teams)
        emp_a = sum(float(t.get("awayGf", def_agf)) for t in lg_teams) / len(lg_teams)
        w_emp = len(lg_teams)
        prior_t = 6.0
        league_baselines[lid] = {
            "avgHomeGoals": round((w_emp * emp_h + prior_t * def_hgf) / (w_emp + prior_t), 2),
            "avgAwayGoals": round((w_emp * emp_a + prior_t * def_agf) / (w_emp + prior_t), 2),
            "sampleMatches": sum(int(t.get("matchesPlayed", 0)) for t in lg_teams) // 2,
        }

    # Prune stale teams not referenced by any fixture or standings cache bloat (> 1,200 teams)
    active_team_ids = {
        tid
        for fx in fixtures_by_id.values()
        for tid in (fx["homeTeamId"], fx["awayTeamId"])
    }
    output_teams = []
    for tid, t in teams_by_id.items():
        if tid in active_team_ids or "_fd_" in tid or tid in pos_by_team:
            if not t.get("tacticalStyle"):
                base_elo = LEAGUE_BASELINE_DEFAULTS.get(t.get("leagueId", ""), (1650.0, 1.5, 1.0, 1.0, 1.3))[0]
                t["tacticalStyle"] = infer_tactical_style(
                    float(t.get("homeGf", 1.5)),
                    float(t.get("homeGa", 1.0)),
                    float(t.get("awayGf", 1.05)),
                    float(t.get("awayGa", 1.3)),
                    float(t.get("eloRating", base_elo)),
                    base_elo,
                )
            output_teams.append(t)

    OUT_FILE.parent.mkdir(parents=True, exist_ok=True)
    payload = {
        "generatedAtUtc": now_utc.isoformat(),
        "leagueBaselines": league_baselines,
        "teams": output_teams,
        "fixtures": list(fixtures_by_id.values()),
        "recentResults": list(recent_results_by_id.values()),
        "meta": {
            "leaguesConfigured": len(FOOTBALL_DATA_LEAGUES) + len(API_FOOTBALL_PRIMARY_LEAGUES),
            "apifStandingsCursor": apif_rotation_cursor,
            "oddsLastFetchedUtc": odds_last_fetched,
            "oddsApiRemaining": odds_state["remaining"],
            "apiFootballRemaining": apif_state["remaining"],
            "teamPositions": pos_by_team,
            "tableSizes": table_size_by_league,
            "processedEloFixtureIds": processed_elo_ids,
        },
    }
    OUT_FILE.write_text(json.dumps(payload, indent=2), encoding="utf-8")
    print(
        f"Wrote {len(payload['teams'])} teams, {len(payload['fixtures'])} fixtures, "
        f"and {len(payload['recentResults'])} recent results to {OUT_FILE} | "
        f"Calls: FD={fd_calls}, API-F={apif_state['calls']} (rem={apif_state['remaining']}), "
        f"Odds={odds_state['calls']} (rem={odds_state['remaining']})"
    )


if __name__ == "__main__":
    main()
