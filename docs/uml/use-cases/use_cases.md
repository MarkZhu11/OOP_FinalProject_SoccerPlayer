# Use cases (v6, 2026-12-07: 11 goal-based use cases for football fans)

**Actor:** User, a football fan who wants to know *who is better* and *by how much*.
There is one actor because the system is a local desktop application.

**Design rule of v6.** A use case is something the user opens the program *for*. Options that only change *how* a
result is shown (scale, filters, xG model, export, light/dark theme) are not use cases of their own: they are the
**shared settings** S1-S5 below, and each use case says in its alternative flows where it uses them. The flexibility behind those
settings lives in the class diagrams (Strategy `ScaleStrategy` / `XgModel` / `RatingModel`, Composite `Filter`).
v4 had 22 use cases, one per screen action; it is kept in `_backup/uml_v4_22uc_2026-12-07` and the mapping is at
the end of this file.

**Precondition of every use case:** the application has loaded the pre-built dataset at startup (`SD0`).
Building that dataset (the Python pipeline and the xG model) happens offline, so it is not a use case.

**Data rules every use case follows**
- a statistic a source does not provide is shown as **"n/a"**, never as 0, and is left out of rankings and charts;
- **estimated** values (model npxG / xA) are marked "≈" and never replace a measured value;
- each value keeps the **source** it came from (tooltip, e.g. "Opta");
- percentiles compare a value only with peers of the same season, role and source.

## Summary

| # | Use case | User goal (fan's question) | Relations | Settings | Sequence |
|---|---|---|---|---|---|
| **Rankings (core)** | | | | | |
| UC1 | Rank Players by a Statistic | "Who scored the most non-penalty goals per 90 this season?" / "Who gives most goals per €1m?" | extended by UC4 (add to comparison) | S1, S2, S4 | SD1 |
| UC2 | Rank Players by Custom Rating | "With my own idea of a complete forward, who is the best?" | extended by UC4 | S2, S4 | SD2 |
| UC3 | Plot Two Statistics | "Who shoots a lot but converts little?" | - | S1, S2 | SD7 |
| **Comparison (core)** | | | | | |
| UC4 | Compare Players | "Haaland or Mbappé, stat by stat?" (table + radar) | extends UC1, UC2, UC7 | S1, S4 | SD3 |
| UC5 | Compare Careers | "Who was better at 23?" | extends UC4 | - | SD8 |
| **Player** | | | | | |
| UC6 | Search Player | find a player by name | - | - | SD4 |
| UC7 | View Player Profile | "How good was this player in that season, and how did his form go?" | extended by UC8, UC9, UC10, UC4 | S1 | SD4 |
| UC8 | View Career Trajectory | "How has he developed over the years?" | extends UC7 | - | SD9 |
| UC9 | Find Similar Players | "Who plays like him?" | extends UC7 | - | SD6 |
| UC10 | Evaluate Finishing | "Was his scoring luck or skill?" (shot map, finishing verdict, match xG story) | extends UC7 | S3, S4 | SD5, SD5b |
| **Personal** | | | | | |
| UC11 | Manage Shortlist | keep the players I follow between runs | - | S4 | SD10 |

The fan's main path is **UC1/UC2 → UC4 → UC7**: open the program on a ranking, tick the top players, compare them,
open one of them.

**Screens (v6).** Five pages: **Rankings** (Top list: UC1, UC2; Scatter: UC3), **Compare** (Table and Radar: UC4;
Careers: UC5), **Player** (Overview and Form: UC7; Career: UC8; Similar: UC9), **Finishing** (Shot map and Match:
UC10), **Shortlist** (UC11). The search box (UC6) is always at the top of the window.

## Shared settings (used inside the use cases, not use cases themselves)

| # | Setting | Choices | Behind it (class diagram) | Rules |
|---|---|---|---|---|
| S1 | Scale | Total, Per 90, Percentile, Per €1m market value | Strategy `ScaleStrategy` (`TotalScale`, `Per90Scale`, `PercentileScale`, `PerMillionValueScale`) | a value the scale cannot compute (e.g. no market value, basic data only for Percentile) is "n/a"; changing the scale recomputes every value and the best-value highlights |
| S2 | Player filter | season, competitions, roles, minimum minutes, club, age range, qualified only, event data only | Composite `Filter<PlayerSeason>` built by `PlayerFilterBuilder` (`AllOf`) | an invalid filter (negative minutes, min age > max age) is refused with a message and the old result stays; the result header describes the filter in words |
| S3 | xG model | Model v2 (default), the provider's own xG (StatsBomb, Sofascore, Opta, Understat), Logistic v1 | Strategy `XgModel`, created by `XgModelFactory` | only models that can value at least one of the shots are offered; a shot a model cannot value is counted and reported, never shown as 0 |
| S4 | Export CSV | - | `TableExporter` (`CsvTableExporter`) | RFC 4180; if the file cannot be written the error is shown and the table is kept |
| S5 | Theme | Light (default), Dark; one button at the right of the top bar | `ThemeSetting` (Observer) holding a `Theme` value; the CSS file colours the controls, `Theme` colours the canvases (radar, shot map) | available on every page and in every use case; switching keeps the open page, its data and its selections, and only redraws; it serves no data goal, so it is a setting, not a use case (in the requirements it is a usability requirement) |

"Qualified" (used by percentiles, radar and similar players): attacking role, at least 900 minutes, league season
(not Champions League).

## Descriptions

Each use case starts with a short table (overview, actors, related use cases, what the system concretely does,
exceptions); the numbered flow of events follows. The same tables are drawn as images in `diagrams/UC_descriptions_*.png`.

### UC1 Rank Players by a Statistic

| | |
|---|---|
| **Use case** | UC1 Rank Players by a Statistic |
| **Overview** | The fan ranks player-seasons by one statistic (e.g. non-penalty goals per 90) to see who is best. This is the first screen of the program. |
| **Actors** | User (football fan) |
| **Related use cases** | Extended by UC4 Compare Players (tick 1-4 rows, click "Compare ticked"). A double-click on a row opens UC7. Uses settings S1 Scale, S2 Filter, S4 Export. |
| **Precondition** | The dataset is loaded (SD0). |
| **What the system does** | Reads all player-seasons from the PlayerRepository (loaded from player_seasons_all.csv), keeps the ones that pass the filter and have a value in the chosen scale, sorts them (lower first when lower is better) and shows the top 50 with rank, player, club, competition, minutes and value. Equal values share a rank. |
| **Exceptions** | Invalid filter (e.g. negative minutes): message, the old ranking stays. Nothing passes: "No player passes these filters". |
| **Postcondition** | The ranking matches the chosen statistic, scale and filter. Nothing is written to disk. |
| **Sequence** | SD1 |

**Flow of events**

- **Main flow:**
  1. The user picks a statistic (e.g. non-penalty goals) and a scale (S1). Default: goals, Per 90, latest season, at least 900 minutes.
  2. The user may set a filter (S2).
  3. The system keeps the player-seasons that pass the filter and have a value for the statistic in that scale.
  4. The system sorts them (descending, or ascending when lower is better) and shows the top N with rank, player, club, competition, minutes and value; players with equal values share a rank.
  5. The user may tick 1-4 rows and click "Compare ticked": the comparison becomes exactly those players (UC4). A double-click on a row opens its profile (UC7).
- **Alternative flows:**
  - 1a. Scale "Per €1m market value" (value for money): player-seasons without a market value are left out and the header says how many.
  - 2a. Invalid filter: refused with a message (S2); the old ranking stays.
  - 3a. No player-season passes: the system shows "No player passes these filters".
  - 4a. The user exports the ranking (S4).
- **Extension points:** Compare (UC4), open profile (UC7).

### UC2 Rank Players by Custom Rating

| | |
|---|---|
| **Use case** | UC2 Rank Players by Custom Rating |
| **Overview** | The fan builds his own rating by weighting six groups (Scoring, Creating, Passing, Carrying, Aerial, Defending), starting from a preset such as "Poacher", and ranks players by it. |
| **Actors** | User (football fan) |
| **Related use cases** | Extended by UC4 Compare Players. Opens UC7. Uses S2 Filter, S4 Export. |
| **Precondition** | The dataset is loaded (SD0). |
| **What the system does** | Each weight is 0.5 to 3.0. The rating of a player-season is the weighted average of its group percentiles (0-100, peers = same season, role and source). "Who moved?" ranks the same players with the preset and with the user's weights and lists who moved most. |
| **Exceptions** | A weight outside 0.5-3.0 is refused and the slider goes back. Seasons that are not qualified or have no event data are left out and counted in the header. |
| **Postcondition** | The ranking and the list of movers match the current weights. |
| **Sequence** | SD2 |

**Flow of events**

- **Main flow:**
  1. The user starts from a preset (Balanced, Poacher, Playmaker, Wide threat, Complete forward).
  2. The user moves the weight of any of the six groups (Scoring, Creating, Passing, Carrying, Aerial, Defending), 0.5 to 3.0; the system shows each group's share of the rating.
  3. The system scores every filtered player-season as the weighted average of its group percentiles (0-100) and shows the top N.
  4. The user may click "Who moved?": the system ranks the same players with the preset and with the user's weights and lists who moved up or down most.
  5. As in UC1 step 5, the user may compare (UC4) or open a profile (UC7).
- **Alternative flows:**
  - 2a. A weight outside 0.5-3.0: refused; the slider returns to the last valid value.
  - 3a. A player-season is not qualified or has no event data: it has no percentiles and is left out; the header says how many.
  - 3b. Invalid filter (S2) / export (S4): as in UC1.

### UC3 Plot Two Statistics

| | |
|---|---|
| **Use case** | UC3 Plot Two Statistics |
| **Overview** | The fan plots two statistics against each other, e.g. shots vs. conversion, to find who shoots a lot but scores little. |
| **Actors** | User (football fan) |
| **Related use cases** | Clicking a dot opens UC7. Uses S1 Scale, S2 Filter. |
| **Precondition** | The dataset is loaded (SD0). |
| **What the system does** | Draws one dot per filtered player-season that has both values and says how many dots there are. Hovering a dot shows the player-season and the source of each value; clicking it opens the profile. |
| **Exceptions** | Invalid filter: message, nothing is plotted. A player-season missing one value is not drawn (never at 0). No dot left: "No player-seasons have both values." |
| **Postcondition** | The chart shows the filtered player-seasons. |
| **Sequence** | SD7 |

**Flow of events**

- **Main flow:**
  1. The user picks a horizontal and a vertical statistic and a scale (S1), and may set a filter (S2).
  2. The system draws one dot per filtered player-season that has both values and shows how many there are.
  3. Hovering a dot shows the player-season and the source of each value; clicking it opens the profile (UC7).
- **Alternative flows:**
  - 1a. The filter is invalid (e.g. negative minutes): the message says why and nothing is plotted.
  - 2a. A player-season lacks one of the two values: it is left out, not drawn at 0.
  - 2b. No dot is left: "No player-seasons have both values."

### UC4 Compare Players

| | |
|---|---|
| **Use case** | UC4 Compare Players |
| **Overview** | The fan puts 2 to 4 players side by side, one season each, in a table and a radar chart. |
| **Actors** | User (football fan) |
| **Related use cases** | Extends UC1 and UC2 ("Compare ticked" replaces the comparison) and UC7 ("Add to comparison" adds a player; UC9 and UC11 have the same button). Extended by UC5. Uses S1 Scale, S4 Export. |
| **Precondition** | The dataset is loaded (SD0). |
| **What the system does** | The ComparisonSession holds at most 4 players. The table has one row per statistic in the current scale and highlights the best value (n/a is ignored). The radar draws each player's percentile on 8 axes; the scoring axes are Goals and Finishing (G-xG)/xG, which needs at least 3.0 npxG. Changing a season, removing a player or changing the scale redraws table, radar and careers. |
| **Exceptions** | 5th player: "At most 4 players". Same player again: refused. Fewer than 2 players: "Add at least 2 players". Radar needs 2 qualified seasons with event data. |
| **Postcondition** | Table and radar show the same players, each with his chosen season. |
| **Sequence** | SD3 |

**Flow of events**

- **Main flow:**
  1. The user fills the comparison with **players**: "Compare ticked" on a ranking (UC1, UC2) replaces it with those players; "Add to comparison" on a profile (UC7), a similar-players result (UC9) or the shortlist (UC11) adds players next to the ones already there.
  2. The system shows one column per player and one row per statistic in the current scale (S1). Each player is shown with one season: the season he was picked with (ranking, profile), or by default his latest season with detailed statistics (shortlist); each header shows season and minutes.
  3. The system highlights the best value in each row (highest, or lowest when lower is better; ties all highlighted).
  4. Next to the table the system draws the radar chart: each player's percentile on 8 axes (goals, finishing (G-xG)/xG, key passes, xA, progressive passes, dribbles, aerial duels, tackles won), one coloured polygon per player. By default the radius zooms on the top 10% (0-90 on the inner 40%, 90-100 on the outer 60%), because compared players are usually all above the 90th percentile; the rings 50 / 90 / 95 / 100 are labelled on the chart.
  5. The user may pick another season of a player (season box next to his name) or remove a player; the table, the radar and the careers refresh at once.
- **Alternative flows:**
  - 1a. Already 4 players: refused, "At most 4 players".
  - 1b. The player is already there (with any season): "... is already in the comparison (change his season there)", nothing changes.
  - 1c. Several players are added from the shortlist and the comparison fills up: the first ones are added, the rest are reported as not added.
  - 2a. Fewer than 2 players: "Add at least 2 players" instead of the table.
  - 3a. A value is missing: "n/a", ignored for the best value.
  - 4a. A player-season is not qualified or has basic data only: left out of the radar with the reason; with fewer than 2 eligible, the radar shows "Radar needs 2 qualified seasons with event data".
  - 4a2. A season with less than 3.0 npxG has no finishing value: it is drawn on the other axes (the shape skips that corner) and a note under the chart says so.
  - 4b. Estimated axes: the legend says so, e.g. "name (2019-20) (est. npxG, xA)".
  - 4c. The user switches the radar radius to "Linear 0-100" (rings 25 / 50 / 75 / 100) and back.
  - 5a. The user changes the scale (S1): table and highlights are recomputed; the radar always uses percentiles.
  - 5b. The user exports the table (S4).
- **Extension points:** Compare Careers (UC5).

### UC5 Compare Careers

| | |
|---|---|
| **Use case** | UC5 Compare Careers |
| **Overview** | The fan lines up two careers to answer e.g. "who was better at 23?". |
| **Actors** | User (football fan) |
| **Related use cases** | Extends UC4 Compare Players ("Careers" tab). |
| **Precondition** | At least 2 players are in the comparison (UC4). |
| **What the system does** | Lines up both careers row by row, by age (default) or by season: club, minutes, goals, assists, goals + assists per 90 and npxG. Draws goals + assists per 90 for both players. |
| **Exceptions** | A season without event data shows the estimated npxG (from player_model_estimates.csv) marked "≈", or an empty cell if there is no estimate. |
| **Postcondition** | The two careers are shown on the same axis. |
| **Sequence** | SD8 |

**Flow of events**

- **Main flow:**
  1. The user opens "Careers" in the comparison; the system offers its players and picks the first two (the user may pick others).
  2. The user aligns by age (default) or by season.
  3. The system lines up both careers row by row (club, minutes, goals, assists, goals + assists per 90, npxG) and draws goals + assists per 90 for both; gaps are left empty.
- **Alternative flows:**
  - 3a. A season has no event data: the estimated npxG is shown with "≈" (data rule), or the cell stays empty if there is no estimate.

### UC6 Search Player

| | |
|---|---|
| **Use case** | UC6 Search Player |
| **Overview** | The fan finds a player by typing part of his name in the search box at the top of the window. |
| **Actors** | User (football fan) |
| **Related use cases** | Selecting a result opens UC7 View Player Profile. |
| **Precondition** | The dataset is loaded (SD0). |
| **What the system does** | Uses only the name field: the query (at least 2 characters) is put in lower case without accents and matched against each player's name. Results show club, role and latest season, best match first (whole word, then word start, then the rest; then most recent and most minutes). |
| **Exceptions** | Fewer than 2 characters: no list. No match: "No player found". |
| **Postcondition** | The selected player's profile is open. |
| **Sequence** | SD4 |

**Flow of events**

- **Main flow:**
  1. The user types at least 2 characters in the search box (always visible at the top).
  2. The system normalises the text (lower case, accents removed) and matches it against each player's name.
  3. The system lists the matches with club, role and latest season, best match first (a name word equal to the query, then a word starting with it, then any other; within each, most recent and most played first).
  4. The user selects a player (click, or Enter for the first result); the system opens the profile (UC7).
- **Alternative flows:**
  - 2a. Fewer than 2 characters: no list yet.
  - 3a. No match: "No player found".

### UC7 View Player Profile

| | |
|---|---|
| **Use case** | UC7 View Player Profile |
| **Overview** | The fan looks at one player-season: personal data, statistics by group and his form during the season. |
| **Actors** | User (football fan) |
| **Related use cases** | Reached from UC6, UC1, UC2, UC3, UC9, UC11. Extended by UC8, UC9, UC10 and UC4 ("Add to comparison"). Adds to UC11. Uses S1 Scale. |
| **Precondition** | A player was selected. |
| **What the system does** | Opens the latest season with event data (else the latest). Shows age, height, club, role, minutes and market value, then the statistics in six core groups (Scoring, Creating, Passing, Carrying, Aerial, Defending) plus three extra groups (Ratios, Discipline, Ball security) in the current scale; hovering a statistic shows its definition (stat_definitions.csv). Form = 5-game rolling average of goals + assists, read from player_matches.csv.gz on first use. |
| **Exceptions** | A season with basic data only shows only the values it has, with a note naming the detailed seasons. |
| **Postcondition** | The profile of the chosen player-season is shown. |
| **Sequence** | SD4 |

**Flow of events**

- **Main flow:**
  1. The system shows the player's information (name, age, height, club, competition, role, minutes, market value) for his most recent season **with event data**, or the latest season if he has none.
  2. The system shows the season's statistics in groups (Scoring, Creating, Passing, Carrying, Aerial, Defending) in the current scale (S1); hovering a statistic shows its definition.
  3. In the "Form" section, the system shows his form: a rolling average (5 games) of goals + assists over the season's matches.
  4. The user may choose another season; everything refreshes.
- **Alternative flows:**
  - 1a. The season has basic data only: only the values it has are shown (no rows of "n/a"), with a note naming the player's seasons that have detailed statistics.
  - 3a. The user picks another form metric (shots, npxG, xA per match); a metric missing in every match of the season is not offered.
  - 4a. The user clicks "Add to comparison" (UC4) or "Add to shortlist" (UC11).
- **Extension points:** Career Trajectory (UC8), Find Similar Players (UC9), Evaluate Finishing (UC10), Compare (UC4).

### UC8 View Career Trajectory

| | |
|---|---|
| **Use case** | UC8 View Career Trajectory |
| **Overview** | The fan sees how a player developed over all seasons 2015-16 to 2025-26. |
| **Actors** | User (football fan) |
| **Related use cases** | Extends UC7 View Player Profile ("Career" tab). |
| **Precondition** | A profile (UC7) is open. |
| **What the system does** | Lists every league season with club, apps, minutes, goals, assists, goals + assists per 90, age, market value and npxG (Champions League seasons in a separate table), and draws goals + assists per 90 and npxG per 90 over time. |
| **Exceptions** | A season without event data shows the estimated npxG marked "≈", or "n/a" if there is no estimate. |
| **Postcondition** | The whole career is shown. |
| **Sequence** | SD9 |

**Flow of events**

- **Main flow:**
  1. The user opens "Career" in the profile.
  2. The system lists every season 2015-16 to 2025-26 (club, competition, minutes, goals, assists, market value) and draws goals + assists per 90 and market value over time.
- **Alternative flows:**
  - 2a. A season has no event data: the pipeline's estimated npxG is shown with "≈", or "n/a" if there is no estimate.

### UC9 Find Similar Players

| | |
|---|---|
| **Use case** | UC9 Find Similar Players |
| **Overview** | The fan asks "who plays like him?" and gets up to 5 players with the closest profile. |
| **Actors** | User (football fan) |
| **Related use cases** | Extends UC7 ("Similar" tab). A result opens UC7 or is added to UC4. |
| **Precondition** | The open profile is a qualified season with event data. |
| **What the system does** | Compares the season's percentile vector on the radar's per-90 axes (finishing left out) with every other qualified season of the same season, using Euclidean (default) or Cosine similarity, and lists the 5 highest scores (higher = closer). Changing the model recomputes the list. |
| **Exceptions** | Not qualified or basic data only: the tab is disabled and its tooltip says which seasons work. |
| **Postcondition** | Up to 5 similar players are listed. |
| **Sequence** | SD6 |

**Flow of events**

- **Main flow:**
  1. The user opens "Similar" in the profile.
  2. The system compares the season's percentile profile with every other qualified season with event data of the same season, using the chosen similarity model (Euclidean by default, or Cosine).
  3. The system lists up to 5 players with the highest similarity (higher = closer).
  4. The user may open one (UC7) or add it to the comparison (UC4).
- **Alternative flows:**
  - 1a. The season is not qualified or has basic data only: "Similar" is disabled and its tooltip says which seasons work.
  - 2a. The user changes the model: the list is recomputed.

### UC10 Evaluate Finishing

| | |
|---|---|
| **Use case** | UC10 Evaluate Finishing |
| **Overview** | The fan checks whether a player's scoring was luck or skill: shot map, verdict and the xG story of a match. |
| **Actors** | User (football fan) |
| **Related use cases** | Extends UC7 ("Finishing" page). Uses S3 xG model, S4 Export. |
| **Precondition** | A profile (UC7) of a season with shot data is open. |
| **What the system does** | Reads shots.csv.gz and matches.csv on first use, values every shot with the chosen xG model, draws the shots on a pitch (size = xG, colour = outcome) with shots, goals, npxG, goals - xG, and gives the verdict from a Poisson-binomial over the shots' xG. Clicking a shot shows that match's cumulative xG. |
| **Exceptions** | No shots: "No shot data for this player-season". Fewer than 10 non-penalty shots: verdict "too few shots". A shot the model cannot value is counted, never shown as 0. |
| **Postcondition** | Map, verdict and match story use the same xG model. The shot filter changes the map and its summary only; the verdict uses all non-penalty shots and the match story all shots of the match. |
| **Sequence** | SD5, SD5b |

**Flow of events**

- **Main flow:**
  1. The user opens the "Finishing" page (it follows the season open on the Player page).
  2. The system loads the shot file on first use, takes the player's shots of that season and values each with the current xG model (S3).
  3. The system draws the shots on a pitch (size = xG, colour = outcome) and a summary: shots, goals, non-penalty goals, non-penalty xG, xG per shot, goals - xG.
  4. The system gives the verdict "lucky or good?": the chance of scoring at least (or at most) that many if every shot went in with its xG chance, and the pipeline's finishing skill with its 80% interval.
  5. The user may click a shot: the system shows that match's xG story (both teams' cumulative xG by minute, score, and win / draw / loss chances from the shots' xG).
- **Alternative flows:**
  - 2a. No shots for this player-season: "No shot data for this player-season".
  - 3a. The user filters the shots (body part, phase, result, no penalties, minimum xG): the map and its summary use only those shots. The verdict always uses all non-penalty shots.
  - 3b. The user changes the xG model (S3): everything is recomputed.
  - 4a. Fewer than 10 non-penalty shots: verdict "too few shots".
  - 5a. The final score is not in the data (Wyscout): score "n/a", the xG story is still drawn.
  - 5b. The user exports the shots (S4).

### UC11 Manage Shortlist

| | |
|---|---|
| **Use case** | UC11 Manage Shortlist |
| **Overview** | The fan keeps a list of the players he follows, so it is still there the next time he opens the program. |
| **Actors** | User (football fan) |
| **Related use cases** | Players are added from UC7, UC1 and UC2. An entry opens UC7; selected entries are added to UC4. Uses S4 Export. |
| **Precondition** | The dataset is loaded (SD0). |
| **What the system does** | Add and Remove write the list at once, with the date added, to ~/.football-compare/shortlist.json. At start the file is read back; the Shortlist page lists player, club, role and date added. |
| **Exceptions** | Already 50 players or player already listed: refused. Damaged file: renamed to .bak and an empty list is started. A saved player no longer in the dataset is skipped. |
| **Postcondition** | The shortlist file is saved and is loaded again on the next start. |
| **Sequence** | SD10 |

**Flow of events**

- **Main flow:**
  1. The user adds a player from a profile (UC7) or a ranking row (UC1, UC2).
  2. The system saves the list with the date to `~/.football-compare/shortlist.json`.
  3. The user opens the Shortlist: the system lists the players with club, role and date added; the user may open one (UC7), remove players, or select players and click "Add to comparison" (UC4): they join the comparison next to the players already there, so the fan can come back and add another one. The shortlist stores players, not seasons.
- **Alternative flows:**
  - 1a. Already 50 players or the player is already listed: refused with a message.
  - 2a. The file is damaged: a `.bak` copy is kept and an empty list is started instead of crashing.
  - 3a. A saved player is no longer in the dataset: skipped.
  - 3b. The user exports the list (S4).

## Traceability: v4 (22 use cases) → v6

| v4 | v6 |
|---|---|
| UC1 Search Player | UC6 |
| UC2 View Player Profile | UC7 |
| UC3 Compare Players, UC4 View Radar Chart | UC4 |
| UC5 Switch Scale | setting S1 |
| UC6 Find Similar Players | UC9 |
| UC7 View Shot Map, UC8 Filter Shots, UC9 View Match Detail, UC10 Analyse Finishing | UC10 |
| UC11 Switch xG Model | setting S3 |
| UC12 Rank Players | UC1 |
| UC13 Filter Players | setting S2 |
| UC14 Customize Rating Weights | UC2 |
| UC15 View Player Form | UC7 (step 3) |
| UC16 Find Value for Money | UC1, scale "Per €1m market value" |
| UC17 View Career Trajectory | UC8 |
| UC18 Compare Careers | UC5 |
| UC19 Read Stat Glossary | tooltip in UC7 step 2 (not a use case) |
| UC20 Manage Shortlist | UC11 |
| UC21 Export Table | setting S4 |
| UC22 Plot Two Metrics | UC3 |
