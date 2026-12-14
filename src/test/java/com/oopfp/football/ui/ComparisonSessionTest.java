package com.oopfp.football.ui;

import com.oopfp.football.service.scale.Per90Scale;
import com.oopfp.football.service.scale.TotalScale;
import com.oopfp.football.support.Fixtures;
import com.oopfp.football.support.RecordingListener;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** TDD 3.6 Comparison session (no JavaFX needed). */
class ComparisonSessionTest {

    private final Fixtures fx = new Fixtures();
    private final ComparisonSession session = new ComparisonSession(new TotalScale());

    @Test
    @DisplayName("CS-01 add 4 different players, then a 5th: ADDED x4, then FULL; size stays 4")
    void limitIsFour() {
        assertEquals(AddResult.ADDED, session.add(fx.suarez2015()));
        assertEquals(AddResult.ADDED, session.add(fx.denis()));
        assertEquals(AddResult.ADDED, session.add(fx.three()));
        assertEquals(AddResult.ADDED, session.add(fx.six()));
        assertEquals(AddResult.FULL, session.add(fx.four()));
        assertEquals(4, session.getPlayers().size());
    }

    @Test
    @DisplayName("CS-02 add the same season twice: second call DUPLICATE; size 1")
    void duplicate() {
        session.add(fx.three());
        assertEquals(AddResult.DUPLICATE, session.add(fx.three()));
        assertEquals(1, session.getPlayers().size());
    }

    @Test
    @DisplayName("CS-03 2 RecordingListeners, then add: each notified once")
    void listenersNotified() {
        RecordingListener a = new RecordingListener();
        RecordingListener b = new RecordingListener();
        session.subscribe(a);
        session.subscribe(b);
        session.add(fx.three());
        assertEquals(1, a.calls);
        assertEquals(1, b.calls);
    }

    @Test
    @DisplayName("CS-03b unsubscribe: the listener is not told about later changes")
    void unsubscribe() {
        RecordingListener l = new RecordingListener();
        session.subscribe(l);
        session.add(fx.three());
        session.unsubscribe(l);
        session.add(fx.six());
        assertEquals(1, l.calls);
    }

    @Test
    @DisplayName("CS-04 setScale(Per90Scale): listeners notified once; getScale() returns it")
    void setScale() {
        RecordingListener l = new RecordingListener();
        session.subscribe(l);
        Per90Scale per90 = new Per90Scale();
        session.setScale(per90);
        assertEquals(1, l.calls);
        assertSame(per90, session.getScale());
    }

    @Test
    @DisplayName("CS-05 remove a season: notified; size decreases; removing down to 1 still notifies")
    void remove() {
        session.add(fx.three());
        session.add(fx.six());
        RecordingListener l = new RecordingListener();
        session.subscribe(l);
        session.remove(fx.six());
        assertEquals(1, l.calls);
        assertEquals(1, session.getPlayers().size());
    }

    @Test
    @DisplayName("CS-06 a rejected add (FULL or DUPLICATE): no notification")
    void rejectedAddIsSilent() {
        session.add(fx.three());
        RecordingListener l = new RecordingListener();
        session.subscribe(l);
        session.add(fx.three());
        session.add(fx.suarez2015());
        session.add(fx.suarez2016());      // same player, other season: DUPLICATE
        session.add(fx.six());
        session.add(fx.denis());
        int afterFill = l.calls;
        session.add(fx.four());            // FULL
        assertEquals(3, afterFill);
        assertEquals(afterFill, l.calls);
    }

    @Test
    @DisplayName("CS-07 getPlayers().clear(): UnsupportedOperationException")
    void playersUnmodifiable() {
        session.add(fx.three());
        assertThrows(UnsupportedOperationException.class, () -> session.getPlayers().clear());
    }

    @Test
    @DisplayName("CS-08 replaceAll(2 seasons): exactly those two, one notification; 5 seasons: refused, old list kept")
    void replaceAll() {
        RecordingListener l = new RecordingListener();
        session.add(fx.three());
        session.subscribe(l);
        session.replaceAll(java.util.List.of(fx.suarez2015(), fx.denis(), fx.denis()));
        assertEquals(java.util.List.of(fx.suarez2015(), fx.denis()), session.getPlayers());
        assertEquals(1, l.calls);
        assertThrows(IllegalArgumentException.class, () -> session.replaceAll(java.util.List.of(
                fx.suarez2015(), fx.four(), fx.denis(), fx.three(), fx.six())));
        assertEquals(2, session.getPlayers().size());
        assertEquals(1, l.calls);
    }

    @Test
    @DisplayName("CS-09 the comparison is of players: a second season of the same player is DUPLICATE; replaceAll keeps his first season")
    void onePlayerOnce() {
        session.add(fx.suarez2015());
        assertEquals(AddResult.DUPLICATE, session.add(fx.suarez2016()));
        assertEquals(AddResult.DUPLICATE, session.add(fx.suarez2015().getPlayer()));
        session.replaceAll(java.util.List.of(fx.suarez2016(), fx.suarez2015(), fx.denis()));
        assertEquals(java.util.List.of(fx.suarez2016(), fx.denis()), session.getPlayers());
    }

    @Test
    @DisplayName("CS-10 changeSeason: same position, one notification; same season again: silent; player not in it: refused")
    void changeSeason() {
        session.add(fx.suarez2015());
        session.add(fx.denis());
        RecordingListener l = new RecordingListener();
        session.subscribe(l);
        session.changeSeason(fx.suarez2016());
        assertEquals(java.util.List.of(fx.suarez2016(), fx.denis()), session.getPlayers());
        assertEquals(1, l.calls);
        session.changeSeason(fx.suarez2016());
        assertEquals(1, l.calls);
        assertEquals(fx.suarez2016(), session.seasonOf(fx.suarez2015().getPlayer()).orElseThrow());
        assertThrows(IllegalArgumentException.class, () -> session.changeSeason(fx.six()));
        assertEquals(1, l.calls);
    }

    @Test
    @DisplayName("CS-11 add(Player) uses his default season; remove(any season of him) removes the player")
    void addPlayerDefaultSeason() {
        var suarez = fx.suarez2015().getPlayer();
        assertEquals(AddResult.ADDED, session.add(suarez));
        assertEquals(suarez.preferredSeason(), session.getPlayers().get(0));
        session.remove(fx.suarez2015());
        assertTrue(session.getPlayers().isEmpty());
    }

    @Test
    @DisplayName("CS-12 shortlist 'Add to comparison' adds next to the players already there; a repeat and a 5th are reported")
    void addPlayersFromShortlist() {
        CompareController c = new CompareController(session);
        java.util.List<String> msg = new java.util.ArrayList<>();
        c.addPlayers(java.util.List.of(fx.denis().getPlayer()), msg::add);
        c.addPlayers(java.util.List.of(fx.three().getPlayer()), msg::add);
        assertEquals(2, session.getPlayers().size());
        assertTrue(msg.get(1).contains("2/4"), msg.get(1));
        c.addPlayers(java.util.List.of(fx.three().getPlayer(), fx.six().getPlayer(), fx.four().getPlayer(),
                fx.suarez2015().getPlayer()), msg::add);
        assertEquals(4, session.getPlayers().size());
        assertTrue(msg.get(2).contains("1 already there") && msg.get(2).contains("1 not added"), msg.get(2));
    }
}
