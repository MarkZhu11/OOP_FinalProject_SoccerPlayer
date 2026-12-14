package com.oopfp.football.ui;

import com.oopfp.football.filter.Filter;
import com.oopfp.football.model.Competition;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.Role;
import com.oopfp.football.model.Season;
import com.oopfp.football.model.shot.Shot;
import com.oopfp.football.repository.ShotRepository;
import com.oopfp.football.service.export.Table;
import com.oopfp.football.service.export.Tables;
import com.oopfp.football.service.shortlist.ShortlistEntry;
import com.oopfp.football.service.xg.XgModel;
import com.oopfp.football.support.Fixtures;
import com.oopfp.football.support.FixtureRepositoryFactory;
import com.oopfp.football.support.SeasonBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

/** TDD 9.x GUI logic that runs without a screen: controllers' rules, the season follower, export helpers. */
class GuiLogicTest {

    private final Fixtures fx = new Fixtures();

    /** A test xG model: every shot is worth 0.2. */
    private static final XgModel FLAT = new XgModel() {
        @Override
        public String name() {
            return "Flat";
        }

        @Override
        public String description() {
            return "0.2 for every shot";
        }

        @Override
        public OptionalDouble xg(Shot shot) {
            return OptionalDouble.of(0.2);
        }
    };

    /** A follower that only counts its loads. */
    private static final class CountingFollower extends SeasonFollower {
        final List<PlayerSeason> loads = new ArrayList<>();

        CountingFollower() {
            super(TaskRunner.DIRECT);
        }

        @Override
        protected void load(PlayerSeason ps) {
            loads.add(ps);
        }
    }

    @Test
    @DisplayName("UI-01 a follower loads only while its tab is visible, and once per season")
    void followerLoadsLazily() {
        CountingFollower f = new CountingFollower();
        f.onSeasonChanged(fx.suarez2015());
        assertTrue(f.loads.isEmpty(), "hidden tab: nothing loaded");
        f.onVisibilityChanged(true);
        assertEquals(List.of(fx.suarez2015()), f.loads);
        f.onVisibilityChanged(false);
        f.onVisibilityChanged(true);
        assertEquals(1, f.loads.size(), "same season again: no second load");
        f.onSeasonChanged(fx.suarez2016());
        assertEquals(List.of(fx.suarez2015(), fx.suarez2016()), f.loads, "visible: loads at once");
        f.refresh();
        assertEquals(3, f.loads.size(), "refresh() always loads (an option changed)");
    }

    @Test
    @DisplayName("UI-02 runLatest drops a late answer from an older request")
    void lateAnswerIsDropped() {
        List<Runnable> pending = new ArrayList<>();
        TaskRunner deferred = new TaskRunner() {
            @Override
            public <T> void run(Supplier<T> work, Consumer<T> onDone, Consumer<Throwable> onError) {
                pending.add(() -> onDone.accept(work.get()));
            }
        };
        List<String> shown = new ArrayList<>();
        AsyncController c = new AsyncController(deferred) {
        };
        c.runLatest(() -> "old season", shown::add, e -> fail());
        c.runLatest(() -> "new season", shown::add, e -> fail());
        pending.get(1).run();          // the newer request finishes first
        pending.get(0).run();          // the older one arrives late
        assertEquals(List.of("new season"), shown);
    }

    @Test
    @DisplayName("UI-03 shot options become one composite filter (headers, no penalties, xG >= 0.3)")
    void shotOptionsToFilter() {
        ShotOptions all = new ShotOptions(FLAT, ShotOptions.Body.ALL, ShotOptions.Phase.ALL, ShotOptions.Result.ALL,
                false, 0);
        assertEquals("all", ShotsController.filterFor(all).describe());

        ShotOptions o = new ShotOptions(FLAT, ShotOptions.Body.HEAD, ShotOptions.Phase.ALL, ShotOptions.Result.ALL,
                true, 0.3);
        String d = ShotsController.filterFor(o).describe();
        assertTrue(d.contains("HEAD") && d.contains("non-penalty") && d.contains("xG (Flat)"), d);

        ShotRepository shots = new FixtureRepositoryFactory().shots();
        List<Shot> sample = shots.findAllMatches().stream().flatMap(m -> shots.findByMatch(m.id()).stream()).toList();
        assertFalse(sample.isEmpty());
        Filter<Shot> headers = ShotsController.filterFor(new ShotOptions(FLAT, ShotOptions.Body.HEAD,
                ShotOptions.Phase.ALL, ShotOptions.Result.ALL, true, 0));
        sample.forEach(s -> assertEquals(s.isHeader() && !s.isPenalty(), headers.test(s), s.toString()));
        Filter<Shot> tooHigh = ShotsController.filterFor(new ShotOptions(FLAT, ShotOptions.Body.ALL,
                ShotOptions.Phase.ALL, ShotOptions.Result.ALL, false, 0.3));
        sample.forEach(s -> assertFalse(tooHigh.test(s), "every shot is 0.2 < 0.3"));
    }

    @Test
    @DisplayName("UI-04 the 'On target' choice keeps goals and saves only; 'Penalties' keeps penalties only")
    void outcomeAndPhaseChoices() {
        ShotRepository shots = new FixtureRepositoryFactory().shots();
        List<Shot> sample = shots.findAllMatches().stream().flatMap(m -> shots.findByMatch(m.id()).stream()).toList();
        Filter<Shot> onTarget = ShotsController.filterFor(new ShotOptions(FLAT, ShotOptions.Body.ALL,
                ShotOptions.Phase.ALL, ShotOptions.Result.ON_TARGET, false, 0));
        Filter<Shot> pens = ShotsController.filterFor(new ShotOptions(FLAT, ShotOptions.Body.ALL,
                ShotOptions.Phase.PENALTIES, ShotOptions.Result.ALL, false, 0));
        for (Shot s : sample) {
            assertEquals(s.getOutcome().isOnTarget(), onTarget.test(s), s.toString());
            assertEquals(s.isPenalty(), pens.test(s), s.toString());
        }
    }

    @Test
    @DisplayName("UI-05 player filter choice: season + role + minutes; 'Any' adds no rule")
    void playerFilterChoice() {
        PlayerFilterChoice any = new PlayerFilterChoice(Optional.empty(), Optional.empty(), Optional.empty(), 0, "",
                OptionalInt.empty(), false, false);
        assertEquals("all", any.toFilter().describe());
        fx.all().forEach(ps -> assertTrue(any.toFilter().test(ps)));

        PlayerFilterChoice c = new PlayerFilterChoice(Optional.of(Season.of(2015)), Optional.of(Competition.LA_LIGA),
                Optional.empty(), 900, " ", OptionalInt.empty(), false, false);
        Filter<PlayerSeason> f = c.toFilter();
        for (PlayerSeason ps : fx.all()) {
            boolean expected = ps.getSeason().equals(Season.of(2015)) && ps.getCompetition() == Competition.LA_LIGA
                    && ps.getMinutes() >= 900;
            assertEquals(expected, f.test(ps), ps.toString());
        }
        assertTrue(f.test(fx.suarez2015()));
        assertFalse(f.test(fx.suarez2016()));
    }

    @Test
    @DisplayName("UI-06 'max age 23' keeps a 23.9-year-old and drops a 24-year-old")
    void maxAgeIsWholeYears() {
        Filter<PlayerSeason> f = new PlayerFilterChoice(Optional.empty(), Optional.empty(), Optional.of(Role.STRIKER), 0,
                "", OptionalInt.of(23), false, false).toFilter();
        assertTrue(f.describe().contains("age 0-23"), f.describe());
        assertTrue(f.test(SeasonBuilder.aSeason().age(23.9).build()));
        assertTrue(f.test(SeasonBuilder.aSeason().age(18.0).build()));
        assertFalse(f.test(SeasonBuilder.aSeason().age(24.0).build()));
        assertFalse(f.test(SeasonBuilder.aSeason().age(null).build()), "unknown age never passes an age rule");
    }

    @Test
    @DisplayName("UI-07 export file names are safe and short")
    void exportFileNames() {
        assertEquals("Rating_Poacher_season_2015-16", ExportController.fileName("Rating: Poacher | season = 2015-16"));
        assertEquals("table", ExportController.fileName("///"));
        assertTrue(ExportController.fileName("x".repeat(200)).length() <= 60);
    }

    @Test
    @DisplayName("UI-08 the shortlist table has one row per saved player")
    void shortlistTable() {
        Table t = Tables.ofShortlist(List.of(new ShortlistEntry(7, "Luis Suárez", LocalDate.of(2026, 12, 4)),
                new ShortlistEntry(9, "Harry Kane", LocalDate.of(2026, 12, 5))));
        assertEquals(List.of("Player id", "Player", "Added"), t.headers());
        assertEquals(List.of("7", "Luis Suárez", "2026-12-04"), t.rows().get(0));
        assertEquals(2, t.rows().size());
    }
}
