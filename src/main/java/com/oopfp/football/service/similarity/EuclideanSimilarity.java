package com.oopfp.football.service.similarity;

/** 1 / (1 + Euclidean distance): 1 means identical, smaller means further apart. */
public class EuclideanSimilarity extends AbstractVectorSimilarity {

    public EuclideanSimilarity(ProfileVector vectors) {
        super(vectors);
    }

    @Override
    public String name() {
        return "Euclidean";
    }

    @Override
    protected double compare(double[] a, double[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) {
            double d = a[i] - b[i];
            sum += d * d;
        }
        return 1.0 / (1.0 + Math.sqrt(sum));
    }
}
