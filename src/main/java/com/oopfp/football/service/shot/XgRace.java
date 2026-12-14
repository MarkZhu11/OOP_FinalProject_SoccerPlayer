package com.oopfp.football.service.shot;

import com.oopfp.football.model.shot.Match;

import java.util.List;

/**
 * UC10 match story: both teams' shots in time order with the running xG, the goals, and the win / draw / loss
 * chances the shots deserved.
 */
public record XgRace(Match match, String modelName, String filterText, List<XgRaceStep> steps, double homeXg,
                     double awayXg, int homeGoals, int awayGoals, double homeWinProbability,
                     double drawProbability, double awayWinProbability) {

    public XgRace {
        steps = List.copyOf(steps);
    }
}
