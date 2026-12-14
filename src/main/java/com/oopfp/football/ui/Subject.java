package com.oopfp.football.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * A list of observers: subscribe, unsubscribe and broadcast. ComparisonSession, ThemeSetting and
 * ProfileController each own one.
 *
 * @param <L> the observer type
 */
public class Subject<L> {

    private final List<L> subscribers = new ArrayList<>();

    public void subscribe(L observer) {
        subscribers.add(Objects.requireNonNull(observer, "observer"));
    }

    public void unsubscribe(L observer) {
        subscribers.remove(observer);
    }

    /** Calls {@code notification} on every subscriber, in the order they subscribed. */
    public void broadcast(Consumer<L> notification) {
        for (L observer : List.copyOf(subscribers)) {
            notification.accept(observer);
        }
    }
}
