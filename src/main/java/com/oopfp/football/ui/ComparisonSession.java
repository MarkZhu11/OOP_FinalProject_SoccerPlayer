package com.oopfp.football.ui;

import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.service.scale.ScaleStrategy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The comparison (UC4): up to 4 players, each shown with one chosen season, and the current scale. Every accepted
 * change is broadcast to the subscribed {@link ComparisonListener}s, so the table, the radar and the careers
 * always show the same players.
 */
public class ComparisonSession {

    public static final int MAX_PLAYERS = 4;

    /** The chosen season of each player, in the order the players were added. */
    private final List<PlayerSeason> players = new ArrayList<>();
    private final Subject<ComparisonListener> listeners = new Subject<>();
    private ScaleStrategy scale;

    public ComparisonSession(ScaleStrategy initialScale) {
        this.scale = Objects.requireNonNull(initialScale, "initialScale");
    }

    /**
     * Adds a player with this season. A player already in the comparison (with any season) is a DUPLICATE; a
     * rejected add (FULL or DUPLICATE) changes nothing and notifies nobody.
     */
    public AddResult add(PlayerSeason ps) {
        Objects.requireNonNull(ps, "ps");
        if (indexOf(ps.getPlayer()) >= 0) {
            return AddResult.DUPLICATE;
        }
        if (players.size() >= MAX_PLAYERS) {
            return AddResult.FULL;
        }
        players.add(ps);
        notifyListeners();
        return AddResult.ADDED;
    }

    /** Adds a player with his default season ({@link Player#preferredSeason()}). */
    public AddResult add(Player p) {
        return add(Objects.requireNonNull(p, "player").preferredSeason());
    }

    /**
     * Shows another season of a player who is already in the comparison; same position, one notification.
     * @throws IllegalArgumentException if that player is not in the comparison
     */
    public void changeSeason(PlayerSeason ps) {
        Objects.requireNonNull(ps, "ps");
        int i = indexOf(ps.getPlayer());
        if (i < 0) {
            throw new IllegalArgumentException(ps.getPlayer().getName() + " is not in the comparison");
        }
        if (players.get(i) != ps) {
            players.set(i, ps);
            notifyListeners();
        }
    }

    /** Removes the player of this season; notifies only when he was in the comparison. */
    public void remove(PlayerSeason ps) {
        int i = indexOf(ps.getPlayer());
        if (i >= 0) {
            players.remove(i);
            notifyListeners();
        }
    }

    /**
     * Replaces the whole comparison with these seasons and notifies once. A second season of the same player is
     * dropped (the first one counts).
     * @throws IllegalArgumentException for more than {@link #MAX_PLAYERS} different players
     */
    public void replaceAll(List<PlayerSeason> seasons) {
        List<PlayerSeason> distinct = new ArrayList<>();
        for (PlayerSeason ps : seasons) {
            Objects.requireNonNull(ps, "ps");
            if (distinct.stream().noneMatch(d -> samePlayer(d.getPlayer(), ps.getPlayer()))) {
                distinct.add(ps);
            }
        }
        if (distinct.size() > MAX_PLAYERS) {
            throw new IllegalArgumentException("at most " + MAX_PLAYERS + " players");
        }
        players.clear();
        players.addAll(distinct);
        notifyListeners();
    }

    public void setScale(ScaleStrategy s) {
        this.scale = Objects.requireNonNull(s, "scale");
        notifyListeners();
    }

    /** The chosen season of each player; unmodifiable, in the order the players were added. */
    public List<PlayerSeason> getPlayers() {
        return Collections.unmodifiableList(players);
    }

    /** The season shown for this player, if he is in the comparison. */
    public Optional<PlayerSeason> seasonOf(Player p) {
        int i = indexOf(p);
        return i < 0 ? Optional.empty() : Optional.of(players.get(i));
    }

    public ScaleStrategy getScale() {
        return scale;
    }

    public void subscribe(ComparisonListener l) {
        listeners.subscribe(l);
    }

    public void unsubscribe(ComparisonListener l) {
        listeners.unsubscribe(l);
    }

    private int indexOf(Player p) {
        for (int i = 0; i < players.size(); i++) {
            if (samePlayer(players.get(i).getPlayer(), p)) {
                return i;
            }
        }
        return -1;
    }

    private static boolean samePlayer(Player a, Player b) {
        return a == b || a.getId() == b.getId();
    }

    private void notifyListeners() {
        listeners.broadcast(l -> l.onComparisonChanged(this));
    }
}
