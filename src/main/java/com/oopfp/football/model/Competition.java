package com.oopfp.football.model;

/** The six competitions in the dataset; {@link #label()} is the text used in the CSV. */
public enum Competition {
    PREMIER_LEAGUE("Premier League"),
    LA_LIGA("La Liga"),
    SERIE_A("Serie A"),
    BUNDESLIGA("Bundesliga"),
    LIGUE_1("Ligue 1"),
    CHAMPIONS_LEAGUE("Champions League");

    private final String label;

    Competition(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** @throws IllegalArgumentException for an unknown label */
    public static Competition fromLabel(String text) {
        for (Competition c : values()) {
            if (c.label.equals(text)) {
                return c;
            }
        }
        throw new IllegalArgumentException("unknown competition: " + text);
    }
}
