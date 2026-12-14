package com.oopfp.football.support;

import com.oopfp.football.model.Competition;
import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.Role;
import com.oopfp.football.model.Season;
import com.oopfp.football.model.SeasonData;
import com.oopfp.football.model.StatsLevel;

import java.util.HashMap;
import java.util.Map;

/** Fluent builder for tests: aSeason().player(1, "Luis Suárez").role(STRIKER).minutes(2700).value("goals", 30).build() */
public class SeasonBuilder {

    private Player player = new Player(99, "Test Player", 180);
    private Competition competition = Competition.LA_LIGA;
    private int startYear = 2015;
    private Role role = Role.STRIKER;
    private int minutes = 2000;
    private Double age = 25.0;
    private StatsLevel level = StatsLevel.EVENT_PROVIDER_XG;
    private final Map<String, Double> values = new HashMap<>();

    public static SeasonBuilder aSeason() {
        return new SeasonBuilder();
    }

    public SeasonBuilder player(int id, String name) {
        this.player = new Player(id, name, 180);
        return this;
    }

    public SeasonBuilder player(Player p) {
        this.player = p;
        return this;
    }

    public SeasonBuilder competition(Competition c) { this.competition = c; return this; }
    public SeasonBuilder season(int year) { this.startYear = year; return this; }
    public SeasonBuilder role(Role r) { this.role = r; return this; }
    public SeasonBuilder minutes(int m) { this.minutes = m; return this; }
    public SeasonBuilder age(Double a) { this.age = a; return this; }
    public SeasonBuilder level(StatsLevel l) { this.level = l; return this; }
    public SeasonBuilder value(String key, double v) { values.put(key, v); return this; }

    public PlayerSeason build() {
        return PlayerSeason.create(player, new SeasonData("Test FC", competition, new Season(startYear), role, age,
                30, 28, minutes, 1_000_000L, level, values));
    }
}
