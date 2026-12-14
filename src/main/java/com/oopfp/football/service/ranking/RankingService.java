package com.oopfp.football.service.ranking;

import com.oopfp.football.filter.Filter;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.repository.PlayerRepository;
import com.oopfp.football.service.scale.ScaleStrategy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;

/**
 * Rankings of UC1 (a statistic in any scale) and UC2 (a rating). Works with any {@code ScaleStrategy},
 * {@code Filter} and {@code RatingModel} it is given.
 */
public class RankingService {

    private final PlayerRepository players;

    public RankingService(PlayerRepository players) {
        this.players = Objects.requireNonNull(players, "players");
    }

    /**
     * Leaderboard of one statistic. Seasons without a value (e.g. basic seasons for an event statistic) are left
     * out. Best first; the scale says whether higher is better.
     *
     * @throws IllegalArgumentException when limit < 1
     */
    public Ranking rank(StatDefinition stat, ScaleStrategy scale, Filter<PlayerSeason> filter, int limit) {
        checkLimit(limit);
        List<Rankings.Scored> scored = new ArrayList<>();
        for (PlayerSeason ps : players.findAllSeasons()) {
            if (!filter.test(ps)) {
                continue;
            }
            OptionalDouble v = scale.apply(ps, stat);
            if (v.isPresent()) {
                scored.add(new Rankings.Scored(ps, v.getAsDouble()));
            }
        }
        return new Ranking(stat.getLabel() + " (" + scale.name() + ")", filter.describe(),
                Rankings.rank(scored, scale.higherIsBetter(stat), limit), scored.size(), stat);
    }

    /** Leaderboard of a rating (UC2). Seasons the model cannot rate are left out. */
    public Ranking rank(RatingModel model, Filter<PlayerSeason> filter, int limit) {
        checkLimit(limit);
        List<Rankings.Scored> scored = new ArrayList<>();
        for (PlayerSeason ps : players.findAllSeasons()) {
            if (filter.test(ps)) {
                model.score(ps).ifPresent(v -> scored.add(new Rankings.Scored(ps, v)));
            }
        }
        return new Ranking("Rating: " + model.name(), filter.describe(), Rankings.rank(scored, true, limit),
                scored.size());
    }

    /**
     * UC2 "how does each player's rank move between two weight settings": every season rated by both models,
     * biggest movers first.
     */
    public List<RankChange> compare(RatingModel from, RatingModel to, Filter<PlayerSeason> filter) {
        Ranking a = rank(from, filter, Integer.MAX_VALUE);
        Ranking b = rank(to, filter, Integer.MAX_VALUE);
        Map<PlayerSeason, RankingEntry> inB = new IdentityHashMap<>();
        b.entries().forEach(e -> inB.put(e.season(), e));
        List<RankChange> out = new ArrayList<>();
        for (RankingEntry ea : a.entries()) {
            RankingEntry eb = inB.get(ea.season());
            if (eb != null) {
                out.add(new RankChange(ea.season(), ea.rank(), eb.rank(), ea.value(), eb.value()));
            }
        }
        out.sort(Comparator.comparingInt((RankChange c) -> -Math.abs(c.change()))
                .thenComparingInt(RankChange::rankFrom));
        return out;
    }

    /** One player-season's rank under each model (data for a slope chart). */
    /** Both statistics for every matching player-season that has the two values (scatter, UC3). */
    public List<MetricPoint> metricPairs(StatDefinition x, StatDefinition y, ScaleStrategy scale,
                                         Filter<PlayerSeason> filter) {
        return rank(x, scale, filter, Integer.MAX_VALUE).entries().stream()
                .flatMap(e -> scale.apply(e.season(), y).stream()
                        .mapToObj(v -> new MetricPoint(e.season(), e.value(), v)))
                .toList();
    }

    private static void checkLimit(int limit) {
        if (limit < 1) {
            throw new IllegalArgumentException("limit must be at least 1");
        }
    }
}
