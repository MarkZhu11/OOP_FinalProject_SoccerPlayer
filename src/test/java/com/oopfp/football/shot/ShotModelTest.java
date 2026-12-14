package com.oopfp.football.shot;

import com.oopfp.football.model.Season;
import com.oopfp.football.model.shot.BodyPart;
import com.oopfp.football.model.shot.PenaltyShot;
import com.oopfp.football.model.shot.PitchPoint;
import com.oopfp.football.model.shot.Shot;
import com.oopfp.football.model.shot.ShotOutcome;
import com.oopfp.football.model.shot.Situation;
import com.oopfp.football.model.shot.Team;
import com.oopfp.football.repository.TeamPool;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.oopfp.football.support.ShotBuilder.aShot;
import static org.junit.jupiter.api.Assertions.*;

/** TDD 3.7 Shot model and the Factory Method / Flyweight patterns. */
class ShotModelTest {

    @Test
    @DisplayName("SH-01 ShotFactory makes a PenaltyShot for situation PENALTY and a plain Shot otherwise")
    void factory() {
        Shot pen = aShot().situation(Situation.PENALTY).build();
        Shot open = aShot().build();
        assertInstanceOf(PenaltyShot.class, pen);
        assertTrue(pen.isPenalty());
        assertFalse(open instanceof PenaltyShot);
        assertFalse(open.isPenalty());
    }

    @Test
    @DisplayName("SH-02 a shot rejects an angle above 180, a negative distance and period 5")
    void validation() {
        assertThrows(IllegalArgumentException.class, () -> aShot().angle(200).build());
        assertThrows(IllegalArgumentException.class, () -> aShot().distance(-1).build());
        assertThrows(IllegalArgumentException.class, () -> aShot().minute(5, 10).build());
    }

    @Test
    @DisplayName("SH-03 goal / header / on-target helpers")
    void helpers() {
        Shot s = aShot().header().goal().build();
        assertTrue(s.isGoal());
        assertTrue(s.isHeader());
        assertTrue(ShotOutcome.SAVED.isOnTarget());
        assertFalse(ShotOutcome.BLOCKED.isOnTarget());
        assertTrue(BodyPart.LEFT_FOOT.isFoot());
        assertTrue(Situation.CORNER.isSetPiece());
        assertFalse(Situation.FAST_BREAK.isSetPiece());
    }

    @Test
    @DisplayName("SH-04 PitchPoint: distance from (94, 34) to the goal centre is 11 m; a NaN location is rejected")
    void pitch() {
        assertEquals(11.0, new PitchPoint(94, 34).distanceToGoal(), 1e-9);
        assertThrows(IllegalArgumentException.class, () -> new PitchPoint(Double.NaN, 1));
    }

    @Test
    @DisplayName("PT-01 Flyweight: TeamPool returns the same Team object for the same name")
    void teamPool() {
        TeamPool pool = new TeamPool();
        Team a = pool.get("FC Barcelona");
        Team b = pool.get("FC Barcelona");
        assertSame(a, b);
        assertNotSame(a, pool.get("Real Madrid"));
        assertEquals(2, pool.size());
        assertThrows(IllegalArgumentException.class, () -> pool.get(" "));
    }

    @Test
    @DisplayName("PT-02 Flyweight: Season.of(2015) is one shared instance, equal to new Season(2015)")
    void seasonPool() {
        assertSame(Season.of(2015), Season.of(2015));
        assertEquals(new Season(2015), Season.of(2015));
    }
}
