package com.oopfp.football.service;

import com.oopfp.football.support.InMemoryShortlistStore;
import com.oopfp.football.support.FixtureRepositoryFactory;
import com.oopfp.football.facade.FootballAnalytics;
import com.oopfp.football.app.AppContext;
import com.oopfp.football.model.NameNormalizer;
import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatCategory;
import com.oopfp.football.service.scale.PercentileScale;
import com.oopfp.football.service.scale.Per90Scale;
import com.oopfp.football.service.scale.TotalScale;
import com.oopfp.football.support.Fixtures;
import com.oopfp.football.support.SeasonBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** TDD 3.4 Services. */
class ServicesTest {

    private final Fixtures fx = new Fixtures();
    private final SearchService search = new SearchService(fx.repo);
    private final ComparisonService comparison = new ComparisonService(fx.catalog);

    private static List<String> names(List<Player> players) {
        return players.stream().map(Player::getName).toList();
    }

    private ComparisonRow row(ComparisonResult r, String key) {
        return r.rows().stream().filter(x -> x.stat().getKey().equals(key)).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("SV-01 normalize(\"Suárez\"), (\"MBAPPÉ\"), (\"Özil\"): suarez, mbappe, ozil")
    void normalizer() {
        assertEquals("suarez", NameNormalizer.normalize("Suárez"));
        assertEquals("mbappe", NameNormalizer.normalize("MBAPPÉ"));
        assertEquals("ozil", NameNormalizer.normalize("Özil"));
    }

    @Test
    @DisplayName("SV-02 search(\"suarez\"): Luis Suárez and Denis Suárez, best match first (same match: more recent season / more minutes first)")
    void searchSortedByName() {
        assertEquals(List.of("Luis Suárez", "Denis Suárez"), names(search.search("suarez")));
    }

    @Test
    @DisplayName("SV-03 search(\"SUÁREZ\") same as SV-02; search(\"luis su\"): Luis Suárez only")
    void searchIgnoresCaseAndAccents() {
        assertEquals(List.of("Luis Suárez", "Denis Suárez"), names(search.search("SUÁREZ")));
        assertEquals(List.of("Luis Suárez"), names(search.search("luis su")));
    }

    @Test
    @DisplayName("SV-04 search(\"s\") (1 character): empty list")
    void searchTooShort() {
        assertTrue(search.search("s").isEmpty());
        assertTrue(search.search(null).isEmpty());
    }

    @Test
    @DisplayName("SV-05 search(\"zzz\"): empty list")
    void searchNoMatch() {
        assertTrue(search.search("zzz").isEmpty());
    }

    @Test
    @DisplayName("SV-06 buildProfile(Suárez 2015-16, Per90Scale): enum order; goals 1.00 under Scoring; \"Per 90\"")
    void profile() {
        PlayerProfile p = new ProfileService(fx.catalog).buildProfile(fx.suarez2015(), new Per90Scale());
        assertEquals("Per 90", p.scaleName());
        List<StatCategory> order = new ArrayList<>(p.groups().keySet());
        List<StatCategory> sorted = new ArrayList<>(order);
        sorted.sort(null);
        assertEquals(sorted, order);
        StatValue goals = p.groups().get(StatCategory.SCORING).get(0);
        assertEquals("goals", goals.stat().getKey());
        assertEquals(1.0, goals.value().getAsDouble(), 1e-9);
    }

    @Test
    @DisplayName("SV-07 profile of the basic season: xa present with an empty value, not left out")
    void profileKeepsMissingValues() {
        PlayerProfile p = new ProfileService(fx.catalog).buildProfile(fx.suarez2016(), new TotalScale());
        StatValue xa = p.groups().get(StatCategory.CREATING).stream()
                .filter(v -> v.stat().getKey().equals("xa")).findFirst().orElseThrow();
        assertTrue(xa.value().isEmpty());
    }

    @Test
    @DisplayName("SV-08 Suárez, Three, Six in Per 90: goals 1.00, 0.90, 0.72; bestIndex 0")
    void compareGoals() {
        ComparisonResult r = comparison.compare(List.of(fx.suarez2015(), fx.three(), fx.six()), new Per90Scale());
        ComparisonRow goals = row(r, "goals");
        assertEquals(1.00, goals.values().get(0).getAsDouble(), 1e-9);
        assertEquals(0.90, goals.values().get(1).getAsDouble(), 1e-9);
        assertEquals(0.72, goals.values().get(2).getAsDouble(), 1e-9);
        assertEquals(0, goals.bestIndex());
        assertEquals("Per 90", r.scaleName());
    }

    @Test
    @DisplayName("SV-09 aerials_lost row: bestIndex points to the lowest value")
    void compareLowerIsBetter() {
        ComparisonResult r = comparison.compare(List.of(fx.six(), fx.three(), fx.suarez2015()), new Per90Scale());
        assertEquals(2, row(r, "aerials_lost").bestIndex());
    }

    @Test
    @DisplayName("SV-09b aerials_lost in Percentile scale: the highest percentile (best) is highlighted")
    void comparePercentileAlreadyOriented() {
        ComparisonResult r = comparison.compare(List.of(fx.six(), fx.three(), fx.suarez2015()),
                new PercentileScale(fx.percentiles));
        ComparisonRow lost = row(r, "aerials_lost");
        assertEquals(100.0, lost.values().get(2).getAsDouble(), 1e-9);
        assertEquals(2, lost.bestIndex());
    }

    @Test
    @DisplayName("SV-10 one player's value empty: bestIndex ignores that column")
    void compareIgnoresMissing() {
        ComparisonResult r = comparison.compare(List.of(fx.suarez2016(), fx.three()), new TotalScale());
        assertTrue(row(r, "xa").values().get(0).isEmpty());
        assertEquals(1, row(r, "xa").bestIndex());
    }

    @Test
    @DisplayName("SV-11 every value in a row empty: bestIndex -1")
    void compareAllMissing() {
        PlayerSeason basic = SeasonBuilder.aSeason().player(50, "Basic Two").value("goals", 3).build();
        ComparisonResult r = comparison.compare(List.of(fx.suarez2016(), basic), new TotalScale());
        assertEquals(-1, row(r, "xa").bestIndex());
    }

    @Test
    @DisplayName("SV-12 1 player; 5 players: IllegalArgumentException")
    void compareNeedsTwoToFour() {
        assertThrows(IllegalArgumentException.class,
                () -> comparison.compare(List.of(fx.suarez2015()), new TotalScale()));
        assertThrows(IllegalArgumentException.class, () -> comparison.compare(
                List.of(fx.suarez2015(), fx.denis(), fx.three(), fx.four(), fx.six()), new TotalScale()));
    }

    @Test
    @DisplayName("SV-13 build([Suárez, Three]): one axis per radar stat; each series has values in [0, 100]")
    void radar() {
        RadarData d = new RadarService(fx.catalog, fx.percentiles).build(List.of(fx.suarez2015(), fx.three()));
        assertEquals(fx.catalog.radarAxes().size(), d.axes().size());
        assertEquals(List.of("Luis Suárez (2015-16)", "Striker Three (2015-16)"), List.copyOf(d.series().keySet()));
        for (double[] s : d.series().values()) {
            assertEquals(d.axes().size(), s.length);
            for (double v : s) {
                assertTrue(v >= 0 && v <= 100, "value " + v);
            }
        }
        assertTrue(d.isDrawable());
    }

    @Test
    @DisplayName("SV-14 list contains the basic season: that player is left out of series")
    void radarExcludesBasic() {
        RadarData d = new RadarService(fx.catalog, fx.percentiles)
                .build(List.of(fx.suarez2015(), fx.suarez2016(), fx.four()));
        assertEquals(1, d.series().size());
        assertTrue(d.excluded().get("Luis Suárez (2016-17)").contains("basic"));
        assertTrue(d.excluded().get("Striker Four (2015-16)").contains("not qualified"));
        assertFalse(d.isDrawable());
    }

    @Test
    @DisplayName("SV-15 real radar axes, seasons without npxG: drawn without the finishing axis (NaN), gap listed")
    void radarSkipsMissingAxis() {
        FootballAnalytics f = AppContext.create(new FixtureRepositoryFactory(), new InMemoryShortlistStore()).analytics();
        PlayerSeason suarez = f.search("Suarez").get(0).getSeasons().stream()
                .filter(ps -> ps.getSeason().startYear() == 2015).findFirst().orElseThrow();
        PlayerSeason three = f.search("Striker Three").get(0).getSeasons().get(0);
        RadarData d = f.radar(List.of(suarez, three));
        int finishing = d.axes().indexOf("Finishing (G-xG)/xG");
        assertTrue(finishing >= 0);
        assertTrue(Double.isNaN(d.series().get(suarez.label())[finishing]));
        assertTrue(d.gaps().get(suarez.label()).contains("Finishing (G-xG)/xG"));
        assertTrue(d.isDrawable());
    }

}
