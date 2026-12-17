#!/usr/bin/env python3
"""
Betculator Shared Feed Builder (Free-Tier Multi-User Cache + Auto-Calculated Real-Life Factors)
Runs via GitHub Actions on a schedule so thousands of Betculator Android users download
ONE cached JSON file instead of hitting third-party sports APIs from user devices.

Automatically computes real-life match factors from live schedules, standings, and injuries:
  - homeRestDays / awayRestDays (from each team's last finished match date)
  - homeFixtureSandwich / awayFixtureSandwich (tight turnaround before next fixture)
  - stakesName (TITLE_RACE / RELEGATION_FIGHT / DERBY_RIVALRY / STANDARD from live table positions)
  - h2hTrendName (from head-to-head / form dominance)
  - homeStrikerOut / homePlaymakerOut / homeDefenderOrGkOut (from API-Football /v3/injuries)
"""

import json
import os
import time
import urllib.request
from datetime import datetime, timezone
from pathlib import Path

OUT_FILE = Path("feed/betculator_feed.json")

FOOTBALL_DATA_LEAGUES = [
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

API_FOOTBALL_LEAGUES = [
    (570, "gpl"),       # Ghana Premier League
    (12, "caf_cl"),     # CAF Champions League
    (332, "npfl"),      # Nigeria NPFL
    (288, "psl"),       # South Africa PSL
    (307, "saudi_pro"), # Saudi Pro League
]

ODDS_API_SPORTS = [
    ("soccer_epl", "epl"),
    ("soccer_spain_la_liga", "laliga"),
    ("soccer_italy_serie_a", "seriea"),
    ("soccer_germany_bundesliga", "bundesliga"),
    ("soccer_uefa_champs_league", "ucl"),
]

DERBY_PAIRS = [
    ("kotoko", "hearts"),
    ("arsenal", "chelsea"),
    ("arsenal", "tottenham"),
    ("manchester city", "manchester united"),
    ("barcelona", "real madrid"),
    ("inter", "milan"),
    ("bayern", "dortmund"),
    ("paris saint-germain", "marseille"),
    ("psv", "ajax"),
    ("sporting", "benfica"),
    ("celtic", "rangers"),
    ("al ahly", "zamalek"),
    ("pirates", "chiefs"),
    ("flamengo", "palmeiras"),
    ("hilal", "nassr"),
]


def http_get_json(url: str, headers: dict | None = None):
    req = urllib.request.Request(url, headers={"Accept": "application/json", **(headers or {})})
    with urllib.request.urlopen(req, timeout=15) as resp:
        return json.loads(resp.read().decode("utf-8"))


def load_previous_feed() -> dict:
    if OUT_FILE.exists():
        try:
            return json.loads(OUT_FILE.read_text(encoding="utf-8"))
        except Exception:
            pass
    return {"teams": [], "fixtures": []}


def normalize_name(name: str) -> str:
    return name.lower().replace(" fc", "").replace(" cf", "").replace(" sc", "").strip()


def parse_iso_utc(date_str: str) -> datetime | None:
    if not date_str:
        return None
    try:
        return datetime.fromisoformat(date_str.replace("Z", "+00:00"))
    except Exception:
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


def fetch_api_football_injuries(apif_key: str, fixture_api_id: int, home_api_id: int, away_api_id: int) -> dict:
    flags = {
        "homeStrikerOut": False,
        "homePlaymakerOut": False,
        "homeDefenderOrGkOut": False,
        "awayStrikerOut": False,
        "awayPlaymakerOut": False,
        "awayDefenderOrGkOut": False,
    }
    try:
        resp = http_get_json(
            f"https://v3.football.api-sports.io/injuries?fixture={fixture_api_id}",
            {"x-apisports-key": apif_key},
        )
        for item in resp.get("response", []):
            tid = item.get("team", {}).get("id")
            reason = (item.get("player", {}).get("type") or "").lower()
            if "missing" not in reason and "questionable" not in reason:
                continue
            # API-Football injury payload includes player name/reason; use position if present
            pos = (item.get("player", {}).get("position") or "").lower()
            prefix = "home" if tid == home_api_id else ("away" if tid == away_api_id else None)
            if not prefix:
                continue
            if "attack" in pos or "forward" in pos or "striker" in pos:
                flags[f"{prefix}StrikerOut"] = True
            elif "midfield" in pos:
                flags[f"{prefix}PlaymakerOut"] = True
            elif "defend" in pos or "goal" in pos:
                flags[f"{prefix}DefenderOrGkOut"] = True
    except Exception:
        pass
    return flags


def main():
    fd_key = os.environ.get("FOOTBALL_DATA_API_KEY", "").strip()
    apif_key = os.environ.get("API_FOOTBALL_KEY", "").strip()
    odds_key = os.environ.get("THE_ODDS_API_KEY", "").strip()

    prev = load_previous_feed()
    prev_fixtures = {f["id"]: f for f in prev.get("fixtures", []) if "id" in f}

    teams_by_id: dict[str, dict] = {}
    fixtures_by_id: dict[str, dict] = {}
    recent_results_by_id: dict[str, dict] = {}
    last_played_by_team: dict[str, datetime] = {}

    # 1. football-data.org (standings + recent finished dates + scheduled matches)
    if fd_key:
        headers = {"X-Auth-Token": fd_key}
        for code, league_id in FOOTBALL_DATA_LEAGUES:
            try:
                standings = http_get_json(
                    f"https://api.football-data.org/v4/competitions/{code}/standings",
                    headers,
                )
                tables = {s.get("type"): s.get("table", []) for s in standings.get("standings", [])}
                total_table = tables.get("TOTAL", [])
                table_size = len(total_table)
                pos_by_team: dict[str, int] = {}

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
                    teams_by_id[tid] = {
                        "id": tid,
                        "name": t.get("name", f"Team {rid}"),
                        "shortName": (t.get("tla") or t.get("name", "CLB")[:3]).upper(),
                        "leagueId": league_id,
                        "eloRating": round(max(1450.0, min(2020.0, 1580.0 + ppg * 165.0)), 1),
                        "homeGf": round(max(0.3, min(3.8, hgf)), 2),
                        "homeGa": round(max(0.3, min(3.5, hga)), 2),
                        "awayGf": round(max(0.3, min(3.5, agf)), 2),
                        "awayGa": round(max(0.3, min(3.8, aga)), 2),
                        "matchesPlayed": played,
                        "formLast5": (row.get("form") or "WDLWD").replace(",", "")[-5:],
                    }

                # Recent finished matches to compute REAL rest days per club AND auto-settle logs
                finished = http_get_json(
                    f"https://api.football-data.org/v4/competitions/{code}/matches?status=FINISHED",
                    headers,
                )
                for fm in finished.get("matches", [])[-30:]:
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
                scheduled_list = matches.get("matches", [])[:12]
                # Track next-match spacing to auto-detect fixture sandwiches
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
                        "homeOdds": prev_f.get("homeOdds"),
                        "drawOdds": prev_f.get("drawOdds"),
                        "awayOdds": prev_f.get("awayOdds"),
                        "openingHomeOdds": prev_f.get("openingHomeOdds"),
                        "openingDrawOdds": prev_f.get("openingDrawOdds"),
                        "openingAwayOdds": prev_f.get("openingAwayOdds"),
                        "stakesName": stakes,
                        "homeRestDays": h_rest,
                        "awayRestDays": a_rest,
                        "homeFixtureSandwich": h_sandwich,
                        "awayFixtureSandwich": a_sandwich,
                        "awayLongTravel": code == "CL",
                        "h2hTrendName": h2h,
                        "strictReferee": stakes == "DERBY_RIVALRY",
                        "researchNote": f"Auto factors: Rest {h_rest}d vs {a_rest}d • {stakes.replace('_', ' ').title()}",
                    }
                time.sleep(12.5)  # Respect 10 req/min free pace limit (3 calls per league)
            except Exception as exc:
                print(f"[WARN] football-data.org {code} skipped: {exc}")

    # 2. API-Football (Ghana PL, CAF CL, NPFL, PSL, Saudi Pro + Auto Injuries)
    if apif_key:
        headers = {"x-apisports-key": apif_key}
        injury_calls = 0
        for api_id, league_id in API_FOOTBALL_LEAGUES:
            try:
                data = http_get_json(
                    f"https://v3.football.api-sports.io/fixtures?league={api_id}&next=8",
                    headers,
                )
                for item in data.get("response", []):
                    fx = item["fixture"]
                    lg = item["league"]
                    home = item["teams"]["home"]
                    away = item["teams"]["away"]
                    hid = f"{league_id}_apif_{home['id']}"
                    aid = f"{league_id}_apif_{away['id']}"
                    for tid, tinfo in ((hid, home), (aid, away)):
                        teams_by_id.setdefault(
                            tid,
                            {
                                "id": tid,
                                "name": tinfo["name"],
                                "shortName": "".join(c for c in tinfo["name"] if c.isalpha())[:3].upper() or "CLB",
                                "leagueId": league_id,
                                "eloRating": 1570.0 if league_id in ("gpl", "npfl") else 1690.0,
                                "homeGf": 1.58,
                                "homeGa": 0.78,
                                "awayGf": 0.92,
                                "awayGa": 1.24,
                                "matchesPlayed": 14,
                                "formLast5": "WDWLD",
                            },
                        )

                    # Pull live injury flags for up to 15 upcoming fixtures per run to stay well under 100/day
                    inj_flags = {
                        "homeStrikerOut": False,
                        "homePlaymakerOut": False,
                        "homeDefenderOrGkOut": False,
                        "awayStrikerOut": False,
                        "awayPlaymakerOut": False,
                        "awayDefenderOrGkOut": False,
                    }
                    if injury_calls < 15:
                        inj_flags = fetch_api_football_injuries(apif_key, fx["id"], home["id"], away["id"])
                        injury_calls += 1

                    stakes = "DERBY_RIVALRY" if is_derby(home["name"], away["name"]) else "STANDARD"
                    fid = f"apif_{api_id}_{fx['id']}"
                    prev_f = prev_fixtures.get(fid, {})
                    fixtures_by_id[fid] = {
                        "id": fid,
                        "leagueId": league_id,
                        "homeTeamId": hid,
                        "awayTeamId": aid,
                        "utcDate": fx.get("date", ""),
                        "matchdayLabel": lg.get("round", "Live Fixture"),
                        "homeOdds": prev_f.get("homeOdds"),
                        "drawOdds": prev_f.get("drawOdds"),
                        "awayOdds": prev_f.get("awayOdds"),
                        "openingHomeOdds": prev_f.get("openingHomeOdds"),
                        "openingDrawOdds": prev_f.get("openingDrawOdds"),
                        "openingAwayOdds": prev_f.get("openingAwayOdds"),
                        "stakesName": stakes,
                        "homeRestDays": 6,
                        "awayRestDays": 6,
                        "awayLongTravel": league_id == "caf_cl",
                        "h2hTrendName": "BALANCED",
                        "strictReferee": stakes == "DERBY_RIVALRY",
                        **inj_flags,
                        "researchNote": "Auto-synced fixtures & injury checks via API-Football",
                    }
                # Fetch last 8 finished fixtures per API-Football league for auto-settle
                last_data = http_get_json(
                    f"https://v3.football.api-sports.io/fixtures?league={api_id}&last=8",
                    headers,
                )
                for item in last_data.get("response", []):
                    fx = item.get("fixture", {})
                    goals = item.get("goals", {})
                    hg = goals.get("home")
                    ag = goals.get("away")
                    status_short = fx.get("status", {}).get("short", "")
                    if hg is not None and ag is not None and status_short in ("FT", "AET", "PEN"):
                        rfid = f"apif_{api_id}_{fx['id']}"
                        recent_results_by_id[rfid] = {
                            "fixtureId": rfid,
                            "leagueId": league_id,
                            "homeTeamName": item.get("teams", {}).get("home", {}).get("name", ""),
                            "awayTeamName": item.get("teams", {}).get("away", {}).get("name", ""),
                            "homeGoals": int(hg),
                            "awayGoals": int(ag),
                            "utcDate": fx.get("date", ""),
                        }
            except Exception as exc:
                print(f"[WARN] API-Football {api_id} skipped: {exc}")

    # 3. The Odds API (Attach pre-match 1X2 odds & preserve opening lines for CLV!)
    if odds_key and fixtures_by_id:
        for sport_key, _ in ODDS_API_SPORTS:
            try:
                events = http_get_json(
                    f"https://api.the-odds-api.com/v4/sports/{sport_key}/odds/"
                    f"?apiKey={odds_key}&regions=eu,uk&markets=h2h&oddsFormat=decimal"
                )
                for ev in events:
                    h_norm = normalize_name(ev.get("home_team", ""))
                    a_norm = normalize_name(ev.get("away_team", ""))
                    h_prices, d_prices, a_prices = [], [], []
                    for bm in ev.get("bookmakers", []):
                        for mk in bm.get("markets", []):
                            if mk.get("key") != "h2h":
                                continue
                            for out in mk.get("outcomes", []):
                                on = normalize_name(out.get("name", ""))
                                price = out.get("price", 0.0)
                                if on == h_norm:
                                    h_prices.append(price)
                                elif on == a_norm:
                                    a_prices.append(price)
                                elif on == "draw":
                                    d_prices.append(price)
                    if not (h_prices and d_prices and a_prices):
                        continue
                    avg_h = round(sum(h_prices) / len(h_prices), 2)
                    avg_d = round(sum(d_prices) / len(d_prices), 2)
                    avg_a = round(sum(a_prices) / len(a_prices), 2)
                    for fx in fixtures_by_id.values():
                        ht = normalize_name(teams_by_id.get(fx["homeTeamId"], {}).get("name", ""))
                        at = normalize_name(teams_by_id.get(fx["awayTeamId"], {}).get("name", ""))
                        if (ht in h_norm or h_norm in ht) and (at in a_norm or a_norm in at):
                            fx["openingHomeOdds"] = fx.get("openingHomeOdds") or avg_h
                            fx["openingDrawOdds"] = fx.get("openingDrawOdds") or avg_d
                            fx["openingAwayOdds"] = fx.get("openingAwayOdds") or avg_a
                            fx["homeOdds"] = avg_h
                            fx["drawOdds"] = avg_d
                            fx["awayOdds"] = avg_a
            except Exception as exc:
                print(f"[WARN] The Odds API {sport_key} skipped: {exc}")

    OUT_FILE.parent.mkdir(parents=True, exist_ok=True)
    payload = {
        "generatedAtUtc": datetime.now(timezone.utc).isoformat(),
        "teams": list(teams_by_id.values()),
        "fixtures": list(fixtures_by_id.values()),
        "recentResults": list(recent_results_by_id.values()),
    }
    OUT_FILE.write_text(json.dumps(payload, indent=2), encoding="utf-8")
    print(
        f"Wrote {len(payload['teams'])} teams, {len(payload['fixtures'])} fixtures, "
        f"and {len(payload['recentResults'])} recent results to {OUT_FILE}"
    )


if __name__ == "__main__":
    main()
