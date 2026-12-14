package com.oopfp.football.model.shot;

import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Season;

import java.time.LocalDate;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * One shot of the event data, immutable; create it with {@link ShotFactory}. A shot does not store "its" xG:
 * the chosen {@code XgModel} computes it from the location, angle, body part and situation kept here.
 * The provider's xG and my pipeline model's value are stored because they were computed outside Java.
 */
public class Shot {

    private final long id;
    private final long matchId;
    private final DataSource source;
    private final Competition competition;
    private final Season season;
    private final LocalDate date;
    private final Team team;
    private final Team opponent;
    private final boolean home;
    private final Integer playerId;
    private final String playerName;
    private final int period;
    private final int minute;
    private final PitchPoint location;
    private final double distanceM;
    private final double angleDeg;
    private final BodyPart bodyPart;
    private final Situation situation;
    private final ShotOutcome outcome;
    private final Double providerXg;
    private final Double pipelineXg;

    /** Use {@link ShotFactory#create}. */
    protected Shot(ShotData d) {
        this.id = d.id();
        this.matchId = d.matchId();
        this.source = Objects.requireNonNull(d.source(), "source");
        this.competition = Objects.requireNonNull(d.competition(), "competition");
        this.season = Objects.requireNonNull(d.season(), "season");
        this.date = Objects.requireNonNull(d.date(), "date");
        this.team = Objects.requireNonNull(d.team(), "team");
        this.opponent = Objects.requireNonNull(d.opponent(), "opponent");
        this.home = d.home();
        this.playerId = d.playerId();
        this.playerName = Objects.requireNonNull(d.playerName(), "playerName");
        this.period = d.period();
        this.minute = d.minute();
        this.location = Objects.requireNonNull(d.location(), "location");
        this.distanceM = d.distanceM();
        this.angleDeg = d.angleDeg();
        this.bodyPart = Objects.requireNonNull(d.bodyPart(), "bodyPart");
        this.situation = Objects.requireNonNull(d.situation(), "situation");
        this.outcome = Objects.requireNonNull(d.outcome(), "outcome");
        this.providerXg = d.providerXg();
        this.pipelineXg = d.pipelineXg();
        if (distanceM < 0 || angleDeg < 0 || angleDeg > 180) {
            throw new IllegalArgumentException("bad distance or angle");
        }
        if (period < 1 || period > 4 || minute < 0) {
            throw new IllegalArgumentException("bad period or minute");
        }
    }

    /** False here; {@link PenaltyShot} overrides it. */
    public boolean isPenalty() {
        return false;
    }

    public boolean isGoal() {
        return outcome == ShotOutcome.GOAL;
    }

    public boolean isHeader() {
        return bodyPart == BodyPart.HEAD;
    }

    public long getId() {
        return id;
    }

    public long getMatchId() {
        return matchId;
    }

    public DataSource getSource() {
        return source;
    }

    public Competition getCompetition() {
        return competition;
    }

    public Season getSeason() {
        return season;
    }

    public LocalDate getDate() {
        return date;
    }

    public Team getTeam() {
        return team;
    }

    public Team getOpponent() {
        return opponent;
    }

    public boolean isHome() {
        return home;
    }

    /** The Transfermarkt id of the shooter; empty when he is not linked (0.6% of shots). */
    public OptionalInt getPlayerId() {
        return playerId == null ? OptionalInt.empty() : OptionalInt.of(playerId);
    }

    public String getPlayerName() {
        return playerName;
    }

    public int getPeriod() {
        return period;
    }

    public int getMinute() {
        return minute;
    }

    public PitchPoint getLocation() {
        return location;
    }

    public double getDistanceM() {
        return distanceM;
    }

    public double getAngleDeg() {
        return angleDeg;
    }

    public BodyPart getBodyPart() {
        return bodyPart;
    }

    public Situation getSituation() {
        return situation;
    }

    public ShotOutcome getOutcome() {
        return outcome;
    }

    /** The event provider's own xG (StatsBomb); empty for Wyscout shots. */
    public OptionalDouble getProviderXg() {
        return providerXg == null ? OptionalDouble.empty() : OptionalDouble.of(providerXg);
    }

    /** My pipeline model's xG (out-of-fold), present for every shot. */
    public OptionalDouble getPipelineXg() {
        return pipelineXg == null ? OptionalDouble.empty() : OptionalDouble.of(pipelineXg);
    }

    @Override
    public String toString() {
        return playerName + " " + minute + "' " + situation.label() + " " + outcome.label();
    }
}
