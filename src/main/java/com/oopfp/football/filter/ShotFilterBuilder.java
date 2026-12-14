package com.oopfp.football.filter;

import com.oopfp.football.model.shot.BodyPart;
import com.oopfp.football.model.shot.Shot;
import com.oopfp.football.model.shot.ShotOutcome;
import com.oopfp.football.model.shot.Situation;
import com.oopfp.football.service.xg.XgModel;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.Set;

/**
 * Builds the shot filter of UC10 (body part, situation, outcome, xG range, penalties). The xG range needs the
 * model in use, because a shot's xG depends on it.
 */
public class ShotFilterBuilder {

    private Set<BodyPart> bodyParts;
    private Set<Situation> situations;
    private Set<ShotOutcome> outcomes;
    private boolean nonPenaltyOnly;
    private XgModel xgModel;
    private double minXg = 0.0;
    private double maxXg = 1.0;

    public ShotFilterBuilder bodyParts(BodyPart... parts) {
        this.bodyParts = parts.length == 0 ? null : EnumSet.copyOf(Arrays.asList(parts));
        return this;
    }

    public ShotFilterBuilder situations(Situation... situations) {
        this.situations = situations.length == 0 ? null : EnumSet.copyOf(Arrays.asList(situations));
        return this;
    }

    public ShotFilterBuilder outcomes(ShotOutcome... outcomes) {
        this.outcomes = outcomes.length == 0 ? null : EnumSet.copyOf(Arrays.asList(outcomes));
        return this;
    }

    public ShotFilterBuilder nonPenaltyOnly() {
        this.nonPenaltyOnly = true;
        return this;
    }

    /** Keep shots whose xG under {@code model} is in [min, max]; shots the model cannot value are dropped. */
    public ShotFilterBuilder xgBetween(XgModel model, double min, double max) {
        this.xgModel = Objects.requireNonNull(model, "model");
        this.minXg = min;
        this.maxXg = max;
        return this;
    }

    /** @throws IllegalArgumentException for an xG range outside 0-1 or with min > max */
    public Filter<Shot> build() {
        if (minXg < 0 || maxXg > 1 || minXg > maxXg) {
            throw new IllegalArgumentException("xG range must satisfy 0 <= min <= max <= 1");
        }
        List<Filter<Shot>> parts = new ArrayList<>();
        if (bodyParts != null) {
            Set<BodyPart> b = EnumSet.copyOf(bodyParts);
            parts.add(Filter.of("body part in " + b, s -> b.contains(s.getBodyPart())));
        }
        if (situations != null) {
            Set<Situation> si = EnumSet.copyOf(situations);
            parts.add(Filter.of("situation in " + si, s -> si.contains(s.getSituation())));
        }
        if (outcomes != null) {
            Set<ShotOutcome> o = EnumSet.copyOf(outcomes);
            parts.add(Filter.of("outcome in " + o, s -> o.contains(s.getOutcome())));
        }
        if (nonPenaltyOnly) {
            parts.add(Filter.of("non-penalty", s -> !s.isPenalty()));
        }
        if (xgModel != null) {
            XgModel m = xgModel;
            double lo = minXg, hi = maxXg;
            parts.add(Filter.of("xG (" + m.name() + ") " + lo + "-" + hi, s -> {
                OptionalDouble x = m.xg(s);
                return x.isPresent() && x.getAsDouble() >= lo && x.getAsDouble() <= hi;
            }));
        }
        return new AllOf<>(parts);
    }
}
