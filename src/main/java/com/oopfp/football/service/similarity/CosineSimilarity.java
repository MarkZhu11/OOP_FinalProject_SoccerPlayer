package com.oopfp.football.service.similarity;

/** Cosine of the angle between the two vectors; 0 when either vector is all zeros (never NaN). */
public class CosineSimilarity extends AbstractVectorSimilarity {

    public CosineSimilarity(ProfileVector vectors) {
        super(vectors);
    }

    @Override
    public String name() {
        return "Cosine";
    }

    @Override
    protected double compare(double[] a, double[] b) {
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        if (na == 0 || nb == 0) {
            return 0.0;
        }
        return dot / (Math.sqrt(na) * Math.sqrt(nb));
    }
}
