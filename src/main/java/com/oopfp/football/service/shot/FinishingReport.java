package com.oopfp.football.service.shot;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.shot.BodyPart;

import java.util.Map;
import java.util.OptionalDouble;

/**
 * Finishing analysis of UC10 for one season and one xG model (non-penalty shots only).
 *
 * @param nonPenalty     totals of the non-penalty shots
 * @param byBodyPart     the same totals split by foot / head
 * @param pAtLeastGoals  chance of scoring at least this many from these chances
 * @param pAtMostGoals   chance of scoring at most this many
 * @param finishingSkill the pipeline's estimate of goals / xG with its 80% interval
 */
public record FinishingReport(PlayerSeason season, String modelName, ShotSummary nonPenalty,
                              Map<BodyPart, ShotSummary> byBodyPart, double pAtLeastGoals, double pAtMostGoals,
                              FinishingVerdict verdict, OptionalDouble finishingSkill, OptionalDouble finishingLo80,
                              OptionalDouble finishingHi80) {

    public FinishingReport {
        byBodyPart = Map.copyOf(byBodyPart);
    }
}
