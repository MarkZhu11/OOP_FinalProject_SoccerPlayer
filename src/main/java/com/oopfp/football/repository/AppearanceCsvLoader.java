package com.oopfp.football.repository;

import com.oopfp.football.model.Appearance;
import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Season;

import java.time.LocalDate;
import java.util.OptionalDouble;

/** One row of player_matches.csv.gz -> one {@link Appearance}. */
public class AppearanceCsvLoader extends CsvLoader<Appearance> {

    @Override
    protected Appearance mapRow(CsvRow row) {
        OptionalDouble xg = row.getDouble("np_xg");
        OptionalDouble xa = row.getDouble("xa");
        return new Appearance(
                row.getInt(row.playerIdColumn()),
                Competition.fromLabel(row.getString("competition")),
                Season.of(row.getInt("season_start")),
                LocalDate.parse(row.getString("date")),
                Long.parseLong(row.getString("game_id")),
                row.getString("opponent"),
                row.getString("result"),
                row.getBoolean("started"),
                row.getInt("minutes"),
                row.getInt("goals"),
                row.getInt("assists"),
                row.getOptionalInt("yellow_cards"),
                row.getOptionalInt("red_cards"),
                row.getOptionalInt("shots"),
                xg.isPresent() ? xg.getAsDouble() : null,
                xa.isPresent() ? xa.getAsDouble() : null);
    }
}
