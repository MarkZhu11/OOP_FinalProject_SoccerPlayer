package com.oopfp.football.service.similarity;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.support.ConstantSimilarity;
import com.oopfp.football.support.Fixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** TDD 3.5 Similarity. */
class SimilarityTest {

    private final Fixtures fx = new Fixtures();
    private final ProfileVector vectors = new ProfileVector(fx.percentiles, fx.catalog.radarAxes());
    private final EuclideanSimilarity euclid = new EuclideanSimilarity(vectors);
    private final CosineSimilarity cosine = new CosineSimilarity(vectors);
    private final SimilarityService service = new SimilarityService(fx.repo);

    @Test
    @DisplayName("SM-01 Euclidean compare([0,0], [3,4]): 1 / (1 + 5) = 0.1667")
    void euclideanDistance() {
        assertEquals(1.0 / 6.0, euclid.compare(new double[]{0, 0}, new double[]{3, 4}), 1e-9);
    }

    @Test
    @DisplayName("SM-02 Euclidean identical vectors: 1.0")
    void euclideanIdentical() {
        assertEquals(1.0, euclid.compare(new double[]{10, 20, 30}, new double[]{10, 20, 30}), 1e-12);
    }

    @Test
    @DisplayName("SM-03 Cosine ([1,0],[0,1]); ([1,2],[2,4]): 0.0; 1.0")
    void cosineAngles() {
        assertEquals(0.0, cosine.compare(new double[]{1, 0}, new double[]{0, 1}), 1e-12);
        assertEquals(1.0, cosine.compare(new double[]{1, 2}, new double[]{2, 4}), 1e-12);
    }

    @Test
    @DisplayName("SM-04 Cosine with a zero vector: 0.0, never NaN")
    void cosineZeroVector() {
        assertEquals(0.0, cosine.compare(new double[]{0, 0}, new double[]{1, 2}));
    }

    @Test
    @DisplayName("SM-05 ProfileVector.of(Suárez 2015-16): length = number of axes; values = the percentiles")
    void profileVector() {
        double[] v = vectors.of(fx.suarez2015()).orElseThrow();
        assertEquals(fx.catalog.radarAxes().size(), v.length);
        for (int i = 0; i < v.length; i++) {
            assertEquals(fx.percentiles.percentile(fx.suarez2015(), fx.catalog.radarAxes().get(i)).getAsDouble(),
                    v[i], 1e-12);
        }
        assertTrue(vectors.of(fx.suarez2016()).isEmpty(), "basic season has no vector");
    }

    @Test
    @DisplayName("SM-06 findSimilar(target, ConstantSimilarity, 1): the highest candidate first")
    void ordering() {
        ConstantSimilarity model = new ConstantSimilarity(Map.of(3, 0.2, 6, 0.9));
        List<SimilarPlayer> two = service.findSimilar(fx.suarez2015(), model, 2);
        assertEquals(List.of(6, 3), two.stream().map(s -> s.season().getPlayer().getId()).toList());
        assertEquals(0.9, two.get(0).similarity());
        List<SimilarPlayer> one = service.findSimilar(fx.suarez2015(), model, 1);
        assertEquals(6, one.get(0).season().getPlayer().getId());
    }

    @Test
    @DisplayName("SM-07 candidate set: never the target; only qualified event-data seasons of the same season")
    void candidates() {
        ConstantSimilarity model = new ConstantSimilarity(Map.of());
        List<PlayerSeason> found = service.findSimilar(fx.suarez2015(), model, 10).stream()
                .map(SimilarPlayer::season).toList();
        // Denis (event, qualified) is an Attacking Mid but still a candidate for the constant model;
        // Four (899 min), Zero (0 min) and Suárez himself are never candidates
        assertEquals(List.of(fx.denis(), fx.three(), fx.six()).stream().map(PlayerSeason::label).sorted().toList(),
                found.stream().map(PlayerSeason::label).sorted().toList());
        for (PlayerSeason ps : found) {
            assertTrue(ps.isQualified() && ps.hasEventData());
            assertEquals(fx.suarez2015().getSeason(), ps.getSeason());
            assertNotEquals(1, ps.getPlayer().getId());
        }
        assertThrows(IllegalArgumentException.class, () -> service.findSimilar(fx.suarez2016(), model, 5));
    }

    @Test
    @DisplayName("SM-08 n larger than the number of candidates: all candidates, no exception")
    void largeN() {
        assertEquals(2, service.findSimilar(fx.suarez2015(), euclid, 50).size(),
                "Three and Six; Denis has no percentile vector (only Attacking Mid) so is skipped");
    }

    @Test
    @DisplayName("SM-09 same target with Euclidean, then Cosine: same method, only the model differs")
    void strategySwap() {
        for (SimilarityModel model : List.of(euclid, cosine)) {
            List<SimilarPlayer> list = service.findSimilar(fx.suarez2015(), model, 5);
            assertFalse(list.isEmpty(), model.name());
            for (int i = 1; i < list.size(); i++) {
                assertTrue(list.get(i - 1).similarity() >= list.get(i).similarity());
            }
        }
    }
}
