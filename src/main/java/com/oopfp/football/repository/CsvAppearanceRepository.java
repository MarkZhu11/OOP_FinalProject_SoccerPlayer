package com.oopfp.football.repository;

import com.oopfp.football.model.Appearance;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Loads player_matches.csv.gz (318,230 appearances) and indexes it by player. */
public class CsvAppearanceRepository implements AppearanceRepository {

    private final Map<Integer, List<Appearance>> byPlayer = new HashMap<>();
    private final int badRowCount;
    private final int size;

    /** @throws DataLoadException when the file is missing */
    public CsvAppearanceRepository(String resource) {
        AppearanceCsvLoader loader = new AppearanceCsvLoader();
        List<Appearance> all = loader.load(resource);
        for (Appearance a : all) {
            byPlayer.computeIfAbsent(a.playerId(), k -> new ArrayList<>()).add(a);
        }
        byPlayer.values().forEach(l -> l.sort(Comparator.comparing(Appearance::date).thenComparingLong(Appearance::gameId)));
        badRowCount = loader.badRowCount();
        size = all.size();
    }

    @Override
    public List<Appearance> findByPlayer(int playerId) {
        return List.copyOf(byPlayer.getOrDefault(playerId, List.of()));
    }

    public int badRowCount() {
        return badRowCount;
    }

    public int size() {
        return size;
    }
}
