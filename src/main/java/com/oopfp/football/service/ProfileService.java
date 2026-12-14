package com.oopfp.football.service;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatCatalog;
import com.oopfp.football.model.StatCategory;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.service.scale.ScaleStrategy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** UC7: groups one player-season's values by category in the chosen scale. */
public class ProfileService {

    private final StatCatalog catalog;

    public ProfileService(StatCatalog catalog) {
        this.catalog = Objects.requireNonNull(catalog, "catalog");
    }

    /** Every statistic is listed, also when its value is missing (shown as n/a, not left out). */
    public PlayerProfile buildProfile(PlayerSeason ps, ScaleStrategy scale) {
        Map<StatCategory, List<StatValue>> groups = new LinkedHashMap<>();
        for (StatCategory c : StatCategory.values()) {
            List<StatValue> values = new ArrayList<>();
            for (StatDefinition stat : catalog.byCategory(c)) {
                values.add(new StatValue(stat, scale.apply(ps, stat)));
            }
            if (!values.isEmpty()) {
                groups.put(c, values);
            }
        }
        return new PlayerProfile(ps, scale.name(), groups);
    }
}
