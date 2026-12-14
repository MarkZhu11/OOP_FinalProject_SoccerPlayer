package com.oopfp.football.service.career;

import com.oopfp.football.model.Player;

import java.util.List;
import java.util.Optional;

/** UC5: two careers on a shared axis (season or age); a side is empty where that player has no season. */
public record CareerComparison(Player a, Player b, CareerAlignment alignment, List<Row> rows) {

    public CareerComparison {
        rows = List.copyOf(rows);
    }

    public record Row(int key, String label, Optional<CareerPoint> a, Optional<CareerPoint> b) {
    }
}
