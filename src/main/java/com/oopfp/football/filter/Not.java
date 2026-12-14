package com.oopfp.football.filter;

import java.util.Objects;

/** The opposite of another filter. */
public final class Not<T> implements Filter<T> {

    private final Filter<T> inner;

    public Not(Filter<T> inner) {
        this.inner = Objects.requireNonNull(inner, "inner");
    }

    @Override
    public boolean test(T item) {
        return !inner.test(item);
    }

    @Override
    public String describe() {
        return "NOT " + inner.describe();
    }
}
