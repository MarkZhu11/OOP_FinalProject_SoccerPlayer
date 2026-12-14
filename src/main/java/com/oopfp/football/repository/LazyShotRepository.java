package com.oopfp.football.repository;

import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Season;
import com.oopfp.football.model.shot.Match;
import com.oopfp.football.model.shot.Shot;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Stands in for the shot repository: the shot file is read the first time a shot or match is asked for.
 * Most sessions never open a shot map, so start-up stays fast.
 */
public class LazyShotRepository implements ShotRepository {

    private final Supplier<ShotRepository> loader;
    private ShotRepository real;

    /** @param loader creates the real repository; called at most once */
    public LazyShotRepository(Supplier<ShotRepository> loader) {
        this.loader = Objects.requireNonNull(loader, "loader");
    }

    public synchronized boolean isLoaded() {
        return real != null;
    }

    private synchronized ShotRepository real() {
        if (real == null) {
            real = Objects.requireNonNull(loader.get(), "loader returned null");
        }
        return real;
    }

    @Override
    public List<Shot> findByPlayerSeason(int playerId, Competition competition, Season season) {
        return real().findByPlayerSeason(playerId, competition, season);
    }

    @Override
    public List<Shot> findByMatch(long matchId) {
        return real().findByMatch(matchId);
    }

    @Override
    public Optional<Match> findMatch(long matchId) {
        return real().findMatch(matchId);
    }

    @Override
    public List<Match> findAllMatches() {
        return real().findAllMatches();
    }
}
