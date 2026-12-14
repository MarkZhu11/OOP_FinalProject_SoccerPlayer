package com.oopfp.football.support;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.service.similarity.SimilarityModel;

import java.util.Map;

/** Returns a fixed score per candidate player id, to test SimilarityService ordering apart from the maths. */
public class ConstantSimilarity implements SimilarityModel {

    private final Map<Integer, Double> scoreById;

    public ConstantSimilarity(Map<Integer, Double> scoreById) {
        this.scoreById = scoreById;
    }

    @Override
    public String name() {
        return "Constant";
    }

    @Override
    public double similarity(PlayerSeason a, PlayerSeason b) {
        return scoreById.getOrDefault(b.getPlayer().getId(), 0.0);
    }
}
