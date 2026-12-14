package com.oopfp.football.model;

/** Which rows of the dataset carry a statistic. */
public enum Availability {
    /** every row */
    ALL,
    /** 2015-16 and 2017-18 event rows */
    EVENT,
    /** 2015-16 StatsBomb rows only */
    STATSBOMB,
    /** Sofascore where the API supplies the statistic. */
    SOFASCORE,
    MERGED_EVENT;

    public static Availability fromCode(String code) {
        return valueOf(code.trim().toUpperCase());
    }
}
