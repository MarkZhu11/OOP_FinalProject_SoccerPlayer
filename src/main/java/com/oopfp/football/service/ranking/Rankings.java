package com.oopfp.football.service.ranking;

import com.oopfp.football.model.PlayerSeason;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Shared sorting and tie rule of every leaderboard. */
final class Rankings {

    private Rankings() {
    }

    /** A value to rank; the key is the player-season. */
    record Scored(PlayerSeason season, double value) {
    }

    /**
     * Sorts best first and gives equal values the same rank. Ties are listed by player name so the order is stable.
     */
    static List<RankingEntry> rank(List<Scored> scored, boolean higherIsBetter, int limit) {
        Comparator<Scored> byValue = Comparator.comparingDouble(Scored::value);
        if (higherIsBetter) {
            byValue = byValue.reversed();
        }
        List<Scored> sorted = new ArrayList<>(scored);
        sorted.sort(byValue.thenComparing(s -> s.season().getPlayer().getName())
                .thenComparing(s -> s.season().getCompetition()));
        List<RankingEntry> out = new ArrayList<>();
        int rank = 0;
        double previous = Double.NaN;
        for (int i = 0; i < sorted.size() && out.size() < limit; i++) {
            Scored s = sorted.get(i);
            if (i == 0 || Double.compare(s.value(), previous) != 0) {
                rank = i + 1;
                previous = s.value();
            }
            out.add(new RankingEntry(rank, s.season(), s.value()));
        }
        return out;
    }
}
