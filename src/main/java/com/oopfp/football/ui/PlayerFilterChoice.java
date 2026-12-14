package com.oopfp.football.ui;

import com.oopfp.football.filter.Filter;
import com.oopfp.football.filter.PlayerFilterBuilder;
import com.oopfp.football.model.Competition;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.Role;
import com.oopfp.football.model.Season;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/** What the user picked in a {@link PlayerFilterPanel} (setting S2); {@link #toFilter()} builds the filter. */
public record PlayerFilterChoice(Optional<Season> season, Optional<Competition> competition, Optional<Role> role,
                                 int minMinutes, String club, OptionalInt maxAge, boolean qualifiedOnly,
                                 boolean eventDataOnly) {

    public PlayerFilterChoice {
        Objects.requireNonNull(season);
        Objects.requireNonNull(competition);
        Objects.requireNonNull(role);
        Objects.requireNonNull(maxAge);
        club = club == null ? "" : club.trim();
    }

    public Filter<PlayerSeason> toFilter() {
        PlayerFilterBuilder b = new PlayerFilterBuilder();
        season.ifPresent(b::season);
        competition.ifPresent(b::competitions);
        role.ifPresent(b::roles);
        if (minMinutes > 0) {
            b.minMinutes(minMinutes);
        }
        if (!club.isEmpty()) {
            b.club(club);
        }
        maxAge.ifPresent(a -> b.ageBetween(0, a + 0.999));     // "max age 23" keeps 23-year-olds
        if (qualifiedOnly) {
            b.qualifiedOnly();
        }
        if (eventDataOnly) {
            b.eventDataOnly();
        }
        return b.build();
    }
}
