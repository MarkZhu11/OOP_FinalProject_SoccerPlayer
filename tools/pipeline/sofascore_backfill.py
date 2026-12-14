#!/usr/bin/env python3
"""Archive historical Sofascore data by season, with resumable local checkpoints."""

import argparse
import csv
import gzip
import json
import os
import sys
from collections import Counter
from contextlib import contextmanager
from datetime import date, datetime, timezone
from pathlib import Path
from types import SimpleNamespace

import fcntl

from sofascore import collect, nonnegative_float, publish
from sofascore_client import BASE_URL, SofascoreClient, SofascoreError, write_json
from sofascore_dataset import COMPETITIONS, ROLES, stat_definitions


class Backfill:
    def __init__(self, args, api):
        self.args = args
        self.api = api
        self.archive = args.output
        self.scopes = [(year, tid) for year in range(args.first_season, args.last_season + 1)
                       for tid in sorted(set(args.tournament or COMPETITIONS))]
        self.seasons = sorted({year for year, _ in self.scopes})

    def status(self, **details):
        core, matches = self.season_archives()
        direct_scopes = {scope_key(scope) for path in core for scope in manifest(path)["season_scopes"]}
        archived_scopes = {scope_key(scope) for path in self.imported_seasons()
                           for scope in manifest(path)["season_scopes"]}
        wanted = set(self.scopes)
        write_json(self.archive / "status.json", dict(
            requested_seasons=len(self.scopes), saved_season_statistics=len(direct_scopes & wanted),
            imported_season_statistics=len((archived_scopes - direct_scopes) & wanted),
            saved_match_seasons=len(matches), requests_this_run=self.api.requests, cache_hits_this_run=self.api.cache_hits,
            updated_at=datetime.now(timezone.utc).isoformat(), **details))

    def imported_seasons(self):
        return sorted(path for path in (self.archive / "imports").glob("*/latest")
                      if (path / "manifest.json").is_file())

    def season_archives(self):
        core = [self.archive / "seasons" / str(year) / "latest" for year in self.seasons]
        matches = [self.archive / "matches" / f"{year}-{tid}" / "latest" for year, tid in self.scopes]
        return [p for p in core if (p / "manifest.json").is_file()], [p for p in matches if (p / "manifest.json").is_file()]

    def save(self, folder, on_event=None, **scope):
        options = dict(tournament=[], season=[], matches=False, match_limit=None, event=[], player=[],
                       profiles=False, team=[], optional_entities=True)
        options.update(scope)
        self.api.missing.clear()
        before = self.api.requests, self.api.cache_hits
        tables, report = collect(self.api, SimpleNamespace(**options), on_event=on_event)
        report["network_requests"] -= before[0]
        report["cache_hits"] -= before[1]
        snapshot = publish(folder, tables, report)
        print(f"Saved {folder.relative_to(self.archive)}: {snapshot.name}", flush=True)

    def core(self):
        for year in self.seasons:
            folder = self.archive / "seasons" / str(year)
            tids = [tid for season, tid in self.scopes if season == year]
            if (folder / "latest/manifest.json").is_file():
                saved = {s["tournament_id"] for s in manifest(folder / "latest")["season_scopes"]}
                if saved == set(tids):
                    continue
            self.status(state="running", phase="season_statistics", season_start=year)
            self.save(folder, tournament=tids, season=[year])

    def matches(self):
        previous_year = None
        for year, tid in sorted(self.scopes, key=lambda scope: (-scope[0], scope[1])):
            if previous_year is not None and previous_year != year:
                self.combined(complete=False)
            previous_year = year
            folder = self.archive / "matches" / f"{year}-{tid}"
            if (folder / "latest/manifest.json").is_file():
                continue

            def progress(index, total, eid):
                if index == 1 or index % 20 == 0:
                    self.status(state="running", phase="matches", season_start=year, tournament_id=tid,
                                event_index=index, season_events=total, current_event=eid)
                    print(f"{COMPETITIONS[tid]} {year}: event {index}/{total}", flush=True)

            self.status(state="running", phase="schedule", season_start=year, tournament_id=tid)
            self.save(folder, on_event=progress, tournament=[tid], season=[year], matches=True)

    def entities(self, paths):
        players = {int(row["sofascore_player_id"]) for p in paths for row in read_rows(p, "player_profiles.csv")}
        teams = {int(row[key]) for p in paths for row in read_rows(p, "matches.csv")
                 for key in ("home_team_id", "away_team_id") if row.get(key)}
        for kind, ids, step in (("team", teams, 30), ("player", players, 100)):
            root = self.archive / kind
            done = {entity for path in root.glob("*/latest/manifest.json")
                    for entity in manifest(path.parent)[f"requested_{kind}s"]}
            pending = sorted(ids - done)
            for start in range(0, len(pending), step):
                batch = pending[start:start + step]
                self.status(state="running", phase=kind, done=len(done & ids), total=len(ids))
                self.save(root / f"{batch[0]}-{batch[-1]}", **{kind: list(batch)})
                done.update(batch)

    def combined(self, complete):
        core, matches = self.season_archives()
        imported = self.imported_seasons()
        widgets = sorted(path for path in (self.archive / "widgets").glob("*/latest")
                         if (path / "manifest.json").is_file())
        match_scopes = {scope_key(scope) for p in matches for scope in manifest(p)["season_scopes"]}
        samples = [path for year, tid in self.scopes if (year, tid) not in match_scopes
                   for path in [self.archive / "samples" / f"{year}-{tid}" / "latest"]
                   if (path / "manifest.json").is_file()]
        entities = [*sorted((self.archive / "team").glob("*/latest")),
                    *sorted((self.archive / "player").glob("*/latest"))]
        archives = [*imported, *widgets, *core, *samples, *matches, *entities]
        saved = [(p, manifest(p)) for p in archives]
        scopes = {scope_key(scope): (p, scope)
                  for p, report in saved if p not in samples for scope in report["season_scopes"]}
        season_sources = {key: scopes[key][0] for key in self.scopes if key in scopes}
        profiles = {}
        for path in archives:
            for row in read_rows(path, "player_profiles.csv"):
                profile = profiles.setdefault(row["sofascore_player_id"], {})
                profile.update({k: v for k, v in row.items() if v})

        def seasons():
            for path in sorted(set(season_sources.values())):
                for row in read_rows(path, "player_seasons_all.csv"):
                    key = (int(row["season_start"]), NAME_ID[row["competition"]])
                    if season_sources.get(key) != path:
                        continue
                    profile = profiles[row["sofascore_player_id"]]
                    row["player"] = profile["player"]
                    if profile.get("height_cm"):
                        row["height_cm"] = profile["height_cm"]
                    if profile.get("birth_date"):
                        days = (date(key[0] + 1, 1, 1) - date.fromisoformat(profile["birth_date"])).days
                        row["age"] = round(days / 365.25, 2)
                    position = profile.get("detailed_positions", "").split()
                    if position:
                        row["main_position"] = position[0]
                        row["role"] = ROLES.get(position[0], "Other")
                        row["qualified"] = row["role"] != "Other" and int(row["minutes"]) >= 900 and key[1] != 7
                    yield row

        def append_rows(paths, name):
            for path in paths:
                yield from read_rows(path, name)

        def match_rows(name, event_key):
            seen = set()
            for row in append_rows([*samples, *matches], name):
                seen.add(row[event_key])
                yield row
            for row in append_rows((path for path in widgets if (path / name).is_file()), name):
                if row[event_key] not in seen:
                    yield row

        if not core:
            raise SofascoreError("No saved season statistics available to publish")
        files = manifest(core[-1])["rows"]
        cols, definitions = stat_definitions()
        tables = {
            name: (header(next((p for p in reversed(archives) if (p / name).is_file())), name),
                   append_rows([*samples, *matches] if name in MATCH_FILES else entities or samples, name))
            for name in files if name not in ("stat_definitions.csv", "player_seasons_all.csv", "player_profiles.csv")
        }
        for name, event_key in (("matches.csv", "match_id"), ("player_matches.csv.gz", "game_id"),
                                ("shots.csv.gz", "match_id")):
            fields, _ = tables[name]
            tables[name] = (fields, match_rows(name, event_key))
        tables["stat_definitions.csv"] = (cols, definitions)
        tables["player_seasons_all.csv"] = (header(core[-1], "player_seasons_all.csv"), seasons())
        tables["player_profiles.csv"] = (header(core[-1], "player_profiles.csv"), profiles.values())
        xg_coverage = Counter(shot_xg=0, shot_xgot=0)
        report = dict(source="Sofascore", base_url=self.api.base_url, complete=complete,
                      requested_scopes=[dict(season_start=year, tournament_id=tid) for year, tid in self.scopes],
                      season_scopes=[scopes[key][1] for key in self.scopes if key in scopes],
                      imported_season_scopes=[scopes[key][1] for key in self.scopes
                                              if key in scopes and scopes[key][0] in imported],
                      match_seasons=len(matches), sampled_match_scopes=[scope for p in samples
                                                                        for scope in manifest(p)["season_scopes"]],
                      widget_scopes=[{**report["widget_scope"], "played": report["scheduled_events"],
                                      "event_scope": report.get("event_scope", "cached_schedule"),
                                      "matches_with_lineups": report["rows"]["matches.csv"],
                                      "appearances": report["rows"]["player_matches.csv.gz"],
                                      "archive_shots": report["rows"].get("shots.csv.gz", 0),
                                      "shots_with_player_id": report.get("shots_with_player_id", 0)}
                                     for path, report in saved if path in widgets],
                      distinct_players=len(profiles),
                      unavailable_endpoints=sorted({path for _, item in saved for path in item["unavailable_endpoints"]}),
                      normalization_errors=[error for _, item in saved for error in item.get("normalization_errors", [])],
                      match_value_coverage=xg_coverage,
                      archive_manifests=[str(p.resolve().relative_to(self.archive.resolve()) / "manifest.json")
                                         for p, _ in saved])
        # Count the streamed CSV rows during publication, including the deduplicated season/profile files.
        counts = Counter()

        def counted(name, rows):
            counts[name] = 0
            for row in rows:
                counts[name] += 1
                if name == "shots.csv.gz":
                    for key, column in (("shot_xg", "provider_xg"), ("shot_xgot", "xg_on_target")):
                        if row[column] not in (None, ""):
                            xg_coverage[key] += 1
                yield row

        report["rows"] = counts
        streams = {name: (fields, counted(name, rows)) for name, (fields, rows) in tables.items()}
        snapshot = publish(self.archive, streams, report)
        print(f"Combined snapshot: {snapshot}", flush=True)


NAME_ID = {name: tid for tid, name in COMPETITIONS.items()}
MATCH_FILES = {"matches.csv", "shots.csv.gz", "player_matches.csv.gz", "match_statistics.csv"}


def manifest(path):
    return json.loads((path / "manifest.json").read_text(encoding="utf-8"))


def scope_key(scope):
    return scope["season_start"], scope["tournament_id"]


@contextmanager
def open_table(path, name):
    opener = gzip.open if name.endswith(".gz") else open
    with opener(path / name, "rt", encoding="utf-8", newline="") as file:
        yield csv.DictReader(file)


def read_rows(path, name):
    with open_table(path, name) as rows:
        yield from rows


def header(path, name):
    with open_table(path, name) as rows:
        return rows.fieldnames


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=Path(__file__).resolve().parent / "data/sofascore/backfill")
    parser.add_argument("--cache", type=Path, default=Path(__file__).resolve().parent / "data/sofascore/cache")
    parser.add_argument("--first-season", type=int, default=2015)
    parser.add_argument("--last-season", type=int, default=2025)
    parser.add_argument("--tournament", type=int, choices=COMPETITIONS, action="append")
    parser.add_argument("--phase", choices=("all", "core", "publish"), default="all")
    parser.add_argument("--interval", type=nonnegative_float, default=1.5)
    parser.add_argument("--cache-only", action="store_true")
    parser.add_argument("--base-url", default=os.environ.get("SOFASCORE_BASE_URL", BASE_URL))
    args = parser.parse_args()
    if not 1900 <= args.first_season <= args.last_season <= datetime.now(timezone.utc).year:
        parser.error("invalid season range")
    args.output.mkdir(parents=True, exist_ok=True)
    with (args.output / ".lock").open("a") as lock:
        try:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError:
            print("A backfill is already running for this output.", file=sys.stderr)
            return 1
        with SofascoreClient(args.cache, args.base_url, args.interval, 10 * 365 * 86400,
                             args.cache_only, "browser", "chrome") as api:
            job = Backfill(args, api)
            try:
                if args.phase != "publish":
                    job.core()
                job.combined(complete=False)
                if args.phase == "all":
                    job.matches()
                    _, matches = job.season_archives()
                    job.entities(matches)
                    job.combined(complete=True)
                state = dict(state="complete" if args.phase == "all" else "partial", phase=args.phase)
                previous = args.output / "status.json"
                if args.phase == "publish" and previous.is_file():
                    old_status = json.loads(previous.read_text(encoding="utf-8"))
                    if old_status.get("state") == "stopped":
                        state.update(state="stopped", error=old_status["error"])
                job.status(**state)
            except (OSError, KeyError, ValueError, TypeError, SofascoreError) as exc:
                job.status(state="stopped", error=str(exc))
                print(f"Backfill stopped: {exc}", file=sys.stderr)
                return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
