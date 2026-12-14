package com.oopfp.football.repository;

import com.oopfp.football.model.shot.Team;

import java.util.HashMap;
import java.util.Map;

/**
 * Hands out one shared {@link Team} per name, creating it on first request. About 80,000 shots and 3,400
 * matches name only about 130 teams.
 */
public class TeamPool {

    private final Map<String, Team> pool = new HashMap<>();

    /** The shared Team for this name. @throws IllegalArgumentException for a blank name */
    public Team get(String name) {
        Team t = pool.get(name);
        if (t == null) {
            t = new Team(name);          // validates the name
            pool.put(name, t);
        }
        return t;
    }

    /** Number of distinct teams created so far. */
    public int size() {
        return pool.size();
    }
}
