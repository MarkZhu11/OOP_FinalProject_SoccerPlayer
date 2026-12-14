package com.oopfp.football.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * One person across all his seasons. Seasons can only be added from inside the model package
 * (by {@link PlayerSeason#create}), so loaded data cannot be changed from the outside.
 */
public class Player {

    /** Latest season first; within a season, league before Champions League, then most minutes. */
    private static final Comparator<PlayerSeason> LATEST_FIRST = Comparator
            .comparing(PlayerSeason::getSeason).reversed()
            .thenComparing(ps -> ps.getCompetition() == Competition.CHAMPIONS_LEAGUE)
            .thenComparing(Comparator.comparingInt(PlayerSeason::getMinutes).reversed());

    private final int id;
    private final String name;
    private final Integer heightCm;
    private final String normalizedName;
    private final List<PlayerSeason> seasons = new ArrayList<>();

    /** @param heightCm height in cm, or {@code null} when unknown */
    public Player(int id, String name, Integer heightCm) {
        this.id = id;
        this.name = Objects.requireNonNull(name, "name");
        this.heightCm = heightCm;
        this.normalizedName = NameNormalizer.normalize(name);
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public OptionalInt getHeightCm() {
        return heightCm == null ? OptionalInt.empty() : OptionalInt.of(heightCm);
    }

    /** All seasons, latest first, as an unmodifiable view. */
    public List<PlayerSeason> getSeasons() {
        return Collections.unmodifiableList(seasons);
    }

    /** The most recent season. */
    public PlayerSeason latestSeason() {
        if (seasons.isEmpty()) {
            throw new IllegalStateException(name + " has no seasons");
        }
        return seasons.get(0);
    }

    /** The most recent season with event statistics (shots, xG, passes ...), if any. */
    public Optional<PlayerSeason> latestEventSeason() {
        return seasons.stream().filter(PlayerSeason::hasEventData).findFirst();
    }

    /** The season a profile opens on: the latest one with event statistics, else the latest one (UC7). */
    public PlayerSeason preferredSeason() {
        return latestEventSeason().orElseGet(this::latestSeason);
    }

    /** @param normalizedQuery a query already passed through {@link NameNormalizer#normalize} */
    public boolean matchesName(String normalizedQuery) {
        return normalizedName.contains(normalizedQuery);
    }

    void addSeason(PlayerSeason ps) {
        seasons.add(ps);
        seasons.sort(LATEST_FIRST);
    }

    @Override
    public String toString() {
        return name + " (" + id + ")";
    }
}
