#!/usr/bin/env python3
"""Multi-season player data 2015-16 .. 2025-26 from transfermarkt-datasets (CC0).

Covers the big-5 leagues + UEFA Champions League, every match. Per appearance it has goals, assists, minutes and
cards (no shots, no xG). Per player: date of birth, height, foot, position, market value history.

Usage:   python3 build_transfermarkt.py      (downloads ~240 MB of .csv.gz once into raw/tm/)
Outputs:
  data/tm_players.csv              one row per player who played in these competitions: bio + latest market value
  data/tm_player_seasons.csv       one row per player x competition x season: apps, starts, minutes, goals, assists,
                                   cards, per-90 values, role (from the positions he started at), age, market value
  data/tm_player_matches.csv       one row per appearance of an attacking player (for match-by-match form)
  data/tm_build_report.txt         coverage table
"""
from common import *

TABLES = ["players", "appearances", "games", "game_lineups", "player_valuations", "clubs"]
ROLE_TM = {"Centre-Forward": "Striker", "Second Striker": "Striker", "Attacking Midfield": "Attacking Mid",
           "Left Winger": "Winger", "Right Winger": "Winger", "Left Midfield": "Winger", "Right Midfield": "Winger"}
ATTACK_ROLES = ["Striker", "Attacking Mid", "Winger"]
MIN_MINUTES = 900


def load(name, **kw):
    f = download(f"{TM_URL}/{name}.csv.gz", RAW / "tm" / f"{name}.csv.gz")
    return pd.read_csv(f, **kw)


if __name__ == "__main__":
    G = load("games", usecols=["game_id", "competition_id", "season", "round", "date", "home_club_id", "away_club_id",
                               "home_club_name", "away_club_name", "home_club_goals", "away_club_goals"])
    G = G[G.competition_id.isin(TM_COMPS) & G.season.isin(TM_SEASONS)].copy()
    A = load("appearances", usecols=["game_id", "player_id", "player_club_id", "date", "player_name", "goals", "assists",
                                     "minutes_played", "yellow_cards", "red_cards"])
    A = A.merge(G[["game_id", "competition_id", "season"]], on="game_id")
    L = load("game_lineups", usecols=["game_id", "player_id", "type", "position"])
    L = L[L.game_id.isin(G.game_id)]
    A = A.merge(L.drop_duplicates(["game_id", "player_id"]), on=["game_id", "player_id"], how="left")
    A["started"] = A.type.eq("starting_lineup")
    A["competition"] = A.competition_id.map(TM_COMPS); A["season_label"] = A.season.map(season_label)

    P = load("players")
    V = load("player_valuations", usecols=["player_id", "date", "market_value_in_eur"])
    V["date"] = pd.to_datetime(V.date)
    C = load("clubs", usecols=["club_id", "name"]).set_index("club_id").name

    # ---- per player-season ----
    key = ["competition", "season_label", "season", "player_id"]
    S = A.groupby(key).agg(player=("player_name", "first"), club_id=("player_club_id", lambda s: s.mode().iat[0]),
                           apps=("game_id", "nunique"), starts=("started", "sum"), minutes=("minutes_played", "sum"),
                           goals=("goals", "sum"), assists=("assists", "sum"), yellow_cards=("yellow_cards", "sum"),
                           red_cards=("red_cards", "sum")).reset_index()
    S["club"] = S.club_id.map(C)
    # role = the position he started at most often that season (falls back to his listed position)
    st = A[A.started & A.position.notna()].groupby(key + ["position"]).size().reset_index(name="n")
    st = st.sort_values("n").drop_duplicates(key, keep="last").set_index(key).position
    S["main_position"] = S.set_index(key).index.map(st)
    S["main_position"] = S.main_position.fillna(S.player_id.map(P.set_index("player_id").sub_position))
    S["role"] = S.main_position.map(ROLE_TM).fillna("Other")
    for c in ("goals", "assists"):
        S[c + "_p90"] = np.where(S.minutes > 0, S[c] / S.minutes * 90, np.nan).round(3)
    S["goal_contributions_p90"] = (S.goals_p90 + S.assists_p90).round(3)
    S["minutes_per_goal"] = np.where(S.goals > 0, S.minutes / S.goals, np.nan).round(1)
    # age on 1 January of the season (FIFA convention) and market value at the end of the season (30 June)
    dob = pd.to_datetime(S.player_id.map(P.set_index("player_id").date_of_birth))
    S["age"] = ((pd.to_datetime((S.season + 1).astype(str) + "-01-01") - dob).dt.days / 365.25).round(1)
    S["height_cm"] = S.player_id.map(P.set_index("player_id").height_in_cm)
    end = pd.to_datetime((S.season + 1).astype(str) + "-06-30")
    Vs = V.sort_values("date")
    mv = pd.merge_asof(pd.DataFrame({"date": end, "player_id": S.player_id, "i": S.index}).sort_values("date"), Vs,
                       on="date", by="player_id", direction="backward").set_index("i").market_value_in_eur
    S["market_value_eur"] = mv
    S["qualified"] = S.role.isin(ATTACK_ROLES) & (S.minutes >= MIN_MINUTES) & S.competition.ne("Champions League")
    Q = S[S.qualified]
    for c in ("goals_p90", "assists_p90", "goal_contributions_p90"):
        S[c + "_pct"] = np.nan
        S.loc[Q.index, c + "_pct"] = Q.groupby(["season", "role"])[c].rank(pct=True).mul(100).round(1)
    S = S.drop(columns=["club_id"]).rename(columns={"player_id": "tm_player_id", "season": "season_start"})
    write_csv(S.sort_values(["competition", "season_start", "club", "player"]), DATA / "tm_player_seasons.csv")

    # ---- player bio (players who appear in these competitions) ----
    ids = set(S.tm_player_id)
    B = P[P.player_id.isin(ids)][["player_id", "name", "first_name", "last_name", "date_of_birth", "country_of_citizenship",
                                  "position", "sub_position", "foot", "height_in_cm", "market_value_in_eur",
                                  "highest_market_value_in_eur", "current_club_name"]].rename(columns={"player_id": "tm_player_id"})
    write_csv(B, DATA / "tm_players.csv")

    # ---- match-by-match rows for attacking players only (form view) ----
    att = set(S[S.role.isin(ATTACK_ROLES)].tm_player_id)
    M = A[A.player_id.isin(att)].merge(G[["game_id", "home_club_id", "home_club_name", "away_club_name", "home_club_goals",
                                          "away_club_goals", "round"]], on="game_id")
    home = M.player_club_id == M.home_club_id
    M["opponent"] = np.where(home, M.away_club_name, M.home_club_name)
    M["score"] = np.where(home, M.home_club_goals.astype("Int64").astype(str) + "-" + M.away_club_goals.astype("Int64").astype(str),
                          M.away_club_goals.astype("Int64").astype(str) + "-" + M.home_club_goals.astype("Int64").astype(str))
    M = M.rename(columns={"player_id": "tm_player_id", "minutes_played": "minutes"})
    M = M[["competition", "season_label", "date", "round", "game_id", "tm_player_id", "player_name", "opponent", "score",
           "started", "position", "minutes", "goals", "assists", "yellow_cards", "red_cards"]]
    write_csv(M.sort_values(["tm_player_id", "date"]), DATA / "tm_player_matches.csv")

    rep = (S.groupby(["season_label", "competition"]).agg(players=("tm_player_id", "nunique"), goals=("goals", "sum"),
                                                          assists=("assists", "sum"), qualified=("qualified", "sum"))
           .unstack("competition"))
    games = G.groupby(["season", "competition_id"]).size().unstack()
    txt = f"games per season:\n{games.to_string()}\n\nplayer-seasons: {len(S)}  qualified attackers: {int(S.qualified.sum())}\n" \
          f"attacking-player appearances: {len(M)}\n\n{rep['qualified'].to_string()}\n"
    write_atomic(DATA / "tm_build_report.txt", txt); print(txt)
