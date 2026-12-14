package com.oopfp.football.repository;

import com.oopfp.football.model.Appearance;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/** Stands in for the appearance repository and reads the file only when the first form line is requested. */
public class LazyAppearanceRepository implements AppearanceRepository {

    private final Supplier<AppearanceRepository> loader;
    private AppearanceRepository real;

    public LazyAppearanceRepository(Supplier<AppearanceRepository> loader) {
        this.loader = Objects.requireNonNull(loader, "loader");
    }

    public synchronized boolean isLoaded() {
        return real != null;
    }

    private synchronized AppearanceRepository real() {
        if (real == null) {
            real = Objects.requireNonNull(loader.get(), "loader returned null");
        }
        return real;
    }

    @Override
    public List<Appearance> findByPlayer(int playerId) {
        return real().findByPlayer(playerId);
    }
}
