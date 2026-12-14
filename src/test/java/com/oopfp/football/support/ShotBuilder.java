package com.oopfp.football.support;

import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Season;
import com.oopfp.football.model.shot.BodyPart;
import com.oopfp.football.model.shot.DataSource;
import com.oopfp.football.model.shot.PitchPoint;
import com.oopfp.football.model.shot.Shot;
import com.oopfp.football.model.shot.ShotData;
import com.oopfp.football.model.shot.ShotFactory;
import com.oopfp.football.model.shot.ShotOutcome;
import com.oopfp.football.model.shot.Situation;
import com.oopfp.football.model.shot.Team;

import java.time.LocalDate;

/** Fluent builder for test shots: aShot().header().distance(6).outcome(GOAL).xg(0.3).build() */
public class ShotBuilder {

    private static long nextId = 1;
    private long matchId = 1;
    private DataSource source = DataSource.STATSBOMB;
    private Team team = new Team("Home FC");
    private Team opponent = new Team("Away FC");
    private boolean home = true;
    private Integer playerId = 1;
    private int period = 1;
    private int minute = 10;
    private double distance = 12.0;
    private double angle = 30.0;
    private BodyPart bodyPart = BodyPart.RIGHT_FOOT;
    private Situation situation = Situation.OPEN_PLAY;
    private ShotOutcome outcome = ShotOutcome.SAVED;
    private Double providerXg = 0.1;
    private double pipelineXg = 0.1;

    public static ShotBuilder aShot() {
        return new ShotBuilder();
    }

    public ShotBuilder match(long id) { matchId = id; return this; }
    public ShotBuilder source(DataSource s) { source = s; return this; }
    public ShotBuilder team(String t, String opp, boolean isHome) { team = new Team(t); opponent = new Team(opp); home = isHome; return this; }
    public ShotBuilder player(Integer id) { playerId = id; return this; }
    public ShotBuilder minute(int period, int minute) { this.period = period; this.minute = minute; return this; }
    public ShotBuilder distance(double d) { distance = d; return this; }
    public ShotBuilder angle(double a) { angle = a; return this; }
    public ShotBuilder bodyPart(BodyPart b) { bodyPart = b; return this; }
    public ShotBuilder header() { bodyPart = BodyPart.HEAD; return this; }
    public ShotBuilder situation(Situation s) { situation = s; return this; }
    public ShotBuilder outcome(ShotOutcome o) { outcome = o; return this; }
    public ShotBuilder goal() { outcome = ShotOutcome.GOAL; return this; }
    public ShotBuilder providerXg(Double x) { providerXg = x; return this; }
    public ShotBuilder xg(double x) { pipelineXg = x; providerXg = x; return this; }

    public ShotData data() {
        return new ShotData(nextId++, matchId, source, Competition.LA_LIGA, Season.of(2015), LocalDate.of(2015, 9, 1),
                team, opponent, home, playerId, "Shooter " + playerId, period, minute, new PitchPoint(95, 34), distance,
                angle, bodyPart, situation, outcome, providerXg, pipelineXg);
    }

    public Shot build() {
        return ShotFactory.create(data());
    }
}
