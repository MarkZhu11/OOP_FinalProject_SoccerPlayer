package com.oopfp.football.filter;

import java.util.List;
import java.util.stream.Collectors;

/** True when at least one part is true; with no parts it accepts nothing. */
public final class AnyOf<T> implements Filter<T> {

    private final List<Filter<T>> parts;

    public AnyOf(List<Filter<T>> parts) {
        this.parts = List.copyOf(parts);
    }

    @Override
    public boolean test(T item) {
        for (Filter<T> f : parts) {
            if (f.test(item)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String describe() {
        if (parts.isEmpty()) {
            return "none";
        }
        return "(" + parts.stream().map(Filter::describe).collect(Collectors.joining(" OR ")) + ")";
    }
}
