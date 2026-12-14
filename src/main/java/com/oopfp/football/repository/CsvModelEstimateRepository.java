package com.oopfp.football.repository;

import com.oopfp.football.model.Competition;
import com.oopfp.football.model.ModelEstimate;
import com.oopfp.football.model.Season;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/** Loads player_model_estimates.csv. */
public class CsvModelEstimateRepository implements ModelEstimateRepository {

    private final Map<String, ModelEstimate> byKey = new HashMap<>();

    /** @throws DataLoadException when the file is missing */
    public CsvModelEstimateRepository(String resource) {
        CsvLoader<ModelEstimate> loader = new CsvLoader<>() {
            @Override
            protected ModelEstimate mapRow(CsvRow row) {
                return new ModelEstimate(row.getInt(row.playerIdColumn()),
                        Competition.fromLabel(row.getString("competition")), Season.of(row.getInt("season_start")),
                        boxed(row.getDouble("finishing_skill")), boxed(row.getDouble("finishing_lo80")),
                        boxed(row.getDouble("finishing_hi80")), boxed(row.getDouble("est_np_xg")),
                        boxed(row.getDouble("est_xa")));
            }
        };
        for (ModelEstimate e : loader.load(resource)) {
            byKey.put(key(e.playerId(), e.competition(), e.season()), e);
        }
    }

    private static Double boxed(OptionalDouble v) {
        return v.isPresent() ? v.getAsDouble() : null;
    }

    private static String key(int id, Competition c, Season s) {
        return id + "|" + c + "|" + s.startYear();
    }

    @Override
    public Optional<ModelEstimate> find(int playerId, Competition competition, Season season) {
        return Optional.ofNullable(byKey.get(key(playerId, competition, season)));
    }
}
