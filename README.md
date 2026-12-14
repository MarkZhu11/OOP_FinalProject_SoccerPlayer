# Attacking Player Comparison System

A JavaFX desktop application for football fans who want to know **who is better, and by how much**, among attacking
players (strikers, attacking midfielders, wingers). The program opens on a ranking; tick the players you want, compare
them side by side (table, radar chart, careers by age), and open any player to see his profile, form, career,
similar players and finishing ("luck or skill?"). OOP final project, Group 26.

- Repository: https://github.com/MarkZhu11/OOP_FinalProject_SoccerPlayer
- Report with all descriptions and UML diagrams: [docs/Final_Report_Group26.pdf](docs/Final_Report_Group26.pdf)
  (in the submission zip it is the PDF next to this folder)

## Run
Requirements: JDK 17 or newer, Maven 3.8+.
```bash
mvn javafx:run                    # start the desktop app
mvn test                          # unit + contract tests
mvn test -Dgroups=integration     # integration tests on the real dataset
```

For an app dataset built from Sofascore, run the [Sofascore pipeline](tools/pipeline/README.md#sofascore-integration).
Set `SOFASCORE_DATA_DIR` to the generated snapshot directory (or its `latest` link) when starting the app.

### Merged historical snapshot

The merged snapshot is included in `data/merged/` (about 80 MB). From this project directory, start the app on it with:

```bash
FOOTBALL_DATA_DIR="$PWD/data/merged" mvn javafx:run
```

The merged dataset spans 2015–16 through 2025–26. Transfermarkt supplies player identities, biography,
market value and the basic season and match totals. StatsBomb and Wyscout supply the primary historical
event data for 2015–16 and 2017–18. Sofascore supplies advanced statistics in selected seasons. Opta
fills missing counts when the player link and playing time agree with Transfermarkt. Season stats keep
their existing source when a value is already present.
The app groups each percentile by season, role and metric source. Estimated xG and xA are marked in the
profile and radar, and comparison and ranking CSV exports carry source labels. The Scatter tab plots any
two metrics using the same filter and scale controls as Rankings.

Shot maps use one provider per verified fixture. Opta fills gaps after the existing shot maps, and
Understat fills additional domestic fixtures. The model menu uses the recorded shot source to offer
applicable models. Form retains Transfermarkt appearance totals and uses Opta for missing linked match
shot counts. The manifest reports shot coverage against the local Transfermarkt fixture list.

Without `FOOTBALL_DATA_DIR` the app runs on the bundled data described below. The merged snapshot was built by
an offline Python workspace from the
[pannadata Opta release](https://github.com/peteowen1/pannadata/releases/tag/opta-latest), the
[Understat archive](https://github.com/peteowen1/pannadata/releases/tag/understat-latest) and
[Transfermarkt fixtures](https://github.com/dcaribou/transfermarkt-datasets); `data/merged/manifest.json` lists
its sources and row counts.

## Data
Bundled in `src/main/resources/data/`, so the app needs no internet connection:

| file | rows | content |
|---|---|---|
| `player_seasons_all.csv` | 36,933 | one row per player x competition x season, 2015-16 to 2025-26 (9,783 players): club, role, age, minutes, market value, and 51 statistics as season totals (a 52nd, finishing (G-xG)/xG, is computed while loading) |
| `stat_definitions.csv` | 51 | label, category, kind (count / ratio), higher-is-better, availability, radar axis and description of every statistic |
| `shots.csv.gz` | 81,864 | every shot of 2015-16 (StatsBomb) and 2017-18 (Wyscout) league games: location in metres, body part, situation, outcome, provider xG and my Model v2 xG |
| `matches.csv` | 3,380 | the matches of those shots: teams, date, score (Wyscout scores not available) |
| `player_matches.csv.gz` | 318,230 | one row per player appearance (minutes, goals, assists; shots, npxG, xA for event seasons) |
| `player_model_estimates.csv` | 7,860 | pipeline models: finishing skill with 80% interval; estimated npxG / xA for seasons without event data |
| `xg_logistic_coefficients.csv` | 20 | coefficients of the Logistic v1 xG model per source, evaluated in Java by `LogisticXgModel` |

Column-by-column description: [docs/data_dictionary.md](docs/data_dictionary.md).

Coverage: Premier League, La Liga, Serie A, Bundesliga, Ligue 1 and Champions League, 2015-16 to 2025-26.
Goals, assists, minutes and cards exist for every season; detailed event statistics (shots, xG, xA, passes, dribbles,
duels) only for 2015-16 (StatsBomb, except most of the Bundesliga) and 2017-18 (Wyscout, xG from my own model).

The files are produced by an offline Python tool in `tools/pipeline/` (see its README). That tool only prepares
the data; it is not part of the Java system.

**Look:** a risograph style in `src/main/resources/ui/app.css` (paper grain, soft ink colours, light and dark). Fonts:
[Space Grotesk](https://github.com/floriankarsten/space-grotesk) and [Space Mono](https://github.com/googlefonts/spacemono),
both SIL Open Font License 1.1; the licence texts are next to the font files in `src/main/resources/ui/fonts/`.

**Data sources:** [transfermarkt-datasets](https://github.com/dcaribou/transfermarkt-datasets) (CC0),
[StatsBomb Open Data](https://github.com/statsbomb/open-data) (non-commercial use, attribution),
[Wyscout public dataset](https://figshare.com/collections/Soccer_match_event_dataset/4415000), Pappalardo et al. 2019 (CC BY 4.0).

## Project layout
```
src/main/java/com/oopfp/football/
  model/                domain objects (Player, PlayerSeason, StatDefinition, StatCatalog, enums)
  model/shot/           Shot, PenaltyShot, Match, Team, PitchPoint, ShotFactory
  repository/           CSV loading (CsvLoader template method), repositories, lazy proxies, RepositoryFactory
  filter/               Filter<T> + Composite (AllOf, AnyOf, Not) + builders
  facade/               FootballAnalytics: one entry point for every use case
  service/              search, profile, comparison, percentiles, radar
  service/xg, shot, ranking, form, career, shortlist, export   UC1-UC3, UC5, UC7-UC11
  service/scale/        ScaleStrategy: Total, Per 90, Percentile, Per €1m value (Strategy)
  service/similarity/   SimilarityModel: Euclidean, Cosine (Strategy) and SimilarityService
  ui/                   JavaFX views and controllers; five pages (SectionedView); ComparisonSession (Observer);
                        Theme + ThemeSetting (S5 light / dark)
  app/                  AppContext: composition root (the only place that names implementations)
src/test/java/...       JUnit 5 tests; test IDs (LD-01, SC-05, ...) follow the Test Design Document
docs/uml/               use case, sequence and class diagrams
data/merged/            merged dataset 2015-16 to 2025-26 (optional, opened with FOOTBALL_DATA_DIR)
tools/pipeline/         offline Python data preparation (not part of the Java system)
```
