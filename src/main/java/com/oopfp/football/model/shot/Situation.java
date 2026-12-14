package com.oopfp.football.model.shot;

/**
 * How the shot came about (the pipeline's shot situations). {@link #code()} is the name the xG coefficients use.
 */
public enum Situation {
    OPEN_PLAY("Open play", "regular"),
    ASSISTED("Assisted", "assisted"),
    FAST_BREAK("Fast break", "fast-break"),
    SET_PIECE("Set piece", "set-piece"),
    CORNER("Corner", "corner"),
    FREE_KICK("Direct free kick", "free-kick"),
    PENALTY("Penalty", "penalty"),
    OTHER("Other", "other");

    private final String label;
    private final String code;

    Situation(String label, String code) {
        this.label = label;
        this.code = code;
    }

    public String label() {
        return label;
    }

    /** The pipeline's code, e.g. "fast-break". */
    public String code() {
        return code;
    }

    /** Corners, set pieces, direct free kicks and penalties. */
    public boolean isSetPiece() {
        return this == SET_PIECE || this == CORNER || this == FREE_KICK || this == PENALTY;
    }
}
