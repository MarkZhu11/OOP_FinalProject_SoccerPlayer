#!/usr/bin/env python3
"""2017-18 big-5 league event data from the public Wyscout dataset (Pappalardo et al. 2019, CC BY 4.0).

Wyscout's public data has NO expected goals, so every shot is valued with my own model (xg_model.py, fitted on
the StatsBomb shots). This is the case the project is built for: xG missing for a league/season -> predict it.

Usage:   python3 build_wyscout.py      (needs data/shots.csv from build_shots.py; downloads ~80 MB once)
Outputs:
  data/wy_shots.csv                one row per shot (same columns as shots.csv where they exist) + xgr
  data/wy_player_match_stats.csv   one row per player per match: minutes + counted stats
  data/wy_player_seasons.csv       one row per player per league: totals, per 90 (role is added by link_players.py)
  data/wy_build_report.txt         counts, goal cross-check, xG calibration on this unseen data

Key passes and xA use StatsBomb's definition: the last completed pass by a team-mate before a non-penalty shot.
Rules: own goals (tag 102) are not shots; penalties are flagged and valued 0.76; there are no shoot-outs in league play.
Coordinates are % of pitch length / width with the attack towards x = 100 (same convention as the original
SofaScore-based common.py), converted to metres with 105 x 68.
"""
import zipfile
from collections import defaultdict
from common import *
import xg_model as X

FIG = "https://ndownloader.figshare.com/files"
T = dict(goal=101, own_goal=102, assist=301, key_pass=302, left=401, right=402, head_body=403, take_on_l=503,
         take_on_r=504, lost=701, neutral=702, won=703, counter=1901, interception=1401, accurate=1801, inaccurate=1802)


def unescape(v):
    """the public Wyscout JSON stores names with literal \\uXXXX escapes ("M\\u00fcnchen")"""
    return v.encode("latin-1", "backslashreplace").decode("unicode_escape") if isinstance(v, str) and "\\u" in v else v


def tags(e):
    return {t["id"] for t in e.get("tags", [])}


def loc(e):
    p = e.get("positions") or []
    return (p[0]["x"], p[0]["y"]) if p else (None, None)


def wy_geometry(x, y):
    if x is None: return np.nan, np.nan
    dx, dy = (100 - x) * 1.05, (y - 50) * 0.68
    ang = abs(math.atan2(dy + HALF_GOAL, max(dx, 0.01)) - math.atan2(dy - HALF_GOAL, max(dx, 0.01))) * 180 / math.pi
    return math.hypot(dx, dy), ang


def in_box(x, y):
    return x is not None and x >= 84 and 19 <= y <= 81


def progressive(a, b):
    if a[0] is None or b[0] is None or a[0] < 33: return False
    d0 = math.hypot((100 - a[0]) * 1.05, (50 - a[1]) * 0.68); d1 = math.hypot((100 - b[0]) * 1.05, (50 - b[1]) * 0.68)
    return d1 <= 0.75 * d0


def raw():
    d = RAW / "wyscout"
    for name in ("events", "matches"):
        if not (d / name).exists():
            z = download(f"{FIG}/{WY_ARTICLES[name]}", d / f"{name}.zip")
            zipfile.ZipFile(z).extractall(d / name)
    for name in ("players", "teams"):
        download(f"{FIG}/{WY_ARTICLES[name]}", d / f"{name}.json")
    return d


def minutes_played(m):
    """starters 90 (or until subbed off), subs from their minute; league matches have no extra time"""
    out = {}
    for t in m["teamsData"].values():
        f = t["formation"]; subs = f.get("substitutions") or []
        if not isinstance(subs, list): subs = []
        off = {s["playerOut"]: s["minute"] for s in subs}; on = {s["playerIn"]: s["minute"] for s in subs}
        for p in f["lineup"]: out[p["playerId"]] = (t["teamId"], min(off.get(p["playerId"], 90), 90), True)
        for pid, mi in on.items(): out[pid] = (t["teamId"], max(0, min(off.get(pid, 90), 90) - mi), False)
    return out


if __name__ == "__main__":
    d = raw()
    PL = {p["wyId"]: {k: unescape(v) for k, v in p.items()} for p in json.load(open(d / "players.json"))}
    TE = {t["wyId"]: unescape(t["name"]) for t in json.load(open(d / "teams.json"))}
    SH, PM, report = [], [], []
    for area, comp in WY_COMPS.items():
        matches = {m["wyId"]: m for m in json.load(open(d / "matches" / f"matches_{area}.json"))}
        evs = json.load(open(d / "events" / f"events_{area}.json"))
        by_match = defaultdict(list)
        for e in evs: by_match[e["matchId"]].append(e)
        for mid, ev in by_match.items():
            ev.sort(key=lambda e: (e["matchPeriod"], e["eventSec"]))
            m = matches[mid]; mins = minutes_played(m)
            S = defaultdict(lambda: defaultdict(float)); pending_kp = {}
            for i, e in enumerate(ev):
                pid, tg, (x, y) = e["playerId"], tags(e), loc(e)
                if not pid: continue
                p = S[pid]; en, se = e["eventName"], e["subEventId"]
                is_pen = se == 35
                if en == "Shot" or se in (33, 35):
                    goal = T["goal"] in tg
                    # situation: look back (same team, same period, <= 10 s) for the set piece that started the move
                    sit = "penalty" if is_pen else "free-kick" if se == 33 else None
                    prev = [q for q in ev[max(0, i - 6):i] if q["teamId"] == e["teamId"] and q["matchPeriod"] == e["matchPeriod"]
                            and e["eventSec"] - q["eventSec"] <= 10]
                    kp = next((q for q in reversed(prev) if q["eventName"] == "Pass" and tags(q) & {T["assist"], T["key_pass"]}), None)
                    # shot assist (StatsBomb's definition of a key pass): the last pass before the shot, by a
                    # team-mate, that reached the shooter. Wyscout's own key-pass tag (302) only marks "clear chances",
                    # which counted about a third of StatsBomb's key passes, so it is used only for `situation` below.
                    lp = next((q for q in reversed(prev) if q["eventName"] == "Pass"), None)
                    sa = lp if (not is_pen and se != 33 and lp is not None and lp["playerId"] != pid
                                and (T["accurate"] in tags(lp) or tags(lp) & {T["assist"], T["key_pass"]})) else None
                    if sit is None:
                        if any(q["subEventId"] == 30 for q in prev): sit = "corner"
                        elif any(q["subEventId"] in (31, 32) for q in prev): sit = "set-piece"
                        elif T["counter"] in tg: sit = "fast-break"
                        elif kp is not None: sit = "assisted"
                        else: sit = "regular"
                    dist, ang = wy_geometry(x, y)
                    head = T["head_body"] in tg
                    home_id = next(t["teamId"] for t in m["teamsData"].values() if t["side"] == "home")
                    SH.append(dict(competition=comp, season="2017-18", match_id=mid, date=m["dateutc"][:10],
                                   team=TE.get(e["teamId"]), is_home=e["teamId"] == home_id, wy_player_id=pid,
                                   player=PL.get(pid, {}).get("shortName"), period=e["matchPeriod"], minute=int(e["eventSec"] // 60) + (45 if e["matchPeriod"] == "2H" else 0),
                                   x=x, y=y, distance_m=round(dist, 3), angle_deg=round(ang, 3), inside_box=in_box(x, y),
                                   body_part="Head/Body" if head else "Left Foot" if T["left"] in tg else "Right Foot" if T["right"] in tg else None,
                                   header=head, situation=sit, goal=goal, penalty=is_pen,
                                   on_target=goal or T["accurate"] in tg, key_pass_player=kp["playerId"] if kp else None,
                                   shot_assist_player=sa["playerId"] if sa else None))
                    p["shots"] += 1; p["goals"] += goal; p["shots_on_target"] += goal or T["accurate"] in tg
                    if is_pen: p["pens_taken"] += 1; p["pens_scored"] += goal
                    else: p["np_shots"] += 1; p["np_goals"] += goal; p["shots_in_box"] += in_box(x, y)
                    if head: p["headed_shots"] += 1; p["headed_goals"] += goal
                elif en == "Pass":
                    ok = T["accurate"] in tg; end = (e["positions"][1]["x"], e["positions"][1]["y"]) if len(e["positions"]) > 1 else (None, None)
                    p["passes"] += 1; p["passes_completed"] += ok
                    p["assists"] += T["assist"] in tg; p["key_passes"] += bool(tg & {T["assist"], T["key_pass"]})
                    if ok and progressive((x, y), end): p["progressive_passes"] += 1
                    if ok and in_box(*end) and not in_box(x, y): p["passes_into_box"] += 1
                    if se == 80: p["crosses"] += 1; p["crosses_completed"] += ok
                    if se == 86: p["through_balls"] += 1
                elif en == "Duel":
                    if se == 10: p["aerials_won"] += T["won"] in tg; p["aerials_lost"] += T["lost"] in tg
                    if se == 11 and tg & {T["take_on_l"], T["take_on_r"]}:
                        p["dribbles"] += 1; p["dribbles_completed"] += T["won"] in tg or T["accurate"] in tg
                    if se == 12: p["tackles"] += 1; p["tackles_won"] += T["won"] in tg
                elif en == "Foul": p["fouls_committed"] += 1
                elif en == "Offside": p["offsides"] += 1
                if T["interception"] in tg: p["interceptions"] += 1
                if in_box(x, y) and en in ("Pass", "Shot", "Duel", "Others on the ball"): p["touches_in_box"] += 1
            for pid, (tid, mi, started) in mins.items():
                st = S.get(pid, {})
                PM.append(dict(competition=comp, season="2017-18", match_id=mid, date=m["dateutc"][:10], team=TE.get(tid),
                               wy_player_id=pid, player=PL.get(pid, {}).get("shortName"), minutes=mi, started=started,
                               **{k: st.get(k, 0.0) for k in X.WY_COUNTS}))
        report.append(f"{comp}: {len(matches)} matches")
    SH = pd.DataFrame(SH); PMd = pd.DataFrame(PM)

    # ---- value every shot with my model ----
    # (1) transfer: fitted on StatsBomb shots only. Kept as a check: Wyscout records shot locations ~1 m further out
    #     and tags set pieces differently, so the transferred model under-predicts (goals / xG ~ 1.28).
    sb = X.features(pd.read_csv(DATA / "shots.csv")); sb = sb[~sb.penalty & sb.x.notna()]
    M, I = X.fit(sb)
    W = X.features(SH); npm = ~W.penalty & W.x.notna()
    SH["xgr_sb_transfer"] = np.where(SH.penalty, PEN_XG, np.nan); SH.loc[npm, "xgr_sb_transfer"] = X.predict(M, I, W[npm])
    # (2) used everywhere: the same specification fitted on Wyscout's own shots, out-of-fold (10 folds of whole
    #     matches), so no shot is valued by a model that saw its outcome (as in the original project).
    rng = np.random.default_rng(2026); ev = SH.loc[npm, "match_id"].unique()
    fold = dict(zip(ev, rng.permutation(len(ev)) % 10)); f = SH.match_id.map(fold)
    SH["xgr"] = np.where(SH.penalty, PEN_XG, np.nan)
    for k in range(10):
        mk, ik = X.fit(W[npm & (f != k)]); sel = npm & (f == k); SH.loc[sel, "xgr"] = X.predict(mk, ik, W[sel])
    write_csv(SH, DATA / "wy_shots.csv")
    # npxG and xA per player-match from the valued shots
    npx = SH[~SH.penalty].groupby(["match_id", "wy_player_id"]).xgr.sum()
    ast = SH[~SH.penalty & SH.shot_assist_player.notna()].groupby(["match_id", "shot_assist_player"])
    xa, kp = ast.xgr.sum(), ast.size()
    xa.index = xa.index.set_names(["match_id", "wy_player_id"]); kp.index = kp.index.set_names(["match_id", "wy_player_id"])
    idx = pd.MultiIndex.from_frame(PMd[["match_id", "wy_player_id"]])
    PMd["np_xg"] = npx.reindex(idx).fillna(0).round(4).values
    PMd["xa"] = xa.reindex(idx).fillna(0).round(4).values
    PMd["key_passes"] = kp.reindex(idx).fillna(0).values   # passes that set up a shot (replaces the tag count)
    write_csv(PMd, DATA / "wy_player_match_stats.csv")

    cnt = X.WY_COUNTS + ["np_xg", "xa"]
    S = PMd.groupby(["competition", "season", "wy_player_id"]).agg(
        player=("player", "first"), team=("team", lambda s: " / ".join(dict.fromkeys(s))), matches=("match_id", "nunique"),
        starts=("started", "sum"), minutes=("minutes", "sum"), **{c: (c, "sum") for c in cnt}).reset_index()
    for c in cnt:
        S[c + "_p90"] = np.where(S.minutes > 0, S[c] / S.minutes * 90, np.nan).round(3)
    S["np_goals_minus_xg"] = (S.np_goals - S.np_xg).round(2)
    p = {k: PL[k] for k in S.wy_player_id if k in PL}
    S["full_name"] = S.wy_player_id.map(lambda k: f"{p[k]['firstName']} {p[k]['lastName']}" if k in p else None)
    S["birth_date"] = S.wy_player_id.map(lambda k: p[k]["birthDate"] if k in p else None)
    S["wy_role"] = S.wy_player_id.map(lambda k: p[k]["role"]["name"] if k in p else None)
    write_csv(S, DATA / "wy_player_seasons.csv")

    goals_from_shots = int(SH.goal.sum())
    goals_actual = sum(int(t["score"]) for area in WY_COMPS for m in json.load(open(d / "matches" / f"matches_{area}.json"))
                       for t in m["teamsData"].values())
    N = SH[~SH.penalty & SH.x.notna()]
    report += [f"shots: {len(SH)} (penalties {int(SH.penalty.sum())})",
               f"goals from shots: {goals_from_shots}; actual goals: {goals_actual} (difference = own goals + data gaps)",
               f"non-penalty: {len(N)} shots, {int(N.goal.sum())} goals, xGr {N.xgr.sum():.1f}  -> goals / xG = {N.goal.sum() / N.xgr.sum():.3f}",
               f"AUC of xGr (held-out matches): {X.auc(N.goal.values, N.xgr.values):.3f}",
               f"StatsBomb-trained model on these shots: AUC {X.auc(N.goal.values, N.xgr_sb_transfer.values):.3f}, goals / xG = {N.goal.sum() / N.xgr_sb_transfer.sum():.3f}",
               "", N.groupby("competition").agg(shots=("goal", "size"), goals=("goal", "sum"), xgr=("xgr", "sum")).round(1).to_string()]
    write_atomic(DATA / "wy_build_report.txt", "\n".join(report) + "\n"); print("\n".join(report))
