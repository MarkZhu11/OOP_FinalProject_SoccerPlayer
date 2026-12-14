package com.oopfp.football.model;

import java.time.LocalDate;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * One match a player appeared in (Transfermarkt, 2015-16 .. 2025-26). Shots, npxG and xA are present only for the
 * league matches of the event seasons (2015-16, 2017-18); elsewhere they are empty, never 0.
 *
 * @param result the score as Transfermarkt writes it, e.g. "2-1" (display only)
 */
public record Appearance(int playerId, Competition competition, Season season, LocalDate date, long gameId,
                         String opponent, String result, boolean started, int minutes, int goals, int assists,
                         Integer yellowCards, Integer redCards, Integer shots, Double npXg, Double xa) {

    public Appearance {
        Objects.requireNonNull(competition, "competition");
        Objects.requireNonNull(season, "season");
        Objects.requireNonNull(date, "date");
        Objects.requireNonNull(opponent, "opponent");
        if (minutes < 0 || goals < 0 || assists < 0) {
            throw new IllegalArgumentException("negative count");
        }
    }

    public boolean hasEventData() {
        return npXg != null;
    }

    public OptionalInt shotsValue() {
        return shots == null ? OptionalInt.empty() : OptionalInt.of(shots);
    }

    public OptionalDouble npXgValue() {
        return npXg == null ? OptionalDouble.empty() : OptionalDouble.of(npXg);
    }

    public OptionalDouble xaValue() {
        return xa == null ? OptionalDouble.empty() : OptionalDouble.of(xa);
    }
}
