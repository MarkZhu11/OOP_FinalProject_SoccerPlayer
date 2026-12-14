package com.oopfp.football.service.career;

import com.oopfp.football.model.Season;

import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalLong;

/**
 * One season of a career: the player's league seasons of that year added up (a winter transfer gives two rows
 * in the data, one point here).
 *
 * @param npXg          measured npxG, or the pipeline's estimate for seasons without event data
 * @param npXgEstimated true when npXg is an estimate
 */
public record CareerPoint(Season season, List<String> clubs, int apps, int minutes, int goals, int assists,
                          OptionalDouble age, OptionalLong marketValueEur, OptionalDouble npXg,
                          boolean npXgEstimated) {

    public CareerPoint {
        clubs = List.copyOf(clubs);
    }

    /** (goals + assists) per 90; NaN without minutes. */
    public double goalsAndAssistsPer90() {
        return minutes == 0 ? Double.NaN : (goals + assists) * 90.0 / minutes;
    }
}
