package com.oopfp.football.ui;

import com.oopfp.football.app.AppContext;
import com.oopfp.football.facade.FootballAnalytics;
import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.Season;
import com.oopfp.football.service.export.CsvTableExporter;
import com.oopfp.football.service.export.Tables;
import com.oopfp.football.service.scale.ScaleStrategy;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;

import java.util.List;

/**
 * Builds the window: the search box at the top, five pages as tabs, and wires views to controllers.
 * <pre>
 *   Rankings  = Top list (UC1, UC2) | Scatter (UC3)
 *   Compare   = Table (UC4) | Radar (UC4) | Careers (UC5)
 *   Player    = Overview (UC7) | Form (UC7) | Career (UC8) | Similar (UC9)
 *   Finishing = Shot map (UC10) | Match (UC10)
 *   Shortlist (UC11)
 * </pre>
 * Every controller talks to the {@link FootballAnalytics} facade only.
 */
public class MainWindow {

    public static final String RANKINGS = "Rankings";
    public static final String COMPARE = "Compare";
    public static final String PLAYER = "Player";
    public static final String FINISHING = "Finishing";

    private final BorderPane root = new BorderPane();
    private final ViewNavigator navigator = new ViewNavigator();

    // package-private so the scripted GUI checks can reach them
    final SearchView searchView;
    final ProfileView profileView;
    final CompareTableView compareView;
    final RadarChartView radarView;
    final CareerCompareView careerCompareView;
    final SimilarPlayersView similarView;
    final ComparisonSession session;
    final ProfileController profileController;
    final CompareController compareController;
    final CareerCompareController careerCompareController;
    final SimilarController similarController;
    final ShotsView shotsView;
    final MatchView matchView;
    final FormView formView;
    final CareerView careerView;
    final RankingsView rankingsView;
    final ScatterView scatterView;
    final ShortlistView shortlistView;
    final ShotsController shotsController;
    final MatchController matchController;
    final FormController formController;
    final CareerController careerController;
    final RankingsController rankingsController;
    final ShortlistController shortlistController;
    final ExportController exportController;
    final ThemeSetting theme = new ThemeSetting(Theme.LIGHT);

    public MainWindow(AppContext ctx) {
        this(ctx, new FxTaskRunner());
    }

    /** @param runner runs slow work in the background (the app) or at once (scripted checks) */
    public MainWindow(AppContext ctx, TaskRunner runner) {
        FootballAnalytics analytics = ctx.analytics();
        ScaleStrategy defaultScale = analytics.scales().get(0);
        searchView = new SearchView();
        profileView = new ProfileView(analytics.scales());
        compareView = new CompareTableView(analytics, analytics.scales());
        radarView = new RadarChartView(analytics);
        careerCompareView = new CareerCompareView();
        similarView = new SimilarPlayersView(analytics.similarityModels());
        session = new ComparisonSession(defaultScale);

        SearchController searchController = new SearchController(analytics, searchView);
        profileController = new ProfileController(analytics, profileView, defaultScale);
        compareController = new CompareController(session);
        careerCompareController = new CareerCompareController(analytics, careerCompareView, runner);
        similarController = new SimilarController(analytics, similarView, analytics.similarityModels().get(0),
                profileController, compareController, runner);

        // everything that shows the comparison subscribes to the one session
        session.subscribe(compareView);
        session.subscribe(radarView);
        session.subscribe(careerCompareController);
        compareView.setController(compareController);

        searchView.setOnQueryChanged(searchController::onQueryChanged);
        searchView.setOnPlayerSelected(p -> {
            profileController.showPlayer(p);
            navigator.show(ProfileView.TITLE);
        });
        profileView.setOnSeasonChanged(profileController::onSeasonChanged);
        profileView.setOnScaleSelected(profileController::onScaleSelected);
        profileView.setOnAddToComparison(ps -> compareController.addPlayer(ps, profileView::showMessage));
        profileView.setOnFindSimilar(ps -> navigator.show(SimilarPlayersView.TITLE));
        similarView.setOnModelSelected(similarController::onModelSelected);
        similarView.setOnOpen(sp -> {
            similarController.onResultSelected(sp);
            navigator.show(ProfileView.TITLE);
        });
        similarView.setOnAdd(similarController::onAddSelected);

        exportController = new ExportController(analytics, new CsvTableExporter(),
                () -> root.getScene() == null ? null : root.getScene().getWindow());
        shotsView = new ShotsView(analytics.xgModels());
        matchView = new MatchView();
        formView = new FormView();
        careerView = new CareerView();
        rankingsView = new RankingsView(analytics.catalog().all(), analytics.scales(), analytics.ratingPresets());
        scatterView = new ScatterView(analytics.catalog().all(), analytics.scales());
        ScatterController scatterController = new ScatterController(analytics, scatterView, runner, this::openProfile);
        scatterView.setOnPlot(scatterController::plot);
        shortlistView = new ShortlistView();
        matchController = new MatchController(analytics, matchView, () -> navigator.show(MatchView.TITLE), runner);
        shotsController = new ShotsController(analytics, shotsView, matchController, exportController, runner);
        formController = new FormController(analytics, formView, runner);
        careerController = new CareerController(analytics, careerView, runner);
        rankingsController = new RankingsController(analytics, rankingsView, exportController, compareController,
                () -> navigator.show(COMPARE), runner);
        shortlistController = new ShortlistController(analytics, shortlistView, exportController,
                "saved on this computer");

        // the sections that show "this player" follow the season open in the profile
        profileController.subscribeToSeason(shotsController::onSeasonChanged);
        profileController.subscribeToSeason(formController::onSeasonChanged);
        profileController.subscribeToSeason(careerController::onSeasonChanged);
        profileController.subscribeToSeason(similarController::onSeasonChanged);

        profileView.setOnAddToShortlist(ps -> shortlistController.add(ps.getPlayer(), profileView::showMessage));
        compareView.setOnExport(r -> exportController.export(Tables.of(r), compareView::showMessage));
        shotsView.setOnOptionsChanged(shotsController::onOptionsChanged);
        shotsView.setOnOpenMatch(shotsController::onOpenMatch);
        shotsView.setOnExport(shotsController::onExport);
        formView.setOnMetricSelected(formController::onMetricSelected);
        rankingsView.setOnRank(rankingsController::onRank);
        rankingsView.setOnPresetSelected(rankingsController::onPresetSelected);
        rankingsView.setOnWeightChanged(rankingsController::onWeightChanged);
        rankingsView.setOnOpen(this::openProfile);
        rankingsView.setOnCompareTicked(rankingsController::onCompareSelected);
        rankingsView.setOnAddToShortlist(ps -> shortlistController.add(ps.getPlayer(), rankingsView::showMessage));
        rankingsView.setOnExport(rankingsController::onExport);
        rankingsView.setOnShowChanges(rankingsController::onShowChanges);
        rankingsView.setOnExportChanges(rankingsController::onExportChanges);
        shortlistView.setOnOpen(p -> {
            profileController.showPlayer(p);
            navigator.show(ProfileView.TITLE);
        });
        shortlistView.setOnRemove(shortlistController::onRemove);
        shortlistView.setOnExport(shortlistController::onExport);
        // UC11 -> UC4: adds next to the players already compared
        shortlistView.setOnAddToComparison(players -> compareController.addPlayers(players, shortlistView::showMessage));

        // the five pages; Rankings first, because the program opens on a ranking (UC1)
        navigator.register(new SectionedView(RANKINGS)
                .add(rankingsView)
                .add(scatterView));
        navigator.register(new SectionedView(COMPARE)
                .add(compareView)
                .add(radarView)
                .add(careerCompareView));
        navigator.register(new SectionedView(PLAYER)
                .add(profileView)
                .add(formView, formController::onVisibilityChanged)
                .add(careerView, careerController::onVisibilityChanged)
                .add(similarView, similarController::onVisibilityChanged));
        navigator.register(new SectionedView(FINISHING)
                .add(shotsView, shotsController::onVisibilityChanged)
                .add(matchView));
        navigator.register(shortlistView, visible -> {
            if (visible) {
                shortlistController.refresh();
            }
        });

        StackPane pages = new StackPane(navigator.node(), searchView.dropdown());
        StackPane.setAlignment(searchView.dropdown(), Pos.TOP_LEFT);
        StackPane.setMargin(searchView.dropdown(), new Insets(0, 0, 0, 240));
        Label status = new Label(String.format("%,d players · %,d player-seasons · %s",
                ctx.players().findAll().size(), ctx.players().findAllSeasons().size(),
                ctx.profile().sourcesLabel()));
        status.getStyleClass().addAll("muted", "status-bar");
        status.setMaxWidth(Double.MAX_VALUE);
        status.setPadding(new Insets(4, 14, 4, 14));
        // S5 theme: swap the CSS style class; the canvases redraw themselves
        Button themeButton = new Button();
        themeButton.getStyleClass().add("theme-toggle");
        themeButton.setOnAction(e -> theme.toggle());
        searchView.addToBarEnd(themeButton);
        theme.subscribe(t -> {
            root.getStyleClass().removeIf(c -> c.equals(Theme.DARK.styleClass()));
            if (!t.styleClass().isEmpty()) {
                root.getStyleClass().add(t.styleClass());
            }
            themeButton.setText(t.next() == Theme.DARK ? "\u263E Dark" : "\u2600 Light");
        });
        theme.subscribe(radarView::setTheme);
        theme.subscribe(shotsView::setTheme);
        root.setTop(searchView.root());
        root.setCenter(pages);
        root.setBottom(status);

        // UC1 default: goals per 90 in the latest season, at least 900 minutes, ranked at start
        rankingsView.chooseMode(RankingsView.Mode.STATISTIC, "goals");
        rankingsView.chooseScale("Per 90");
        rankingsView.filters().set(Season.of(PlayerFilterPanel.LAST_SEASON), null, null, 900);
        rankingsController.onRank();
    }

    private void openProfile(PlayerSeason ps) {
        profileController.showSeason(ps);
        navigator.show(ProfileView.TITLE);
    }

    public Parent root() {
        return root;
    }

    public ViewNavigator navigator() {
        return navigator;
    }
}
