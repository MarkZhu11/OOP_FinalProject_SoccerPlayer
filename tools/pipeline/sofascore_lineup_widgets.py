#!/usr/bin/env python3
"""Save public Sofascore lineup widgets for matches in a cached season schedule."""

import argparse
from contextlib import ExitStack
import csv
from hashlib import sha1
import json
from pathlib import Path
import time
import unicodedata

import fcntl

from sofascore import nonnegative_float, positive_int, publish, season_events, tournament_seasons
from sofascore_client import BASE_URL, SofascoreClient, SofascoreError, write_json
from sofascore_dataset import APP_COLS, COMPETITIONS, MATCH_COLS, PROFILE_COLS, SHOT_COLS
from sofascore_dataset import appearance_rows, match_row, player_profile_row, season_year, shot_rows
from sofascore_github_archive import COMMIT


WIDGET_URL = "https://widgets.sofascore.com/embed/lineups"
DATA = Path(__file__).resolve().parent / "data/sofascore"
SHOT_ARCHIVE = f"https://github.com/m-mahadi/top5-football-dataset/blob/{COMMIT}/data/barcelona/sofascore_ucl_shots.csv"
SHOT_BLOB = "6b5b8e1b456bd9da3b0857c4bbef04bf8c250288"


def fetch_widget(page, match_id):
    url = f"{WIDGET_URL}?id={match_id}"
    response = page.goto(url, wait_until="domcontentloaded", timeout=20_000)
    if response is not None and response.status == 404:
        return dict(url=url, status=404, lineups=None)
    if response is None or response.status != 200:
        status = response.status if response is not None else "No response"
        raise SofascoreError(f"Widget {match_id} returned {status}")
    if "/captcha.html" in page.url:
        raise SofascoreError(f"Widget {match_id} requires Sofascore verification")
    props = json.loads(page.locator("script#__NEXT_DATA__").text_content(timeout=5_000))["props"]["pageProps"]
    event = props["initialEvent"]
    if event["id"] != match_id:
        raise SofascoreError(f"Widget event ID mismatch for {match_id}")
    return dict(url=url, status=200, event=event, lineups=props.get("initialLineups"))


def load_archived_shots(path, year):
    content = path.read_bytes()
    if sha1(f"blob {len(content)}\0".encode() + content).hexdigest() != SHOT_BLOB:
        raise SofascoreError("The shot CSV does not match the recorded GitHub archive")
    tag = f"{year%100:02d}{(year+1)%100:02d}"
    by_event = {}
    with path.open(encoding="utf-8", newline="") as file:
        for row in csv.DictReader(file):
            if row["season"] == tag:
                by_event.setdefault(int(row["match_id"]), []).append(row)
    if not by_event:
        raise SofascoreError(f"The shot CSV has no rows for the season starting in {year}")
    return by_event


def name_key(name):
    return "".join(char for char in unicodedata.normalize("NFD", name.casefold())
                   if not unicodedata.combining(char))


def link_archived_shots(rows, match, lineups):
    teams = {name.casefold(): side for side, name in (("home", match["home"]), ("away", match["away"]))}
    players = {}
    for side in ("home", "away"):
        for entry in lineups[side]["players"]:
            player = entry["player"]
            players.setdefault((side, name_key(player["name"])), set()).add(player["id"])
    fixture = f"{match['home']} v {match['away']}".casefold()
    raw = []
    for index, row in enumerate(rows):
        side = teams.get(row["team"].casefold())
        if row["match"].casefold() != fixture or row["date"] != match["date"].isoformat() or side is None:
            raise SofascoreError(f"Shot archive does not match widget for event {match['match_id']}")
        ids = players.get((side, name_key(row["player"])), set())
        # Use a stable local ID because the CSV contains no provider shot ID.
        shot_id = 2**62 + (match["match_id"] << 16) + index
        raw.append(dict(id=shot_id, player=dict(name=row["player"], id=next(iter(ids)) if len(ids) == 1 else None),
                        isHome=side == "home", time=int(row["minute"]), shotType=row["shot_type"],
                        goalType=row["goal_type"], situation=row["situation"], bodyPart=row["body_part"],
                        playerCoordinates=dict(x=float(row["x"]), y=float(row["y"])),
                        xg=float(row["xg"]) if row["xg"] else None, xgot=float(row["xgot"]) if row["xgot"] else None))
    return shot_rows({"shotmap": raw}, match)


def export_widgets(output, schedule, tid, year, sid, archived_shots=None):
    matches, appearances, shots, profiles, unavailable = [], [], [], {}, []
    for listed in schedule:
        eid = listed["id"]
        cache = output / "raw" / f"{eid}.json"
        if not cache.is_file():
            continue
        payload = json.loads(cache.read_text(encoding="utf-8"))
        lineups = payload["lineups"]
        if not lineups or not all(isinstance((lineups.get(side) or {}).get("players"), list) for side in ("home", "away")):
            unavailable.append(eid)
            continue
        event = payload["event"] if archived_shots is not None else listed
        if archived_shots is not None:
            if (event["tournament"]["uniqueTournament"]["id"] != tid or season_year(event["season"]) != year
                    or event["status"]["type"] != "finished" or (sid is not None and event["season"]["id"] != sid)):
                raise SofascoreError(f"Unexpected season or status for event {eid}")
            sid = event["season"]["id"]
        match = match_row(event, tid, year)
        matches.append(match)
        event_shots = link_archived_shots(archived_shots[eid], match, lineups) if archived_shots is not None else None
        shots.extend(event_shots or [])
        appearances.extend(appearance_rows(lineups, event_shots, match, event))
        for side in ("home", "away"):
            for entry in lineups[side]["players"]:
                player = entry["player"]
                profiles[player["id"]] = player_profile_row(player["id"], player)
    tables = {
        "matches.csv": (MATCH_COLS, matches),
        "player_matches.csv.gz": (APP_COLS, appearances),
        "player_profiles.csv": (PROFILE_COLS, profiles.values()),
    }
    report = dict(source="Sofascore", acquisition="public_lineup_widget", archive_url=WIDGET_URL,
                  season_scopes=[], widget_scope=dict(tournament_id=tid, season_start=year, season_id=sid),
                  scheduled_events=len(schedule), processed_widgets=len(matches)+len(unavailable),
                  unavailable_widgets=unavailable, unavailable_endpoints=[],
                  rows={name: len(rows) for name, (_, rows) in tables.items()})
    if archived_shots is not None:
        tables["shots.csv.gz"] = (SHOT_COLS, shots)
        source_rows = sum(len(archived_shots[match["match_id"]]) for match in matches)
        report.update(event_scope="archive_match_list", shot_archive_url=SHOT_ARCHIVE,
                      archive_rows_in_matched_fixtures=source_rows, excluded_shot_rows=source_rows-len(shots),
                      shots_with_player_id=sum(s["sofascore_player_id"] is not None for s in shots))
        report["rows"]["shots.csv.gz"] = len(shots)
    snapshot = publish(output, tables, report)
    print(f"Saved {len(matches)}/{len(schedule)} lineup widgets and {len(appearances)} appearances in {snapshot}",
          flush=True)


def sync_widgets(args, output):
    archived_shots = None
    if args.shot_archive:
        tid, year, sid = args.tournament, args.season, None
        archived_shots = load_archived_shots(args.shot_archive, year)
        schedule = [{"id": eid} for eid in archived_shots]
    else:
        with SofascoreClient(args.cache, BASE_URL, 0, 0, True, "browser", "chrome") as api:
            tid, year, sid = next(tournament_seasons(api, [args.tournament], [args.season]))
            schedule = season_events(api, f"/unique-tournament/{tid}/season/{sid}")
    event_ids = [e["id"] for e in schedule[:args.match_limit]]
    pending = [eid for eid in event_ids if not (output / "raw" / f"{eid}.json").is_file()]
    if pending:
        from playwright.sync_api import sync_playwright
        try:
            with sync_playwright() as pw, ExitStack() as session:
                browser = pw.chromium.launch(channel="chrome", headless=True)
                session.callback(browser.close)
                page = browser.new_page()
                for index, eid in enumerate(pending, start=1):
                    if index > 1:
                        time.sleep(args.interval)
                    write_json(output / "raw" / f"{eid}.json", fetch_widget(page, eid))
                    if index % 25 == 0:
                        print(f"{index}/{len(pending)} new widgets cached", flush=True)
        finally:
            export_widgets(output, schedule, tid, year, sid, archived_shots)
    else:
        export_widgets(output, schedule, tid, year, sid, archived_shots)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--tournament", type=int, choices=COMPETITIONS, required=True)
    parser.add_argument("--season", type=positive_int, required=True, help="season start year")
    parser.add_argument("--match-limit", type=positive_int, help="limit to this many recent completed matches")
    parser.add_argument("--shot-archive", type=Path, help="include the pinned Barcelona Champions League shot archive")
    parser.add_argument("--interval", type=nonnegative_float, default=3, help="seconds between widget requests")
    parser.add_argument("--cache", type=Path, default=DATA / "cache")
    parser.add_argument("--output", type=Path, default=DATA / "backfill/widgets")
    args = parser.parse_args()
    if args.shot_archive and args.tournament != 7:
        parser.error("--shot-archive requires Champions League tournament 7")
    output = args.output / f"{args.season}-{args.tournament}"
    output.mkdir(parents=True, exist_ok=True)
    with (output / ".lock").open("a") as lock:
        try:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
            sync_widgets(args, output)
        except Exception as exc:
            parser.exit(1, f"Sofascore lineup widgets stopped: {exc}\n")


if __name__ == "__main__":
    main()
