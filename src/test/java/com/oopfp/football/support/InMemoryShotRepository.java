package com.oopfp.football.support;

import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Season;
import com.oopfp.football.model.shot.Match;
import com.oopfp.football.model.shot.Shot;
import com.oopfp.football.repository.ShotRepository;

import java.util.List;
import java.util.Optional;

/** Test double: shots and matches from lists. */
public class InMemoryShotRepository implements ShotRepository {

    private final List<Shot> shots;
    private final List<Match> matches;

    public InMemoryShotRepository(List<Shot> shots, List<Match> matches) {
        this.shots = List.copyOf(shots);
        this.matches = List.copyOf(matches);
    }

    @Override
    public List<Shot> findByPlayerSeason(int playerId, Competition competition, Season season) {
        return shots.stream().filter(s -> s.getPlayerId().isPresent() && s.getPlayerId().getAsInt() == playerId
                && s.getCompetition() == competition && s.getSeason().equals(season)).toList();
    }

    @Override
    public List<Shot> findByMatch(long matchId) {
        return shots.stream().filter(s -> s.getMatchId() == matchId).toList();
    }

    @Override
    public Optional<Match> findMatch(long matchId) {
        return matches.stream().filter(m -> m.id() == matchId).findFirst();
    }

    @Override
    public List<Match> findAllMatches() {
        return matches;
    }
}
