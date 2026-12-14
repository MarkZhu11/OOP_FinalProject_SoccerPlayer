package com.oopfp.football.service.export;

import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.service.ComparisonResult;
import com.oopfp.football.service.ComparisonRow;
import com.oopfp.football.service.ranking.RankChange;
import com.oopfp.football.service.ranking.Ranking;
import com.oopfp.football.service.ranking.RankingEntry;
import com.oopfp.football.service.shortlist.ShortlistEntry;
import com.oopfp.football.service.shot.ShotMap;
import com.oopfp.football.service.shot.ShotPoint;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalDouble;

/** Turns results into {@link Table}s for export. Numbers use a dot and up to 3 decimals; missing is empty. */
public final class Tables {

    private Tables() {
    }

    public static Table of(ComparisonResult r) {
        List<String> headers = new ArrayList<>(List.of("Statistic"));
        r.players().forEach(ps -> headers.add(ps.label() + " " + ps.getCompetition().label()));
        boolean sourced = r.rows().stream().anyMatch(row -> r.players().stream()
                .anyMatch(ps -> !ps.origin(row.stat()).label().isEmpty()));
        if (sourced) {
            r.players().forEach(ps -> headers.add(ps.label() + " " + ps.getCompetition().label() + " source"));
        }
        List<List<String>> rows = new ArrayList<>();
        for (ComparisonRow row : r.rows()) {
            List<String> cells = new ArrayList<>(List.of(row.stat().getLabel()));
            row.values().forEach(value -> cells.add(num(value)));
            if (sourced) {
                r.players().forEach(ps -> cells.add(ps.origin(row.stat()).label()));
            }
            rows.add(cells);
        }
        return new Table("Comparison (" + r.scaleName() + ")", headers, rows);
    }

    public static Table of(Ranking r) {
        List<List<String>> rows = new ArrayList<>();
        List<String> headers = new ArrayList<>(List.of("Rank", "Player", "Season", "Competition", "Club", "Role", "Minutes", "Value"));
        boolean sourced = r.stat() != null && r.entries().stream()
                .anyMatch(e -> !e.season().origin(r.stat()).label().isEmpty());
        if (sourced) {
            headers.add("Source");
        }
        for (RankingEntry e : r.entries()) {
            PlayerSeason ps = e.season();
            List<String> cells = new ArrayList<>(List.of(String.valueOf(e.rank()), ps.getPlayer().getName(), ps.getSeason().label(),
                    ps.getCompetition().label(), ps.getClub(), ps.getRole().label(), String.valueOf(ps.getMinutes()),
                    num(e.value())));
            if (sourced) {
                cells.add(ps.origin(r.stat()).label());
            }
            rows.add(cells);
        }
        return new Table(r.title() + " | " + r.filterText(), headers, rows);
    }

    public static Table ofRankChanges(String from, String to, List<RankChange> changes) {
        List<List<String>> rows = new ArrayList<>();
        for (RankChange c : changes) {
            rows.add(List.of(c.season().getPlayer().getName(), c.season().getSeason().label(),
                    c.season().getCompetition().label(), String.valueOf(c.rankFrom()), String.valueOf(c.rankTo()),
                    String.valueOf(c.change()), num(c.scoreFrom()), num(c.scoreTo())));
        }
        return new Table("Rank changes: " + from + " -> " + to, List.of("Player", "Season", "Competition",
                "Rank " + from, "Rank " + to, "Change", "Score " + from, "Score " + to), rows);
    }

    public static Table of(ShotMap m) {
        List<List<String>> rows = new ArrayList<>();
        for (ShotPoint p : m.points()) {
            var s = p.shot();
            rows.add(List.of(s.getDate().toString(), s.getOpponent().name(), String.valueOf(s.getMinute()),
                    num(s.getLocation().x()), num(s.getLocation().y()), s.getBodyPart().label(),
                    s.getSituation().label(), s.getOutcome().label(), num(p.xg())));
        }
        return new Table("Shots of " + m.season().label() + " (" + m.modelName() + ")",
                List.of("Date", "Opponent", "Minute", "x (m)", "y (m)", "Body part", "Situation", "Outcome", "xG"), rows);
    }

    /** UC11 + S4: the shortlist, one row per saved player. */
    public static Table ofShortlist(List<ShortlistEntry> entries) {
        List<List<String>> rows = new ArrayList<>();
        for (ShortlistEntry e : entries) {
            rows.add(List.of(String.valueOf(e.playerId()), e.name(), e.added().toString()));
        }
        return new Table("Shortlist", List.of("Player id", "Player", "Added"), rows);
    }

    static String num(OptionalDouble v) {
        return v.isPresent() ? num(v.getAsDouble()) : "";
    }

    static String num(double v) {
        if (!Double.isFinite(v)) {
            return "";
        }
        if (v == Math.rint(v) && Math.abs(v) < 1e12) {
            return String.valueOf((long) v);
        }
        return String.format(Locale.ROOT, "%.3f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }
}
