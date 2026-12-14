package com.oopfp.football.service.career;

import com.oopfp.football.model.Competition;
import com.oopfp.football.model.ModelEstimate;
import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.model.Season;
import com.oopfp.football.model.StatCatalog;
import com.oopfp.football.model.StatDefinition;
import com.oopfp.football.repository.ModelEstimateRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** UC8 career trajectory and UC5 career comparison. */
public class CareerService {

    private final ModelEstimateRepository estimates;
    private final StatDefinition goals;
    private final StatDefinition assists;
    private final StatDefinition npXg;

    public CareerService(ModelEstimateRepository estimates, StatCatalog catalog) {
        this.estimates = Objects.requireNonNull(estimates, "estimates");
        this.goals = catalog.get("goals");
        this.assists = catalog.get("assists");
        this.npXg = catalog.get("np_xg");
    }

    public Career career(Player player) {
        Map<Season, List<PlayerSeason>> league = new TreeMap<>();
        Map<Season, List<PlayerSeason>> cl = new TreeMap<>();
        for (PlayerSeason ps : player.getSeasons()) {
            (ps.getCompetition() == Competition.CHAMPIONS_LEAGUE ? cl : league)
                    .computeIfAbsent(ps.getSeason(), s -> new ArrayList<>()).add(ps);
        }
        return new Career(player, points(league), points(cl));
    }

    private List<CareerPoint> points(Map<Season, List<PlayerSeason>> bySeason) {
        List<CareerPoint> out = new ArrayList<>();
        bySeason.forEach((season, rows) -> out.add(point(season, rows)));
        return out;
    }

    private CareerPoint point(Season season, List<PlayerSeason> rows) {
        rows = rows.stream().sorted(Comparator.comparingInt(PlayerSeason::getMinutes).reversed()).toList();
        int apps = 0, minutes = 0, g = 0, a = 0;
        double xg = 0;
        boolean anyXg = false, estimated = false;
        for (PlayerSeason ps : rows) {
            apps += ps.getApps();
            minutes += ps.getMinutes();
            g += (int) ps.value(goals).orElse(0);
            a += (int) ps.value(assists).orElse(0);
            OptionalDouble real = ps.value(npXg);
            if (real.isPresent()) {
                xg += real.getAsDouble();
                anyXg = true;
                estimated |= ps.origin(npXg).estimated();
            } else {
                OptionalDouble est = estimates.find(ps).map(ModelEstimate::estimatedNpXg).orElse(OptionalDouble.empty());
                if (est.isPresent()) {
                    xg += est.getAsDouble();
                    anyXg = true;
                    estimated = true;
                }
            }
        }
        PlayerSeason main = rows.get(0);
        OptionalLong value = rows.stream().map(PlayerSeason::getMarketValueEur).filter(OptionalLong::isPresent)
                .mapToLong(OptionalLong::getAsLong).max();
        List<String> clubs = rows.stream().map(PlayerSeason::getClub).filter(c -> !c.isEmpty()).distinct()
                .collect(Collectors.toList());
        return new CareerPoint(season, clubs, apps, minutes, g, a, main.getAge(), value,
                anyXg ? OptionalDouble.of(xg) : OptionalDouble.empty(), estimated);
    }

    /** UC5: both league careers on one axis. A player with two seasons at the same age keeps the later one. */
    public CareerComparison compare(Player a, Player b, CareerAlignment alignment) {
        Map<Integer, CareerPoint> ka = keyed(career(a).league(), alignment);
        Map<Integer, CareerPoint> kb = keyed(career(b).league(), alignment);
        TreeMap<Integer, Boolean> keys = new TreeMap<>();
        ka.keySet().forEach(k -> keys.put(k, true));
        kb.keySet().forEach(k -> keys.put(k, true));
        List<CareerComparison.Row> rows = new ArrayList<>();
        for (int k : keys.keySet()) {
            rows.add(new CareerComparison.Row(k, alignment.keyLabel(k), Optional.ofNullable(ka.get(k)),
                    Optional.ofNullable(kb.get(k))));
        }
        return new CareerComparison(a, b, alignment, rows);
    }

    private static Map<Integer, CareerPoint> keyed(List<CareerPoint> points, CareerAlignment alignment) {
        Map<Integer, CareerPoint> out = new TreeMap<>();
        for (CareerPoint p : points) {
            OptionalInt k = alignment.key(p);
            k.ifPresent(key -> out.put(key, p));      // oldest first, so a later season at the same age wins
        }
        return out;
    }
}
