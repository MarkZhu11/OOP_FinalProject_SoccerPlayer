package com.oopfp.football.model;

import java.util.OptionalDouble;

/**
 * What the pipeline's player models say about one player-season (player_model_estimates.csv).
 * Event seasons have a finishing-skill estimate; basic seasons have estimated npxG and xA. Missing = null.
 *
 * @param finishingSkill posterior mean of goals / xG for this player (1.07 = 7% more goals than his chances)
 * @param finishingLo80  lower end of the 80% credible interval
 * @param finishingHi80  upper end of the 80% credible interval
 * @param estNpXg        estimated season npxG for a season without event data
 * @param estXa          estimated season xA for a season without event data
 */
public record ModelEstimate(int playerId, Competition competition, Season season, Double finishingSkill,
                            Double finishingLo80, Double finishingHi80, Double estNpXg, Double estXa) {

    public OptionalDouble finishing() {
        return finishingSkill == null ? OptionalDouble.empty() : OptionalDouble.of(finishingSkill);
    }

    public OptionalDouble estimatedNpXg() {
        return estNpXg == null ? OptionalDouble.empty() : OptionalDouble.of(estNpXg);
    }

    public OptionalDouble estimatedXa() {
        return estXa == null ? OptionalDouble.empty() : OptionalDouble.of(estXa);
    }
}
