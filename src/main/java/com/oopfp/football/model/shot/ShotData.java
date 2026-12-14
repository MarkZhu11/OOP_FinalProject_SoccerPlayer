package com.oopfp.football.model.shot;

import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Season;

import java.time.LocalDate;

/**
 * The raw values of one shot, as read from the file; {@link ShotFactory} turns them into a {@link Shot}.
 * {@code playerId} and {@code providerXg} may be null (not linked / no provider xG).
 */
public record ShotData(long id, long matchId, DataSource source, Competition competition, Season season,
                       LocalDate date, Team team, Team opponent, boolean home, Integer playerId, String playerName,
                       int period, int minute, PitchPoint location, double distanceM, double angleDeg,
                       BodyPart bodyPart, Situation situation, ShotOutcome outcome, Double providerXg,
                       Double pipelineXg) {
}
