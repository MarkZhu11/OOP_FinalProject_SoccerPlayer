package com.oopfp.football.model.shot;

/** Which event provider recorded a shot or match. */
public enum DataSource {
    /** 2015-16 leagues and three Champions League finals; comes with the provider's own xG */
    STATSBOMB("StatsBomb"),
    /** 2017-18 leagues; no provider xG */
    WYSCOUT("Wyscout"),
    SOFASCORE("Sofascore"),
    OPTA("Opta"),
    UNDERSTAT("Understat");

    private final String label;

    DataSource(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Parses a source code used in the CSV. */
    public static DataSource fromCode(String code) {
        return valueOf(code.trim().toUpperCase());
    }
}
