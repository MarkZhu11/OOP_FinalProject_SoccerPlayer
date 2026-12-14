package com.oopfp.football.model;

import java.util.Locale;

/**
 * The source a statistic value came from. It also decides the percentile peer group and, through
 * {@link #minutesColumn()}, which minutes a per-90 value is divided by.
 */
public enum StatOrigin {
    UNKNOWN("", false, ""),
    TRANSFERMARKT("Transfermarkt", false, ""),
    STATSBOMB("StatsBomb", false, ""),
    WYSCOUT("Wyscout", false, ""),
    WYSCOUT_MODEL("Wyscout · my model", true, ""),
    SOFASCORE("Sofascore", false, "sofascore_minutes"),
    SOFASCORE_ESTIMATE("Sofascore counts · estimate", true, "sofascore_minutes"),
    OPTA("Opta", false, "opta_minutes"),
    OPTA_MODEL("Opta events · Panna model", true, "opta_model_minutes");

    private final String label;
    private final boolean estimated;
    private final String minutesColumn;

    StatOrigin(String label, boolean estimated, String minutesColumn) {
        this.label = label;
        this.estimated = estimated;
        this.minutesColumn = minutesColumn;
    }

    /**
     * CSV column holding the minutes this source covered for the season, or "" when its values cover the
     * player's league minutes (Transfermarkt).
     */
    public String minutesColumn() { return minutesColumn; }

    public String label() { return label; }
    public boolean estimated() { return estimated; }

    public static StatOrigin fromCode(String code) {
        return valueOf(code.toUpperCase(Locale.ROOT));
    }
}
