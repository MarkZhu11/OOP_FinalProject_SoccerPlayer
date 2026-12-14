package com.oopfp.football.service.ranking;

import com.oopfp.football.model.Role;
import com.oopfp.football.model.StatCategory;

import java.util.List;

/** Ready-made weight settings for UC2, built with the same checks as the user's own weights. */
public final class RatingPresets {

    public static final RatingWeights BALANCED = new RatingWeights.Builder("Balanced").build();

    public static final RatingWeights POACHER = new RatingWeights.Builder("Poacher")
            .weight(StatCategory.SCORING, 3.0).weight(StatCategory.CREATING, 0.5).weight(StatCategory.PASSING, 0.5)
            .weight(StatCategory.CARRYING, 0.5).weight(StatCategory.AERIAL, 1.5).weight(StatCategory.DEFENDING, 0.5)
            .build();

    public static final RatingWeights PLAYMAKER = new RatingWeights.Builder("Playmaker")
            .weight(StatCategory.SCORING, 1.0).weight(StatCategory.CREATING, 3.0).weight(StatCategory.PASSING, 2.5)
            .weight(StatCategory.CARRYING, 1.5).weight(StatCategory.AERIAL, 0.5).weight(StatCategory.DEFENDING, 0.5)
            .build();

    public static final RatingWeights WIDE_THREAT = new RatingWeights.Builder("Wide threat")
            .weight(StatCategory.SCORING, 1.5).weight(StatCategory.CREATING, 2.0).weight(StatCategory.PASSING, 1.0)
            .weight(StatCategory.CARRYING, 3.0).weight(StatCategory.AERIAL, 0.5).weight(StatCategory.DEFENDING, 0.5)
            .build();

    public static final RatingWeights COMPLETE_FORWARD = new RatingWeights.Builder("Complete forward")
            .weight(StatCategory.SCORING, 2.0).weight(StatCategory.CREATING, 1.5).weight(StatCategory.PASSING, 1.0)
            .weight(StatCategory.CARRYING, 1.5).weight(StatCategory.AERIAL, 1.5).weight(StatCategory.DEFENDING, 1.0)
            .build();

    private RatingPresets() {
    }

    public static List<RatingWeights> all() {
        return List.of(BALANCED, POACHER, PLAYMAKER, WIDE_THREAT, COMPLETE_FORWARD);
    }

    /** The preset a role starts with. */
    public static RatingWeights forRole(Role role) {
        return switch (role) {
            case STRIKER -> POACHER;
            case ATTACKING_MID -> PLAYMAKER;
            case WINGER -> WIDE_THREAT;
            case OTHER -> BALANCED;
        };
    }
}
