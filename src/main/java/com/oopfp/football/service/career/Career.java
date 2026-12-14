package com.oopfp.football.service.career;

import com.oopfp.football.model.Player;

import java.util.List;

/** UC8: one player's seasons, oldest first, with his Champions League record kept apart. */
public record Career(Player player, List<CareerPoint> league, List<CareerPoint> championsLeague) {

    public Career {
        league = List.copyOf(league);
        championsLeague = List.copyOf(championsLeague);
    }
}
