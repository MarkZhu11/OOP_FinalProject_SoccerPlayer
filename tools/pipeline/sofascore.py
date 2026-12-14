#!/usr/bin/env python3
"""Sync Sofascore data and publish a local, immutable Java app dataset."""

import argparse
import math
import os
import sys
from collections import defaultdict
from datetime import datetime, timezone
from pathlib import Path
from tempfile import TemporaryDirectory, mkdtemp

from sofascore_client import BASE_URL, SofascoreClient, SofascoreError, write_json
from sofascore_dataset import (
    APP_COLS, COMPETITIONS, ESTIMATE_COLS, FIELDS, HISTORY_COLS, MATCH_COLS, PROFILE_COLS,
    ROSTER_COLS, SEASON_COLS, SHOT_COLS, TEAM_STAT_COLS,
    appearance_rows, coverage, match_row, player_profile_row, season_row, season_year, shot_rows, stat_definitions,
    team_stat_rows, write_table,
)


def tournament_seasons(api, tournaments, years):
    for tid in sorted(set(tournaments)):
        seasons = api.get(f"/unique-tournament/{tid}/seasons")["seasons"]
        by_year = {season_year(s): s for s in seasons}
        for year in sorted(set(years)):
            if year not in by_year:
                raise SofascoreError(f"{COMPETITIONS[tid]} has no season for {year}")
            yield tid, year, by_year[year]["id"]


def season_players(api, prefix):
    limit = 100
    offset = 0
    by_player = {}
    while True:
        data = api.get(prefix + "/statistics", {
            "limit": limit, "offset": offset, "order": "-minutesPlayed", "accumulation": "total",
            "fields": ",".join(FIELDS), "filters": "position.in.F~M~D~G",
        }, optional=True)
        if data is None and offset == 0:
            return []
        if data is None or (data["results"] and data["page"] != offset // limit + 1):
            raise SofascoreError(f"Unexpected player stats pagination: {prefix}, offset {offset}")
        for record in data["results"]:
            pid = record["player"]["id"]
            if pid in by_player:
                raise SofascoreError(f"Duplicate player {pid} in {prefix} at offset {offset}. Refresh the cache.")
            by_player[pid] = record
        if data["page"] >= data["pages"]:
            return list(by_player.values())
        if not data["results"]:
            raise SofascoreError(f"Missing page at offset {offset} in {prefix}")
        offset += limit


def season_events(api, prefix):
    events = {}
    seen = set()
    page = 0
    while True:
        data = api.get(f"{prefix}/events/last/{page}")
        event_ids = {event["id"] for event in data["events"]}
        if data["hasNextPage"] and not (event_ids - seen):
            raise SofascoreError(f"No new events on page {page} in {prefix}")
        seen.update(event_ids)
        for event in data["events"]:
            if event["status"]["type"] == "finished":
                events[event["id"]] = event
        if not data["hasNextPage"]:
            return sorted(events.values(), key=lambda e: (e["startTimestamp"], e["id"]), reverse=True)
        page += 1


def collect(api, args, on_event=None):
    profiles, event_requests, season_stats = {}, {}, {}
    matches, shots, appearances, team_stats, histories, rosters = [], [], [], [], [], []
    scopes, normalization_errors = [], []
    event_summaries = {}
    optional_entities = getattr(args, "optional_entities", False)

    def normalize(path, transform, *values):
        try:
            return transform(*values)
        except (KeyError, TypeError, ValueError) as error:
            if not optional_entities:
                raise
            normalization_errors.append({"endpoint": path, "error": str(error)})
            return None

    for tid, year, sid in tournament_seasons(api, args.tournament, args.season):
        prefix = f"/unique-tournament/{tid}/season/{sid}"
        records = season_players(api, prefix)
        for record in records:
            player = record["player"]
            profiles[player["id"]] = player
            if ((record.get("statistics") or record).get("minutesPlayed") or 0) > 0:
                season_stats[tid, year, player["id"]] = record
        scopes.append(dict(tournament_id=tid, season_id=sid, season_start=year, player_records=len(records)))
        print(f"{COMPETITIONS[tid]} {year}: {len(records)} season player records", flush=True)
        if args.matches or args.match_limit:
            events = season_events(api, prefix)
            selected = events[:args.match_limit]
            for event in selected:
                event_requests[event["id"]] = (tid, year, sid)
                event_summaries[event["id"]] = event
            scopes[-1].update(completed_events=len(events), scheduled_for_sync=len(selected))

    for eid in args.event:
        event_requests.setdefault(eid, None)
    for index, (eid, scope) in enumerate(event_requests.items(), start=1):
        if on_event is not None:
            on_event(index, len(event_requests), eid)
        path = f"/event/{eid}"
        detail = api.get(path, optional=optional_entities and eid in event_summaries)
        event = detail["event"] if detail is not None else event_summaries[eid]
        tid = event["tournament"]["uniqueTournament"]["id"]
        year = season_year(event["season"])
        if tid not in COMPETITIONS or year is None:
            raise SofascoreError(f"Event {eid} is outside the six supported football competitions or has no season")
        if scope and scope != (tid, year, event["season"]["id"]):
            raise SofascoreError(f"Event {eid} did not match its tournament season")
        match = match_row(event, tid, year)
        matches.append(match)
        if event["status"]["type"] != "finished":
            continue
        stats = api.get(path + "/statistics", optional=True)
        lineups = api.get(path + "/lineups", optional=True)
        shotmap = api.get(path + "/shotmap", optional=True)
        event_shots = normalize(path + "/shotmap", shot_rows, shotmap, match) if shotmap is not None else None
        if event_shots is not None:
            shots.extend(event_shots)
        if stats is not None:
            stats_rows = normalize(path + "/statistics", lambda: list(team_stat_rows(stats, eid)))
            team_stats.extend(stats_rows or [])
        if lineups is not None and all(isinstance((lineups.get(side) or {}).get("players"), list)
                                      for side in ("home", "away")):
            apps = normalize(path + "/lineups", appearance_rows, lineups, event_shots, match, event)
            appearances.extend(apps or [])
            for side in ("home", "away"):
                for entry in lineups[side]["players"]:
                    player = entry["player"]
                    profiles[player["id"]] = {**profiles.get(player["id"], {}), **player}

    for tid in sorted(set(args.team)):
        team = api.get(f"/team/{tid}/players", optional=optional_entities)
        if team is None:
            continue
        for entry in team["players"]:
            player = entry["player"]
            pid = player["id"]
            profiles[pid] = {**profiles.get(pid, {}), **player}
            rosters.append(dict(team_id=tid, sofascore_player_id=pid, player=player["name"],
                                position=player.get("position")))
    profile_ids = set(args.player)
    if args.profiles:
        profile_ids.update(pid for _, _, pid in season_stats)
    for pid in sorted(profile_ids):
        profile = api.get(f"/player/{pid}", optional=optional_entities or pid not in args.player)
        if profile is not None:
            player = profile["player"]
            if player["id"] != pid:
                raise SofascoreError(f"Profile ID mismatch: requested {pid}, received {player['id']}")
            profiles[pid] = {**profiles.get(pid, {}), **player}
    for pid in sorted(set(args.player)):
        history = api.get(f"/player/{pid}/statistics/seasons", optional=True)
        if history is not None:
            for entry in history["uniqueTournamentSeasons"]:
                tournament = entry["uniqueTournament"]
                for season in entry["seasons"]:
                    histories.append(dict(sofascore_player_id=pid, tournament_id=tournament["id"],
                                          tournament=tournament["name"], season_id=season["id"], season=season["year"]))

    matches.sort(key=lambda row: (row["date"], row["match_id"]))
    shots.sort(key=lambda row: (row["match_id"], row["period"], row["minute"], row["shot_id"]))
    appearances.sort(key=lambda row: (row["sofascore_player_id"], row["date"], row["game_id"]))
    by_season = defaultdict(list)
    for row in appearances:
        by_season[row["competition"], row["season_start"], row["sofascore_player_id"]].append(row)
    seasons = [season_row(record, profiles[pid], tid, year, by_season[COMPETITIONS[tid], year, pid])
               for (tid, year, pid), record in sorted(season_stats.items())]
    bio = [player_profile_row(pid, profile) for pid, profile in sorted(profiles.items())]
    definition_cols, definitions = stat_definitions()
    tables = {
        "stat_definitions.csv": (definition_cols, definitions),
        "player_seasons_all.csv": (SEASON_COLS + [d["key"] for d in definitions], seasons),
        "matches.csv": (MATCH_COLS, matches),
        "shots.csv.gz": (SHOT_COLS, shots),
        "player_matches.csv.gz": (APP_COLS, appearances),
        "player_model_estimates.csv": (ESTIMATE_COLS, []),
        "match_statistics.csv": (TEAM_STAT_COLS, team_stats),
        "player_profiles.csv": (PROFILE_COLS, bio),
        "player_statistics_seasons.csv": (HISTORY_COLS, histories),
        "team_players.csv": (ROSTER_COLS, rosters),
    }
    manifest = dict(source="Sofascore", base_url=api.base_url, season_scopes=scopes, requested_events=args.event,
                    requested_players=args.player, requested_teams=args.team, expanded_player_profiles=args.profiles,
                    match_limit_per_season=args.match_limit, appearance_coverage=coverage(appearances),
                    rows={name: len(rows) for name, (_, rows) in tables.items()}, network_requests=api.requests,
                    cache_hits=api.cache_hits, unavailable_endpoints=sorted(set(api.missing)),
                    normalization_errors=normalization_errors)
    manifest["value_coverage"] = {
        "season_xg": sum(row.get("xg") is not None for row in seasons),
        "season_xa": sum(row.get("xa") is not None for row in seasons),
        "shot_xg": sum(row.get("provider_xg") is not None for row in shots),
        "shot_xgot": sum(row.get("xg_on_target") is not None for row in shots),
    }
    return tables, manifest


def publish(output, tables, manifest):
    snapshots = output / "snapshots"
    snapshots.mkdir(parents=True, exist_ok=True)
    timestamp = datetime.now(timezone.utc)
    with TemporaryDirectory(prefix=".sync-", dir=output) as temp:
        staging = Path(temp) / "dataset"
        staging.mkdir()
        for name, (fields, rows) in tables.items():
            write_table(staging / name, fields, rows)
        write_json(staging / "manifest.json", {**manifest, "published_at": timestamp.isoformat()})
        snapshot = Path(mkdtemp(prefix=timestamp.strftime("%Y%m%dT%H%M%SZ-"), dir=snapshots))
        staging.rename(snapshot)
        link = Path(temp) / "latest"
        link.symlink_to(Path("snapshots") / snapshot.name, target_is_directory=True)
        link.replace(output / "latest")
    return snapshot


def positive_int(text):
    number = int(text)
    if number <= 0:
        raise argparse.ArgumentTypeError("must be positive")
    return number


def nonnegative_float(text):
    number = float(text)
    if not math.isfinite(number) or number < 0:
        raise argparse.ArgumentTypeError("must be finite and nonnegative")
    return number


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--tournament", action="append", type=int, choices=COMPETITIONS, default=[],
                        help="17 PL, 8 La Liga, 23 Serie A, 35 Bundesliga, 34 Ligue 1, 7 UCL; repeatable")
    parser.add_argument("--season", action="append", type=positive_int, default=[], help="season start year; repeatable")
    parser.add_argument("--matches", action="store_true", help="sync completed matches for selected seasons")
    parser.add_argument("--match-limit", type=positive_int, help="sync only this many recent matches per season")
    parser.add_argument("--event", action="append", type=positive_int, default=[], help="extra event ID; repeatable")
    parser.add_argument("--player", action="append", type=positive_int, default=[], help="profile and season history ID")
    parser.add_argument("--profiles", action="store_true", help="fetch detailed profiles for all season players")
    parser.add_argument("--team", action="append", type=positive_int, default=[], help="current squad team ID")
    parser.add_argument("--output", type=Path, default=Path(__file__).resolve().parent / "data/sofascore")
    parser.add_argument("--base-url", default=os.environ.get("SOFASCORE_BASE_URL", BASE_URL))
    parser.add_argument("--transport", choices=("browser", "http"), default="browser")
    parser.add_argument("--browser-channel", choices=("chrome", "chromium"), default="chrome")
    parser.add_argument("--interval", type=nonnegative_float, default=1.5, help="seconds between requests")
    parser.add_argument("--cache-hours", type=nonnegative_float, default=24, help="reuse fresh responses for this long")
    cache = parser.add_mutually_exclusive_group()
    cache.add_argument("--refresh", action="store_true", help="refresh cached responses")
    cache.add_argument("--cache-only", action="store_true", help="build using only existing cached responses")
    args = parser.parse_args()
    if bool(args.tournament) != bool(args.season):
        parser.error("--tournament and --season must be supplied together")
    if (args.matches or args.match_limit or args.profiles) and not args.season:
        parser.error("--matches, --match-limit and --profiles require --tournament and --season")
    if not (args.season or args.event or args.player or args.team):
        parser.error("select a tournament season, event, player or team")

    try:
        with SofascoreClient(args.output / "cache", args.base_url, args.interval,
                             0 if args.refresh else args.cache_hours * 3600,
                             args.cache_only, args.transport, args.browser_channel) as api:
            tables, manifest = collect(api, args)
        if args.season and not tables["player_seasons_all.csv"][1]:
            raise SofascoreError("No season player statistics found for the selected scope")
        snapshot = publish(args.output, tables, manifest)
    except (SofascoreError, KeyError, TypeError, ValueError, OSError) as exc:
        print(f"Sofascore sync failed: {exc}", file=sys.stderr)
        return 1
    print(f"Snapshot: {snapshot.resolve()}\nApp data: {(args.output / 'latest').absolute()}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
