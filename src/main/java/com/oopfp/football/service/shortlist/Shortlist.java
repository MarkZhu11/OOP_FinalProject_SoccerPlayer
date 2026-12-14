package com.oopfp.football.service.shortlist;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** UC11: an ordered list of players without duplicates (by id). */
public class Shortlist {

    public static final int MAX_SIZE = 50;

    private final List<ShortlistEntry> entries = new ArrayList<>();

    /** @return false when the player is already on the list. @throws IllegalStateException when the list is full */
    public boolean add(ShortlistEntry e) {
        if (contains(e.playerId())) {
            return false;
        }
        if (entries.size() >= MAX_SIZE) {
            throw new IllegalStateException("the shortlist holds at most " + MAX_SIZE + " players");
        }
        entries.add(e);
        return true;
    }

    public boolean remove(int playerId) {
        return entries.removeIf(e -> e.playerId() == playerId);
    }

    public boolean contains(int playerId) {
        return entries.stream().anyMatch(e -> e.playerId() == playerId);
    }

    public List<ShortlistEntry> entries() {
        return Collections.unmodifiableList(entries);
    }

    public int size() {
        return entries.size();
    }
}
