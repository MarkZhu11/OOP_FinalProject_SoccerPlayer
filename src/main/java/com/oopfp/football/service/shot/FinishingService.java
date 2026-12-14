package com.oopfp.football.service.shot;

import com.oopfp.football.model.ModelEstimate;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.shot.BodyPart;
import com.oopfp.football.model.shot.Shot;
import com.oopfp.football.repository.ModelEstimateRepository;
import com.oopfp.football.repository.ShotRepository;
import com.oopfp.football.service.xg.XgModel;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * UC10 finishing analysis: goals against xG, shot quality, how unusual the tally is, and the pipeline's
 * finishing-skill estimate. Shots the model cannot value are left out.
 */
public class FinishingService {

    private final ShotRepository shots;
    private final ModelEstimateRepository estimates;

    public FinishingService(ShotRepository shots, ModelEstimateRepository estimates) {
        this.shots = Objects.requireNonNull(shots, "shots");
        this.estimates = Objects.requireNonNull(estimates, "estimates");
    }

    /** @throws IllegalArgumentException when the season has no event data */
    public FinishingReport analyse(PlayerSeason ps, XgModel model) {
        List<Shot> recorded = shotsOf(ps);
        if (recorded.isEmpty() && !ps.hasEventData()) {
            throw new IllegalArgumentException(ps.label() + " has no event data, so no finishing analysis");
        }
        List<ShotPoint> np = recorded
                .stream().filter(s -> !s.isPenalty()).map(s -> new ShotPoint(s, model.xg(s))).toList();
        ShotSummary all = ShotSummary.of(np);

        Map<BodyPart, ShotSummary> byPart = new EnumMap<>(BodyPart.class);
        for (BodyPart b : BodyPart.values()) {
            List<ShotPoint> part = np.stream().filter(p -> p.shot().getBodyPart() == b).toList();
            if (!part.isEmpty()) {
                byPart.put(b, ShotSummary.of(part));
            }
        }

        List<ShotPoint> valued = np.stream().filter(p -> p.xg().isPresent()).toList();
        double[] chances = valued.stream().mapToDouble(p -> p.xg().getAsDouble()).toArray();
        int goals = (int) valued.stream().filter(p -> p.shot().isGoal()).count();
        double pAtLeast = PoissonBinomial.atLeast(chances, goals);
        double pAtMost = PoissonBinomial.atMost(chances, goals);

        Optional<ModelEstimate> est = estimates.find(ps);
        return new FinishingReport(ps, model.name(), all, byPart, pAtLeast, pAtMost,
                FinishingVerdict.of(valued.size(), pAtLeast, pAtMost),
                est.map(ModelEstimate::finishing).orElse(OptionalDouble.empty()),
                est.map(e -> opt(e.finishingLo80())).orElse(OptionalDouble.empty()),
                est.map(e -> opt(e.finishingHi80())).orElse(OptionalDouble.empty()));
    }

    private static OptionalDouble opt(Double d) {
        return d == null ? OptionalDouble.empty() : OptionalDouble.of(d);
    }

    /** Shots of a season (all, penalties included), for callers that need the raw list. */
    public List<Shot> shotsOf(PlayerSeason ps) {
        return shots.findByPlayerSeason(ps.getPlayer().getId(), ps.getCompetition(), ps.getSeason());
    }
}
