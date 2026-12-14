package com.oopfp.football.model;

import com.oopfp.football.support.Fixtures;
import com.oopfp.football.support.SeasonBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** TDD 3.2 Domain model (model). */
class DomainModelTest {

    private final Fixtures fx = new Fixtures();

    @Test
    @DisplayName("MD-01 latestSeason() for player 1: the 2016-17 season")
    void latestSeason() {
        assertEquals("2016-17", fx.player(1).latestSeason().getSeason().label());
    }

    @Test
    @DisplayName("MD-02 matchesName(\"suarez\") on \"Luis Suárez\": true")
    void matchesNameIgnoresAccents() {
        assertTrue(fx.player(1).matchesName("suarez"));
        assertFalse(fx.player(1).matchesName("messi"));
    }

    @Test
    @DisplayName("MD-03 getSeasons().add(...): UnsupportedOperationException")
    void seasonsAreUnmodifiable() {
        Player p = fx.player(1);
        assertThrows(UnsupportedOperationException.class, () -> p.getSeasons().add(fx.denis()));
    }

    @Test
    @DisplayName("MD-04 value(xa) on the basic 2016-17 row: empty")
    void missingValueIsEmptyNotZero() {
        assertTrue(fx.suarez2016().value(fx.stat("xa")).isEmpty());
        assertEquals(29.0, fx.suarez2016().value(fx.stat("goals")).getAsDouble());
    }

    @Test
    @DisplayName("MD-05 isQualified() at 900 and 899 minutes; OTHER with 2000 minutes: true, false, false")
    void qualifiedRule() {
        assertTrue(fx.three().isQualified());
        assertFalse(fx.four().isQualified());
        assertFalse(SeasonBuilder.aSeason().role(Role.OTHER).minutes(2000).build().isQualified());
        assertFalse(SeasonBuilder.aSeason().competition(Competition.CHAMPIONS_LEAGUE).minutes(2000).build()
                .isQualified(), "Champions League seasons are not qualified (same rule as the dataset)");
    }

    @Test
    @DisplayName("MD-06 hasEventData() for basic and event rows: false, true")
    void eventData() {
        assertFalse(fx.suarez2016().hasEventData());
        assertTrue(fx.suarez2015().hasEventData());
    }

    @Test
    @DisplayName("MD-07 new Season(2015).label(): \"2015-16\"")
    void seasonLabel() {
        assertEquals("2015-16", new Season(2015).label());
        assertEquals("1999-00", new Season(1999).label());
        assertEquals("Luis Suárez (2015-16)", fx.suarez2015().label());
    }

    @Test
    @DisplayName("MD-08 isBetter(1, 2) for goals and for aerials_lost: false, true")
    void isBetterRespectsDirection() {
        assertFalse(fx.stat("goals").isBetter(1, 2));
        assertTrue(fx.stat("aerials_lost").isBetter(1, 2));
    }

    @Test
    @DisplayName("MD-09 preferredSeason(): the latest season with event data (2015-16), not the basic 2016-17 one")
    void preferredSeasonHasEventData() {
        assertEquals(2016, fx.player(1).latestSeason().getSeason().startYear());
        assertEquals(2015, fx.player(1).preferredSeason().getSeason().startYear());
        assertTrue(fx.player(1).latestEventSeason().isPresent());
    }
}
