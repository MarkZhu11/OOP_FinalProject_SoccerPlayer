package com.oopfp.football.ux;

import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.service.ComparisonResult;
import com.oopfp.football.service.ComparisonRow;
import com.oopfp.football.service.ComparisonService;
import com.oopfp.football.service.SearchService;
import com.oopfp.football.service.scale.TotalScale;
import com.oopfp.football.support.Fixtures;
import com.oopfp.football.support.InMemoryPlayerRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.oopfp.football.support.SeasonBuilder.aSeason;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Changes made after using the GUI (see docs/uml/README.md, "Design reflection"). */
class InteractionImprovementsTest {

    @Test
    @DisplayName("UX-01 search lists a whole-word match before a name that only contains the query")
    void searchRanksWholeWordFirst() {
        PlayerSeason bissaka = aSeason().player(1, "Aaron Wan-Bissaka").season(2025).minutes(2500).build();
        PlayerSeason saka = aSeason().player(2, "Bukayo Saka").season(2025).minutes(2000).build();
        PlayerSeason sakai = aSeason().player(3, "Hiroki Sakai").season(2020).minutes(2000).build();
        SearchService s = new SearchService(new InMemoryPlayerRepository(List.of(bissaka, saka, sakai)));
        assertEquals(List.of("Bukayo Saka", "Hiroki Sakai", "Aaron Wan-Bissaka"),
                s.search("saka").stream().map(Player::getName).toList());
    }

    @Test
    @DisplayName("UX-02 equal match: the player with the more recent season, then more minutes, comes first")
    void searchThenRecentAndMinutes() {
        PlayerSeason old = aSeason().player(1, "Mohamed Salah").season(2015).minutes(3000).build();
        PlayerSeason recentFew = aSeason().player(2, "Ibrahim Salah").season(2025).minutes(500).build();
        PlayerSeason recentMany = aSeason().player(3, "Anass Salah").season(2025).minutes(2500).build();
        SearchService s = new SearchService(new InMemoryPlayerRepository(List.of(old, recentFew, recentMany)));
        assertEquals(List.of("Anass Salah", "Ibrahim Salah", "Mohamed Salah"),
                s.search("salah").stream().map(Player::getName).toList());
    }

    @Test
    @DisplayName("UX-03 comparison: tied best values are all highlighted, a missing value never")
    void tiesAreAllBest() {
        Fixtures fx = new Fixtures();
        StatDefinition goals = fx.stat("goals");
        PlayerSeason a = aSeason().player(1, "A").value("goals", 7).build();
        PlayerSeason b = aSeason().player(2, "B").value("goals", 7).build();
        PlayerSeason c = aSeason().player(3, "C").value("goals", 3).build();
        PlayerSeason d = aSeason().player(4, "D").build();
        ComparisonResult r = new ComparisonService(fx.catalog).compare(List.of(a, b, c, d), new TotalScale());
        ComparisonRow row = r.rows().stream().filter(x -> x.stat() == goals).findFirst().orElseThrow();
        assertTrue(row.isBest(0));
        assertTrue(row.isBest(1));
        assertFalse(row.isBest(2));
        assertFalse(row.isBest(3));
    }
}
