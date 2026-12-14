"""Map Sofascore football payloads to the Java repositories' CSV schemas."""

import csv
import gzip
import math
import re
from collections import Counter, defaultdict
from datetime import date, datetime, timezone
from pathlib import Path


COMPETITIONS = {17: "Premier League", 8: "La Liga", 23: "Serie A", 35: "Bundesliga",
                34: "Ligue 1", 7: "Champions League"}
SEASON_FIELDS = {
    "goals": "goals", "assists": "assists", "yellow_cards": "yellowCards", "red_cards": "redCards",
    "pens_scored": "penaltyGoals", "pens_taken": "penaltiesTaken", "shots": "totalShots",
    "shots_on_target": "shotsOnTarget", "shots_in_box": "shotsFromInsideTheBox", "xg": "expectedGoals",
    "headed_goals": "headedGoals", "key_passes": "keyPasses", "xa": "expectedAssists", "passes": "totalPasses",
    "passes_completed": "accuratePasses", "crosses": "totalCross", "crosses_completed": "accurateCrosses",
    "dribbles": "totalContest", "dribbles_completed": "successfulDribbles", "touches_in_box": "touchesInOppBox",
    "aerials_won": "aerialDuelsWon", "aerial_win_pct": "aerialDuelsWonPercentage",
    "tackles": "tackles", "tackles_won": "tacklesWon", "interceptions": "interceptions",
    "fouls_committed": "fouls", "offsides": "offsides", "dispossessed": "dispossessed",
}
FIELDS = ("minutesPlayed", "appearances", "matchesStarted", *SEASON_FIELDS.values())
RATIOS = {
    "conversion_pct": ("np_goals", "np_shots"), "on_target_pct": ("shots_on_target", "shots"),
    "pass_completion_pct": ("passes_completed", "passes"), "cross_completion_pct": ("crosses_completed", "crosses"),
    "dribble_success_pct": ("dribbles_completed", "dribbles"), "tackle_win_pct": ("tackles_won", "tackles"),
}
ROLES = {"ST": "Striker", "CF": "Striker", "AM": "Attacking Mid", "CAM": "Attacking Mid",
         "LW": "Winger", "RW": "Winger"}
SITUATIONS = {"regular": "OPEN_PLAY", "assisted": "ASSISTED", "fast-break": "FAST_BREAK",
              "set-piece": "SET_PIECE", "throw-in-set-piece": "SET_PIECE", "corner": "CORNER",
              "free-kick": "FREE_KICK", "penalty": "PENALTY"}
BODY_PARTS = {"left-foot": "LEFT_FOOT", "right-foot": "RIGHT_FOOT", "head": "HEAD"}
OUTCOMES = {"goal": "GOAL", "save": "SAVED", "block": "BLOCKED", "blocked-off-line": "BLOCKED",
            "miss": "OFF_TARGET", "post": "OFF_TARGET"}
MATCH_COLS = ("match_id source competition season_start date home away home_score away_score "
              "home_team_id away_team_id").split()
SHOT_COLS = ("shot_id match_id source competition season_start date team opponent is_home sofascore_player_id player "
             "period minute x_m y_m distance_m angle_deg body_part situation outcome provider_xg xg_v2 "
             "xg_on_target added_time time_seconds raw_x raw_y raw_shot_type raw_situation").split()
APP_COLS = ("sofascore_player_id competition season_start date game_id opponent result started minutes goals assists "
            "yellow_cards red_cards shots np_xg xa team_id").split()
SEASON_COLS = ("sofascore_player_id player club competition season_start season_label role main_position age "
               "height_cm apps starts minutes market_value_eur qualified stats_level event_minutes").split()
TEAM_STAT_COLS = "match_id period group key name home away home_value away_value home_total away_total".split()
PROFILE_COLS = "sofascore_player_id player team_id position detailed_positions height_cm birth_date".split()
HISTORY_COLS = "sofascore_player_id tournament_id tournament season_id season".split()
ROSTER_COLS = "team_id sofascore_player_id player position".split()
ESTIMATE_COLS = ("sofascore_player_id competition season_start finishing_skill finishing_lo80 finishing_hi80 "
                 "est_np_xg est_xa").split()
TEMPLATE = Path(__file__).resolve().parents[2] / "src/main/resources/data/stat_definitions.csv"


def season_year(season):
    year = season["year"].strip()
    match = re.fullmatch(r"(\d{2}|\d{4})[/-](\d{2}|\d{4})", year)
    if match:
        first, second = map(int, match.groups())
        if (first + 1) % 100 == second % 100:
            if len(match[1]) == 4:
                return first
            current = datetime.now(timezone.utc).year
            candidate = (current // 100) * 100 + first
            return candidate if candidate <= current + 1 else candidate - 100
    if re.fullmatch(r"\d{4}", year):
        return int(year)
    return None


def utc_date(timestamp):
    return datetime.fromtimestamp(timestamp, timezone.utc).date()


def player_profile_row(pid, profile):
    dob = profile.get("dateOfBirthTimestamp")
    return dict(sofascore_player_id=pid, player=profile["name"], team_id=(profile.get("team") or {}).get("id"),
                position=profile.get("position"), detailed_positions=" ".join(profile.get("positionsDetailed") or []),
                height_cm=profile.get("height"), birth_date=utc_date(dob) if dob is not None else None)


def match_row(event, tournament_id, year):
    return dict(match_id=event["id"], source="sofascore", competition=COMPETITIONS[tournament_id],
                season_start=year, date=utc_date(event["startTimestamp"]), home=event["homeTeam"]["name"],
                away=event["awayTeam"]["name"], home_score=event.get("homeScore", {}).get("current"),
                away_score=event.get("awayScore", {}).get("current"), home_team_id=event["homeTeam"]["id"],
                away_team_id=event["awayTeam"]["id"])


def shot_rows(payload, match):
    rows = {}
    for raw in payload["shotmap"]:
        if (raw.get("goalType") in ("own", "own-goal") or raw["time"] > 120 or raw.get("period") == 5
                or raw.get("situation") in ("penalty-shootout", "penalty-shoot-out")):
            continue
        coords = raw["playerCoordinates"]
        if not (0 <= coords["x"] <= 100 and 0 <= coords["y"] <= 100):
            raise ValueError(f"Shot {raw['id']} is outside the Sofascore pitch")
        distance_x = 1.05 * coords["x"]
        y = 0.68 * coords["y"]
        distance_y = y - 34
        angle = math.degrees(math.atan2(7.32 * distance_x, distance_x ** 2 + distance_y ** 2 - 3.66 ** 2))
        home = raw["isHome"]
        player = raw.get("player") or {}
        minute = raw["time"]
        period = 1 + sum(minute > end for end in (45, 90, 105))
        situation = "PENALTY" if raw.get("goalType") == "penalty" else SITUATIONS.get(raw.get("situation"), "OTHER")
        row = dict(shot_id=raw["id"], match_id=match["match_id"], source=match["source"],
                   competition=match["competition"], season_start=match["season_start"], date=match["date"],
                   team=match["home" if home else "away"], opponent=match["away" if home else "home"], is_home=home,
                   sofascore_player_id=player.get("id"), player=player.get("name") or "Unknown player",
                   period=period, minute=minute, x_m=round(105 - distance_x, 4),
                   y_m=round(y, 4), distance_m=round(math.hypot(distance_x, distance_y), 4), angle_deg=round(angle, 4),
                   body_part=BODY_PARTS.get(raw.get("bodyPart"), "OTHER"), situation=situation,
                   outcome=OUTCOMES.get(raw["shotType"], "OTHER"), provider_xg=raw.get("xg"), xg_on_target=raw.get("xgot"),
                   added_time=raw.get("addedTime"), time_seconds=raw.get("timeSeconds"),
                   raw_x=coords["x"], raw_y=coords["y"], raw_shot_type=raw["shotType"],
                   raw_situation=raw.get("situation"))
        rows[row["shot_id"]] = row
    return list(rows.values())


def appearance_rows(lineups, shots, match, event):
    shots_by_player = defaultdict(list)
    for shot in shots or []:
        shots_by_player[shot["sofascore_player_id"]].append(shot)
    rows = []
    for side, other in (("home", "away"), ("away", "home")):
        score = (match[f"{side}_score"], match[f"{other}_score"])
        result = f"{score[0]}-{score[1]}" if None not in score else ""
        for entry in lineups[side]["players"]:
            stats = entry.get("statistics") or {}
            minutes = stats.get("minutesPlayed") or 0
            if minutes <= 0:
                continue
            pid = entry["player"]["id"]
            player_shots = shots_by_player[pid]
            non_penalty = [s["provider_xg"] for s in player_shots if s["situation"] != "PENALTY"]
            total_shots = stats.get("totalShots")
            npxg = None
            if shots is not None and total_shots == len(player_shots) and None not in non_penalty:
                npxg = math.fsum(non_penalty)
            rows.append(dict(sofascore_player_id=pid, competition=match["competition"],
                             season_start=match["season_start"], date=match["date"], game_id=match["match_id"],
                             opponent=match[other], result=result, started=not entry["substitute"], minutes=minutes,
                             goals=stats.get("goals") or 0, assists=stats.get("goalAssist") or 0,
                             yellow_cards=stats.get("yellowCards"), red_cards=stats.get("redCards"),
                             shots=total_shots, np_xg=npxg, xa=stats.get("expectedAssists"),
                             team_id=event[f"{side}Team"]["id"]))
    return rows


def team_stat_rows(payload, event_id):
    for period in payload["statistics"]:
        for group in period["groups"]:
            for raw in group["statisticsItems"]:
                yield dict(match_id=event_id, period=period["period"], group=group["groupName"], key=raw.get("key"),
                           name=raw["name"], home=raw.get("home"), away=raw.get("away"),
                           home_value=raw.get("homeValue"), away_value=raw.get("awayValue"),
                           home_total=raw.get("homeTotal"), away_total=raw.get("awayTotal"))


def subtract(values, total, part):
    a, b = values.get(total), values.get(part)
    return a - b if a is not None and b is not None and a >= b else None


def season_row(record, profile, tournament_id, year, apps):
    player = record["player"]
    stats = {**record, **(record.get("statistics") or {})}
    positions = profile.get("positionsDetailed") or player.get("positionsDetailed") or []
    position = positions[0] if positions else profile.get("position") or player.get("position") or ""
    role = ROLES.get(position, "Other")
    minutes = stats["minutesPlayed"]
    appearances, starts = stats["appearances"], stats["matchesStarted"]
    if not (0 < minutes and 0 <= starts <= appearances):
        raise ValueError(f"Invalid season totals for player {player['id']} in {tournament_id}/{year}")
    dob = profile.get("dateOfBirthTimestamp")
    age = (date(year + 1, 1, 1) - utc_date(dob)).days / 365.25 if dob is not None else None
    values = {dest: stats.get(source) for dest, source in SEASON_FIELDS.items()}
    values["np_goals"] = subtract(values, "goals", "pens_scored")
    values["np_shots"] = subtract(values, "shots", "pens_taken")
    values["np_xg"] = values["xg"] if values["pens_taken"] == 0 else None
    if (len(apps) == appearances and all(a["np_xg"] is not None for a in apps)
            and sum(a["shots"] for a in apps) == values["shots"]):
        values["np_xg"] = math.fsum(a["np_xg"] for a in apps)
    for key, (num, den) in RATIOS.items():
        top, bottom = values[num], values[den]
        values[key] = 100 * top / bottom if top is not None and bottom and 0 <= top <= bottom else None
    values["xg_per_shot"] = (values["np_xg"] / values["np_shots"]
                             if values["np_xg"] is not None and values["np_shots"] else None)
    values["np_goals_minus_xg"] = (values["np_goals"] - values["np_xg"]
                                   if values["np_goals"] is not None and values["np_xg"] is not None else None)
    return dict(sofascore_player_id=player["id"], player=profile.get("name") or player["name"],
                club=(record.get("team") or {}).get("name"), competition=COMPETITIONS[tournament_id],
                season_start=year, season_label=f"{year}-{(year+1)%100:02d}", role=role, main_position=position,
                age=round(age, 2) if age is not None else None, height_cm=profile.get("height"),
                apps=appearances, starts=starts, minutes=minutes,
                qualified=role != "Other" and minutes >= 900 and tournament_id != 7,
                stats_level="sofascore", **values)


def stat_definitions():
    included = {*SEASON_FIELDS, *RATIOS, "np_goals", "np_shots", "np_xg", "xg_per_shot", "np_goals_minus_xg"}
    axes = {"goals", "xg", "xa", "key_passes", "shots", "dribbles_completed", "aerials_won", "tackles_won"}
    with TEMPLATE.open(encoding="utf-8", newline="") as file:
        reader = csv.DictReader(file)
        fields = reader.fieldnames
        rows = [row for row in reader if row["key"] in included]
    rows.append(dict(key="xg", label="Expected goals (xG)", category="SCORING", kind="COUNT",
                     higher_is_better="true", description="Sofascore season xG including penalties"))
    for row in rows:
        key = row["key"]
        row["availability"] = "sofascore"
        row["radar_axis"] = key in axes
        if key in SEASON_FIELDS:
            row["description"] = f"Sofascore season statistic ({SEASON_FIELDS[key]})"
        elif key == "np_xg":
            row["description"] = "Sofascore xG from non-penalty shots where coverage is available"
        elif key == "np_goals_minus_xg":
            row["description"] = "Non-penalty goals minus Sofascore non-penalty xG where available"
    return fields, rows


def write_table(path, fields, rows):
    opener = gzip.open if path.suffix == ".gz" else open
    with opener(path, "wt", encoding="utf-8", newline="") as file:
        writer = csv.DictWriter(file, fields, lineterminator="\n")
        writer.writeheader()
        for row in rows:
            writer.writerow({key: (value.replace("\r", " ").replace("\n", " ") if isinstance(value, str) else value)
                             for key, value in row.items()})


def coverage(appearances):
    counts = Counter((row["competition"], row["season_start"]) for row in appearances)
    return [{"competition": comp, "season_start": year, "appearances": total}
            for (comp, year), total in sorted(counts.items())]
