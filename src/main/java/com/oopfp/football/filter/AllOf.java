package com.oopfp.football.filter;

import java.util.List;
import java.util.stream.Collectors;

/** True when every part is true; with no parts it accepts everything. */
public final class AllOf<T> implements Filter<T> {

    private final List<Filter<T>> parts;

    public AllOf(List<Filter<T>> parts) {
        this.parts = List.copyOf(parts);
    }

    @Override
    public boolean test(T item) {
        for (Filter<T> f : parts) {
            if (!f.test(item)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public String describe() {
        if (parts.isEmpty()) {
            return "all";
        }
        return parts.stream().map(Filter::describe).collect(Collectors.joining(" AND "));
    }

    public List<Filter<T>> parts() {
        return parts;
    }
}
