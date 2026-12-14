#!/usr/bin/env python3
"""Build the two files the Java app reads (the last pipeline step).

Usage:   python3 build_app_dataset.py      (after link_players.py; reads only files in data/)
Outputs (data/app/, copied unchanged to the repo's src/main/resources/data/):
  player_seasons_all.csv   one row per player x competition x season, 2015-16 .. 2025-26
  stat_definitions.csv     one row per statistic column of player_seasons_all.csv
  data_quality_report.txt  every check below, with counts; the script stops if a check fails

What goes into player_seasons_all.csv
  * Transfermarkt basics for every row: apps, starts, minutes, goals, assists, cards, club, role, age, height,
    market value. Goals, assists, minutes and cards ALWAYS come from Transfermarkt (one definition for every season).
  * Event statistics (shots, xG, xA, passes, dribbles, duels, ...) only where an event source covers the WHOLE
    player-season:
        2015-16  StatsBomb   (xG by StatsBomb)        stats_level = event_provider_xg
        2017-18  Wyscout     (xG by my own model)      stats_level = event_model_xg
    "Covers the whole season" = the source's minutes are 88% .. 120% of Transfermarkt's minutes (or within 30 min).
    This drops the 2015-16 Bundesliga players StatsBomb only saw in one or two of its 34 matches, and the
    Champions League rows (StatsBomb only has the finals). StatsBomb counts stoppage time, so its minutes run
    about 4% higher than Transfermarkt's.
  * Totals only. Per 90 and percentiles are computed by the Java app (SDD 3.3). Ratios (%, per shot) are stored,
    because they cannot be rebuilt from per-90 values.
  * Missing = empty cell, never 0.

File format (so a plain split(",", -1) works): UTF-8, header row, comma separator, "\\n" line ends, no quoting:
no cell contains a comma, a double quote or a line break. Booleans are true / false. Whole numbers have no ".0".
"""
from common import *

OUT = DATA / "app"
ATTACK_ROLES = ["Striker", "Attacking Mid", "Winger"]
MIN_MINUTES = 900
COVER_LO, COVER_HI, COVER_ABS = 0.88, 1.20, 30
LEVEL = {2015: "event_provider_xg", 2017: "event_model_xg"}

# key: (label, category, kind, higher_is_better, availability, description)
#   category = StatCategory enum name, kind = StatKind enum name, availability: all | event | statsbomb
STATS = {
    # --- Transfermarkt, every season ---
    "goals": ("Goals", "SCORING", "COUNT", True, "all", "Goals scored (penalties included; own goals excluded). Source: Transfermarkt"),
    "assists": ("Assists", "CREATING", "COUNT", True, "all", "Assists as counted by Transfermarkt"),
    "yellow_cards": ("Yellow cards", "DISCIPLINE", "COUNT", False, "all", "Yellow cards. Source: Transfermarkt"),
    "red_cards": ("Red cards", "DISCIPLINE", "COUNT", False, "all", "Red cards (a second yellow counts as red). Source: Transfermarkt"),
    # --- event data, 2015-16 and 2017-18 ---
    "np_goals": ("Non-penalty goals", "SCORING", "COUNT", True, "event", "Goals from open play and set pieces (penalties excluded). Source: event data"),
    "pens_scored": ("Penalties scored", "SCORING", "COUNT", True, "event", "In-match penalties scored"),
    "pens_taken": ("Penalties taken", "SCORING", "COUNT", True, "event", "In-match penalties taken"),
    "shots": ("Shots", "SCORING", "COUNT", True, "event", "Shots (penalties included)"),
    "np_shots": ("Non-penalty shots", "SCORING", "COUNT", True, "event", "Shots (penalties excluded)"),
    "shots_on_target": ("Shots on target", "SCORING", "COUNT", True, "event", "Shots that were scored or saved"),
    "shots_in_box": ("Shots in box", "SCORING", "COUNT", True, "event", "Shots taken inside the penalty area"),
    "np_xg": ("Non-penalty xG", "SCORING", "COUNT", True, "event", "Non-penalty expected goals: the summed chance that each shot is scored. 2015-16: StatsBomb xG; 2017-18: my own model (Wyscout has no xG)"),
    "headed_shots": ("Headed shots", "AERIAL", "COUNT", True, "event", "Shots with the head"),
    "headed_goals": ("Headed goals", "AERIAL", "COUNT", True, "event", "Goals with the head"),
    "key_passes": ("Key passes", "CREATING", "COUNT", True, "event", "Passes that set up a shot: the last pass to the shooter (assists included)"),
    "xa": ("Expected assists (xA)", "CREATING", "COUNT", True, "event", "The xG of the shots this player's passes set up (same xG source as np_xg)"),
    "passes": ("Passes", "PASSING", "COUNT", True, "event", "Passes attempted"),
    "passes_completed": ("Passes completed", "PASSING", "COUNT", True, "event", "Passes that reached a team-mate"),
    "progressive_passes": ("Progressive passes", "PASSING", "COUNT", True, "event", "Completed passes that move the ball at least 25% closer to goal and start outside the own third"),
    "passes_into_box": ("Passes into box", "PASSING", "COUNT", True, "event", "Completed passes ending in the opponent's penalty area that started outside it"),
    "crosses": ("Crosses", "PASSING", "COUNT", True, "event", "Crosses attempted"),
    "crosses_completed": ("Crosses completed", "PASSING", "COUNT", True, "event", "Crosses that reached a team-mate"),
    "through_balls": ("Through balls", "PASSING", "COUNT", True, "event", "Through balls attempted"),
    "dribbles": ("Dribbles", "CARRYING", "COUNT", True, "event", "Take-ons attempted"),
    "dribbles_completed": ("Dribbles completed", "CARRYING", "COUNT", True, "event", "Take-ons that beat the opponent"),
    "touches_in_box": ("Touches in box", "CARRYING", "COUNT", True, "event", "On-ball actions inside the opponent's penalty area"),
    "aerials_won": ("Aerial duels won", "AERIAL", "COUNT", True, "event", "Aerial duels won"),
    "aerials_lost": ("Aerial duels lost", "AERIAL", "COUNT", False, "event", "Aerial duels lost"),
    "tackles": ("Tackles", "DEFENDING", "COUNT", True, "event", "Tackles attempted"),
    "tackles_won": ("Tackles won", "DEFENDING", "COUNT", True, "event", "Tackles that won the ball"),
    "interceptions": ("Interceptions", "DEFENDING", "COUNT", True, "event", "Opponent passes intercepted"),
    "fouls_committed": ("Fouls committed", "DISCIPLINE", "COUNT", False, "event", "Fouls committed"),
    "offsides": ("Offsides", "DISCIPLINE", "COUNT", False, "event", "Times caught offside"),
    # --- StatsBomb only (2015-16) ---
    "progressive_carries": ("Progressive carries", "CARRYING", "COUNT", True, "statsbomb", "Carries that move the ball at least 25% closer to goal (at least 5 yards) and start outside the own third"),
    "carries_into_box": ("Carries into box", "CARRYING", "COUNT", True, "statsbomb", "Carries that enter the opponent's penalty area"),
    "dispossessed": ("Dispossessed", "BALL_SECURITY", "COUNT", False, "statsbomb", "Times tackled and lost the ball"),
    "miscontrols": ("Miscontrols", "BALL_SECURITY", "COUNT", False, "statsbomb", "Poor touches that lost the ball"),
    "recoveries": ("Ball recoveries", "DEFENDING", "COUNT", True, "statsbomb", "Loose balls recovered"),
    "pressures": ("Pressures", "DEFENDING", "COUNT", True, "statsbomb", "Pressure applied to an opponent on the ball"),
    "pressures_att_third": ("Pressures in attacking third", "DEFENDING", "COUNT", True, "statsbomb", "Pressures applied in the attacking third"),
    "blocks": ("Blocks", "DEFENDING", "COUNT", True, "statsbomb", "Shots or passes blocked"),
    "fouls_won": ("Fouls won", "DISCIPLINE", "COUNT", True, "statsbomb", "Fouls suffered"),
    # --- ratios (shown unchanged on every scale; empty when the denominator is 0) ---
    "conversion_pct": ("Conversion %", "RATIO", "RATIO", True, "event", "Non-penalty goals per non-penalty shot (in %)"),
    "on_target_pct": ("Shots on target %", "RATIO", "RATIO", True, "event", "Shots on target per shot (in %)"),
    "xg_per_shot": ("xG per shot", "RATIO", "RATIO", True, "event", "Average chance quality: non-penalty xG per non-penalty shot"),
    "np_goals_minus_xg": ("Goals minus xG", "RATIO", "RATIO", True, "event", "Finishing over the season: non-penalty goals minus non-penalty xG (positive = scored more than expected)"),
    "pass_completion_pct": ("Pass completion %", "RATIO", "RATIO", True, "event", "Passes completed per pass attempted (in %)"),
    "cross_completion_pct": ("Cross completion %", "RATIO", "RATIO", True, "event", "Crosses completed per cross attempted (in %)"),
    "dribble_success_pct": ("Dribble success %", "RATIO", "RATIO", True, "event", "Take-ons completed per take-on attempted (in %)"),
    "aerial_win_pct": ("Aerial win %", "RATIO", "RATIO", True, "event", "Aerial duels won per aerial duel (in %)"),
    "tackle_win_pct": ("Tackle win %", "RATIO", "RATIO", True, "event", "Tackles won per tackle attempted (in %)"),
}
RADAR = ["goals", "np_xg", "xa", "key_passes", "progressive_passes", "dribbles_completed", "aerials_won", "tackles_won"]
TM_STATS = [k for k, v in STATS.items() if v[4] == "all"]
EVENT_COUNTS = [k for k, v in STATS.items() if v[4] in ("event", "statsbomb") and v[2] == "COUNT"]
SB_ONLY = [k for k, v in STATS.items() if v[4] == "statsbomb"]
RATIOS = [k for k, v in STATS.items() if v[2] == "RATIO"]
FLOAT_STATS = {"np_xg", "xa"} | set(RATIOS)

ID_COLS = ["tm_player_id", "player", "club", "competition", "season_start", "season_label", "role", "main_position",
           "age", "height_cm", "apps", "starts", "minutes", "market_value_eur", "qualified", "stats_level",
           "event_minutes"]
CLUB_FIX = {'Футбольный клуб "Локомотив" Москва': "Lokomotiv Moscow"}


def pct(num, den):
    return np.where(den > 0, num / den.where(den > 0) * 100, np.nan)


def attach(A, ev, id_col, season):
    """copy event totals onto the Transfermarkt rows they cover; returns the coverage table for the report"""
    rows = A[(A.season_start == season) & A[id_col].notna() & A.competition.ne("Champions League")]
    ev = ev.rename(columns={"minutes": "ev_minutes"}).set_index(["competition", id_col])
    keys = list(zip(rows.competition, rows[id_col].astype(int)))
    found = [k in ev.index for k in keys]
    rows = rows[found]; E = ev.loc[[k for k, f in zip(keys, found) if f]]
    r = E.ev_minutes.values / rows.minutes.values
    full = ((r >= COVER_LO) & (r <= COVER_HI)) | (np.abs(E.ev_minutes.values - rows.minutes.values) <= COVER_ABS)
    idx = rows.index[full]
    for c in EVENT_COUNTS:
        if c in E.columns: A.loc[idx, c] = E[c].values[full]
    A.loc[idx, "event_minutes"] = E.ev_minutes.values[full].round()
    A.loc[idx, "stats_level"] = LEVEL[season]
    part = rows[~full].assign(ev_minutes=E.ev_minutes.values[~full])
    return part[["competition", "player", "club", "minutes", "ev_minutes", "qualified"]]


def fmt(v, is_float):
    if v is None or (isinstance(v, float) and np.isnan(v)) or v is pd.NA: return ""
    if isinstance(v, (bool, np.bool_)): return "true" if v else "false"
    if isinstance(v, (int, np.integer)): return str(int(v))
    if isinstance(v, (float, np.floating)):
        if not is_float and float(v).is_integer(): return str(int(v))
        return f"{v:.3f}".rstrip("0").rstrip(".") if is_float else str(round(float(v), 3))
    return str(v)


def write_plain_csv(df, path, float_cols):
    lines = [",".join(df.columns)]
    fl = [c in float_cols for c in df.columns]
    for row in df.itertuples(index=False):
        lines.append(",".join(fmt(v, f) for v, f in zip(row, fl)))
    write_atomic(path, "\n".join(lines) + "\n")


if __name__ == "__main__":
    TM = pd.read_csv(DATA / "tm_player_seasons.csv")
    LINK = pd.read_csv(DATA / "player_links.csv")
    SB = pd.read_csv(DATA / "player_season_stats.csv").rename(columns={"player_id": "sb_player_id"})
    WY = pd.read_csv(DATA / "wy_player_seasons.csv")
    SB = SB[SB.season == "2015-16"]

    A = TM.copy()
    A["club"] = A.club.replace(CLUB_FIX)
    A["sb_player_id"] = A.tm_player_id.map(LINK.dropna(subset=["sb_player_id"]).set_index("tm_player_id").sb_player_id)
    A["wy_player_id"] = A.tm_player_id.map(LINK.dropna(subset=["wy_player_id"]).set_index("tm_player_id").wy_player_id)
    A["stats_level"] = "basic"; A["event_minutes"] = np.nan
    for c in EVENT_COUNTS: A[c] = np.nan
    part_sb = attach(A, SB, "sb_player_id", 2015)
    part_wy = attach(A, WY, "wy_player_id", 2017)

    A["conversion_pct"] = pct(A.np_goals, A.np_shots)
    A["on_target_pct"] = pct(A.shots_on_target, A.shots)
    A["xg_per_shot"] = np.where(A.np_shots > 0, A.np_xg / A.np_shots.where(A.np_shots > 0), np.nan)
    A["np_goals_minus_xg"] = A.np_goals - A.np_xg
    A["pass_completion_pct"] = pct(A.passes_completed, A.passes)
    A["cross_completion_pct"] = pct(A.crosses_completed, A.crosses)
    A["dribble_success_pct"] = pct(A.dribbles_completed, A.dribbles)
    A["aerial_win_pct"] = pct(A.aerials_won, A.aerials_won + A.aerials_lost)
    A["tackle_win_pct"] = pct(A.tackles_won, A.tackles)
    for c in ("np_xg", "xa", "xg_per_shot", "np_goals_minus_xg"): A[c] = A[c].round(3)
    for c in RATIOS: A[c] = A[c].round(3) if c in ("xg_per_shot", "np_goals_minus_xg") else A[c].round(1)

    # one name and one height per person (Transfermarkt's latest spelling)
    A["player"] = A.groupby("tm_player_id").player.transform("last")
    A["height_cm"] = A.groupby("tm_player_id").height_cm.transform("max")
    A["qualified"] = A.role.isin(ATTACK_ROLES) & (A.minutes >= MIN_MINUTES) & A.competition.ne("Champions League")
    for c in ("apps", "starts", "minutes", "height_cm", "market_value_eur", "season_start", "tm_player_id",
              "event_minutes", *TM_STATS, *[c for c in EVENT_COUNTS if c not in FLOAT_STATS]):
        A[c] = A[c].round().astype("Int64")
    A = A[ID_COLS + list(STATS)].sort_values(["season_start", "competition", "club", "player"], na_position="last")
    A = A.reset_index(drop=True)

    # ------------------------------------------------------------------ checks
    chk, fails = [], []
    def check(name, bad, detail=""):
        n = int(bad.sum()) if hasattr(bad, "sum") else int(bad)
        chk.append(f"[{'ok' if n == 0 else 'FAIL'}] {name}: {n}{('  ' + detail) if detail else ''}")
        if n: fails.append(name)
    ev = A.stats_level.ne("basic")
    check("duplicate (tm_player_id, competition, season_start)", A.duplicated(["tm_player_id", "competition", "season_start"]))
    check("ids with more than one name", A.groupby("tm_player_id").player.nunique() > 1)
    check("unknown competition", ~A.competition.isin(TM_COMPS.values()))
    check("season outside 2015..2025", ~A.season_start.between(2015, 2025))
    check("unknown role", ~A.role.isin(ATTACK_ROLES + ["Other"]))
    check("unknown stats_level", ~A.stats_level.isin(["basic", *LEVEL.values()]))
    check("minutes <= 0", A.minutes <= 0)
    check("starts > apps", A.starts > A.apps)
    check("minutes > 120 x apps", A.minutes > 120 * A.apps)
    check("qualified rule broken", A.qualified != (A.role.isin(ATTACK_ROLES) & (A.minutes >= MIN_MINUTES) & A.competition.ne("Champions League")))
    check("event row outside 2015-16 / 2017-18", ev & ~A.season_start.isin(LEVEL))
    check("Champions League row with event data", ev & A.competition.eq("Champions League"))
    check("event row missing a radar statistic", ev & A[RADAR].isna().any(axis=1))
    check("basic row with an event statistic", ~ev & A[EVENT_COUNTS + RATIOS].notna().any(axis=1))
    check("Wyscout row with a StatsBomb-only statistic", A.stats_level.eq("event_model_xg") & A[SB_ONLY].notna().any(axis=1))
    check("negative count", (A[TM_STATS + EVENT_COUNTS] < 0).any(axis=1))
    for small, big in [("np_shots", "shots"), ("shots_on_target", "shots"), ("np_goals", "np_shots"), ("shots_in_box", "shots"),
                       ("headed_goals", "headed_shots"), ("pens_scored", "pens_taken"), ("passes_completed", "passes"),
                       ("crosses_completed", "crosses"), ("dribbles_completed", "dribbles"), ("tackles_won", "tackles"),
                       ("key_passes", "passes")]:
        check(f"{small} > {big}", A[small] > A[big])
    check("percentage outside 0..100", (A[[c for c in RATIOS if c.endswith("_pct")]].lt(0) | A[[c for c in RATIOS if c.endswith("_pct")]].gt(100)).any(axis=1))
    cov = A.event_minutes / A.minutes
    check("event coverage outside the rule", ev & ~(cov.between(COVER_LO - 0.005, COVER_HI + 0.005) | (A.event_minutes - A.minutes).abs().le(COVER_ABS + 1)))
    txt = A.select_dtypes(include=["object", "string"])
    check("cell with comma, quote or line break", txt.apply(lambda s: s.astype(str).str.contains(r'[,"\n\r]')).any(axis=1))
    check("statistic column without a definition", pd.Series([c not in STATS for c in A.columns if c not in ID_COLS]))
    check("radar axis without a definition", pd.Series([c not in STATS for c in RADAR]))

    spot = [("Luis Suárez", "La Liga", 2015, dict(goals=40, assists=18, minutes=3150, role="Striker", stats_level="event_provider_xg")),
            ("Lionel Messi", "La Liga", 2017, dict(goals=34, assists=14, stats_level="event_model_xg")),
            ("Harry Kane", "Premier League", 2015, dict(goals=25, stats_level="event_provider_xg")),
            ("Mesut Özil", "Champions League", 2015, dict(minutes=720, stats_level="basic", qualified=False))]
    for name, comp, season, want in spot:
        r = A[(A.player == name) & (A.competition == comp) & (A.season_start == season)]
        got = {k: (r[k].iat[0] if len(r) else None) for k in want}
        check(f"spot check {name} {comp} {season_label(season)} {want}", len(r) != 1 or any(got[k] != v for k, v in want.items()), "" if len(r) else "row not found")

    # ------------------------------------------------------------------ write
    OUT.mkdir(parents=True, exist_ok=True)
    write_plain_csv(A, OUT / "player_seasons_all.csv", FLOAT_STATS | {"age"})
    D = pd.DataFrame([dict(key=k, label=v[0], category=v[1], kind=v[2], higher_is_better=v[3], availability=v[4],
                           radar_axis=k in RADAR, description=v[5]) for k, v in STATS.items()])
    check("definition text with comma, quote or line break", D.description.str.contains(r'[,"\n\r]') | D.label.str.contains(r'[,"\n\r]'))
    write_plain_csv(D, OUT / "stat_definitions.csv", set())

    q = A[A.qualified]
    E = A[ev]
    med = (E[E.qualified].assign(**{c + "_p90": E[c] / E.minutes * 90 for c in RADAR})
           .groupby("stats_level")[[c + "_p90" for c in RADAR]].median().round(2).T)
    rep = ["player_seasons_all.csv", f"  rows {len(A)}, players {A.tm_player_id.nunique()}, columns {A.shape[1]}",
           f"  qualified attacker-seasons {len(q)} (Striker {int((q.role == 'Striker').sum())}, Winger {int((q.role == 'Winger').sum())}, "
           f"Attacking Mid {int((q.role == 'Attacking Mid').sum())})",
           f"  with event data {int(ev.sum())} (StatsBomb 2015-16 {int((A.stats_level == 'event_provider_xg').sum())}, "
           f"Wyscout 2017-18 {int((A.stats_level == 'event_model_xg').sum())}); qualified with event data {int(q.stats_level.ne('basic').sum())}",
           f"  missing: age {int(A.age.isna().sum())}, height {int(A.height_cm.isna().sum())}, market value {int(A.market_value_eur.isna().sum())}, "
           f"club {int(A.club.isna().sum())} (Champions League opponents outside the big 5)",
           "", "checks:", *chk,
           "", "qualified attacker-seasons by season and data level:",
           q.groupby(["season_label", "stats_level"]).size().unstack(fill_value=0).to_string(),
           "", "qualified attacker-seasons in the event seasons by competition:",
           q[q.season_start.isin(LEVEL)].groupby(["season_label", "competition", "stats_level"]).size().unstack(fill_value=0).to_string(),
           "", "linked to an event source but left as basic because the source saw only part of the season "
               f"(StatsBomb {len(part_sb)}, Wyscout {len(part_wy)}); qualified ones:",
           pd.concat([part_sb.assign(src="StatsBomb"), part_wy.assign(src="Wyscout")]).query("qualified")
             .drop(columns="qualified").to_string(index=False),
           "", "median per 90 of the radar statistics, qualified attackers (the two providers count slightly differently;",
           "percentiles compare players within one season, so each season is internally consistent):", med.to_string()]
    write_atomic(OUT / "data_quality_report.txt", "\n".join(rep) + "\n"); print("\n".join(rep))
    if fails:
        raise SystemExit(f"{len(fails)} check(s) failed: {fails}")
