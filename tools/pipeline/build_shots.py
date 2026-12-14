#!/usr/bin/env python3
"""Download StatsBomb Open Data and build one row per shot + one row per player-match (minutes).

Usage:   python3 build_shots.py            (about 10-20 min, ~4 GB streamed, nothing big kept on disk)
Outputs: data/matches.csv, data/shots.csv, data/player_matches.csv, data/build_report.txt

Rules (same spirit as the original build_ucl.py):
  * penalty shootout kicks (period 5) are dropped;
  * own goals are not shots in StatsBomb ("Own Goal For/Against" events), so they never enter shots.csv;
  * in-match penalties are kept and flagged (penalty = True).
"""
from concurrent.futures import ThreadPoolExecutor
from common import *

# StatsBomb play pattern / shot type -> the situation labels used by the xG spec
def situation(shot, play_pattern):
    t = shot["type"]["name"]
    if t == "Penalty": return "penalty"
    if t == "Free Kick": return "free-kick"
    pp = play_pattern
    if pp == "From Corner": return "corner"
    if pp == "From Free Kick": return "set-piece"
    # "From Throw In" in StatsBomb tags the whole possession, so most of those shots are open play: not used
    if pp == "From Counter": return "fast-break"
    if shot.get("key_pass_id"): return "assisted"
    return "regular"


def mmss(s):
    m, sec = s.split(":"); return int(m) + int(sec) / 60


def one_match(m, comp, season):
    mid = m["match_id"]
    ev = get_json(f"events/{mid}.json", cache=False)
    lu = get_json(f"lineups/{mid}.json", cache=False)
    home, away = m["home_team"]["home_team_name"], m["away_team"]["away_team_name"]
    end = max((e["minute"] + e["second"] / 60 for e in ev if e["period"] <= 4), default=90)
    shots = []
    for e in ev:
        if e["type"]["name"] != "Shot" or e["period"] == 5:
            continue
        s = e["shot"]; x, y = (e.get("location") or [None, None])[:2]
        d, a = geometry(x, y)
        team = e["team"]["name"]
        ff = s.get("freeze_frame") or []
        shots.append(dict(
            competition=comp, season=season, stage=m["competition_stage"]["name"], match_id=mid,
            date=m["match_date"], team=team, opponent=away if team == home else home, is_home=team == home,
            player=e["player"]["name"], player_id=e["player"]["id"], period=e["period"],
            minute=e["minute"], second=e["second"], x=x, y=y, distance_m=round(d, 3), angle_deg=round(a, 3),
            inside_box=inside_box(x, y), body_part=s["body_part"]["name"], header=s["body_part"]["name"] == "Head",
            shot_type=s["type"]["name"], play_pattern=e["play_pattern"]["name"],
            situation=situation(s, e["play_pattern"]["name"]), technique=s.get("technique", {}).get("name"),
            first_time=bool(s.get("first_time")), under_pressure=bool(e.get("under_pressure")),
            outcome=s["outcome"]["name"], goal=s["outcome"]["name"] == "Goal", penalty=s["type"]["name"] == "Penalty",
            sb_xg=s.get("statsbomb_xg"),
            defenders_in_frame=sum(1 for p in ff if not p["teammate"] and p["position"]["name"] != "Goalkeeper"),
        ))
    pm = []
    for t in lu:
        for p in t["lineup"]:
            if not p.get("positions"):
                continue
            mins = 0.0
            for pos in p["positions"]:
                if pos.get("from_period", 1) == 5: continue
                a = mmss(pos["from"]); b = mmss(pos["to"]) if pos.get("to") else end
                mins += max(0.0, b - a)
            pm.append(dict(competition=comp, season=season, match_id=mid, team=t["team_name"],
                           player=p["player_name"], player_id=p["player_id"], nickname=p.get("player_nickname"),
                           position=p["positions"][0]["position"], started=p["positions"][0]["start_reason"] == "Starting XI",
                           minutes=round(min(mins, end), 1)))
    row = dict(competition=comp, season=season, stage=m["competition_stage"]["name"], match_id=mid, date=m["match_date"],
               home=home, away=away, home_score=m["home_score"], away_score=m["away_score"], n_shots=len(shots))
    return row, shots, pm


if __name__ == "__main__":
    jobs = []
    for (cid, sid), (comp, season) in COMPETITIONS.items():
        for m in get_json(f"matches/{cid}/{sid}.json"):
            jobs.append((m, comp, season))
    print("matches to fetch:", len(jobs), flush=True)
    M, S, P, failed = [], [], [], []
    with ThreadPoolExecutor(12) as pool:
        futs = {pool.submit(one_match, *j): j for j in jobs}
        for i, f in enumerate(futs, 1):
            try:
                r, s, p = f.result(); M.append(r); S += s; P += p
            except Exception as ex:
                failed.append((futs[f][0]["match_id"], repr(ex)))
            if i % 100 == 0: print(f"{i}/{len(jobs)}", flush=True)
    M = pd.DataFrame(M).sort_values(["competition", "date", "match_id"])
    S = pd.DataFrame(S).sort_values(["competition", "date", "match_id", "period", "minute", "second"])
    P = pd.DataFrame(P).sort_values(["competition", "match_id", "team", "player"])
    nick = P.dropna(subset=["nickname"]).drop_duplicates("player_id").set_index("player_id").nickname
    S.insert(S.columns.get_loc("player_id") + 1, "nickname", S.player_id.map(nick))   # e.g. "Lionel Messi" for "Lionel Andrés Messi Cuccittini"
    write_csv(M, DATA / "matches.csv"); write_csv(S, DATA / "shots.csv"); write_csv(P, DATA / "player_matches.csv")
    # goals in shots.csv + own goals should reproduce the final score; report mismatches
    g = S[S.goal].groupby(["match_id", "is_home"]).size().unstack(fill_value=0).reindex(columns=[True, False], fill_value=0)
    chk = M.set_index("match_id").join(g); chk = chk.fillna(0)
    diff = chk[(chk[True] > chk.home_score) | (chk[False] > chk.away_score)]
    rep = [f"matches fetched: {len(M)} / {len(jobs)}", f"failed: {failed}",
           f"shots: {len(S)}  (penalties {int(S.penalty.sum())}, non-penalty {int((~S.penalty).sum())})",
           f"goals from shots: {int(S.goal.sum())}; actual goals: {int(M.home_score.sum() + M.away_score.sum())} (difference = own goals)",
           f"matches where shot goals exceed the final score (should be 0): {len(diff)}",
           "", S.groupby(["competition", "season"]).agg(matches=("match_id", "nunique"), shots=("goal", "size"),
                                                         goals=("goal", "sum"), sb_xg=("sb_xg", "sum")).round(1).to_string()]
    write_atomic(DATA / "build_report.txt", "\n".join(rep) + "\n"); print("\n".join(rep))
