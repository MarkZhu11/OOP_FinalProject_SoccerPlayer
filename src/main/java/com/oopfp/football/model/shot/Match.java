package com.oopfp.football.model.shot;

import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Season;

import java.time.LocalDate;
import java.util.Objects;
import java.util.OptionalInt;

/**
 * One match of the event data. The final score is known for StatsBomb matches only (the Wyscout file has no
 * score); then {@link #homeScore()} and {@link #awayScore()} are empty.
 */
public final class Match {

    private final long id;
    private final DataSource source;
    private final Competition competition;
    private final Season season;
    private final LocalDate date;
    private final Team home;
    private final Team away;
    private final Integer homeScore;
    private final Integer awayScore;

    public Match(long id, DataSource source, Competition competition, Season season, LocalDate date, Team home,
                 Team away, Integer homeScore, Integer awayScore) {
        this.id = id;
        this.source = Objects.requireNonNull(source, "source");
        this.competition = Objects.requireNonNull(competition, "competition");
        this.season = Objects.requireNonNull(season, "season");
        this.date = Objects.requireNonNull(date, "date");
        this.home = Objects.requireNonNull(home, "home");
        this.away = Objects.requireNonNull(away, "away");
        if ((homeScore == null) != (awayScore == null)) {
            throw new IllegalArgumentException("score must be both or neither");
        }
        this.homeScore = homeScore;
        this.awayScore = awayScore;
    }

    public long id() {
        return id;
    }

    public DataSource source() {
        return source;
    }

    public Competition competition() {
        return competition;
    }

    public Season season() {
        return season;
    }

    public LocalDate date() {
        return date;
    }

    public Team home() {
        return home;
    }

    public Team away() {
        return away;
    }

    public OptionalInt homeScore() {
        return homeScore == null ? OptionalInt.empty() : OptionalInt.of(homeScore);
    }

    public OptionalInt awayScore() {
        return awayScore == null ? OptionalInt.empty() : OptionalInt.of(awayScore);
    }

    /** "Arsenal - Leicester City (2017-08-11)" */
    public String label() {
        return home + " - " + away + " (" + date + ")";
    }

    @Override
    public String toString() {
        return label();
    }
}
