package com.oopfp.football.repository;

import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Season;
import com.oopfp.football.model.shot.DataSource;
import com.oopfp.football.model.shot.Match;

import java.time.LocalDate;
import java.util.Objects;

/** One row of matches.csv -> one {@link Match}; shares Team objects with the shots through the same TeamPool. */
public class MatchCsvLoader extends CsvLoader<Match> {

    private final TeamPool teams;

    public MatchCsvLoader(TeamPool teams) {
        this.teams = Objects.requireNonNull(teams, "teams");
    }

    @Override
    protected Match mapRow(CsvRow row) {
        String hs = row.getString("home_score");
        String as = row.getString("away_score");
        return new Match(
                Long.parseLong(row.getString("match_id")),
                DataSource.fromCode(row.getString("source")),
                Competition.fromLabel(row.getString("competition")),
                Season.of(row.getInt("season_start")),
                LocalDate.parse(row.getString("date")),
                teams.get(row.getString("home")),
                teams.get(row.getString("away")),
                hs.isEmpty() ? null : Integer.valueOf(hs),
                as.isEmpty() ? null : Integer.valueOf(as));
    }
}
