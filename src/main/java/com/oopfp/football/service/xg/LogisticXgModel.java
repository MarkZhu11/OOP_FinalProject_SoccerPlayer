package com.oopfp.football.service.xg;

import com.oopfp.football.model.shot.Shot;

import java.util.Objects;
import java.util.OptionalDouble;

/**
 * My first model, computed in Java: logistic regression on log distance, goal-mouth angle, header, header x
 * log distance and situation, with coefficients fitted by the pipeline for each source.
 * <pre>xG = 1 / (1 + exp(-(b0 + b_situation + b1 ln(max(d, 0.5) + 0.5) + b2 angle + b3 header + b4 header ln(...))))</pre>
 */
public class LogisticXgModel extends AbstractXgModel {

    private final LogisticCoefficients coefficients;

    public LogisticXgModel(LogisticCoefficients coefficients) {
        this.coefficients = Objects.requireNonNull(coefficients, "coefficients");
    }

    @Override
    public String name() {
        return "Logistic v1";
    }

    @Override
    public String description() {
        return "My first model: distance, angle, header and situation (logistic regression), computed in the app";
    }

    @Override
    public boolean supports(Shot shot) {
        return coefficients.hasSource(shot.getSource());
    }

    @Override
    protected OptionalDouble nonPenaltyXg(Shot shot) {
        if (!coefficients.hasSource(shot.getSource())) {
            return OptionalDouble.empty();
        }
        LogisticCoefficients.Terms t = coefficients.forSource(shot.getSource());
        double logD = Math.log(Math.max(shot.getDistanceM(), 0.5) + 0.5);
        double header = shot.isHeader() ? 1.0 : 0.0;
        double z = t.intercept() + t.situation(shot.getSituation())
                + t.logDistance() * logD + t.angle() * Math.min(shot.getAngleDeg(), 180.0)
                + t.header() * header + t.headerXLogDistance() * header * logD;
        return OptionalDouble.of(1.0 / (1.0 + Math.exp(-z)));
    }
}
