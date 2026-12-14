package com.oopfp.football.repository;

import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.Role;
import com.oopfp.football.model.Season;
import com.oopfp.football.model.SeasonData;
import com.oopfp.football.model.StatCatalog;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.model.StatOrigin;
import com.oopfp.football.model.StatsLevel;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;

/**
 * Turns one row of player_seasons_all.csv into a {@link PlayerSeason}. Rows of the same player id share one
 * {@link Player} object (playerCache, used only while loading).
 */
public class PlayerSeasonCsvLoader extends CsvLoader<PlayerSeason> {

    private final StatCatalog catalog;
    private final Map<Integer, Player> playerCache = new HashMap<>();

    public PlayerSeasonCsvLoader(StatCatalog catalog) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
    }

    @Override
    protected void onStart() {
        playerCache.clear();
    }

    @Override
    protected PlayerSeason mapRow(CsvRow row) {
        int id = row.getInt(row.playerIdColumn());
        String name = row.getString("player");
        if (name.isEmpty()) {
            throw new IllegalArgumentException("player name is empty");
        }
        OptionalDouble height = row.getDouble("height_cm");

        Map<String, Double> values = new HashMap<>();
        for (StatDefinition stat : catalog.all()) {
            if (DerivedStats.KEYS.contains(stat.getKey()) && !row.hasColumn(stat.getKey())) {
                continue;
            }
            OptionalDouble metric = row.getDouble(stat.getKey());
            String estimate = "estimated_" + stat.getKey();
            if (metric.isEmpty() && row.hasColumn(estimate)) {
                metric = row.getDouble(estimate);
            }
            metric.ifPresent(v -> values.put(stat.getKey(), v));
        }
        Map<String, StatOrigin> origins = new HashMap<>();
        if (row.hasColumn("stat_sources") && !row.getString("stat_sources").isEmpty()) {
            for (String item : row.getString("stat_sources").split("\\|")) {
                String[] parts = item.split("=", 2);
                origins.put(parts[0], StatOrigin.fromCode(parts[1]));
            }
        }
        DerivedStats.addTo(catalog, values, origins);
        OptionalDouble age = row.getDouble("age");
        OptionalDouble value = row.getDouble("market_value_eur");
        SeasonData data = new SeasonData(
                row.getString("club"),
                Competition.fromLabel(row.getString("competition")),
                Season.of(row.getInt("season_start")),
                Role.fromLabel(row.getString("role")),
                age.isPresent() ? age.getAsDouble() : null,
                row.getInt("apps"),
                row.getInt("starts"),
                row.getInt("minutes"),
                value.isPresent() ? (long) value.getAsDouble() : null,
                StatsLevel.fromCode(row.getString("stats_level")),
                values, origins, sourceMinutes(row));

        // a row is fully validated before a Player is created, so a bad row leaves no empty Player behind
        Player owner = playerCache.computeIfAbsent(id,
                k -> new Player(k, name, height.isPresent() ? (int) height.getAsDouble() : null));
        return PlayerSeason.create(owner, data);
    }

    /** Reads each origin's own minutes column, as named by {@link StatOrigin#minutesColumn()}. */
    private static Map<StatOrigin, Integer> sourceMinutes(CsvRow row) {
        Map<StatOrigin, Integer> out = new EnumMap<>(StatOrigin.class);
        for (StatOrigin origin : StatOrigin.values()) {
            String column = origin.minutesColumn();
            if (!column.isEmpty() && row.hasColumn(column)) {
                Integer m = row.getOptionalInt(column);
                if (m != null) {
                    out.put(origin, m);
                }
            }
        }
        return out;
    }
}
