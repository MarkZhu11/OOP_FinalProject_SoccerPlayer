"""Shared definitions for the football player comparison data pipeline.

Data sources (all open, no scraping):
  * StatsBomb Open Data   https://github.com/statsbomb/open-data   (non-commercial use, attribution)
      event data with xG: 2015/16 big-4 leagues (+34 Bundesliga matches), UCL finals 2016-18
  * Wyscout public dataset (Pappalardo et al. 2019, Scientific Data)   CC BY 4.0, figshare collection 4415000
      event data without xG: 2017/18 Premier League, La Liga, Serie A, Bundesliga, Ligue 1
  * transfermarkt-datasets (github.com/dcaribou/transfermarkt-datasets)   CC0
      goals / assists / minutes / cards per appearance, player bio and market values, 2012 - 2025/26

Rewritten from the original common.py (which read cached SofaScore files):
  * geometry() now converts StatsBomb coordinates (120 x 80 yards, attacking towards x = 120)
    instead of SofaScore percentages; the distance / goal-mouth angle formula is unchanged.
  * the markdown fences and the lost '*' operators of the pasted version are fixed.
"""
import json, math, os, tempfile, time, unicodedata, re, urllib.request
from pathlib import Path

import numpy as np
import pandas as pd

BASE = Path(__file__).resolve().parent
RAW, DATA = BASE / "raw", BASE / "data"
for p in (RAW, DATA):
    p.mkdir(parents=True, exist_ok=True)

SB_ROOT = "https://raw.githubusercontent.com/statsbomb/open-data/master/data"

# (competition_id, season_id) -> label. Full seasons except where noted.
COMPETITIONS = {
    (2, 27): ("Premier League", "2015-16"),
    (11, 27): ("La Liga", "2015-16"),
    (12, 27): ("Serie A", "2015-16"),
    (7, 27): ("Ligue 1", "2015-16"),
    (9, 27): ("Bundesliga", "2015-16"),        # partial: 34 matches only
    (16, 27): ("Champions League", "2015-16"),  # final only
    (16, 2): ("Champions League", "2016-17"),   # final only
    (16, 1): ("Champions League", "2017-18"),   # final only
}

TM_URL = "https://pub-e682421888d945d684bcae8890b0ec20.r2.dev/data"
TM_COMPS = {"GB1": "Premier League", "ES1": "La Liga", "IT1": "Serie A", "L1": "Bundesliga", "FR1": "Ligue 1",
            "CL": "Champions League"}
TM_SEASONS = range(2015, 2026)          # 2015 = 2015-16 ... 2025 = 2025-26

WY_ARTICLES = {"events": 14464685, "matches": 14464622, "players": 15073721, "teams": 15073697}
WY_COMPS = {"England": "Premier League", "Spain": "La Liga", "Italy": "Serie A", "Germany": "Bundesliga",
            "France": "Ligue 1"}


def season_label(start_year):
    return f"{start_year}-{str(start_year + 1)[-2:]}"


def download(url, dest, tries=4):
    """GET url -> dest (skipped when dest exists)."""
    dest = Path(dest)
    if dest.exists():
        return dest
    dest.parent.mkdir(parents=True, exist_ok=True)
    for k in range(tries):
        try:
            with urllib.request.urlopen(url, timeout=600) as r:
                write_atomic(dest, r.read())
            return dest
        except Exception:
            if k == tries - 1:
                raise
            time.sleep(2 ** k)


PEN_XG = 0.76          # fixed value for penalties (original project convention)
PITCH_L, PITCH_W = 105.0, 68.0
HALF_GOAL = 3.66       # metres


def norm_name(s):
    return re.sub(r"[^a-z]", "", "".join(c for c in unicodedata.normalize("NFKD", str(s))
                                         if not unicodedata.combining(c)).lower())


def write_atomic(path, text_or_bytes):
    path = Path(path); path.parent.mkdir(parents=True, exist_ok=True)
    fd, tmp = tempfile.mkstemp(dir=path.parent, prefix="." + path.name + ".", suffix=".tmp")
    with os.fdopen(fd, "wb" if isinstance(text_or_bytes, bytes) else "w") as fh:
        fh.write(text_or_bytes)
    os.chmod(tmp, 0o644); os.replace(tmp, path)


def write_csv(df, path):
    write_atomic(path, df.to_csv(index=False))


def get_json(rel, cache=True, tries=4):
    """GET {SB_ROOT}/{rel}; small files are cached under raw/, big event files are not."""
    f = RAW / rel
    if cache and f.exists():
        return json.loads(f.read_text())
    for k in range(tries):
        try:
            with urllib.request.urlopen(f"{SB_ROOT}/{rel}", timeout=60) as r:
                body = r.read()
            if cache:
                write_atomic(f, body)
            return json.loads(body)
        except Exception:
            if k == tries - 1:
                raise
            time.sleep(2 ** k)


def geometry(x, y):
    """StatsBomb location (x 0..120 towards goal, y 0..80) -> distance to goal centre (m),
    angle subtended by the goal mouth (deg). Same formula as the original SofaScore version."""
    if x is None or y is None or (isinstance(x, float) and math.isnan(x)):
        return np.nan, np.nan
    dx = (120.0 - x) * PITCH_L / 120.0
    dy = (y - 40.0) * PITCH_W / 80.0
    ang = abs(math.atan2(dy + HALF_GOAL, max(dx, 0.01)) - math.atan2(dy - HALF_GOAL, max(dx, 0.01))) * 180 / math.pi
    return math.hypot(dx, dy), ang


def inside_box(x, y):
    return x is not None and x >= 102 and 18 <= y <= 62


def pois_binom(p):
    """exact distribution of the number of goals from independent shots with chances p"""
    f = np.zeros(len(p) + 1); f[0] = 1.0
    for q in p:
        f[1:] = f[1:] * (1 - q) + f[:-1] * q
        f[0] *= (1 - q)
    return f
