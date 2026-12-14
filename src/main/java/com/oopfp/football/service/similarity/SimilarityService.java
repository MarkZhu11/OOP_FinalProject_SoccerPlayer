package com.oopfp.football.service.similarity;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.repository.PlayerRepository;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** UC9: ranks the candidates with the {@link SimilarityModel} it is given. */
public class SimilarityService {

    private final PlayerRepository players;

    public SimilarityService(PlayerRepository players) {
        this.players = Objects.requireNonNull(players, "players");
    }

    /** Whether UC9 is available for this season (the GUI disables the button otherwise). */
    public static boolean canFindSimilar(PlayerSeason ps) {
        return ps.isQualified() && ps.hasEventData();
    }

    /**
     * The n most similar player-seasons, highest score first. Candidates: qualified seasons with event data of the
     * same season, never the target's own player; one entry per player (his best-scoring season row).
     *
     * @throws IllegalArgumentException when the target is not qualified or has basic data only, or n < 1
     */
    public List<SimilarPlayer> findSimilar(PlayerSeason target, SimilarityModel model, int n) {
        if (!canFindSimilar(target)) {
            throw new IllegalArgumentException(target.label() + " is not qualified or has no event data");
        }
        if (n < 1) {
            throw new IllegalArgumentException("n must be at least 1");
        }
        Map<Integer, SimilarPlayer> bestPerPlayer = new HashMap<>();
        for (PlayerSeason c : players.findAllSeasons()) {
            if (!canFindSimilar(c)
                    || !c.getSeason().equals(target.getSeason())
                    || c.getPlayer().getId() == target.getPlayer().getId()) {
                continue;
            }
            double score = model.similarity(target, c);
            if (!Double.isFinite(score)) {
                continue;
            }
            bestPerPlayer.merge(c.getPlayer().getId(), new SimilarPlayer(c, score),
                    (old, neu) -> neu.similarity() > old.similarity() ? neu : old);
        }
        return bestPerPlayer.values().stream()
                .sorted(Comparator.comparingDouble(SimilarPlayer::similarity).reversed()
                        .thenComparing(sp -> sp.season().getPlayer().getName()))
                .limit(n)
                .toList();
    }
}
