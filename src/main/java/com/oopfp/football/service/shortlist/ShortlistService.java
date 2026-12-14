package com.oopfp.football.service.shortlist;

import com.oopfp.football.model.Player;
import com.oopfp.football.repository.PlayerRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** UC11: every change is saved at once, so the list is still there next time. */
public class ShortlistService {

    private final ShortlistStore store;
    private final PlayerRepository players;
    private final Clock clock;
    private final Shortlist list;

    public ShortlistService(ShortlistStore store, PlayerRepository players, Clock clock) {
        this.store = Objects.requireNonNull(store, "store");
        this.players = Objects.requireNonNull(players, "players");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.list = store.load();
    }

    /** @return false when he is already on the list */
    /**
     * Adds the player and saves the list at once.
     * @throws java.io.UncheckedIOException if the list cannot be saved; the player is then not added
     */
    public boolean add(Player p) {
        boolean added = list.add(new ShortlistEntry(p.getId(), p.getName(), LocalDate.now(clock)));
        if (added) {
            try {
                store.save(list);
            } catch (RuntimeException e) {
                list.remove(p.getId());
                throw e;
            }
        }
        return added;
    }

    /**
     * Removes the player and saves the list at once.
     * @throws java.io.UncheckedIOException if the list cannot be saved; the player then stays on the list
     */
    public boolean remove(Player p) {
        Optional<ShortlistEntry> entry = list.entries().stream().filter(e -> e.playerId() == p.getId()).findFirst();
        boolean removed = list.remove(p.getId());
        if (removed) {
            try {
                store.save(list);
            } catch (RuntimeException e) {
                list.add(entry.orElseThrow());
                throw e;
            }
        }
        return removed;
    }

    /** True when no more players can be added ({@link Shortlist#MAX_SIZE}). */
    public boolean isFull() {
        return list.size() >= Shortlist.MAX_SIZE;
    }

    public boolean contains(Player p) {
        return list.contains(p.getId());
    }

    public List<ShortlistEntry> entries() {
        return list.entries();
    }

    /** The saved players that still exist in the dataset, in list order. */
    public List<Player> players() {
        return list.entries().stream().map(e -> players.findById(e.playerId())).flatMap(Optional::stream).toList();
    }
}
