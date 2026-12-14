package com.oopfp.football.repository;

import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Season;
import com.oopfp.football.model.shot.BodyPart;
import com.oopfp.football.model.shot.DataSource;
import com.oopfp.football.model.shot.PitchPoint;
import com.oopfp.football.model.shot.Shot;
import com.oopfp.football.model.shot.ShotData;
import com.oopfp.football.model.shot.ShotFactory;
import com.oopfp.football.model.shot.ShotOutcome;
import com.oopfp.football.model.shot.Situation;

import java.time.LocalDate;
import java.util.Objects;
import java.util.OptionalDouble;

/** One row of shots.csv.gz -> one {@link Shot} (via {@link ShotFactory}); team names go through the TeamPool. */
public class ShotCsvLoader extends CsvLoader<Shot> {

    private final TeamPool teams;

    public ShotCsvLoader(TeamPool teams) {
        this.teams = Objects.requireNonNull(teams, "teams");
    }

    @Override
    protected Shot mapRow(CsvRow row) {
        OptionalDouble provider = row.getDouble("provider_xg");
        OptionalDouble v2 = row.getDouble("xg_v2");
        DataSource source = DataSource.fromCode(row.getString("source"));
        if (v2.isEmpty() && source != DataSource.SOFASCORE) {
            throw new IllegalArgumentException("xg_v2 is empty");
        }
        ShotData d = new ShotData(
                Long.parseLong(row.getString("shot_id")),
                Long.parseLong(row.getString("match_id")),
                source,
                Competition.fromLabel(row.getString("competition")),
                Season.of(row.getInt("season_start")),
                LocalDate.parse(row.getString("date")),
                teams.get(row.getString("team")),
                teams.get(row.getString("opponent")),
                row.getBoolean("is_home"),
                row.getOptionalInt(row.playerIdColumn()),
                row.getString("player"),
                row.getInt("period"),
                row.getInt("minute"),
                new PitchPoint(required(row, "x_m"), required(row, "y_m")),
                required(row, "distance_m"),
                required(row, "angle_deg"),
                BodyPart.valueOf(row.getString("body_part")),
                Situation.valueOf(row.getString("situation")),
                ShotOutcome.valueOf(row.getString("outcome")),
                provider.isPresent() ? provider.getAsDouble() : null,
                v2.isPresent() ? v2.getAsDouble() : null);
        return ShotFactory.create(d);
    }

    private static double required(CsvRow row, String col) {
        OptionalDouble v = row.getDouble(col);
        if (v.isEmpty()) {
            throw new IllegalArgumentException(col + " is empty");
        }
        return v.getAsDouble();
    }
}
