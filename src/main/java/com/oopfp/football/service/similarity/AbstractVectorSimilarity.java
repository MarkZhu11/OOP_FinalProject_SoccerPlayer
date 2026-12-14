package com.oopfp.football.service.similarity;

import com.oopfp.football.model.PlayerSeason;

import java.util.Objects;
import java.util.Optional;

/** Builds both percentile vectors in {@link #similarity} and leaves only {@link #compare} to the subclass. */
public abstract class AbstractVectorSimilarity implements SimilarityModel {

    private final ProfileVector vectors;

    protected AbstractVectorSimilarity(ProfileVector vectors) {
        this.vectors = Objects.requireNonNull(vectors, "vectors");
    }

    @Override
    public final double similarity(PlayerSeason a, PlayerSeason b) {
        Optional<double[]> va = vectors.of(a);
        Optional<double[]> vb = vectors.of(b);
        if (va.isEmpty() || vb.isEmpty()) {
            return Double.NaN;
        }
        return compare(va.get(), vb.get());
    }

    /** Score of two vectors of the same length; higher means closer. */
    protected abstract double compare(double[] a, double[] b);
}
