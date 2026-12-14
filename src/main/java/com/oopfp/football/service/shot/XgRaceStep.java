package com.oopfp.football.service.shot;

import com.oopfp.football.model.shot.Shot;

/** One shot on the xG race chart: who shot, and both teams' running xG totals after it. */
public record XgRaceStep(Shot shot, double xg, double homeXg, double awayXg) {
}
