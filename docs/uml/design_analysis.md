# Design analysis

This part is a “diary” I made during developing that checks the design against the principles and patterns
from the course. For each one it says where the design follows it. The class diagrams and the sequence diagrams
in this report show the design after these changes. Class diagrams 01a-10b list every class of the code with all
its attributes and methods, and every arrow in SD0-SD10 is a method call that exists in the code.

## 1. Design goals

| goal | how the design reaches it |
|---|---|
| Low coupling | The GUI talks to one object, the `FootballAnalytics` facade. Services only know repository interfaces. Concrete classes are named in one place, `AppContext`. |
| Extensibility | Scales, similarity models, xG models, rating models, radar scales and exporters are Strategy interfaces. A new one is a new class plus one line in `AppContext` (diagram 07). |
| Encapsulation | `Player`, `PlayerSeason`, `RatingWeights` and the filter objects are immutable. `AppContext` keeps its repositories and the facade in private fields. |
| Reusability | `CsvLoader<T>` is reused by six loaders, `SeasonFollower` by four controllers, `Subject<L>` by three observable objects, and `PlayerFilterPanel` by two pages. |
| Maintainability | One class, one job (see SRP below). 210 automated tests, and contract tests run every implementation of an interface through the same checks. |
| Flexibility | The user changes the scale, similarity model, xG model, radar scale and theme while the program runs. Each change swaps one object. |
| Performance | The two large files (82k shots, 318k appearances) are read on first use only (Proxy). Teams and seasons are shared objects (Flyweight). |

## 2. SOLID

| principle | where the design follows it |
|---|---|
| **S**ingle responsibility | Parsing a CSV line (`CsvLoader`), turning a row into an object (`PlayerSeasonCsvLoader.mapRow`), storing players (`CsvPlayerRepository`), computing (services), showing (views) and reacting to clicks (controllers) are separate classes. |
| **O**pen/closed | New behaviour is added as a new class behind an existing interface: `ScaleStrategy`, `SimilarityModel`, `XgModel`, `RatingModel`, `RadarScale`, `TableExporter`, `Filter<T>`, `View`. Value for money was added as one more scale (`PerMillionValueScale`) without changing a service. |
| **L**iskov substitution | Any `ScaleStrategy`, `SimilarityModel` or `XgModel` can replace another. `SimilarityModelContract` and `XgModelContract` run the same tests on every implementation. |
| **I**nterface segregation | Interfaces are small: `ComparisonListener` (1 method), `SimilarityModel` (2), `ScaleStrategy` (2 + 1 default), `TaskRunner` (1). |
| **D**ependency inversion | Services depend on `PlayerRepository`, `ShotRepository`, `ShortlistStore` and the strategy interfaces. `AppContext` creates the implementations through a `RepositoryFactory`, so the tests pass in small fixture data. |

Changes made for SOLID after the lecture: items 3, 4, 5 and 6 in section 4.

## 3. Course patterns used in the design

| pattern | course example | my classes | how it matches the course pattern |
|---|---|---|---|
| Strategy | interchangeable algorithms behind one interface | `ScaleStrategy` (Total, Per 90, Percentile, Per €1m value), `SimilarityModel` (Euclidean, Cosine), `XgModel`, `RatingModel`, `RadarScale`, `TableExporter`, `TaskRunner` | The context (a service or a view) holds the interface and the user picks the concrete strategy at run time from a combo box. |
| Template Method | fixed algorithm skeleton, steps filled in by subclasses | `CsvLoader<T>.load()` with abstract `mapRow`; `AbstractVectorSimilarity.similarity()` with abstract `compare`; `AbstractChartView.draw()` with abstract `drawSeries`; `SeasonFollower.onSeasonChanged()` with abstract `load` | The skeleton methods are `final`, and subclasses only supply the varying step. |
| Observer | Subject with `subscribe`, `unsubscribe`, `broadcast` | `Subject<L>` used by `ComparisonSession` (listeners: table, radar, careers), `ThemeSetting` (charts, window) and `ProfileController` (form, career, finishing, similar) | Same three operations as the course Subject. The subject does not know the concrete observers. |
| Composite | `Item`, with `File` and `Folder`; a folder holds items and `browse()` goes through all of them | `Filter<T>` with `AllOf`, `AnyOf`, `Not`; `View` with `SectionedView` holding views | `AllOf` is a filter made of filters. `SectionedView` is a view made of views, and `ViewNavigator` treats both the same way. |
| Builder | build a complex object step by step | `PlayerFilterBuilder`, `ShotFilterBuilder`, `RatingWeights.Builder`, `LogisticCoefficients.Builder` | Optional parts are set one by one and `build()` checks them and returns an immutable object. |
| Factory | `getShape(type)` returns the right subclass | `XgModelFactory.create(Type)`, `ShotFactory.create(...)` returns `Shot` or `PenaltyShot` | The caller passes a type and gets the interface back; the `switch` is in one place. |
| Abstract Factory | a factory for a family of related objects | `RepositoryFactory` → `CsvRepositoryFactory` (and test factories) | It creates the whole family (catalog, players, shots, appearances, estimates, xG coefficients) from one data folder, so the families never mix. |
| Proxy | a stand-in that controls access to the real object | `LazyShotRepository`, `LazyAppearanceRepository` | Same interface as the real repository. The file is read on the first call only. |
| Flyweight | a factory with a pool of shared objects | `TeamPool`, `Season.of(year)` | 82k shots share one `Team` object per club name, and every row shares one `Season` per year. |
| Facade | one simple entry point to a subsystem | `FootballAnalytics` | One method per use case step. It delegates to 14 services and adds no logic of its own. |

## 4. What I changed after the lecture

Each item says what the design had, why it was weak, and what I changed. Items 4.1-4.10 keep the same
features; item 4.11 is a change to what the radar shows. 210 tests pass and the GUI was checked by hand (search, compare 3 players, radar, profile, similar,
finishing, dark theme).

### 4.1 Observer: one Subject instead of three hand-made lists

- **Before.** `ComparisonSession`, `ThemeSetting` and `ProfileController` each kept their own `List` of listeners
  with an `addListener` method and their own loop. None of them could remove a listener.
- **Why weak.** The course Subject has `subscribe`, `unsubscribe` and `broadcast`. Without `unsubscribe` a closed
  view would keep getting events. The same loop was also written three times.
- **Change.** New generic class `Subject<L>` with `subscribe`, `unsubscribe` and `broadcast(Consumer<L>)`. The
  three classes now hold a `Subject` and offer `subscribe` and `unsubscribe`. New test CS-03b checks that an
  unsubscribed listener gets no more events.
- **Diagrams.** 08 (`Subject<L>`), 09, SD3, SD4 and SD6 (`broadcast(...)`).

### 4.2 Composite: the navigator no longer asks "are you a page?"

- **Before.** `ViewNavigator.register` did `if (v instanceof SectionedView page)` to find section titles and
  visibility events.
- **Why weak.** In the course Composite, the client treats a `File` and a `Folder` through the same `Item`
  interface. A type check in the client breaks that, and a new kind of container would need another `instanceof`.
- **Change.** `View` got three default methods: `sectionTitles()` (empty), `showSection(title)` and
  `onVisibilityChanged(visible)` (does nothing). `SectionedView` overrides them, and `ViewNavigator` calls them on
  every view without checking its type.
- **Diagrams.** 08 (`View`, `SectionedView`, `ViewNavigator`).

### 4.3 Strategy and LSP: the scale decides which value is better

- **Before.** `ScaleStrategy` had a flag `higherIsAlwaysBetter()`. `ComparisonService` and `RankingService` each
  combined the flag with `stat.isHigherIsBetter()` in their own `if`.
- **Why weak.** The meaning of "better" belongs to the strategy, but two clients had to know how to combine the
  flag with the stat. A new scale with a different rule would have needed changes in both services, which breaks
  OCP and makes the scales less substitutable.
- **Change.** The method is now `higherIsBetter(StatDefinition stat)`. The default returns the stat's own direction,
  and `PercentileScale` returns `true` (100 is always best). Both services just ask the scale. New test SC-08b.
- **Diagrams.** 03, SD1, SD3.

### 4.4 OCP: no `switch` over data levels in the GUI

- **Before.** `Formats.level()` had a `switch` over every `StatsLevel` constant to get its display text.
- **Why weak.** Each new data source meant one more enum constant *and* one more case in a GUI helper class.
- **Change.** Each `StatsLevel` constant carries its label (`BASIC("basic data only")`), and the profile calls
  `getStatsLevel().label()`. A new level is one new line in the enum.
- **Diagrams.** 01b.

### 4.5 SRP and ISP: a smaller facade without unused parts

- **Before.** The facade had 16 services. Some of them had no screen any more: value-for-money trend line,
  glossary, weighted-score similarity, and `RankingService.ranksAcross`. The facade also computed the scatter
  points (`metricPairs`) itself.
- **Why weak.** A facade should be a simple entry point that delegates. Code no screen calls makes the interface
  bigger than any client needs (ISP), and computation inside the facade gives it a second job (SRP).
- **Change.** The unused services and their tests were removed (value for money stays as the scale "Per €1m
  value"; definitions stay as tooltips). `metricPairs` moved into `RankingService` with a small `MetricPoint`
  record, and the facade only delegates. The facade now has 14 services.
- **Diagrams.** 00, 04, 05a, 07, SD7.

### 4.6 Facade, DIP and low coupling: the GUI only knows the facade

- **Before.** Five GUI classes (`SearchController`, `ProfileController`, `SimilarController`, `CompareTableView`,
  `RadarChartView`) got services straight from `AppContext`, whose fields were all `public`.
- **Why weak.** The facade was there, but half the GUI went around it. The GUI was coupled to five service classes
  and could change the context's fields.
- **Change.** These classes now take `FootballAnalytics`. `AppContext` fields are `private` with read-only getters
  (`analytics()`, `profile()`, `badRowCount()`, `players()`). The `ui` package no longer creates or calls any
  service.
- **Diagrams.** 00 (`ui → facade` only), 07, 08-10b, SD1-SD10.

### 4.7 Encapsulation: fewer ways to build the context

- **Before.** `AppContext` had five static creation methods (`create()`, `createMerged`, `createSofascore`,
  `create(String, String)`, `create(factory, store)`), and `CsvRepositoryFactory.withPlayerFiles` changed a
  factory after it was made.
- **Why weak.** Several methods did the same thing with different names, and a factory that can be changed after
  it is built is harder to reason about.
- **Change.** Three methods are left: `bundled()`, `open(folder, profile)` and `create(factory, store)` for the
  tests. The factory's file names are now `final`.
- **Diagrams.** 02, 07, SD0.

### 4.8 Naming: `toBuilder()` is a Builder, not a Prototype

- **Before.** `RatingWeights.toBuilder()` was labelled Prototype in the diagrams and the README.
- **Why weak.** The course Prototype makes copies with `clone()`. `RatingWeights` is immutable, so a copy is never
  needed. `toBuilder()` starts a new Builder from a preset's values, and that is part of the Builder pattern.
- **Change.** The label was corrected in diagram 05a, SD2 and the README.

### 4.9 Factory: one `switch` over the type

- **Before.** `XgModelFactory.create(Type)` handled `PROVIDER` in an `if`, then checked the coefficients, then
  used a `switch` whose `PROVIDER` case could never run and threw `AssertionError`.
- **Why weak.** The course factory `getShape(type)` is one clear choice per type. Mine split that choice over an
  `if` and a `switch` with a dead branch.
- **Change.** `create(type)` is now one `switch` with one case per type, like `getShape(type)`. The coefficient
  check moved to a small private method.
- **Diagrams.** 06, 07.

### 4.10 Comments

Class comments that named patterns, lecture numbers, version numbers or dates were rewritten to say what the class
does. Long inline class names were replaced by imports. Comments now explain *why* something is done, not which
pattern it is; this document gives the pattern mapping.

### 4.11 Radar: finishing instead of non-penalty xG

- **Before.** The radar had eight percentile axes, two of them about scoring: Goals and non-penalty xG.
- **Why weak.** npxG measures how many chances a player gets, not how well he uses them, and Goals already
  contains it (goals ≈ npxG + finishing). So the radar showed chance volume twice and finishing not at all.
- **Change.** The npxG axis was replaced by **Finishing (G-xG)/xG** = (non-penalty goals - npxG) / npxG
  (+0.25 = 25% more goals than the chances were worth).
  - A ratio over a small npxG is mostly luck: on my data, 3 goals from 0.44 npxG would give +577% and the best
    percentile. So the value is left empty below 3.0 npxG (the median of qualified seasons is 3.8).
  - The value is computed while loading by a small class `DerivedStats` and keeps the source of its npxG, so
    percentiles still compare like with like. No pipeline file had to change; each dataset only flips one
    `radar_axis` flag and adds one line to `stat_definitions.csv` (OCP: the radar code does not name the statistic).
  - Before, one missing axis removed the player from the radar. Now an axis without a value is skipped (the
    shape joins its neighbours) and a note under the chart says which axis is missing. A player is still left
    out when fewer than 3 axes have a value.
  - Similar players (UC9) now compare only the radar's per-90 count axes, because a noisy ratio that is often
    missing does not describe a playing style.
- **Tests.** DS-01..03 (formula, the 3.0 limit, goals minus penalties when np_goals is missing), SV-15 (a missing
  axis is skipped and listed), IT-05b (Suárez 2015-16: (37 - 23.73) / 23.73 = +0.56).
- **Diagrams.** 02, 04, SD0, SD3, SD6, UC4 and UC9 descriptions.

### 4.12 Facade boundary and a full shortlist (after a review of the finished program)

- **Before.** `ProfileController` asked the concrete `SimilarityService` whether a season can be compared, and
  `SearchController`, `CompareTableView` and `ShortlistController` read constants of `SearchService` and
  `ComparisonService` or worked on the `ShortlistService` returned by `FootballAnalytics.shortlist()`. Adding a 51st
  player to the shortlist threw an `IllegalStateException` that no controller caught.
- **Why weak.** The GUI should depend only on the facade and on interfaces (DIP), as the package diagram claims.
  An exception that reaches the user is a crash, not a message.
- **Change.** The facade now offers `canFindSimilar`, `MIN_COMPARED_PLAYERS`, `MIN_QUERY_LENGTH` and the shortlist
  operations (`addToShortlist`, `removeFromShortlist`, `isOnShortlist`, `isShortlistFull`, `shortlistEntries`,
  `shortlistPlayers`). `ShortlistController.add` checks `isShortlistFull()` first and shows "The shortlist is full".
  If the shortlist file cannot be written, `ShortlistService.add`/`remove` undo the change in memory before the
  exception leaves, so the list on screen and the file stay the same; the controller shows "Could not save the
  shortlist". New tests SL-04b and SL-04c.
- **Diagrams.** 00, 05c, 07, 09, 10b, SD10.
