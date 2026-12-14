package com.oopfp.football.contract;

import com.oopfp.football.model.shot.BodyPart;
import com.oopfp.football.model.shot.DataSource;
import com.oopfp.football.model.shot.Shot;
import com.oopfp.football.model.shot.Situation;
import com.oopfp.football.repository.XgCoefficientCsvLoader;
import com.oopfp.football.service.xg.AbstractXgModel;
import com.oopfp.football.service.xg.LogisticCoefficients;
import com.oopfp.football.service.xg.LogisticXgModel;
import com.oopfp.football.service.xg.PipelineXgModel;
import com.oopfp.football.service.xg.ProviderXgModel;
import com.oopfp.football.service.xg.XgModel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;

import static com.oopfp.football.support.ShotBuilder.aShot;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Liskov check: every XgModel keeps the interface contract (CT-X1..3), so the shot map, finishing analysis and
 * xG race can take any of them.
 */
abstract class XgModelContract {

    protected abstract XgModel model();

    private static List<Shot> variedShots() {
        List<Shot> out = new ArrayList<>();
        for (DataSource src : DataSource.values()) {
            for (Situation sit : Situation.values()) {
                for (BodyPart b : BodyPart.values()) {
                    for (double d : new double[]{0.3, 6, 18, 40}) {
                        out.add(aShot().source(src).situation(sit).bodyPart(b).distance(d).angle(d < 1 ? 179 : 20)
                                .providerXg(src == DataSource.WYSCOUT ? null : 0.2).build());
                    }
                }
            }
        }
        return out;
    }

    @Test
    @DisplayName("CT-X1 every value is a probability in [0, 1] (all sources, situations, body parts, distances)")
    void ctX1_valuesAreProbabilities() {
        for (Shot s : variedShots()) {
            OptionalDouble v = model().xg(s);
            if (v.isPresent()) {
                assertTrue(v.getAsDouble() >= 0 && v.getAsDouble() <= 1, model().name() + " " + s);
            }
        }
    }

    @Test
    @DisplayName("CT-X2 a penalty gets the same fixed value in every model")
    void ctX2_penaltyIsFixed() {
        assertEquals(AbstractXgModel.PENALTY_XG, model().xg(aShot().situation(Situation.PENALTY).build()).getAsDouble());
    }

    @Test
    @DisplayName("CT-X3 the same shot always gets the same value; the model has a name and a description")
    void ctX3_deterministicAndNamed() {
        Shot s = aShot().distance(10).build();
        assertEquals(model().xg(s), model().xg(s));
        assertFalse(model().name().isBlank());
        assertFalse(model().description().isBlank());
    }
}

class ProviderXgModelContractTest extends XgModelContract {
    @Override protected XgModel model() { return new ProviderXgModel(); }
}

class LogisticXgModelContractTest extends XgModelContract {
    static final LogisticCoefficients C =
            new XgCoefficientCsvLoader().loadCoefficients("/fixtures/xg_logistic_coefficients.csv");

    @Override protected XgModel model() { return new LogisticXgModel(C); }
}

class PipelineXgModelContractTest extends XgModelContract {
    @Override protected XgModel model() { return new PipelineXgModel(); }
}
