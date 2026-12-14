package com.oopfp.football.model.shot;

/** What the shot was taken with. Wyscout's "head/body" counts as HEAD. */
public enum BodyPart {
    RIGHT_FOOT("Right foot"),
    LEFT_FOOT("Left foot"),
    HEAD("Head"),
    OTHER("Other");

    private final String label;

    BodyPart(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public boolean isFoot() {
        return this == RIGHT_FOOT || this == LEFT_FOOT;
    }
}
