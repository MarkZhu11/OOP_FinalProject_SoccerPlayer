package com.oopfp.football.model;

import java.util.Map;
import java.util.Objects;

/**
 * The raw data of one player-season, as read from one CSV row. A loader fills it in and hands it to
 * {@link PlayerSeason#create(Player, SeasonData)}; it carries no behaviour of its own.
 *
 * @param age            age in years, or {@code null} when unknown
 * @param marketValueEur market value in euros, or {@code null} when unknown
 * @param values         statistic key to season total; a missing statistic has no entry (never 0)
 * @param origins        statistic key to the source of its value
 * @param sourceMinutes  minutes a source covered, when it differs from {@code minutes} (see
 *                       {@link StatOrigin#minutesColumn()}); a source without an entry uses {@code minutes}
 */
public record SeasonData(String club, Competition competition, Season season, Role role, Double age,
                         int apps, int starts, int minutes, Long marketValueEur,
                         StatsLevel statsLevel, Map<String, Double> values, Map<String, StatOrigin> origins,
                         Map<StatOrigin, Integer> sourceMinutes) {

    /** A season with values only (no source information): every value covers the league minutes. */
    public SeasonData(String club, Competition competition, Season season, Role role, Double age,
                      int apps, int starts, int minutes, Long marketValueEur,
                      StatsLevel statsLevel, Map<String, Double> values) {
        this(club, competition, season, role, age, apps, starts, minutes, marketValueEur,
                statsLevel, values, Map.of(), Map.of());
    }

    public SeasonData {
        Objects.requireNonNull(competition, "competition");
        Objects.requireNonNull(season, "season");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(statsLevel, "statsLevel");
        if (minutes < 0) {
            throw new IllegalArgumentException("minutes < 0: " + minutes);
        }
        club = club == null ? "" : club;
        values = Map.copyOf(values);
        origins = Map.copyOf(origins);
        sourceMinutes = Map.copyOf(sourceMinutes);
    }
}
