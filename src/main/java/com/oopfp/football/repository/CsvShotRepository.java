package com.oopfp.football.repository;

import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Season;
import com.oopfp.football.model.shot.Match;
import com.oopfp.football.model.shot.Shot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Loads shots.csv.gz and matches.csv into memory and indexes them by player-season and by match. */
public class CsvShotRepository implements ShotRepository {

    private static final Comparator<Shot> IN_TIME = Comparator.comparing(Shot::getDate)
            .thenComparingLong(Shot::getMatchId).thenComparingInt(Shot::getPeriod).thenComparingInt(Shot::getMinute)
            .thenComparingLong(Shot::getId);

    private final Map<String, List<Shot>> byPlayerSeason = new HashMap<>();
    private final Map<Long, List<Shot>> byMatch = new HashMap<>();
    private final Map<Long, Match> matches = new LinkedHashMap<>();
    private final int badRowCount;
    private final int teamCount;

    /**
     * @throws DataLoadException when a file is missing
     */
    public CsvShotRepository(String shotsResource, String matchesResource) {
        TeamPool teams = new TeamPool();
        MatchCsvLoader ml = new MatchCsvLoader(teams);
        for (Match m : ml.load(matchesResource)) {
            matches.put(m.id(), m);
        }
        ShotCsvLoader sl = new ShotCsvLoader(teams);
        List<Shot> shots = new ArrayList<>(sl.load(shotsResource));
        shots.sort(IN_TIME);
        for (Shot s : shots) {
            byMatch.computeIfAbsent(s.getMatchId(), k -> new ArrayList<>()).add(s);
            s.getPlayerId().ifPresent(id ->
                    byPlayerSeason.computeIfAbsent(key(id, s.getCompetition(), s.getSeason()), k -> new ArrayList<>()).add(s));
        }
        badRowCount = ml.badRowCount() + sl.badRowCount();
        teamCount = teams.size();
    }

    private static String key(int playerId, Competition c, Season s) {
        return playerId + "|" + c + "|" + s.startYear();
    }

    @Override
    public List<Shot> findByPlayerSeason(int playerId, Competition competition, Season season) {
        return List.copyOf(byPlayerSeason.getOrDefault(key(playerId, competition, season), List.of()));
    }

    @Override
    public List<Shot> findByMatch(long matchId) {
        return List.copyOf(byMatch.getOrDefault(matchId, List.of()));
    }

    @Override
    public Optional<Match> findMatch(long matchId) {
        return Optional.ofNullable(matches.get(matchId));
    }

    @Override
    public List<Match> findAllMatches() {
        return List.copyOf(matches.values());
    }

    public int badRowCount() {
        return badRowCount;
    }

    /** Distinct Team objects shared by all shots and matches. */
    public int teamCount() {
        return teamCount;
    }
}
