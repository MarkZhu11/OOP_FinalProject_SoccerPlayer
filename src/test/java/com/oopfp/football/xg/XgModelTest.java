package com.oopfp.football.xg;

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
import com.oopfp.football.service.xg.XgModelFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static com.oopfp.football.support.ShotBuilder.aShot;
import static org.junit.jupiter.api.Assertions.*;

/** TDD 3.9 xG models (Strategy + Template Method + Factory Method). */
class XgModelTest {

    static final LogisticCoefficients COEF =
            new XgCoefficientCsvLoader().loadCoefficients("/fixtures/xg_logistic_coefficients.csv");

    @Test
    @DisplayName("XG-01 every model values a penalty at 0.76, whatever the shot says")
    void penalty() {
        Shot pen = aShot().situation(Situation.PENALTY).xg(0.5).build();
        for (XgModel m : new XgModelFactory(COEF).all()) {
            assertEquals(AbstractXgModel.PENALTY_XG, m.xg(pen).getAsDouble(), 1e-12, m.name());
        }
    }

    @Test
    @DisplayName("XG-02 provider xG is empty for a Wyscout shot; Model v2 always has a value")
    void provider() {
        Shot wy = aShot().source(DataSource.WYSCOUT).providerXg(null).build();
        assertTrue(new ProviderXgModel().xg(wy).isEmpty());
        assertTrue(new PipelineXgModel().xg(wy).isPresent());
    }

    @Test
    void sofascoreUsesReportedPenaltyXg() {
        XgModel provider = XgModelFactory.providersOnly(List.of(DataSource.SOFASCORE)).all().get(0);
        Shot pen = aShot().source(DataSource.SOFASCORE).situation(Situation.PENALTY).providerXg(0.79).build();
        Shot noXg = aShot().source(DataSource.SOFASCORE).situation(Situation.PENALTY).providerXg(null).build();
        assertEquals("Sofascore xG", provider.name());
        assertEquals(0.79, provider.xg(pen).orElseThrow());
        assertTrue(provider.xg(noXg).isEmpty());
    }

    @Test
    @DisplayName("XG-03 Logistic v1 equals the formula by hand (StatsBomb, 12 m, 30 deg, right foot, open play)")
    void logisticByHand() {
        LogisticCoefficients c = new LogisticCoefficients.Builder()
                .add(DataSource.STATSBOMB, "intercept", 2.0).add(DataSource.STATSBOMB, "log_distance", -2.0)
                .add(DataSource.STATSBOMB, "angle", 0.02).add(DataSource.STATSBOMB, "header", -1.0)
                .add(DataSource.STATSBOMB, "header_x_log_distance", 0.1)
                .add(DataSource.STATSBOMB, "situation_regular", -0.5).build();
        double z = 2.0 - 0.5 - 2.0 * Math.log(12.5) + 0.02 * 30;
        double expected = 1 / (1 + Math.exp(-z));
        assertEquals(expected, new LogisticXgModel(c).xg(aShot().distance(12).angle(30).build()).getAsDouble(), 1e-12);
        double zh = z - 1.0 + 0.1 * Math.log(12.5);
        assertEquals(1 / (1 + Math.exp(-zh)),
                new LogisticXgModel(c).xg(aShot().distance(12).angle(30).header().build()).getAsDouble(), 1e-12);
    }

    @Test
    @DisplayName("XG-04 Logistic v1 (real coefficients): closer and wider-angle shots are worth more; headers less")
    void logisticShape() {
        XgModel m = new LogisticXgModel(COEF);
        double near = m.xg(aShot().distance(6).angle(60).build()).getAsDouble();
        double far = m.xg(aShot().distance(25).angle(14).build()).getAsDouble();
        double head = m.xg(aShot().distance(6).angle(60).header().build()).getAsDouble();
        assertTrue(near > far);
        assertTrue(head < near);
        assertTrue(near > 0.2 && near < 0.6, "6 m central shot: " + near);
    }

    @Test
    @DisplayName("XG-05 XgModelFactory creates each type; all() lists Model v2 first")
    void factory() {
        XgModelFactory f = new XgModelFactory(COEF);
        assertInstanceOf(ProviderXgModel.class, f.create(XgModelFactory.Type.PROVIDER));
        assertInstanceOf(LogisticXgModel.class, f.create(XgModelFactory.Type.LOGISTIC_V1));
        assertInstanceOf(PipelineXgModel.class, f.create(XgModelFactory.Type.PIPELINE_V2));
        List<XgModel> all = f.all();
        assertEquals(3, all.size());
        assertEquals("Model v2", all.get(0).name());
        assertEquals(3, all.stream().map(XgModel::name).distinct().count());
    }

    @Test
    @DisplayName("XG-06 a model returning a value outside [0, 1] is caught by the template method")
    void guard() {
        XgModel broken = new AbstractXgModel() {
            @Override
            public String name() {
                return "broken";
            }

            @Override
            public String description() {
                return "";
            }

            @Override
            protected java.util.OptionalDouble nonPenaltyXg(Shot shot) {
                return java.util.OptionalDouble.of(1.5);
            }
        };
        assertThrows(IllegalStateException.class, () -> broken.xg(aShot().build()));
        assertEquals(Map.of(), Map.of());
    }
}
