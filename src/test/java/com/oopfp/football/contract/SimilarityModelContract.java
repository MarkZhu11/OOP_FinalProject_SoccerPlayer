package com.oopfp.football.contract;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.service.similarity.CosineSimilarity;
import com.oopfp.football.service.similarity.EuclideanSimilarity;
import com.oopfp.football.service.similarity.ProfileVector;
import com.oopfp.football.service.similarity.SimilarityModel;
import com.oopfp.football.support.Fixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TDD 4: rules every SimilarityModel keeps. Fixture percentile vectors (goals, xa, key_passes, tackles_won):
 * Suárez [100,100,100,0], Three [50,50,0,100], Six [0,0,50,50]; Six is closer to Three than Suárez is.
 */
abstract class SimilarityModelContract {

    protected final Fixtures fx = new Fixtures();
    protected final ProfileVector vectors = new ProfileVector(fx.percentiles, fx.catalog.radarAxes());

    protected abstract SimilarityModel model();

    private List<PlayerSeason> eligible() {
        return List.of(fx.suarez2015(), fx.three(), fx.six());
    }

    @Test
    @DisplayName("CT-M1 similarity(a, a) is the maximum value the model returns")
    void selfIsMaximum() {
        for (PlayerSeason a : eligible()) {
            double self = model().similarity(a, a);
            assertTrue(Double.isFinite(self));
            for (PlayerSeason b : eligible()) {
                assertTrue(self >= model().similarity(a, b), a + " vs " + b);
            }
        }
    }

    @Test
    @DisplayName("CT-M2 symmetric: similarity(a, b) == similarity(b, a)")
    void symmetric() {
        for (PlayerSeason a : eligible()) {
            for (PlayerSeason b : eligible()) {
                assertEquals(model().similarity(a, b), model().similarity(b, a), 1e-12);
            }
        }
    }

    @Test
    @DisplayName("CT-M3 higher means more similar: b closer to a than c gives similarity(a, b) > similarity(a, c)")
    void higherIsCloser() {
        assertTrue(model().similarity(fx.three(), fx.six()) > model().similarity(fx.three(), fx.suarez2015()));
    }
}

class EuclideanSimilarityContractTest extends SimilarityModelContract {
    @Override protected SimilarityModel model() { return new EuclideanSimilarity(vectors); }
}

class CosineSimilarityContractTest extends SimilarityModelContract {
    @Override protected SimilarityModel model() { return new CosineSimilarity(vectors); }
}
