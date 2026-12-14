package com.oopfp.football.ui;

import java.util.Objects;
import java.util.function.Consumer;

/** Shared setting S5: the current colour theme. Subscribers are told when it changes. */
public class ThemeSetting {

    private Theme current;
    private final Subject<Consumer<Theme>> listeners = new Subject<>();

    public ThemeSetting(Theme initial) {
        this.current = Objects.requireNonNull(initial);
    }

    public Theme current() {
        return current;
    }

    /** Subscribes and calls the listener once with the current theme, so it starts in step. */
    public void subscribe(Consumer<Theme> listener) {
        listeners.subscribe(listener);
        listener.accept(current);
    }

    public void unsubscribe(Consumer<Theme> listener) {
        listeners.unsubscribe(listener);
    }

    /** Changes the theme; listeners hear only real changes. */
    public void set(Theme theme) {
        Objects.requireNonNull(theme);
        if (theme == current) {
            return;
        }
        current = theme;
        listeners.broadcast(l -> l.accept(theme));
    }

    /** Light to dark and back (the button in the top bar). */
    public void toggle() {
        set(current.next());
    }
}
