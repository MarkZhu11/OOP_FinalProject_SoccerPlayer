package com.oopfp.football.service.shortlist;

import java.time.LocalDate;
import java.util.Objects;

/** One player on the watch list. The name is stored too, so the file is readable and survives a data update. */
public record ShortlistEntry(int playerId, String name, LocalDate added) {

    public ShortlistEntry {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(added, "added");
    }
}
