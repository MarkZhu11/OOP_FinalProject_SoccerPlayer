package com.oopfp.football.service.xg;

import com.oopfp.football.model.shot.Shot;

import java.util.OptionalDouble;

/**
 * My second model, computed by the pipeline (xg_model_v2.py): the average of a spline logistic model and a
 * gradient-boosted tree model, out-of-fold by match. The default model.
 */
public class PipelineXgModel extends AbstractXgModel {

    @Override
    public String name() {
        return "Model v2";
    }

    @Override
    public String description() {
        return "My second model: logistic + gradient-boosted trees averaged, validated out-of-fold by match";
    }

    @Override
    protected OptionalDouble nonPenaltyXg(Shot shot) {
        return shot.getPipelineXg();
    }
}
