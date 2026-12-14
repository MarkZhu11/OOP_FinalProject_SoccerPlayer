package com.oopfp.football.service.ranking;

import com.oopfp.football.model.StatDefinition;

import java.util.List;
import java.util.Optional;

/**
 * A leaderboard (UC1, UC2).
 *
 * @param title      what is ranked, e.g. "Goals (Per 90)" or "Rating: Poacher"
 * @param filterText the active filter, e.g. "role in {Striker} AND minutes >= 900"
 * @param candidates player-seasons that passed the filter and had a value, before the limit
 */
public record Ranking(String title, String filterText, List<RankingEntry> entries, int candidates, StatDefinition stat) {

    public Ranking(String title, String filterText, List<RankingEntry> entries, int candidates) {
        this(title, filterText, entries, candidates, null);
    }

    public Ranking {
        entries = List.copyOf(entries);
    }

    /** The entry of one player-season, if it is in the list. */
    public Optional<RankingEntry> entryOf(com.oopfp.football.model.PlayerSeason ps) {
        return entries.stream().filter(e -> e.season() == ps).findFirst();
    }
}
