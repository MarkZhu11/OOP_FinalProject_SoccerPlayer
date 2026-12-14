package com.oopfp.football.service.shot;

import com.oopfp.football.filter.Filter;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.shot.Shot;
import com.oopfp.football.repository.ShotRepository;
import com.oopfp.football.service.xg.XgModel;

import java.util.List;
import java.util.Objects;

/** UC10 shot map: the player-season's shots, filtered and valued with the given xG model. */
public class ShotMapService {

    private final ShotRepository shots;

    public ShotMapService(ShotRepository shots) {
        this.shots = Objects.requireNonNull(shots, "shots");
    }

    public List<Shot> recordedShots(PlayerSeason ps) {
        return shots.findByPlayerSeason(ps.getPlayer().getId(), ps.getCompetition(), ps.getSeason());
    }

    /** @throws IllegalArgumentException when the season has no event data (the GUI disables the tab instead) */
    public ShotMap shotMap(PlayerSeason ps, XgModel model, Filter<Shot> filter) {
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(filter, "filter");
        List<Shot> recorded = recordedShots(ps);
        if (recorded.isEmpty() && !ps.hasEventData()) {
            throw new IllegalArgumentException(ps.label() + " has no event data, so no shots");
        }
        List<ShotPoint> points = recorded
                .stream().filter(filter::test).map(s -> new ShotPoint(s, model.xg(s))).toList();
        return new ShotMap(ps, model.name(), filter.describe(), points, ShotSummary.of(points));
    }
}
