package com.oopfp.football.service.keep;

import com.oopfp.football.model.Player;
import com.oopfp.football.service.ComparisonService;
import com.oopfp.football.service.export.CsvTableExporter;
import com.oopfp.football.service.export.Table;
import com.oopfp.football.service.export.Tables;
import com.oopfp.football.service.ranking.RankingService;
import com.oopfp.football.service.scale.TotalScale;
import com.oopfp.football.service.shortlist.JsonShortlistStore;
import com.oopfp.football.service.shortlist.Shortlist;
import com.oopfp.football.service.shortlist.ShortlistEntry;
import com.oopfp.football.service.shortlist.ShortlistService;
import com.oopfp.football.service.shortlist.ShortlistStore;
import com.oopfp.football.support.Fixtures;
import com.oopfp.football.support.InMemoryShortlistStore;
import com.oopfp.football.filter.Filter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** TDD 3.14 UC20 Manage Shortlist and UC21 Export Table. */
class ShortlistAndExportTest {

    private final Fixtures fx = new Fixtures();
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-04T10:00:00Z"), ZoneOffset.UTC);

    @Test
    @DisplayName("SL-01 add saves at once; a second add of the same player is refused; remove saves too")
    void service() {
        InMemoryShortlistStore store = new InMemoryShortlistStore();
        ShortlistService s = new ShortlistService(store, fx.repo, clock);
        Player suarez = fx.player(1);
        assertTrue(s.add(suarez));
        assertFalse(s.add(suarez));
        assertEquals(1, store.saves);
        assertTrue(s.contains(suarez));
        assertEquals(LocalDate.of(2026, 12, 4), s.entries().get(0).added());
        assertTrue(s.remove(suarez));
        assertFalse(s.remove(suarez));
        assertEquals(2, store.saves);
    }

    @Test
    @DisplayName("SL-02 JSON file round trip, names with quotes and accents survive; a new service sees the saved list")
    void jsonRoundTrip(@TempDir Path dir) {
        JsonShortlistStore store = new JsonShortlistStore(dir.resolve("sub/shortlist.json"));
        Shortlist list = new Shortlist();
        list.add(new ShortlistEntry(1, "Luis Suárez", LocalDate.of(2026, 12, 1)));
        list.add(new ShortlistEntry(999, "The \"Quote\" Kid", LocalDate.of(2026, 12, 2)));
        store.save(list);
        Shortlist back = store.load();
        assertEquals(list.entries(), back.entries());
        ShortlistService again = new ShortlistService(store, fx.repo, clock);
        assertEquals(List.of("Luis Suárez"), again.players().stream().map(Player::getName).toList(),
                "id 999 is not in the fixture dataset, so it is skipped");
    }

    @Test
    @DisplayName("SL-03 no file = empty list; a damaged file is moved to .bak and the list starts empty")
    void damaged(@TempDir Path dir) throws IOException {
        Path f = dir.resolve("shortlist.json");
        assertEquals(0, new JsonShortlistStore(f).load().size());
        Files.writeString(f, "this is not json");
        assertEquals(0, new JsonShortlistStore(f).load().size());
        assertTrue(Files.exists(dir.resolve("shortlist.json.bak")));
        assertFalse(Files.exists(f));
    }

    @Test
    @DisplayName("SL-04 the list holds at most 50 players")
    void full() {
        Shortlist list = new Shortlist();
        for (int i = 0; i < Shortlist.MAX_SIZE; i++) {
            list.add(new ShortlistEntry(i, "P" + i, LocalDate.of(2026, 1, 1)));
        }
        assertThrows(IllegalStateException.class, () -> list.add(new ShortlistEntry(99, "X", LocalDate.of(2026, 1, 1))));
    }

    @Test
    @DisplayName("SL-04b the service reports a full list, so the screen can refuse the 51st player with a message")
    void serviceFull() {
        InMemoryShortlistStore store = new InMemoryShortlistStore();
        Shortlist full = new Shortlist();
        for (int i = 0; i < Shortlist.MAX_SIZE; i++) {
            full.add(new ShortlistEntry(10_000 + i, "P" + i, LocalDate.of(2026, 1, 1)));
        }
        store.save(full);
        ShortlistService s = new ShortlistService(store, fx.repo, clock);
        assertTrue(s.isFull());
        assertFalse(s.contains(fx.player(1)));
        s.remove(fx.player(1));
        assertTrue(s.isFull(), "removing a player who is not there frees no place");
    }

    @Test
    @DisplayName("SL-04c a failed save changes nothing: the player is not added, or stays after a failed remove")
    void failedSave() {
        boolean[] fail = {false};
        ShortlistStore flaky = new ShortlistStore() {
            @Override
            public Shortlist load() {
                return new Shortlist();
            }

            @Override
            public void save(Shortlist list) {
                if (fail[0]) {
                    throw new UncheckedIOException("disk full", new IOException("disk full"));
                }
            }
        };
        ShortlistService s = new ShortlistService(flaky, fx.repo, clock);
        Player suarez = fx.player(1);
        fail[0] = true;
        assertThrows(UncheckedIOException.class, () -> s.add(suarez));
        assertFalse(s.contains(suarez));
        fail[0] = false;
        assertTrue(s.add(suarez));
        fail[0] = true;
        assertThrows(UncheckedIOException.class, () -> s.remove(suarez));
        assertTrue(s.contains(suarez));
    }

    @Test
    @DisplayName("EX-01 CSV export: header + rows, CRLF, a cell with a comma or quote is quoted and quotes doubled")
    void csv() throws IOException {
        Table t = new Table("t", List.of("a", "b"), List.of(List.of("1, 2", "say \"hi\""), List.of("x", "")));
        StringWriter w = new StringWriter();
        new CsvTableExporter().write(t, w);
        assertEquals("a,b\r\n\"1, 2\",\"say \"\"hi\"\"\"\r\nx,\r\n", w.toString());
        assertThrows(IllegalArgumentException.class, () -> new Table("t", List.of("a"), List.of(List.of("1", "2"))));
    }

    @Test
    @DisplayName("EX-02 a comparison and a ranking become tables (missing value = empty cell; 1.142857 -> 1.143)")
    void tables(@TempDir Path dir) throws IOException {
        Table cmp = Tables.of(new ComparisonService(fx.catalog).compare(List.of(fx.suarez2015(), fx.suarez2016()),
                new TotalScale()));
        assertEquals("Statistic", cmp.headers().get(0));
        List<String> xa = cmp.rows().stream().filter(r -> r.get(0).equals("Expected assists (xA)")).findFirst().orElseThrow();
        assertEquals("", xa.get(2), "basic season has no xA");
        Table rank = Tables.of(new RankingService(fx.repo).rank(fx.stat("goals"), new TotalScale(), Filter.all(), 2));
        assertEquals(List.of("1", "Luis Suárez", "2015-16", "La Liga", "FC Fixture", "Striker", "2700", "30"), rank.rows().get(0));
        Path f = dir.resolve("rank.csv");
        new CsvTableExporter().writeTo(rank, f);
        assertTrue(Files.readString(f).startsWith("Rank,Player"));
    }
}
