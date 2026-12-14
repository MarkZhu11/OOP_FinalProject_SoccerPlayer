package com.oopfp.football.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Lookup of all statistic definitions, in file order. */
public class StatCatalog {

    private final Map<String, StatDefinition> byKey = new LinkedHashMap<>();

    public StatCatalog(List<StatDefinition> defs) {
        for (StatDefinition d : defs) {
            if (byKey.putIfAbsent(d.getKey(), d) != null) {
                throw new IllegalArgumentException("duplicate statistic: " + d.getKey());
            }
        }
    }

    /** @throws IllegalArgumentException for an unknown key */
    public StatDefinition get(String key) {
        StatDefinition d = byKey.get(key);
        if (d == null) {
            throw new IllegalArgumentException("unknown statistic: " + key);
        }
        return d;
    }

    public boolean contains(String key) {
        return byKey.containsKey(key);
    }

    public List<StatDefinition> byCategory(StatCategory c) {
        return byKey.values().stream().filter(d -> d.getCategory() == c).toList();
    }

    public List<StatDefinition> radarAxes() {
        return byKey.values().stream().filter(StatDefinition::isRadarAxis).toList();
    }

    public List<StatDefinition> all() {
        return List.copyOf(byKey.values());
    }
}
