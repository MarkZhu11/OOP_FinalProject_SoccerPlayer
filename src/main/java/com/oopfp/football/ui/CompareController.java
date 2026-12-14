package com.oopfp.football.ui;

import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.service.scale.ScaleStrategy;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** UC4 (SD3): turns the user's actions into changes of the {@link ComparisonSession}. */
public class CompareController {

    private final ComparisonSession session;

    public CompareController(ComparisonSession session) {
        this.session = Objects.requireNonNull(session);
    }

    /**
     * Adds a player-season and reports the outcome through {@code messages}.
     *
     * @return the session's answer
     */
    public AddResult addPlayer(PlayerSeason ps, Consumer<String> messages) {
        AddResult r = session.add(ps);
        messages.accept(switch (r) {
            case ADDED -> ps.label() + " added to the comparison (" + session.getPlayers().size() + "/"
                    + ComparisonSession.MAX_PLAYERS + ")";
            case DUPLICATE -> ps.getPlayer().getName() + " is already in the comparison (change his season there)";
            case FULL -> "At most " + ComparisonSession.MAX_PLAYERS + " players";
        });
        return r;
    }

    /**
     * "Add to comparison" for several players at once (the shortlist): each joins the comparison with his default
     * season, next to the players already there. Reports how many were added and how many were refused.
     */
    public void addPlayers(List<Player> list, Consumer<String> messages) {
        int added = 0, already = 0, full = 0;
        for (Player p : list) {
            switch (session.add(p)) {
                case ADDED -> added++;
                case DUPLICATE -> already++;
                case FULL -> full++;
            }
        }
        StringBuilder m = new StringBuilder(added == 1 ? "1 player added" : added + " players added");
        if (already > 0) {
            m.append(", ").append(already).append(" already there");
        }
        if (full > 0) {
            m.append(", ").append(full).append(" not added (at most ").append(ComparisonSession.MAX_PLAYERS).append(")");
        }
        m.append(" · comparison ").append(session.getPlayers().size()).append("/").append(ComparisonSession.MAX_PLAYERS);
        if (session.getPlayers().size() >= 2) {
            m.append(": open Compare to see them");
        }
        messages.accept(m.toString());
    }

    /** The user picked another season for a player in the comparison. */
    public void changeSeason(PlayerSeason ps) {
        session.changeSeason(ps);
    }

    /** "Compare these": the comparison becomes exactly these 1-4 player-seasons (from a ranking or the shortlist). */
    public void compareOnly(List<PlayerSeason> seasons, Consumer<String> messages) {
        try {
            session.replaceAll(seasons);
            messages.accept("");
        } catch (IllegalArgumentException e) {
            messages.accept("Pick at most " + ComparisonSession.MAX_PLAYERS + " players");
        }
    }

    public void removePlayer(PlayerSeason ps) {
        session.remove(ps);
    }

    public void onScaleSelected(ScaleStrategy s) {
        session.setScale(s);
    }
}
