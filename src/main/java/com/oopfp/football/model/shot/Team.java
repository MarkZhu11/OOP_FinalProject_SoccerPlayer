package com.oopfp.football.model.shot;

import java.util.Objects;

/**
 * A team, by name. Immutable, so one instance is shared by every shot and match of that team
 * (see {@code repository.TeamPool}).
 */
public record Team(String name) {

    public Team {
        Objects.requireNonNull(name, "name");
        if (name.isBlank()) {
            throw new IllegalArgumentException("team name is empty");
        }
    }

    @Override
    public String toString() {
        return name;
    }
}
