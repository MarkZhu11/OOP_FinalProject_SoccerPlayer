package com.oopfp.football.model;

/** How detailed a player-season's statistics are. */
public enum StatsLevel {
    /** Transfermarkt only: goals, assists, cards, minutes. */
    BASIC("basic data only"),
    /** 2015-16 StatsBomb event data with the provider's xG. */
    EVENT_PROVIDER_XG("event data (StatsBomb)"),
    /** 2017-18 Wyscout event data with xG from my own model. */
    EVENT_MODEL_XG("event data (Wyscout, my xG model)"),
    /** Sofascore season statistics; coverage varies by competition and season. */
    SOFASCORE("Sofascore statistics"),
    /** Opta match statistics summed over a season. */
    OPTA("Opta statistics");

    private final String label;

    StatsLevel(String label) {
        this.label = label;
    }

    /** Text shown in the profile, e.g. "event data (StatsBomb)". */
    public String label() {
        return label;
    }

    /** Parses the lower-case CSV code, e.g. {@code event_model_xg}. */
    public static StatsLevel fromCode(String code) {
        return valueOf(code.trim().toUpperCase());
    }
}
