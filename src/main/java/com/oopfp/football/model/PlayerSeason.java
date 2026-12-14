package com.oopfp.football.model;

import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.OptionalLong;

/**
 * One player in one competition and one season. Immutable after loading (no setters); a statistic that is not
 * available is an empty {@link OptionalDouble}, never 0. Percentiles are not stored here: see PercentileTable.
 */
public class PlayerSeason {

    /** Minimum minutes for a qualified season. */
    public static final int QUALIFYING_MINUTES = 900;

    private final Player player;
    private final String club;
    private final Competition competition;
    private final Season season;
    private final Role role;
    private final Double age;
    private final int apps;
    private final int starts;
    private final int minutes;
    private final Long marketValueEur;
    private final StatsLevel statsLevel;
    private final Map<String, Double> values;
    private final Map<String, StatOrigin> origins;
    private final Map<StatOrigin, Integer> sourceMinutes;

    private PlayerSeason(Player player, SeasonData d) {
        this.player = player;
        this.club = d.club();
        this.competition = d.competition();
        this.season = d.season();
        this.role = d.role();
        this.age = d.age();
        this.apps = d.apps();
        this.starts = d.starts();
        this.minutes = d.minutes();
        this.marketValueEur = d.marketValueEur();
        this.statsLevel = d.statsLevel();
        this.values = d.values();
        this.origins = d.origins();
        this.sourceMinutes = d.sourceMinutes();
    }

    /** The single way to build a season: it is created and attached to its owner in one step. */
    public static PlayerSeason create(Player owner, SeasonData data) {
        Objects.requireNonNull(owner, "owner");
        PlayerSeason ps = new PlayerSeason(owner, Objects.requireNonNull(data, "data"));
        owner.addSeason(ps);
        return ps;
    }

    /** The stored season total (or ratio), empty when the statistic is not available. */
    public OptionalDouble value(StatDefinition stat) {
        Double v = values.get(stat.getKey());
        return v == null ? OptionalDouble.empty() : OptionalDouble.of(v);
    }

    /**
     * The value on a per-90-minutes basis for COUNT statistics, unchanged for RATIO statistics.
     * Empty when the value is missing or (for a count) when the player has no minutes.
     */
    public OptionalDouble valuePer90(StatDefinition stat) {
        OptionalDouble v = value(stat);
        if (v.isEmpty() || stat.getKind() == StatKind.RATIO) {
            return v;
        }
        int played = minutesCovering(stat);
        if (played <= 0) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(v.getAsDouble() / played * 90.0);
    }

    /** Minutes the source of this statistic covered; the league minutes when the source has no own count. */
    public int minutesCovering(StatDefinition stat) {
        return sourceMinutes.getOrDefault(origin(stat), minutes);
    }

    public StatOrigin origin(StatDefinition stat) {
        return origins.getOrDefault(stat.getKey(), StatOrigin.UNKNOWN);
    }

    public boolean hasEventData() {
        return statsLevel != StatsLevel.BASIC;
    }

    /**
     * Attacking role, at least 900 minutes, and a league (not Champions League) season.
     * Same rule as the {@code qualified} column of the dataset; percentiles and similarity use these seasons only.
     */
    public boolean isQualified() {
        return role.isAttacking() && minutes >= QUALIFYING_MINUTES && competition != Competition.CHAMPIONS_LEAGUE;
    }

    /** "Luis Suárez (2015-16)" */
    public String label() {
        return player.getName() + " (" + season.label() + ")";
    }

    public Player getPlayer() {
        return player;
    }

    public String getClub() {
        return club;
    }

    public Competition getCompetition() {
        return competition;
    }

    public Season getSeason() {
        return season;
    }

    public Role getRole() {
        return role;
    }

    public OptionalDouble getAge() {
        return age == null ? OptionalDouble.empty() : OptionalDouble.of(age);
    }

    public int getApps() {
        return apps;
    }

    public int getStarts() {
        return starts;
    }

    public int getMinutes() {
        return minutes;
    }

    public OptionalLong getMarketValueEur() {
        return marketValueEur == null ? OptionalLong.empty() : OptionalLong.of(marketValueEur);
    }

    public StatsLevel getStatsLevel() {
        return statsLevel;
    }

    @Override
    public String toString() {
        return label() + " " + competition.label();
    }
}
