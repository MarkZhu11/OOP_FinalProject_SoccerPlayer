#!/usr/bin/env python3
"""Import the published Sofascore-only season table into the local backfill."""

import argparse
import csv
import json
import math
from collections import Counter
from hashlib import sha1
from pathlib import Path

from sofascore import publish
from sofascore_dataset import FIELDS, PROFILE_COLS, SEASON_COLS, season_row, stat_definitions


COMMIT = "8940299c2c56c2c0932d3caf292336f5e1689893"
BLOB = "c8ce62bf6c20e35e563a9e1dc70afcb6ef14465e"
SOURCE = f"https://github.com/m-mahadi/top5-football-dataset/blob/{COMMIT}/data/clean/sofascore_player_seasons.csv"
ARCHIVE = Path(__file__).resolve().parent / "data/sofascore/backfill/imports/github-top5"


def number(value):
    if not value:
        return None
    parsed = float(value)
    if not math.isfinite(parsed):
        raise ValueError(f"Non-finite archive statistic: {value}")
    return int(parsed) if parsed.is_integer() else parsed


def import_seasons(path, output):
    body = path.read_bytes()
    blob = sha1(f"blob {len(body)}\0".encode() + body).hexdigest()
    if blob != BLOB:
        raise ValueError(f"Unexpected Git blob for the pinned Sofascore archive: {blob}")

    scopes = Counter()
    profiles = {}
    seasons = {}
    excluded = 0
    with path.open(encoding="utf-8", newline="") as file:
        for row in csv.DictReader(file):
            stats = {key: number(row.get(key)) for key in FIELDS}
            if not stats["minutesPlayed"]:
                excluded += 1
                continue
            player_id = int(row["player_id"])
            tid, sid = int(row["tourn_id"]), int(row["season_id"])
            year = 2000 + int(row["season"][:2])
            player = {"id": player_id, "name": row["player"], "position": row["position"]}
            stats.update(player=player, team={"name": row["team"]})
            key = tid, year, player_id
            if key in seasons:
                raise ValueError(f"Duplicate Sofascore player season in archive: {key}")
            seasons[key] = season_row(stats, player, tid, year, [])
            scopes[tid, sid, year] += 1
            profiles[player_id] = dict(sofascore_player_id=player_id, player=row["player"], position=row["position"])

    cols, definitions = stat_definitions()
    tables = {
        "stat_definitions.csv": (cols, definitions),
        "player_seasons_all.csv": (SEASON_COLS + [d["key"] for d in definitions], seasons.values()),
        "player_profiles.csv": (PROFILE_COLS, profiles.values()),
    }
    report = dict(source="Sofascore", acquisition="github_archive", archive_url=SOURCE, git_blob_sha1=BLOB,
                  season_scopes=[dict(tournament_id=tid, season_id=sid, season_start=year, player_records=count,
                                      acquisition="github_archive", coverage="partial_archive")
                                 for (tid, sid, year), count in sorted(scopes.items())],
                  archive_zero_minute_rows=excluded, unavailable_endpoints=[],
                  rows={name: len(rows) for name, (_, rows) in tables.items()})
    destination = publish(output, tables, report)
    print(json.dumps(dict(snapshot=str(destination), player_seasons=len(seasons), scopes=len(scopes))))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("csv", type=Path, help="CSV from the pinned GitHub archive")
    parser.add_argument("--output", type=Path, default=ARCHIVE)
    args = parser.parse_args()
    try:
        import_seasons(args.csv, args.output)
    except (OSError, KeyError, ValueError, TypeError) as exc:
        parser.exit(1, f"Sofascore archive import failed: {exc}\n")


if __name__ == "__main__":
    main()
