#!/usr/bin/env python3
"""Link the same player across the three sources (no shared ids exist between them).

Usage:   python3 link_players.py     (after build_player_stats / build_transfermarkt / build_wyscout)
Outputs:
  data/player_links.csv   tm_player_id <-> sb_player_id <-> wy_player_id, with how each link was made
  data/link_report.txt

Matching rules
  pass 1  Wyscout -> Transfermarkt    same date of birth AND similar name (surname or full name)      -> 'dob+name'
          StatsBomb -> Transfermarkt  same league + season, similar name (full name or nickname),
                                      minutes within 25% of each other                                -> 'name+minutes'
          a pass-1 link is kept only when exactly one candidate passes, on both sides.
  pass 2  for player-seasons still unlinked in 2015-16 (StatsBomb) or 2017-18 (Wyscout): same league + season,
          one name's words contain the other's (or same surname + first initial), minutes within 12% (+30 min); pairs are taken best-first and each player
          is used once                                                                                 -> 'name+minutes (pass 2)'
          (catches e.g. "J. Cordoba" / "Jhon Cordoba" or a different date of birth in the two sources)

The app-ready table is built afterwards by build_app_dataset.py.
"""
from difflib import SequenceMatcher
from common import *

ATTACK_ROLES = ["Striker", "Attacking Mid", "Winger"]


def toks(s):
    s = "".join(c for c in unicodedata.normalize("NFKD", str(s)) if not unicodedata.combining(c)).lower()
    return set(re.findall(r"[a-z]+", s))


def similar(a, b):
    ta, tb = toks(a), toks(b)
    if not ta or not tb: return 0.0
    if ta <= tb or tb <= ta: return 1.0
    return max(len(ta & tb) / min(len(ta), len(tb)), SequenceMatcher(None, norm_name(a), norm_name(b)).ratio())


def name_match(ev_name, tm_name):
    """pass-2 rule: one name's words contain the other's, or same surname + same first initial.
    Returns the word overlap (Jaccard, > 0) when the rule holds, else 0."""
    a, b = toks(ev_name), toks(tm_name)
    if not a or not b: return 0.0

    tm_words = [t for t in re.findall(r"[a-z]+", "".join(c for c in unicodedata.normalize("NFKD", str(tm_name))
                                                            if not unicodedata.combining(c)).lower())]
    ok = a <= b or b <= a or (len(tm_words) > 1 and tm_words[-1] in a and tm_words[0][0] in {t[0] for t in a})
    return len(a & b) / len(a | b) if ok else 0.0


CLUB_STOP = {"fc", "cf", "club", "de", "ac", "as", "ss", "us", "rc", "ca", "cd", "sd", "ud", "sc", "ssc", "afc", "sv",
             "vfl", "vfb", "tsg", "fsv", "ogc", "losc", "calcio", "futbol", "football", "spa", "s", "p", "a", "the", "city",
             "united", "real", "olympique", "sporting", "athletic", "atletico", "stade", "girondins", "bc", "and", "hove"}


def club_match(a, b):
    """1 when the two club names share a distinctive word ("Rayo Vallecano" / "Rayo Vallecano de Madrid"), else 0"""
    return float(bool((toks(a) - CLUB_STOP) & (toks(b) - CLUB_STOP)))


if __name__ == "__main__":
    TM = pd.read_csv(DATA / "tm_player_seasons.csv"); TP = pd.read_csv(DATA / "tm_players.csv")
    SB = pd.read_csv(DATA / "player_season_stats.csv"); WY = pd.read_csv(DATA / "wy_player_seasons.csv")
    links = []

    # ---- Wyscout -> Transfermarkt by date of birth + name ----
    tp = TP.dropna(subset=["date_of_birth"]).copy(); tp["dob"] = tp.date_of_birth.str[:10]
    by_dob = {k: g for k, g in tp.groupby("dob")}
    for r in WY.drop_duplicates("wy_player_id").itertuples():
        c = by_dob.get(str(r.birth_date)[:10])
        if c is None: continue
        sc = c.apply(lambda t: max(similar(r.full_name, t["name"]), similar(r.player, t["name"])), axis=1)
        ok = c[sc >= 0.6]
        if len(ok) == 1: links.append(dict(tm_player_id=ok.tm_player_id.iat[0], wy_player_id=r.wy_player_id, wy_method="dob+name"))

    # ---- StatsBomb -> Transfermarkt by league-season + name + minutes ----
    sb_links = []
    tm15 = TM[TM.season_label == "2015-16"]
    for r in SB[SB.competition.ne("Champions League")].itertuples():
        c = tm15[tm15.competition == r.competition]
        sc = c.player.apply(lambda n: max(similar(r.player, n), similar(r.nickname, n) if isinstance(r.nickname, str) else 0))
        mins_ok = (c.minutes - r.minutes).abs() <= 0.25 * np.maximum(c.minutes, r.minutes) + 45
        ok = c[(sc >= 0.75) & mins_ok]
        if len(ok) > 1: ok = ok[sc[ok.index] == sc[ok.index].max()]
        if len(ok) == 1: sb_links.append(dict(tm_player_id=ok.tm_player_id.iat[0], sb_player_id=r.player_id, sb_method="name+minutes"))
    def one_to_one(df, src):
        df = df.drop_duplicates(["tm_player_id", src])
        return df[~df.tm_player_id.duplicated(keep=False) & ~df[src].duplicated(keep=False)]
    L = one_to_one(pd.DataFrame(links), "wy_player_id")
    S = one_to_one(pd.DataFrame(sb_links), "sb_player_id")

    # ---- pass 2: leftover player-seasons, same league + season, looser name, close minutes ----
    TM["k"] = TM.tm_player_id
    def pass2(ev, id_col, links_df, season, name_cols):
        used_tm, used_ev = set(links_df.tm_player_id), set(links_df[id_col])
        tm = TM[(TM.season_start == season) & ~TM.tm_player_id.isin(used_tm) & TM.competition.ne("Champions League")]
        ev = ev[~ev[id_col].isin(used_ev) & ev.competition.ne("Champions League")]
        cand = []
        for comp, e in ev.groupby("competition"):
            t = tm[tm.competition == comp]
            for r in e.itertuples():
                close = t[(t.minutes - getattr(r, "minutes")).abs() <= 0.12 * np.maximum(t.minutes, r.minutes) + 30]
                for u in close.itertuples():
                    sim = max(name_match(getattr(r, c), u.player) for c in name_cols if isinstance(getattr(r, c), str))
                    if sim > 0:
                        cand.append((sim + 0.5 * club_match(r.team, u.club) - abs(u.minutes - r.minutes) / max(u.minutes, r.minutes, 1),
                                     u.tm_player_id, getattr(r, id_col), u.player, getattr(r, name_cols[0]), comp))
        out, a, b = [], set(), set()
        for sc, t_id, e_id, tn, en, comp in sorted(cand, reverse=True):
            if t_id in a or e_id in b: continue
            a.add(t_id); b.add(e_id); out.append(dict(tm_player_id=t_id, **{id_col: e_id}, tm_name=tn, ev_name=en, competition=comp))
        return pd.DataFrame(out, columns=["tm_player_id", id_col, "tm_name", "ev_name", "competition"])

    S2 = pass2(SB.rename(columns={"player_id": "sb_player_id"}), "sb_player_id", S, 2015, ["player", "nickname"])
    L2 = pass2(WY, "wy_player_id", L, 2017, ["full_name", "player"])
    S = pd.concat([S, S2.assign(sb_method="name+minutes (pass 2)")[["tm_player_id", "sb_player_id", "sb_method"]]])
    L = pd.concat([L, L2.assign(wy_method="name+minutes (pass 2)")[["tm_player_id", "wy_player_id", "wy_method"]]])
    LINK = pd.merge(L, S, on="tm_player_id", how="outer").sort_values("tm_player_id")
    LINK["wy_player_id"] = LINK.wy_player_id.astype("Int64"); LINK["sb_player_id"] = LINK.sb_player_id.astype("Int64")
    write_csv(LINK, DATA / "player_links.csv")

    rep = [f"Wyscout players linked to Transfermarkt: {len(L)} of {WY.wy_player_id.nunique()}  (pass 2 added {len(L2)})",
           f"StatsBomb players linked to Transfermarkt: {len(S)} of {SB[SB.competition.ne('Champions League')].player_id.nunique()}  (pass 2 added {len(S2)})",
           "", "pass 2 links (check by eye):",
           S2.assign(src="StatsBomb").to_string(index=False) if len(S2) else "  StatsBomb: none",
           L2.assign(src="Wyscout").to_string(index=False) if len(L2) else "  Wyscout: none"]
    write_atomic(DATA / "link_report.txt", "\n".join(rep) + "\n"); print("\n".join(rep))
