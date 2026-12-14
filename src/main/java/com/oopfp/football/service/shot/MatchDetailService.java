package com.oopfp.football.service.shot;

import com.oopfp.football.filter.Filter;
import com.oopfp.football.model.shot.Match;
import com.oopfp.football.model.shot.Shot;
import com.oopfp.football.repository.ShotRepository;
import com.oopfp.football.service.xg.XgModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;

/** UC10 match story: the xG race of one match, with the same shot filter. */
public class MatchDetailService {

    private final ShotRepository shots;

    public MatchDetailService(ShotRepository shots) {
        this.shots = Objects.requireNonNull(shots, "shots");
    }

    /** @throws IllegalArgumentException for an unknown match id */
    public XgRace race(long matchId, XgModel model, Filter<Shot> filter) {
        Match match = shots.findMatch(matchId)
                .orElseThrow(() -> new IllegalArgumentException("unknown match: " + matchId));
        List<XgRaceStep> steps = new ArrayList<>();
        List<Double> home = new ArrayList<>();
        List<Double> away = new ArrayList<>();
        double h = 0, a = 0;
        int hg = 0, ag = 0;
        for (Shot s : shots.findByMatch(matchId)) {
            if (!filter.test(s)) {
                continue;
            }
            OptionalDouble x = model.xg(s);
            double v = x.orElse(0.0);
            boolean isHome = s.getTeam().equals(match.home());
            if (isHome) {
                h += v;
                home.add(v);
                hg += s.isGoal() ? 1 : 0;
            } else {
                a += v;
                away.add(v);
                ag += s.isGoal() ? 1 : 0;
            }
            if (x.isPresent()) {
                steps.add(new XgRaceStep(s, v, h, a));
            }
        }
        double[] ph = PoissonBinomial.distribution(home.stream().mapToDouble(Double::doubleValue).toArray());
        double[] pa = PoissonBinomial.distribution(away.stream().mapToDouble(Double::doubleValue).toArray());
        double win = 0, draw = 0, loss = 0;
        for (int i = 0; i < ph.length; i++) {
            for (int j = 0; j < pa.length; j++) {
                double p = ph[i] * pa[j];
                if (i > j) {
                    win += p;
                } else if (i == j) {
                    draw += p;
                } else {
                    loss += p;
                }
            }
        }
        return new XgRace(match, model.name(), filter.describe(), steps, h, a, hg, ag, win, draw, loss);
    }
}
