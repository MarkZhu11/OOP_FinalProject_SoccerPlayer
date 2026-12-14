# Data pipeline (Python, offline tool: not part of the graded Java system)

The pipeline ran once, before the app. It writes the files the Java app reads into `data/app/`, copied unchanged
to `src/main/resources/data/`: **`player_seasons_all.csv`**, **`stat_definitions.csv`** (core, UC1-UC6) and, since
2026-12-04, **`shots.csv.gz`**, **`matches.csv`**, **`player_matches.csv.gz`**, **`player_model_estimates.csv`**,
**`xg_logistic_coefficients.csv`** (UC7-UC21). Their columns are described in [`data/app/README.md`](data/app/README.md).

## Sources (all open data, no scraping)
| source | license | seasons | what it gives |
|---|---|---|---|
| [transfermarkt-datasets](https://github.com/dcaribou/transfermarkt-datasets) | CC0 | 2015-16 .. 2025-26, big 5 + Champions League, every match | apps, starts, minutes, goals, assists, cards per appearance; age, height, position, market value |
| [StatsBomb Open Data](https://github.com/statsbomb/open-data) | non-commercial, attribution | 2015-16: PL, La Liga, Serie A complete, Ligue 1 377/380, Bundesliga 34 matches; UCL finals 2016-18 | full event data **with StatsBomb xG** |
| [Wyscout public dataset](https://figshare.com/collections/Soccer_match_event_dataset/4415000) (Pappalardo et al. 2019) | CC BY 4.0 | 2017-18, big 5 complete | full event data, **no xG** -> valued with my own model |

The bundled CSVs come from the three sources above.

## Sofascore integration

`sofascore.py` syncs football data for local personal use, as authorized in Sofascore support's reply. Run from the
Java project folder with Python 3.10+ and Google Chrome available.

```bash
python3 -m pip install playwright
python3 tools/pipeline/sofascore.py --tournament 17 --season 2025 --match-limit 2 \
    --event 14025013 --player 159665 --team 44
SOFASCORE_DATA_DIR="$PWD/tools/pipeline/data/sofascore/latest" mvn javafx:run
```

With Playwright's bundled Chromium, run `python3 -m playwright install chromium` and pass
`--browser-channel chromium`. The default is the Sofascore website's `https://www.sofascore.com/api/v1`,
verified with Chrome. Set `--base-url` or `SOFASCORE_BASE_URL` to select another API host.

| Option | What it collects |
|---|---|
| `--tournament 17 --season 2025` | Tournament 17, season starting in 2025. Resolves the provider season ID and collects every page of the player table. Repeat either flag to expand the scope. |
| `--matches` | Every completed event in the selected tournament seasons, including event details, team statistics, lineups and shots where available. |
| `--match-limit N` | The latest N completed events per selected tournament season. |
| `--event ID` | One specific match, with the same detail feeds for completed events. Repeat to include more. |
| `--player ID` | One biography and the player's competition/season history. Repeat to include more. |
| `--profiles` | Detailed biographies for all players in the selected season tables. This adds one request per player and provides detailed positions for the attacking-role filter. |
| `--team ID` | A current team roster. Repeat to include more. |

Supported app tournaments are Premier League (`17`), La Liga (`8`), Serie A (`23`), Bundesliga (`35`),
Ligue 1 (`34`) and Champions League (`7`). A run typically reuses responses for 24 hours and sends at most one
request every 1.5 seconds. Use `--refresh` for fresh responses or `--cache-only` to rebuild offline from the same
request scope. HTTP 403 and 429 stop the run. Optional match feeds can return 404 and appear in the manifest.

The pipeline writes the raw responses under `tools/pipeline/data/sofascore/cache/`, and links `latest` to the newest
complete snapshot. Use `--output` to give independent sync scopes their own cache and snapshots. Each snapshot
includes a `manifest.json` with the requested seasons, row counts and unavailable endpoints. The app reads the
player-season, appearance, match and shot files directly. Team statistics, player biographies, player season
history and club rosters are also available as CSVs alongside them.

Shots retain the raw goal-relative coordinates and convert them to the app's 105 × 68 m pitch. Provider xG and xGOT
have separate columns. The app uses provider xG for this dataset. Non-penalty xG is populated from the season total
for players with zero penalty attempts, or from shot maps when the appearance and shot counts cover the season.
Detailed positions come from the player biography when available. Historical market values are blank in this
dataset. Use a full match sync for season-wide shot maps and form coverage.

The tournament/season/event relationship follows [soccerdata's Sofascore reader](https://github.com/probberechts/soccerdata/blob/master/soccerdata/sofascore.py).
Field mapping was checked against live responses and the [Sofascore football API reference](https://github.com/Tariq-15/TacosScore/blob/main/docs/sofascore-api-reference.md).

### Historical backfill, 2015–16 through 2025–26

```bash
python3 tools/pipeline/sofascore_backfill.py
SOFASCORE_DATA_DIR="$PWD/tools/pipeline/data/sofascore/backfill/latest" mvn javafx:run
```

The backfill saves player-season tables first, then completed matches and their data for each tournament season.
Player profiles, career season inventories and available current team rosters follow. Historical team selections
are available through the lineups. The archive uses the same raw cache as the regular pipeline and saves complete
checkpoints under `backfill/seasons/`, `backfill/matches/`, `backfill/player/` and `backfill/team/`.
Run the same command again to continue after an interruption. `--phase core` limits a run to season stats, and
`--phase publish --cache-only` builds an app snapshot from saved checkpoints while the sync is stopped.

`backfill/status.json` records progress. The combined `backfill/latest/manifest.json` lists the selected seasons,
the number of completed match seasons, CSV row counts and endpoints with missing data. The raw cache preserves
responses with schema differences for inspection. Optional match endpoints and the xG/xGOT fields vary by season.
At the configured request interval, the full match and player backfill can take several days.

### Import a published Sofascore archive

The local `backfill/imports/github-top5/source/` directory can hold the Sofascore-only season CSV and the
separate Barcelona Champions League shot CSV. Its manifest identifies the exact GitHub commit and blobs.
The season CSV contains 2024–25 and 2025–26 domestic league rows with Sofascore player IDs. The publisher
deduplicated players across leagues, so these scopes are marked `partial_archive`. A direct API snapshot
takes priority when it covers the same tournament season. [Source and terms](https://github.com/m-mahadi/top5-football-dataset/blob/8940299c2c56c2c0932d3caf292336f5e1689893/README.md#licence-and-terms)

```bash
python3 tools/pipeline/sofascore_github_archive.py \
    tools/pipeline/data/sofascore/backfill/imports/github-top5/source/sofascore_player_seasons.csv
python3 tools/pipeline/sofascore_backfill.py --phase publish --cache-only
```

The shot CSV carries Sofascore match IDs, player names and shot coordinates. The widget collector can join
those names to official player IDs within the same match and team. Ambiguous matches leave the player ID blank.
The collector assigns stable local shot IDs because the archive omits provider shot IDs.

### Recover appearances from public lineup widgets

For a tournament season with a complete cached schedule, Sofascore's public lineup widget serves squads and
player match statistics. Run the widget collector, then publish a combined snapshot. [Sofascore Widgets](https://corporate.sofascore.com/widgets)

```bash
python3 tools/pipeline/sofascore_lineup_widgets.py --tournament 17 --season 2025
python3 tools/pipeline/sofascore_backfill.py --phase publish --cache-only
```

The collector checks the event ID returned by the widget and saves its event and lineup data under
`backfill/widgets/2025-17/raw/`. A repeat run reuses saved widgets. The combined snapshot prefers existing
match or appearance rows when both sources cover the same match and records widget coverage in its manifest.

The Barcelona shot archive supplies its own fixture IDs, so those matches can be imported without a cached
league schedule.

```bash
archive=tools/pipeline/data/sofascore/backfill/imports/github-top5/source/sofascore_ucl_shots.csv
python3 tools/pipeline/sofascore_lineup_widgets.py --tournament 7 --season 2024 --shot-archive "$archive"
python3 tools/pipeline/sofascore_lineup_widgets.py --tournament 7 --season 2025 --shot-archive "$archive"
python3 tools/pipeline/sofascore_backfill.py --phase publish --cache-only
```

## Run
```bash
python3 -m venv .venv && . .venv/bin/activate
pip install pandas numpy statsmodels patsy scipy scikit-learn
python3 build_shots.py          # ~15 min, StatsBomb events -> shots.csv, player_matches.csv, matches.csv
python3 xg_model.py             # fits xG on StatsBomb shots, validation + coefficients for Java
python3 build_player_stats.py   # ~10 min, StatsBomb 2015-16 per-player stats (42 counts)
python3 build_transfermarkt.py  # ~2 min, multi-season basics 2015-16 .. 2025-26
python3 build_wyscout.py        # ~1 min after the 80 MB download, 2017-18 events + my xG on every shot
python3 link_players.py         # ~1 min, links the same player across the three sources
python3 build_app_dataset.py    # ~2 s, the app's two core CSV files + data-quality checks (stops if one fails)
python3 xg_model_v2.py          # ~3 min, xG v2 (splines + gradient boosting + ensemble) on both sources
python3 player_models.py        # ~30 s, finishing skill (shrinkage) + npxG/xA estimates for basic seasons
python3 build_app_extras.py     # ~20 s, shots / matches / appearances for the app + checks
cp data/app/*.csv data/app/*.csv.gz ../OOP_FinalProject_SoccerPlayer/src/main/resources/data/
```
The machine needs plain internet access to raw.githubusercontent.com, figshare.com and the transfermarkt-datasets mirror.
Note: transfermarkt-datasets is updated weekly, so re-running `build_transfermarkt.py` later can change a few numbers
of the most recent season (and the exact counts quoted in the test design document).

## What the app gets (data/app/)
| | |
|---|---|
| rows | 36,933 player-seasons (one per player x competition x season), 9,783 players |
| competitions | Premier League, La Liga, Serie A, Bundesliga, Ligue 1, Champions League |
| seasons | 2015-16 .. 2025-26 |
| qualified attacker-seasons | 6,296 (Striker 2,323, Winger 3,091, Attacking Mid 882): role Striker / Attacking Mid / Winger, >= 900 league minutes |
| with event data | 4,815 player-seasons (StatsBomb 2015-16: 2,212; Wyscout 2017-18: 2,603), of which 1,028 qualified |
| statistics | 51: 4 from Transfermarkt for every season, 38 event counts, 9 ratios |

## Coverage limits (say these in the report and in the GUI)
* **Event statistics (shots, xG, xA, passes, dribbles, duels ...) exist only for 2015-16 and 2017-18.** Every other
  season has the Transfermarkt basics only (minutes, goals, assists, cards, age, value). The app shows "n/a"; the radar
  and the similarity search are only available for event seasons.
* **Bundesliga 2015-16:** StatsBomb released only 34 of the 306 matches (essentially one club's season). Only the
  players of that club have event data (5 qualified attackers); the other 90 qualified Bundesliga attackers of that
  season are basic. Kingsley Coman and Andrej Kramaric, for example, appear in only 1-2 of those matches, so their
  event stats are deliberately left out rather than shown for 5% of their season.
* **Ligue 1 2015-16:** 377 of 380 matches; a few players miss up to 3 matches of event data (inside the 12% tolerance).
* **Champions League:** basic data only in every season (StatsBomb has the finals only, Wyscout has none). CL rows are
  never qualified, so they do not enter percentiles.
* **2017-18 xG and xA are mine**, not a provider's: a logistic model fitted on Wyscout's own shots, out-of-fold by match
  (AUC 0.799, goals / xG = 1.000). 2015-16 xG is StatsBomb's.
* **Two providers, slightly different counting.** Median per 90 for qualified attackers (2017-18 Wyscout / 2015-16 StatsBomb):
  key passes 1.08 / 1.24, xA 0.13 / 0.13, progressive passes 3.37 / 2.40, aerials won 0.95 / 1.24, dribbles completed
  1.32 / 1.42. Percentiles compare players within one season, so each season is internally consistent; comparing a
  2015-16 player with a 2017-18 player on Total / Per 90 for these event stats is approximate.
* **Not linked:** 6 of 2,571 Wyscout players and 308 of 2,513 StatsBomb players (mostly Bundesliga players StatsBomb saw
  in one match) could not be matched to Transfermarkt. Outside the Bundesliga, only 2 qualified attackers in the event
  seasons end up basic for this reason (one in La Liga 2015-16, one in the Premier League 2017-18).
* Missing values: age 15 rows, height 174, market value 521, club 37 (Champions League opponents outside the big 5).

## Phase 4 models (2026-12-04)

### xG v2 (`xg_model_v2.py`)
Same honest test for every model: 10 folds, each fold whole matches (GroupKFold), non-penalty shots only.
New features (both sources): lateral offset from the centre, x position, a close-central "zone" flag, spline terms.
Models: `xg_logit_v2` (spline logistic), `xg_boost` (HistGradientBoosting), `xg_context` (StatsBomb only: defenders in
the shot frame, under pressure, first time, technique). **`xg_v2` = average of the logistic v2 and the best tree model.**

| source | model | AUC | log loss | ECE | goals / xG |
|---|---|---|---|---|---|
| StatsBomb 2015-16 | v1 linear | 0.779 | 0.2666 | 0.0108 | 1.000 |
| | **xg_v2** | **0.795** | **0.2594** | **0.0031** | 1.000 |
| | StatsBomb's own xG (benchmark) | 0.815 | 0.2487 | 0.0095 | 1.039 |
| Wyscout 2017-18 | v1 linear | 0.798 | 0.2746 | 0.0101 | 1.000 |
| | **xg_v2** | **0.802** | **0.2719** | **0.0057** | 1.000 |

ECE = expected calibration error over 10 equal-count bins (lower = predicted chances closer to the real scoring rate).
v2 is better calibrated than StatsBomb's own xG, which under-predicts goals by 4% on these shots; StatsBomb still ranks
shots better (it knows the goalkeeper's position). Penalties: observed 308/411 (75%) and 393/541 (73%), so the fixed
0.76 stays. Also writes `app/xg_logistic_coefficients.csv` (the v1 linear model refitted per source) so the Java
`LogisticXgModel` evaluates the formula itself.

### Player models (`player_models.py`, report in `data/player_models_report.txt`)
1. **Finishing skill ("lucky or good?").** goals / npxG for one season is mostly chance. Normal-normal empirical Bayes:
   the chance variance of each player's ratio comes from his shots (Poisson-binomial), the true-skill spread is fitted
   on the 1,028 qualified attacker-seasons: mean 1.07, sd 0.052. A typical season keeps only ~1% of its own ratio.
   Check on 224 players with both seasons: predicting 2017-18 goals from 2015-16, the shrunk skill (MAE 1.93 goals)
   beats the raw ratio (2.41) and "everyone average" (1.97).
2. **npxG and xA for seasons without event data** (2016-17, 2018-19 .. 2025-26): a gradient-boosted regressor from
   goals, assists, minutes, starts, role, league, age, height and market value, cross-validated by player.
   Per-90 MAE: npxG 0.059 (naive goals-based 0.077, R^2 0.70), xA 0.046 (naive 0.060, R^2 0.47). 6,832 seasons
   estimated; the app labels them "estimate".

### App extras (`build_app_extras.py`, report in `data/app/extras_report.txt`)
`shots.csv.gz` 81,864 shots of both sources in one format (metres on a 105 x 68 pitch, attacking towards x = 105),
99.4% linked to a Transfermarkt player id, with provider xG (StatsBomb only) and `xg_v2`; `matches.csv` 3,380 matches;
`player_matches.csv.gz` 318,230 appearances with shots / npxG / xA for event-season league games. Checks: unique ids,
valid ranges, shots per player-season equal the season file's shots column, no match where goals from shots exceed
the score.

## Which numbers win when sources disagree
Goals, assists, minutes and cards always come from Transfermarkt (one definition for every season). Event stats come
from StatsBomb (2015-16) or Wyscout (2017-18). Goals per event source differ from Transfermarkt for a few dozen players;
assists differ more often (providers define them differently, e.g. Messi 2017-18: Transfermarkt 14, Wyscout 11).

## Linking the same player across sources (`link_players.py`)
There are no shared ids, so:
* pass 1: Wyscout -> Transfermarkt by date of birth + similar name; StatsBomb -> Transfermarkt by league + season,
  similar name and minutes within 25%. Kept only when exactly one candidate passes on both sides.
* pass 2 (added 2026-12-01, for player-seasons still unlinked in 2015-16 / 2017-18): same league + season, one name's
  words contain the other's (or same surname + first initial), minutes within 12% (+30 min), same-club bonus,
  best pair first. Added 26 StatsBomb and 81 Wyscout links (e.g. Mandzukic, Pépé, Sala, Felipe Anderson, Alex Sandro);
  every pass-2 link is listed in `data/link_report.txt` for checking by eye.
* `build_app_dataset.py` copies event stats only when the event source covers the whole player-season: its minutes
  are 88-120% of Transfermarkt's (StatsBomb counts stoppage time, about +4%) or within 30 minutes.

## Data-quality checks (`build_app_dataset.py`, all must pass; see `data/app/data_quality_report.txt`)
Unique (player, competition, season); one name per player id; valid competition / season / role / stats_level;
minutes > 0, starts <= apps, minutes <= 120 x apps; the qualified rule; event data only in 2015-16 / 2017-18 and never
for the Champions League; every event row has all 8 radar statistics; basic rows have no event value; Wyscout rows have
no StatsBomb-only value; no negative count; 11 "part <= whole" rules (np_shots <= shots, passes_completed <= passes,
np_goals <= np_shots, ...); percentages within 0-100; the coverage rule; no comma, quote or line break inside a cell;
every column has a definition; spot checks (Suárez 2015-16: 40 goals, 18 assists, 3,150 min; Messi 2017-18: 34 goals,
14 assists; Kane 2015-16: 25 goals; Özil Champions League 2015-16: basic, 720 min).

## Other outputs (data/, for analysis and possible extensions such as a shot map)
| file | rows | content |
|---|---|---|
| matches.csv | 1,554 | StatsBomb matches: competition, season, stage, date, teams, score |
| shots.csv / shots_xg.csv | 38,827 | StatsBomb shots: location, distance, angle, body part, situation, outcome, StatsBomb xG; `_xg` adds my models |
| xg_validation.csv, xg_linear_coefficients.json | | xG model validation; coefficients a Java `LogisticXgModel` could evaluate |
| player_matches.csv, player_match_stats.csv | | StatsBomb per player per match |
| player_season_stats.csv, stat_definitions.csv | 2,587 / 51 | StatsBomb 2015-16 per player-season with per 90 and percentiles (the app's first dataset, superseded by data/app/) |
| tm_player_seasons.csv, tm_players.csv, tm_player_matches.csv.gz | 36,933 / ... / 318,230 | Transfermarkt per player-season, bio, every appearance of an attacking player |
| wy_shots.csv, wy_player_match_stats.csv, wy_player_seasons.csv | 43,037 / ... | Wyscout 2017-18 shots (xgr = my model) and per-player stats |
| player_links.csv | | tm_player_id <-> sb_player_id <-> wy_player_id and how each link was made |
| *_report.txt | | counts and cross-checks of each step |

## Rules
* Penalty shoot-out kicks are dropped; in-match penalties are kept with `penalty = True` and xG = 0.76.
* Own goals are not shots (goals from shots 3,970 + own goals = 4,104 actual goals in the StatsBomb matches).
* In no match do the goals from shots exceed the final score.
* Wyscout key passes and xA (changed 2026-12-01) use StatsBomb's definition: the last completed pass by a team-mate
  before a non-penalty shot. Wyscout's own key-pass tag only marks "clear chances" and gave about a third of the count.
  The xG values are unchanged by this.

## xG validation (StatsBomb non-penalty shots, n = 38,416)
| model | AUC | log loss |
|---|---|---|
| xgr (spline) | 0.785 | 0.2637 |
| xgr_cv (held-out matches) | 0.784 | 0.2641 |
| xgr_linear (for Java) | 0.780 | 0.2663 |
| StatsBomb xG (uses defender and goalkeeper positions) | 0.815 | 0.2487 |

On Wyscout 2017-18: the StatsBomb-trained model gives AUC 0.779 but under-predicts (goals / xG = 1.277: Wyscout records
shots ~1 m further out and tags set pieces differently); the same specification fitted on Wyscout, out-of-fold by
match, gives AUC 0.799 and goals / xG = 1.000, and is the one used.
