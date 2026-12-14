package com.oopfp.football.service.xg;

import com.oopfp.football.model.shot.Shot;

import java.util.OptionalDouble;

/**
 * The chance that a shot is scored (setting S3). A present value is in [0, 1]; every model gives a penalty the
 * same value ({@link AbstractXgModel#PENALTY_XG}); a model that cannot value a shot returns empty.
 */
public interface XgModel {

    /** Short name for the GUI, e.g. "StatsBomb xG". */
    String name();

    /** One sentence on where the numbers come from. */
    String description();

    OptionalDouble xg(Shot shot);

    default boolean supports(Shot shot) {
        return xg(shot).isPresent();
    }
}
