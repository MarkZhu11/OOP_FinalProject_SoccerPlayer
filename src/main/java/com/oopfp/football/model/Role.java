package com.oopfp.football.model;

/** Playing role, derived by the pipeline from the position a player started at most often. */
public enum Role {
    STRIKER("Striker"),
    ATTACKING_MID("Attacking Mid"),
    WINGER("Winger"),
    OTHER("Other");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Striker, Attacking Mid and Winger are the attacking roles this system is about. */
    public boolean isAttacking() {
        return this != OTHER;
    }

    /** @throws IllegalArgumentException for an unknown label */
    public static Role fromLabel(String text) {
        for (Role r : values()) {
            if (r.label.equals(text)) {
                return r;
            }
        }
        throw new IllegalArgumentException("unknown role: " + text);
    }
}
