package com.oopfp.football.contract;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.service.scale.PercentileScale;
import com.oopfp.football.service.scale.Per90Scale;
import com.oopfp.football.service.scale.PerMillionValueScale;
import com.oopfp.football.service.scale.ScaleStrategy;
import com.oopfp.football.service.scale.TotalScale;
import com.oopfp.football.support.Fixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.*;

/** TDD 4: rules every ScaleStrategy keeps (Liskov). A new scale gets these checks with one subclass. */
abstract class ScaleStrategyContract {

    protected final Fixtures fx = new Fixtures();

    protected abstract ScaleStrategy scale();

    /** The scales registered side by side in the app. */
    protected List<ScaleStrategy> registered() {
        return List.of(new TotalScale(), new Per90Scale(), new PercentileScale(fx.percentiles),
                new PerMillionValueScale());
    }

    @Test
    @DisplayName("CT-S1 apply never throws for a missing value, 0 minutes or a basic season; it returns empty")
    void neverThrowsForMissingData() {
        StatDefinition xa = fx.stat("xa");
        assertTrue(assertDoesNotThrow(() -> scale().apply(fx.suarez2016(), xa)).isEmpty(), "basic season");
        assertDoesNotThrow(() -> scale().apply(fx.zero(), fx.stat("goals")));
        for (StatDefinition stat : fx.catalog.all()) {
            assertDoesNotThrow(() -> scale().apply(fx.suarez2016(), stat));
        }
    }

    @Test
    @DisplayName("CT-S2 name() is non-blank and unique among the registered scales")
    void nameIsUnique() {
        assertFalse(scale().name().isBlank());
        long same = registered().stream().filter(s -> s.name().equals(scale().name())).count();
        assertEquals(1, same);
    }

    @Test
    @DisplayName("CT-S3 the result is never NaN or infinite")
    void resultIsFinite() {
        for (PlayerSeason ps : fx.all()) {
            for (StatDefinition stat : fx.catalog.all()) {
                OptionalDouble v = scale().apply(ps, stat);
                if (v.isPresent()) {
                    assertTrue(Double.isFinite(v.getAsDouble()), ps + " " + stat);
                }
            }
        }
    }
}

class TotalScaleContractTest extends ScaleStrategyContract {
    @Override protected ScaleStrategy scale() { return new TotalScale(); }
}

class Per90ScaleContractTest extends ScaleStrategyContract {
    @Override protected ScaleStrategy scale() { return new Per90Scale(); }
}

class PercentileScaleContractTest extends ScaleStrategyContract {
    @Override protected ScaleStrategy scale() { return new PercentileScale(fx.percentiles); }
}

class PerMillionValueScaleContractTest extends ScaleStrategyContract {
    @Override protected ScaleStrategy scale() { return new PerMillionValueScale(); }
}
