package com.oopfp.football.service;

import com.oopfp.football.model.NameNormalizer;
import com.oopfp.football.model.Player;
import com.oopfp.football.repository.PlayerRepository;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** UC6: find players by name, ignoring case and accents. */
public class SearchService {

    /** Shorter queries return nothing (UC6 alternative flow 2a). */
    public static final int MIN_QUERY_LENGTH = 2;

    private final PlayerRepository players;

    public SearchService(PlayerRepository players) {
        this.players = Objects.requireNonNull(players, "players");
    }

    /**
     * Players whose normalised name contains the normalised query, best match first: a name word equal to the
     * query, then a word starting with it, then any other match ("saka" lists Bukayo Saka before Aaron
     * Wan-Bissaka). Within one level, the player with the most recent season comes first, then the one with
     * more minutes in it, then by name.
     */
    public List<Player> search(String query) {
        String q = NameNormalizer.normalize(query);
        if (q.length() < MIN_QUERY_LENGTH) {
            return List.of();
        }
        return players.findAll().stream()
                .filter(p -> p.matchesName(q))
                .sorted(Comparator.comparingInt((Player p) -> matchLevel(p, q))
                        .thenComparing((Player p) -> p.latestSeason().getSeason(), Comparator.reverseOrder())
                        .thenComparing(Comparator.comparingInt((Player p) -> p.latestSeason().getMinutes()).reversed())
                        .thenComparing(p -> NameNormalizer.normalize(p.getName()))
                        .thenComparingInt(Player::getId))
                .toList();
    }

    /** 0 = the name or one of its words equals the query, 1 = a word starts with it, 2 = found inside a word. */
    static int matchLevel(Player p, String normalizedQuery) {
        String name = NameNormalizer.normalize(p.getName());
        String[] words = name.split("[\\s\\-'.]+");
        if (name.equals(normalizedQuery) || Arrays.asList(words).contains(normalizedQuery)) {
            return 0;
        }
        boolean wordStart = name.startsWith(normalizedQuery)
                || name.contains(" " + normalizedQuery) || name.contains("-" + normalizedQuery)
                || Arrays.stream(words).anyMatch(w -> w.startsWith(normalizedQuery));
        return wordStart ? 1 : 2;
    }
}
