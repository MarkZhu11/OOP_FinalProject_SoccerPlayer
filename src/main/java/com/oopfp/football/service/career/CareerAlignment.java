package com.oopfp.football.service.career;

import java.util.OptionalInt;

/** How two careers are lined up in UC5: by season (same years) or by age ("who was better at 25?"). */
public enum CareerAlignment {
    BY_SEASON("Season") {
        @Override
        public OptionalInt key(CareerPoint p) {
            return OptionalInt.of(p.season().startYear());
        }

        @Override
        public String keyLabel(int key) {
            return com.oopfp.football.model.Season.of(key).label();
        }
    },
    BY_AGE("Age") {
        @Override
        public OptionalInt key(CareerPoint p) {
            return p.age().isPresent() ? OptionalInt.of((int) Math.floor(p.age().getAsDouble())) : OptionalInt.empty();
        }

        @Override
        public String keyLabel(int key) {
            return "age " + key;
        }
    };

    private final String label;

    CareerAlignment(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** The x-axis position of a season; empty when unknown (e.g. no age). */
    public abstract OptionalInt key(CareerPoint p);

    public abstract String keyLabel(int key);
}
