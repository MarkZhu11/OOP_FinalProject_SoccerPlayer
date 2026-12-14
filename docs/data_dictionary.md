# App dataset: data dictionary

Built by `tools/pipeline/build_app_dataset.py`. These two files are copied unchanged to `src/main/resources/data/`.

## File format
* UTF-8, one header row, comma separator, `\n` line ends.
* **No quoting:** no cell contains a comma, a double quote or a line break, so `line.split(",", -1)` gives every
  cell (keep the `-1`: rows of basic seasons end in many empty cells).
* Empty cell = value not available (never 0). Booleans are `true` / `false`. Whole numbers have no `.0`.
* Every row of `player_seasons_all.csv` has 68 cells; every row of `stat_definitions.csv` has 8.

## player_seasons_all.csv (36,933 rows: one per player x competition x season)
Unique key: `tm_player_id` + `competition` + `season_start`. Sorted by season, competition, club, player.

| column | type | meaning |
|---|---|---|
| tm_player_id | int | Transfermarkt player id; the same person in every season and competition |
| player | text | name (one spelling per id) |
| club | text | club he played most matches for in that competition-season; empty for 37 CL rows |
| competition | text | `Premier League`, `La Liga`, `Serie A`, `Bundesliga`, `Ligue 1`, `Champions League` |
| season_start | int | 2015 = 2015-16 ... 2025 = 2025-26 |
| season_label | text | `2015-16` (redundant with season_start, for display) |
| role | text | `Striker`, `Attacking Mid`, `Winger`, `Other`, from the position he started at most often |
| main_position | text | that Transfermarkt position (`Centre-Forward`, `Left Winger`, ...) |
| age | decimal | age on 1 January of the season |
| height_cm | int | height |
| apps, starts, minutes | int | appearances, starts, minutes played (Transfermarkt; minutes > 0 in every row) |
| market_value_eur | int | Transfermarkt market value at the end of the season (30 June) |
| qualified | bool | role is Striker / Attacking Mid / Winger AND minutes >= 900 AND not Champions League. Percentiles and similarity use qualified rows only |
| stats_level | text | `basic` (Transfermarkt only), `event_provider_xg` (2015-16 StatsBomb, StatsBomb xG), `event_model_xg` (2017-18 Wyscout, my xG); matches the `StatsLevel` enum |
| event_minutes | int | minutes the event source recorded (StatsBomb includes stoppage time); empty for basic rows. For information only: per 90 uses `minutes` |
| goals ... tackle_win_pct | number | the 51 statistics, one column each, described in `stat_definitions.csv`, in the same order (`finishing_vs_xg` has no column: it is computed while loading) |

Season totals only. The app computes per 90 (`value / minutes x 90`, COUNT statistics only) and percentiles
(qualified rows of the same season and role) itself.

## stat_definitions.csv (51 rows, one per statistic column)
| column | values | meaning |
|---|---|---|
| key | e.g. `np_xg` | the column name in player_seasons_all.csv |
| label | e.g. `Non-penalty xG` | short name for table rows and chart axes |
| category | `SCORING`, `CREATING`, `PASSING`, `CARRYING`, `AERIAL`, `DEFENDING`, `RATIO`, `DISCIPLINE`, `BALL_SECURITY` | `StatCategory` enum name |
| kind | `COUNT`, `RATIO` | `StatKind`: COUNT is scaled per 90, RATIO is shown unchanged |
| higher_is_better | `true` / `false` | false for yellow_cards, red_cards, aerials_lost, fouls_committed, offsides, dispossessed, miscontrols |
| availability | `all`, `event`, `statsbomb` | `all` = every row; `event` = 2015-16 and 2017-18 event rows; `statsbomb` = 2015-16 only |
| radar_axis | `true` / `false` | the 8 radar axes: goals, key_passes, xa, progressive_passes, dribbles_completed, aerials_won, tackles_won, finishing_vs_xg |
| description | text | tooltip text |

`finishing_vs_xg` (Finishing (G-xG)/xG) is defined in `stat_definitions.csv` but computed while loading
(`DerivedStats`): (non-penalty goals - npxG) / npxG, where non-penalty goals = `np_goals`, or `goals - pens_scored`
when `np_goals` is empty. It is left empty when npxG is under 3.0, because a few lucky goals from little xG would
otherwise top the percentiles (3 goals from 0.44 npxG = +5.77). The value keeps the source of its npxG.

## Counts by level
| | rows | qualified |
|---|---|---|
| basic | 32,118 | 5,268 |
| event_provider_xg (2015-16) | 2,212 | 464 |
| event_model_xg (2017-18) | 2,603 | 564 |

Coverage limits and how the sources were combined: see `tools/pipeline/README.md`.

## Files added 2026-12-04 (UC7-UC21)
Written by `xg_model_v2.py`, `player_models.py` and `build_app_extras.py`. Same format rules as above; `.gz` files are
gzip-compressed CSV (the Java `CsvLoader` unpacks them). Booleans are `true` / `false`; empty = not available.

### shots.csv.gz (81,864 rows: every shot of the 2015-16 StatsBomb and 2017-18 Wyscout league matches)
| column | type | meaning |
|---|---|---|
| shot_id | int | unique id |
| match_id | int | key into `matches.csv` |
| source | text | `statsbomb` or `wyscout` (`DataSource` enum) |
| competition, season_start, date | text, int, date | as in `player_seasons_all.csv`; date `yyyy-mm-dd` |
| team, opponent, is_home | text, text, bool | shooting team and its opponent |
| tm_player_id, player | int, text | shooter; id empty for the 0.6% not linked to Transfermarkt |
| period, minute | int | 1-4 (4 = second half of extra time), match minute |
| x_m, y_m | decimal | location in metres on a 105 x 68 pitch, attacking towards x = 105 |
| distance_m, angle_deg | decimal | distance to the goal centre; angle the goal mouth subtends (0-180) |
| body_part | text | `RIGHT_FOOT`, `LEFT_FOOT`, `HEAD`, `OTHER` |
| situation | text | `OPEN_PLAY`, `ASSISTED`, `FAST_BREAK`, `SET_PIECE`, `CORNER`, `FREE_KICK`, `PENALTY` |
| outcome | text | `GOAL`, `SAVED`, `BLOCKED`, `OFF_TARGET` |
| provider_xg | decimal | StatsBomb's own xG; empty for Wyscout shots (Wyscout has none) |
| xg_v2 | decimal | my Model v2 xG, out-of-fold (penalties 0.76) |

### matches.csv (3,380 rows)
`match_id, source, competition, season_start, date, home, away, home_score, away_score`. Scores are empty for
Wyscout matches (the public Wyscout files have no final score).

### player_matches.csv.gz (318,230 rows: one per appearance of a player, Transfermarkt)
`tm_player_id, competition, season_start, date, game_id, opponent, result, started, minutes, goals, assists,
yellow_cards, red_cards, shots, np_xg, xa`. `shots`, `np_xg`, `xa` are filled only for 2015-16 / 2017-18 league games
with event data.

### player_model_estimates.csv (7,860 rows)
| column | meaning |
|---|---|
| tm_player_id, competition, season_start | key, as in `player_seasons_all.csv` |
| finishing_skill, finishing_lo80, finishing_hi80 | qualified attacker-seasons with event data: shrunk goals / npxG ratio and its 80% interval (1.10 = scores 10% more than his chances) |
| est_np_xg, est_xa | attacking seasons with >= 450 minutes and no event data: estimated season totals (labelled "estimate" in the app) |

### xg_logistic_coefficients.csv (20 rows)
`source, term, coefficient`: the Logistic v1 xG model per source. Terms: `intercept`, `situation_<name>`,
`log_distance` (ln(max(d, 0.5) + 0.5)), `angle` (degrees), `header`, `header_x_log_distance`.
xG = 1 / (1 + exp(-(sum of terms))). Evaluated in Java by `LogisticXgModel`.
