package com.oopfp.football.service.form;

import com.oopfp.football.model.Appearance;

import java.util.OptionalDouble;

/**
 * What the form line of UC7 shows. Each constant reads its own value from an appearance. Event metrics are
 * empty outside the event seasons.
 */
public enum FormMetric {
    GOALS("Goals", false) {
        @Override
        public OptionalDouble of(Appearance a) {
            return OptionalDouble.of(a.goals());
        }
    },
    ASSISTS("Assists", false) {
        @Override
        public OptionalDouble of(Appearance a) {
            return OptionalDouble.of(a.assists());
        }
    },
    GOALS_AND_ASSISTS("Goals + assists", false) {
        @Override
        public OptionalDouble of(Appearance a) {
            return OptionalDouble.of(a.goals() + a.assists());
        }
    },
    MINUTES("Minutes", false) {
        @Override
        public OptionalDouble of(Appearance a) {
            return OptionalDouble.of(a.minutes());
        }
    },
    SHOTS("Shots", true) {
        @Override
        public OptionalDouble of(Appearance a) {
            return a.shotsValue().isPresent() ? OptionalDouble.of(a.shotsValue().getAsInt()) : OptionalDouble.empty();
        }
    },
    NP_XG("Non-penalty xG", true) {
        @Override
        public OptionalDouble of(Appearance a) {
            return a.npXgValue();
        }
    },
    XA("Expected assists", true) {
        @Override
        public OptionalDouble of(Appearance a) {
            return a.xaValue();
        }
    };

    private final String label;
    private final boolean eventOnly;

    FormMetric(String label, boolean eventOnly) {
        this.label = label;
        this.eventOnly = eventOnly;
    }

    public abstract OptionalDouble of(Appearance a);

    public String label() {
        return label;
    }

    /** True for metrics that exist only in 2015-16 and 2017-18 league matches. */
    public boolean isEventOnly() {
        return eventOnly;
    }
}
