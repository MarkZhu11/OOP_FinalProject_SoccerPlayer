#!/usr/bin/env python3
"""Per-player attacking (and work-rate) statistics from StatsBomb Open Data events.

Usage:   python3 build_player_stats.py      (needs data/matches.csv from build_shots.py; ~10-20 min;
                                             event files are cached gzipped under raw/events, ~0.5 GB)
Outputs:
  data/player_match_stats.csv   one row per player per match: minutes, positions, ~40 counted stats
  data/player_season_stats.csv  one row per player per competition-season: totals, per-90 values, role,
                                and percentile ranks among attackers of the same role (>= 900 minutes)
  data/stat_definitions.csv     what every column means (the GUI can show these as tooltips)

Roles (from StatsBomb lineup positions, by most minutes played in the season):
  Striker           Center Forward, Left/Right Center Forward, Secondary Striker
  Attacking Mid     Center/Left/Right Attacking Midfield
  Winger            Left/Right Wing, Left/Right Midfield
  (everyone else is 'Other' and is kept in the files but not ranked)

There is no player rating in StatsBomb (SofaScore / WhoScored ratings are proprietary); the Java app computes
its own transparent rating from the per-90 percentiles (see stat_definitions.csv).
"""
import gzip
from concurrent.futures import ThreadPoolExecutor
from collections import defaultdict
from common import *

ROLE = {**{p: "Striker" for p in ("Center Forward", "Left Center Forward", "Right Center Forward", "Secondary Striker")},
        **{p: "Attacking Mid" for p in ("Center Attacking Midfield", "Left Attacking Midfield", "Right Attacking Midfield")},
        **{p: "Winger" for p in ("Left Wing", "Right Wing", "Left Midfield", "Right Midfield")}}
ATTACK_ROLES = ["Striker", "Attacking Mid", "Winger"]
MIN_MINUTES = 900

DEFS = {  # column -> (group, definition)
    "goals": ("Scoring", "Goals scored (own goals excluded, penalties included)"),
    "np_goals": ("Scoring", "Non-penalty goals"),
    "pens_scored": ("Scoring", "In-match penalties scored"),
    "pens_taken": ("Scoring", "In-match penalties taken"),
    "shots": ("Scoring", "Shots (penalties included, shoot-outs excluded)"),
    "np_shots": ("Scoring", "Non-penalty shots"),
    "shots_on_target": ("Scoring", "Shots that were scored or saved"),
    "np_xg": ("Scoring", "Non-penalty expected goals (StatsBomb xG)"),
    "shots_in_box": ("Scoring", "Shots taken inside the penalty area"),
    "headed_shots": ("Aerial", "Shots with the head"),
    "headed_goals": ("Aerial", "Goals with the head"),
    "assists": ("Creating", "Passes that led directly to a goal"),
    "key_passes": ("Creating", "Passes that led directly to a shot (assists included)"),
    "xa": ("Creating", "Expected assists: StatsBomb xG of the shots this player's passes set up"),
    "passes": ("Passing", "Passes attempted (throw-ins excluded)"),
    "passes_completed": ("Passing", "Passes completed"),
    "progressive_passes": ("Passing", "Completed passes that move the ball >= 25% closer to goal, starting outside the own third"),
    "passes_into_box": ("Passing", "Completed passes ending in the opponent's penalty area, started outside it"),
    "crosses": ("Passing", "Crosses attempted"),
    "crosses_completed": ("Passing", "Crosses completed"),
    "through_balls": ("Passing", "Through balls attempted"),
    "dribbles": ("Carrying", "Take-ons attempted"),
    "dribbles_completed": ("Carrying", "Take-ons completed"),
    "progressive_carries": ("Carrying", "Carries that move the ball >= 25% closer to goal (>= 5 yards), starting outside the own third"),
    "carries_into_box": ("Carrying", "Carries that enter the opponent's penalty area"),
    "touches_in_box": ("Carrying", "Balls received inside the opponent's penalty area"),
    "dispossessed": ("Ball security", "Times tackled and lost the ball"),
    "miscontrols": ("Ball security", "Poor touches that lost the ball"),
    "aerials_won": ("Aerial", "Aerial duels won"),
    "aerials_lost": ("Aerial", "Aerial duels lost"),
    "tackles": ("Defending", "Tackles attempted"),
    "tackles_won": ("Defending", "Tackles won"),
    "interceptions": ("Defending", "Interceptions"),
    "recoveries": ("Defending", "Loose balls recovered"),
    "pressures": ("Defending", "Pressures applied to an opponent on the ball"),
    "pressures_att_third": ("Defending", "Pressures applied in the attacking third"),
    "blocks": ("Defending", "Shots or passes blocked"),
    "fouls_won": ("Discipline", "Fouls suffered"),
    "fouls_committed": ("Discipline", "Fouls committed"),
    "offsides": ("Discipline", "Caught offside"),
    "yellow_cards": ("Discipline", "Yellow cards (second yellow counts as a red)"),
    "red_cards": ("Discipline", "Red cards"),
}
COUNTS = list(DEFS)
# derived ratios (computed on season totals, never per-90)
RATIOS = {
    "conversion_pct": ("np_goals", "np_shots", "Non-penalty goals per non-penalty shot, %"),
    "on_target_pct": ("shots_on_target", "shots", "Shots on target, %"),
    "xg_per_shot": ("np_xg", "np_shots", "Average shot quality (npxG per non-penalty shot)"),
    "pass_completion_pct": ("passes_completed", "passes", "Pass completion, %"),
    "cross_completion_pct": ("crosses_completed", "crosses", "Cross completion, %"),
    "dribble_success_pct": ("dribbles_completed", "dribbles", "Take-on success, %"),
    "aerial_win_pct": ("aerials_won", None, "Aerial duels won, % of aerial duels"),
    "tackle_win_pct": ("tackles_won", "tackles", "Tackles won, %"),
}


def goal_dist(x, y):
    return math.hypot(120 - x, 40 - y)


def in_box(loc):
    return loc is not None and loc[0] >= 102 and 18 <= loc[1] <= 62


def progressive(a, b, min_gain=0.0):
    if a is None or b is None or a[0] < 40: return False
    d0, d1 = goal_dist(*a[:2]), goal_dist(*b[:2])
    return d1 <= 0.75 * d0 and (d0 - d1) >= min_gain


def mmss(s):
    m, sec = s.split(":"); return int(m) + int(sec) / 60


def events(mid):
    f = RAW / "events" / f"{mid}.json.gz"
    if f.exists():
        return json.loads(gzip.decompress(f.read_bytes()))
    ev = get_json(f"events/{mid}.json", cache=False)
    write_atomic(f, gzip.compress(json.dumps(ev).encode()))
    return ev


def one_match(m):
    mid = m["match_id"]; ev = events(mid); lu = get_json(f"lineups/{mid}.json", cache=False)
    end = max((e["minute"] + e["second"] / 60 for e in ev if e["period"] <= 4), default=90)
    S = defaultdict(lambda: defaultdict(float))
    shot_xg = {e["id"]: (e["shot"].get("statsbomb_xg") or 0.0) for e in ev if e["type"]["name"] == "Shot" and e["period"] < 5}
    for e in ev:
        if e["period"] == 5 or "player" not in e: continue
        t = e["type"]["name"]; p = S[e["player"]["id"]]; loc = e.get("location")
        if t == "Shot":
            s = e["shot"]; pen = s["type"]["name"] == "Penalty"; goal = s["outcome"]["name"] == "Goal"
            p["shots"] += 1; p["goals"] += goal
            p["shots_on_target"] += s["outcome"]["name"] in ("Goal", "Saved", "Saved To Post")
            if pen: p["pens_taken"] += 1; p["pens_scored"] += goal
            else:
                p["np_shots"] += 1; p["np_goals"] += goal; p["np_xg"] += s.get("statsbomb_xg") or 0.0
                p["shots_in_box"] += in_box(loc)
            if s["body_part"]["name"] == "Head": p["headed_shots"] += 1; p["headed_goals"] += goal
            p["aerials_won"] += bool(s.get("aerial_won"))
        elif t == "Pass":
            ps = e["pass"]; typ = (ps.get("type") or {}).get("name")
            p["aerials_won"] += bool(ps.get("aerial_won"))
            if typ == "Throw-in": continue
            done = "outcome" not in ps
            p["passes"] += 1; p["passes_completed"] += done
            if ps.get("goal_assist"): p["assists"] += 1
            if ps.get("goal_assist") or ps.get("shot_assist"):
                p["key_passes"] += 1; p["xa"] += shot_xg.get(ps.get("assisted_shot_id"), 0.0)
            end_loc = ps.get("end_location")
            if done and typ not in ("Corner", "Free Kick", "Goal Kick", "Kick Off"):
                p["progressive_passes"] += progressive(loc, end_loc)
            if done and in_box(end_loc) and not in_box(loc): p["passes_into_box"] += 1
            if ps.get("cross"): p["crosses"] += 1; p["crosses_completed"] += done
            if ps.get("through_ball") or (ps.get("technique") or {}).get("name") == "Through Ball": p["through_balls"] += 1
        elif t == "Carry":
            el = e["carry"].get("end_location")
            p["progressive_carries"] += progressive(loc, el, 5.0)
            if in_box(el) and not in_box(loc): p["carries_into_box"] += 1
        elif t == "Ball Receipt*":
            if "ball_receipt" not in e and in_box(loc): p["touches_in_box"] += 1   # no outcome = received successfully
        elif t == "Dribble":
            p["dribbles"] += 1; p["dribbles_completed"] += e["dribble"]["outcome"]["name"] == "Complete"
        elif t == "Duel":
            d = e["duel"]; dt = d["type"]["name"]
            if dt == "Aerial Lost": p["aerials_lost"] += 1
            if dt == "Tackle":
                p["tackles"] += 1; p["tackles_won"] += d.get("outcome", {}).get("name") in ("Won", "Success In Play", "Success Out")
        elif t == "Clearance": p["aerials_won"] += bool(e["clearance"].get("aerial_won"))
        elif t == "Miscontrol": p["miscontrols"] += 1; p["aerials_won"] += bool(e.get("miscontrol", {}).get("aerial_won"))
        elif t == "Dispossessed": p["dispossessed"] += 1
        elif t == "Interception": p["interceptions"] += 1
        elif t == "Ball Recovery":
            if not e.get("ball_recovery", {}).get("recovery_failure"): p["recoveries"] += 1
        elif t == "Pressure":
            p["pressures"] += 1; p["pressures_att_third"] += loc is not None and loc[0] >= 80
        elif t == "Block": p["blocks"] += 1
        elif t == "Foul Won": p["fouls_won"] += 1
        elif t == "Foul Committed": p["fouls_committed"] += 1
        elif t == "Offside": p["offsides"] += 1
        if t == "Pass" and (e["pass"].get("outcome") or {}).get("name") == "Pass Offside": p["offsides"] += 1
    rows = []
    for t in lu:
        for pl in t["lineup"]:
            if not pl.get("positions"): continue
            pos_min = defaultdict(float)
            for pos in pl["positions"]:
                if pos.get("from_period", 1) == 5: continue
                a = mmss(pos["from"]); b = mmss(pos["to"]) if pos.get("to") else end
                pos_min[pos["position"]] += max(0.0, b - a)
            mins = min(sum(pos_min.values()), end)
            if mins <= 0: continue
            cards = [c["card_type"] for c in pl.get("cards", [])]
            st = S.get(pl["player_id"], {})
            r = dict(match_id=mid, team=t["team_name"], player_id=pl["player_id"], player=pl["player_name"],
                     nickname=pl.get("player_nickname"), country=(pl.get("country") or {}).get("name"),
                     minutes=round(mins, 1), started=pl["positions"][0]["start_reason"] == "Starting XI",
                     positions=json.dumps({k: round(v, 1) for k, v in pos_min.items()}))
            for c in COUNTS:
                r[c] = round(st.get(c, 0.0), 4)
            r["yellow_cards"] = sum(c == "Yellow Card" for c in cards)
            r["red_cards"] = sum(c in ("Red Card", "Second Yellow") for c in cards)
            rows.append(r)
    return rows


if __name__ == "__main__":
    (RAW / "events").mkdir(parents=True, exist_ok=True)
    M = pd.read_csv(DATA / "matches.csv")
    jobs = M.to_dict("records"); rows, failed = [], []
    with ThreadPoolExecutor(12) as pool:
        futs = {pool.submit(one_match, m): m for m in jobs}
        for i, f in enumerate(futs, 1):
            try: rows += f.result()
            except Exception as ex: failed.append((futs[f]["match_id"], repr(ex)))
            if i % 100 == 0: print(f"{i}/{len(jobs)}", flush=True)
    print("failed:", failed)
    PM = pd.DataFrame(rows).merge(M[["match_id", "competition", "season", "stage", "date"]], on="match_id")
    front = ["competition", "season", "stage", "date", "match_id", "team"]
    PM = PM[front + [c for c in PM.columns if c not in front]].sort_values(["competition", "date", "match_id", "team", "player"])
    write_csv(PM, DATA / "player_match_stats.csv")

    # ---- season aggregation ----
    key = ["competition", "season", "player_id"]
    agg = PM.groupby(key).agg(player=("player", "first"), nickname=("nickname", "first"), country=("country", "first"),
                              team=("team", lambda s: " / ".join(dict.fromkeys(s))), matches=("match_id", "nunique"),
                              starts=("started", "sum"), minutes=("minutes", "sum"), **{c: (c, "sum") for c in COUNTS}).reset_index()
    posmin = defaultdict(lambda: defaultdict(float))
    for r in PM[key + ["positions"]].itertuples(index=False):
        for k, v in json.loads(r.positions).items(): posmin[(r.competition, r.season, r.player_id)][k] += v
    agg["main_position"] = [max(posmin[k].items(), key=lambda kv: kv[1])[0] for k in zip(agg.competition, agg.season, agg.player_id)]
    agg["role"] = agg.main_position.map(ROLE).fillna("Other")
    agg["display_name"] = agg.nickname.fillna(agg.player)
    for c in COUNTS:
        agg[c + "_p90"] = np.where(agg.minutes > 0, agg[c] / agg.minutes * 90, np.nan).round(3)
    for name, (num, den, _) in RATIOS.items():
        d = agg[den] if den else agg.aerials_won + agg.aerials_lost
        agg[name] = np.where(d > 0, agg[num] / d * (1 if name == "xg_per_shot" else 100), np.nan).round(3)
    agg["np_goals_minus_xg"] = (agg.np_goals - agg.np_xg).round(2)
    agg["qualified"] = agg.role.isin(ATTACK_ROLES) & (agg.minutes >= MIN_MINUTES)
    # percentiles within role, across all leagues of the same season, qualified players only
    pct_cols = [c + "_p90" for c in COUNTS] + list(RATIOS)
    Q = agg[agg.qualified]
    pct = Q.groupby(["season", "role"])[pct_cols].rank(pct=True).mul(100).round(1)
    for c in pct_cols:
        agg[c + "_pct"] = np.nan; agg.loc[Q.index, c + "_pct"] = pct[c]
    front = ["competition", "season", "player_id", "display_name", "player", "nickname", "country", "team", "role", "main_position",
             "qualified", "matches", "starts", "minutes"]
    agg = agg[front + [c for c in agg.columns if c not in front]]
    write_csv(agg.sort_values(["competition", "season", "team", "display_name"]), DATA / "player_season_stats.csv")

    D = [dict(column=c, group=g, definition=d, per90=True) for c, (g, d) in DEFS.items()]
    D += [dict(column=k, group="Ratio", definition=v[2], per90=False) for k, v in RATIOS.items()]
    D += [dict(column="np_goals_minus_xg", group="Scoring", definition="Finishing: non-penalty goals minus npxG", per90=False)]
    write_csv(pd.DataFrame(D), DATA / "stat_definitions.csv")
    print(agg.qualified.sum(), "qualified attackers;", agg.groupby("role").size().to_dict())
