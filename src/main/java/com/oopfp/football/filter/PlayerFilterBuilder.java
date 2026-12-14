package com.oopfp.football.filter;

import com.oopfp.football.model.Competition;
import com.oopfp.football.model.NameNormalizer;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.Role;
import com.oopfp.football.model.Season;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Builds the player filter of setting S2. Set only the rules you need, in any order; {@link #build()} checks
 * them and returns one combined filter.
 *
 * <pre>
 * Filter&lt;PlayerSeason&gt; f = new PlayerFilterBuilder()
 *         .roles(Role.STRIKER).competitions(Competition.LA_LIGA)
 *         .season(Season.of(2015)).minMinutes(1500).build();
 * </pre>
 */
public class PlayerFilterBuilder {

    private Set<Role> roles;
    private Set<Competition> competitions;
    private Season season;
    private String club;
    private Integer minMinutes;
    private Double minAge;
    private Double maxAge;
    private boolean qualifiedOnly;
    private boolean eventDataOnly;
    private boolean leaguesOnly;

    public PlayerFilterBuilder roles(Role... roles) {
        this.roles = roles.length == 0 ? null : EnumSet.copyOf(Arrays.asList(roles));
        return this;
    }

    public PlayerFilterBuilder competitions(Competition... competitions) {
        this.competitions = competitions.length == 0 ? null : EnumSet.copyOf(Arrays.asList(competitions));
        return this;
    }

    public PlayerFilterBuilder season(Season season) {
        this.season = season;
        return this;
    }

    /** Part of the club name, accents and case ignored ("bayern" finds "Bayern Munich"). */
    public PlayerFilterBuilder club(String club) {
        this.club = club == null || club.isBlank() ? null : NameNormalizer.normalize(club);
        return this;
    }

    public PlayerFilterBuilder minMinutes(int minutes) {
        this.minMinutes = minutes;
        return this;
    }

    public PlayerFilterBuilder ageBetween(double min, double max) {
        this.minAge = min;
        this.maxAge = max;
        return this;
    }

    /** Attacking role, 900+ league minutes (the percentile peer group). */
    public PlayerFilterBuilder qualifiedOnly() {
        this.qualifiedOnly = true;
        return this;
    }

    /** Seasons with event statistics (2015-16, 2017-18). */
    public PlayerFilterBuilder eventDataOnly() {
        this.eventDataOnly = true;
        return this;
    }

    /** Leave out Champions League rows. */
    public PlayerFilterBuilder leaguesOnly() {
        this.leaguesOnly = true;
        return this;
    }

    /** @throws IllegalArgumentException for negative minutes or an age range with min > max */
    public Filter<PlayerSeason> build() {
        if (minMinutes != null && minMinutes < 0) {
            throw new IllegalArgumentException("minimum minutes cannot be negative");
        }
        if (minAge != null && minAge > maxAge) {
            throw new IllegalArgumentException("age range: min " + minAge + " > max " + maxAge);
        }
        List<Filter<PlayerSeason>> parts = new ArrayList<>();
        if (roles != null) {
            Set<Role> r = EnumSet.copyOf(roles);
            parts.add(Filter.of("role in " + labels(r.stream().map(Role::label).toList()), ps -> r.contains(ps.getRole())));
        }
        if (competitions != null) {
            Set<Competition> c = EnumSet.copyOf(competitions);
            parts.add(Filter.of("competition in " + labels(c.stream().map(Competition::label).toList()),
                    ps -> c.contains(ps.getCompetition())));
        }
        if (leaguesOnly) {
            parts.add(Filter.of("league only", ps -> ps.getCompetition() != Competition.CHAMPIONS_LEAGUE));
        }
        if (season != null) {
            Season s = season;
            parts.add(Filter.of("season = " + s.label(), ps -> ps.getSeason().equals(s)));
        }
        if (club != null) {
            String q = club;
            parts.add(Filter.of("club contains '" + q + "'", ps -> NameNormalizer.normalize(ps.getClub()).contains(q)));
        }
        if (minMinutes != null) {
            int m = minMinutes;
            parts.add(Filter.of("minutes >= " + m, ps -> ps.getMinutes() >= m));
        }
        if (minAge != null) {
            double lo = minAge, hi = maxAge;
            parts.add(Filter.of("age " + (int) Math.floor(lo) + "-" + (int) Math.floor(hi),
                    ps -> ps.getAge().isPresent() && ps.getAge().getAsDouble() >= lo && ps.getAge().getAsDouble() <= hi));
        }
        if (qualifiedOnly) {
            parts.add(Filter.of("qualified", PlayerSeason::isQualified));
        }
        if (eventDataOnly) {
            parts.add(Filter.of("event data", PlayerSeason::hasEventData));
        }
        return new AllOf<>(parts);
    }

    private static String labels(List<String> names) {
        return names.stream().collect(Collectors.joining(", ", "{", "}"));
    }
}
