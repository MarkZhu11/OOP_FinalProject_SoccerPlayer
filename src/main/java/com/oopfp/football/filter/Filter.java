package com.oopfp.football.filter;

import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * A yes/no rule about an object (a player-season, a shot). Rules combine with {@link #and}, {@link #or}
 * and {@link #negate}; the result is again a Filter, so code that takes a filter works with one rule or many.
 * Every filter can describe itself for the result header.
 *
 * @param <T> what is filtered
 */
public interface Filter<T> {

    boolean test(T item);

    /** Human-readable rule, e.g. "role = Striker". */
    String describe();

    default Filter<T> and(Filter<T> other) {
        return new AllOf<>(List.of(this, other));
    }

    default Filter<T> or(Filter<T> other) {
        return new AnyOf<>(List.of(this, other));
    }

    default Filter<T> negate() {
        return new Not<>(this);
    }

    /** A leaf rule from a description and a predicate. */
    static <T> Filter<T> of(String description, Predicate<T> rule) {
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(rule, "rule");
        return new Filter<>() {
            @Override
            public boolean test(T item) {
                return rule.test(item);
            }

            @Override
            public String describe() {
                return description;
            }
        };
    }

    /** Accepts everything (an empty AllOf). */
    static <T> Filter<T> all() {
        return new AllOf<>(List.of());
    }
}
