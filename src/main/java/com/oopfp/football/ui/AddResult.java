package com.oopfp.football.ui;

/** Outcome of {@link ComparisonSession#add}, so the GUI can show the right message. */
public enum AddResult {
    ADDED,
    /** the same player-season is already in the comparison */
    DUPLICATE,
    /** the comparison already holds {@link ComparisonSession#MAX_PLAYERS} */
    FULL
}
