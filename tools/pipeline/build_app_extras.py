#!/usr/bin/env python3
"""Extra app files for the shot-level and match-level features (run after xg_model_v2.py, link_players.py,
build_app_dataset.py and player_models.py; reads only files in data/).

Outputs (data/app/, copied unchanged to the repo's src/main/resources/data/):
  shots.csv.gz           every shot of the event seasons (StatsBomb 2015-16 + UCL finals, Wyscout 2017-18)
  matches.csv            the matches those shots belong to
  player_matches.csv.gz  every league / Champions League appearance of an attacking player, 2015-16 .. 2025-26
                         (Transfermarkt), with shots / npxG / xA added for the event seasons
Same format as the other app files: UTF-8, header, comma separator, no quoting, empty = not available,
booleans true / false. The script checks every rule below and stops if one fails.

shots.csv.gz columns (gzip-compressed CSV)
  shot_id, match_id, source (statsbomb | wyscout), competition, season_start, date, team, opponent, is_home,
  tm_player_id (empty when the shooter is not linked to Transfermarkt), player, period (1 | 2 | 3 | 4), minute,
  x_m, y_m          location in metres on a 105 x 68 pitch, the shooting team attacks towards x = 105, y = 0 is the
                    left touchline seen from the shooter
  distance_m, angle_deg (goal-mouth angle), body_part (RIGHT_FOOT | LEFT_FOOT | HEAD | OTHER),
  situation (OPEN_PLAY | ASSISTED | FAST_BREAK | SET_PIECE | CORNER | FREE_KICK | PENALTY),
  outcome (GOAL | SAVED | BLOCKED | OFF_TARGET; Wyscout does not tag blocked shots: they count as OFF_TARGET),
  provider_xg (StatsBomb's own xG; empty for Wyscout), xg_v2 (my v2 model, out-of-fold; penalties 0.76)
"""
from common import *

APP = DATA / "app"
SIT = {"regular": "OPEN_PLAY", "assisted": "ASSISTED", "fast-break": "FAST_BREAK", "set-piece": "SET_PIECE",
       "corner": "CORNER", "free-kick": "FREE_KICK", "penalty": "PENALTY"}
BODY = {"Right Foot": "RIGHT_FOOT", "Left Foot": "LEFT_FOOT", "Head": "HEAD", "Head/Body": "HEAD", "Other": "OTHER"}
SB_OUT = {"Goal": "GOAL", "Saved": "SAVED", "Saved to Post": "SAVED", "Saved Off Target": "SAVED", "Blocked": "BLOCKED",
          "Off T": "OFF_TARGET", "Wayward": "OFF_TARGET", "Post": "OFF_TARGET"}
SHOT_COLS = ["shot_id", "match_id", "source", "competition", "season_start", "date", "team", "opponent", "is_home",
             "tm_player_id", "player", "period", "minute", "x_m", "y_m", "distance_m", "angle_deg", "body_part",
             "situation", "outcome", "provider_xg", "xg_v2"]
checks = []


def check(name, ok, detail=""):
    checks.append(f"[{'ok' if ok else 'FAIL'}] {name} {detail}".rstrip())
    if not ok:
        print("\n".join(checks)); raise SystemExit(f"check failed: {name}")


def clean_text(s):
    return s.astype(str).str.replace(",", " ", regex=False).str.replace('"', "", regex=False).str.strip()


def to_app_csv(df, path, gz=False):
    df = df.copy()
    for c in df.columns:
        if df[c].dtype == bool:
            df[c] = df[c].map({True: "true", False: "false"})
        elif pd.api.types.is_string_dtype(df[c]):
            df[c] = df[c].where(df[c].isna(), clean_text(df[c].fillna("")))
    text = df.to_csv(index=False, lineterminator="\n")
    check(f"{path.name}: no quote in any cell", '"' not in text)
    if gz:
        import gzip
        write_atomic(path, gzip.compress(text.encode("utf-8"), mtime=0))
    else:
        write_atomic(path, text)


def season_start(label):
    return int(str(label)[:4])


def links():
    L = pd.read_csv(DATA / "player_links.csv")
    sb = L.dropna(subset=["sb_player_id"]).astype({"sb_player_id": int}).set_index("sb_player_id").tm_player_id
    wy = L.dropna(subset=["wy_player_id"]).astype({"wy_player_id": int}).set_index("wy_player_id").tm_player_id
    return sb, wy


def tm_names():
    S = pd.read_csv(APP / "player_seasons_all.csv", usecols=["tm_player_id", "player"]).drop_duplicates("tm_player_id")
    return S.set_index("tm_player_id").player


def build_shots(sb_link, wy_link, names):
    A = pd.read_csv(DATA / "shots_xg_v2.csv")
    A = A[A.period <= 4]                                    # (shoot-outs were already dropped upstream)
    a = pd.DataFrame({"match_id": A.match_id, "source": "statsbomb", "competition": A.competition,
                      "season_start": A.season.map(season_start), "date": A.date, "team": A.team, "opponent": A.opponent,
                      "is_home": A.is_home.astype(bool), "tm_player_id": A.player_id.map(sb_link), "sb_name": A.player,
                      "period": A.period, "minute": A.minute,
                      "x_m": (A.x * PITCH_L / 120).round(2), "y_m": (A.y * PITCH_W / 80).round(2),
                      "distance_m": A.distance_m.round(2), "angle_deg": A.angle_deg.round(2), "body_part": A.body_part.map(BODY),
                      "situation": A.situation.map(SIT), "outcome": A.outcome.map(SB_OUT),
                      "provider_xg": A.sb_xg.round(4), "xg_v2": A.xg_v2.round(4)})
    W = pd.read_csv(DATA / "wy_shots_xg_v2.csv")
    # both teams of each match come from the per-player match stats (a team may not have a single shot)
    teams = pd.read_csv(DATA / "wy_player_match_stats.csv", usecols=["match_id", "team"]).drop_duplicates()
    opp = teams.merge(teams, on="match_id").query("team_x != team_y").set_index(["match_id", "team_x"]).team_y
    w = pd.DataFrame({"match_id": W.match_id, "source": "wyscout", "competition": W.competition,
                      "season_start": W.season.map(season_start), "date": W.date, "team": W.team,
                      "opponent": [opp.get((m, t), np.nan) for m, t in zip(W.match_id, W.team)],
                      "is_home": W.is_home.astype(bool), "tm_player_id": W.wy_player_id.map(wy_link), "sb_name": W.player,
                      "period": W.period.map({"1H": 1, "2H": 2, "E1": 3, "E2": 4}), "minute": W.minute,
                      "x_m": (W.x * PITCH_L / 100).round(2), "y_m": (W.y * PITCH_W / 100).round(2),
                      "distance_m": W.distance_m.round(2), "angle_deg": W.angle_deg.round(2), "body_part": W.body_part.map(BODY),
                      "situation": W.situation.map(SIT),
                      "outcome": np.where(W.goal, "GOAL", np.where(W.on_target, "SAVED", "OFF_TARGET")),
                      "provider_xg": np.nan, "xg_v2": W.xg_v2.round(4)})
    S = pd.concat([a, w], ignore_index=True).sort_values(["date", "match_id", "period", "minute"], kind="stable")
    # one spelling per person: the Transfermarkt name when linked, otherwise the event provider's name
    S["player"] = S.tm_player_id.map(names).fillna(S.sb_name)
    S = S.drop(columns="sb_name").reset_index(drop=True)
    S.insert(0, "shot_id", np.arange(1, len(S) + 1))
    S["tm_player_id"] = S.tm_player_id.astype("Int64")
    for c in ("body_part", "situation", "outcome", "period"):
        check(f"shots: every {c} is known", S[c].notna().all(), f"({S[c].isna().sum()} missing)")
    check("shots: opponent known", S.opponent.notna().all(), f"({S.opponent.isna().sum()} missing)")
    check("shots: penalty <=> situation PENALTY has xg 0.76", (S[S.situation == "PENALTY"].xg_v2 == PEN_XG).all())
    check("shots: xG in (0, 1)", S.xg_v2.between(0, 1, inclusive="neither").all())
    check("shots: location on the pitch", S.x_m.between(0, PITCH_L + 1).all() and S.y_m.between(0, PITCH_W + 1).all())
    return S[SHOT_COLS]


def build_matches(S):
    M = pd.read_csv(DATA / "matches.csv")
    a = pd.DataFrame({"match_id": M.match_id, "source": "statsbomb", "competition": M.competition,
                      "season_start": M.season.map(season_start), "date": M.date, "home": M.home, "away": M.away,
                      "home_score": M.home_score, "away_score": M.away_score})
    W = S[S.source == "wyscout"]
    h = W[W.is_home].groupby("match_id").team.first(); aw = W[~W.is_home].groupby("match_id").team.first()
    first = W.groupby("match_id").first()
    w = pd.DataFrame({"match_id": first.index, "source": "wyscout", "competition": first.competition.values,
                      "season_start": first.season_start.values, "date": first.date.values})
    w["home"] = w.match_id.map(h); w["away"] = w.match_id.map(aw)
    # a side without a shot: take it from the other side's opponent column
    opp_of_home = W[W.is_home].groupby("match_id").opponent.first(); opp_of_away = W[~W.is_home].groupby("match_id").opponent.first()
    miss_h = w.home.isna(); w.loc[miss_h, "home"] = w[miss_h].match_id.map(opp_of_away)
    miss_a = w.away.isna(); w.loc[miss_a, "away"] = w[miss_a].match_id.map(opp_of_home)
    w["home_score"] = np.nan; w["away_score"] = np.nan    # Wyscout file has no final score (own goals unknown)
    out = pd.concat([a, w], ignore_index=True).sort_values(["date", "match_id"]).reset_index(drop=True)
    for c in ("home_score", "away_score"):
        out[c] = out[c].astype("Int64")
    check("matches: unique id", not out.match_id.duplicated().any())
    check("matches: every shot has its match", S.match_id.isin(out.match_id).all())
    check("matches: home and away known", out.home.notna().all() and out.away.notna().all())
    return out


def build_player_matches(sb_link, wy_link):
    T = pd.read_csv(DATA / "tm_player_matches.csv.gz")
    T["season_start"] = T.season_label.map(season_start)
    T["result"] = T.score.astype(str)
    T["opponent"] = T.opponent.replace({'Футбольный клуб "Локомотив" Москва': "Lokomotiv Moscow"})
    P = pd.read_csv(DATA / "player_match_stats.csv", usecols=["date", "player_id", "shots", "np_xg", "xa"])
    P["tm_player_id"] = P.player_id.map(sb_link)
    Q = pd.read_csv(DATA / "wy_player_match_stats.csv", usecols=["date", "wy_player_id", "shots", "np_xg", "xa"])
    Q["tm_player_id"] = Q.wy_player_id.map(wy_link)
    E = pd.concat([P, Q])[["tm_player_id", "date", "shots", "np_xg", "xa"]].dropna(subset=["tm_player_id"])
    E = E.groupby(["tm_player_id", "date"], as_index=False).sum()
    E["tm_player_id"] = E.tm_player_id.astype(int)
    T = T.merge(E, on=["tm_player_id", "date"], how="left")
    event = T.season_start.isin([2015, 2017]) & (T.competition != "Champions League")
    for c in ("shots", "np_xg", "xa"):
        T.loc[~event, c] = np.nan                           # only where an event source covers the season
    T["np_xg"], T["xa"] = T.np_xg.round(3), T.xa.round(3)
    T["shots"] = T.shots.astype("Int64")
    cols = ["tm_player_id", "competition", "season_start", "date", "game_id", "opponent", "result", "started", "minutes",
            "goals", "assists", "yellow_cards", "red_cards", "shots", "np_xg", "xa"]
    T = T[cols].sort_values(["tm_player_id", "date", "competition"]).reset_index(drop=True)
    check("player_matches: unique (player, game)", not T.duplicated(["tm_player_id", "game_id"]).any())
    S = pd.read_csv(APP / "player_seasons_all.csv", usecols=["tm_player_id", "competition", "season_start", "goals", "minutes"])
    G = T.groupby(["tm_player_id", "competition", "season_start"]).agg(g=("goals", "sum"), m=("minutes", "sum")).reset_index()
    J = G.merge(S, on=["tm_player_id", "competition", "season_start"])
    check("player_matches: goals per season = player_seasons_all goals", (J.g == J.goals).mean() > 0.999,
          f"({(J.g == J.goals).mean():.4f} of {len(J)} seasons)")
    check("player_matches: event columns only for 2015-16 / 2017-18 league games",
          T[~T.season_start.isin([2015, 2017])].np_xg.isna().all())
    return T


if __name__ == "__main__":
    sb_link, wy_link = links(); names = tm_names()
    S = build_shots(sb_link, wy_link, names)
    M = build_matches(S)
    PM = build_player_matches(sb_link, wy_link)
    to_app_csv(S, APP / "shots.csv.gz", gz=True); to_app_csv(M, APP / "matches.csv"); to_app_csv(PM, APP / "player_matches.csv.gz", gz=True)
    summary = [f"shots: {len(S)} ({(S.source == 'statsbomb').sum()} StatsBomb, {(S.source == 'wyscout').sum()} Wyscout), "
               f"linked to a Transfermarkt player: {S.tm_player_id.notna().mean():.1%}",
               f"matches: {len(M)}", f"player_matches: {len(PM)} appearances, with event data: {PM.np_xg.notna().sum()}"]
    write_atomic(APP / "extras_report.txt", "\n".join(summary + [""] + checks) + "\n")
    print("\n".join(summary + checks))
