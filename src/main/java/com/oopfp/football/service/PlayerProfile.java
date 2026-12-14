package com.oopfp.football.service;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatCategory;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** UC7 result: one player-season's statistics grouped by category (in enum order), in one scale. */
public record PlayerProfile(PlayerSeason season, String scaleName, Map<StatCategory, List<StatValue>> groups) {

    public PlayerProfile {
        Map<StatCategory, List<StatValue>> copy = new LinkedHashMap<>();
        groups.forEach((k, v) -> copy.put(k, List.copyOf(v)));
        groups = Collections.unmodifiableMap(copy);
    }
}
