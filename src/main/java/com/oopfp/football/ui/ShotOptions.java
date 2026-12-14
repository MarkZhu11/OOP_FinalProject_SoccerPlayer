package com.oopfp.football.ui;

import com.oopfp.football.service.xg.XgModel;

import java.util.Objects;

/**
 * What the user picked on the Finishing page (shot filters and the xG model). {@link ShotsController#filterFor}
 * turns it into a filter.
 */
public record ShotOptions(XgModel model, Body body, Phase phase, Result result, boolean excludePenalties,
                          double minXg) {

    public ShotOptions {
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(body, "body");
        Objects.requireNonNull(phase, "phase");
        Objects.requireNonNull(result, "result");
    }

    public enum Body {
        ALL("All"), FOOT("Foot"), HEAD("Head");

        private final String label;

        Body(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum Phase {
        ALL("All"), OPEN_PLAY("Open play"), SET_PIECES("Set pieces"), PENALTIES("Penalties");

        private final String label;

        Phase(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public enum Result {
        ALL("All"), GOALS("Goals"), ON_TARGET("On target"), NOT_SCORED("Not scored");

        private final String label;

        Result(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }
}
