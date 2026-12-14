package com.oopfp.football.contract;

import com.oopfp.football.model.Player;
import com.oopfp.football.model.PlayerSeason;
import com.oopfp.football.repository.PlayerRepository;
import com.oopfp.football.support.Fixtures;
import com.oopfp.football.support.InMemoryPlayerRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** TDD 4: rules every PlayerRepository keeps; also run on the test double so service tests can trust it. */
abstract class PlayerRepositoryContract {

    protected final Fixtures fx = new Fixtures();

    protected abstract PlayerRepository repository();

    @Test
    @DisplayName("CT-R1 findAll() and findAllSeasons() return unmodifiable lists")
    void unmodifiable() {
        PlayerRepository r = repository();
        assertThrows(UnsupportedOperationException.class, () -> r.findAll().clear());
        assertThrows(UnsupportedOperationException.class, () -> r.findAllSeasons().clear());
    }

    @Test
    @DisplayName("CT-R2 findById of an unknown id returns Optional.empty()")
    void unknownId() {
        assertTrue(repository().findById(-12345).isEmpty());
        assertTrue(repository().findById(1).isPresent());
    }

    @Test
    @DisplayName("CT-R3 every season in findAllSeasons() belongs to a player in findAll()")
    void seasonsBelongToPlayers() {
        PlayerRepository r = repository();
        Set<Player> players = Set.copyOf(r.findAll());
        for (PlayerSeason ps : r.findAllSeasons()) {
            assertTrue(players.contains(ps.getPlayer()), ps.toString());
        }
        Set<Integer> ids = r.findAll().stream().map(Player::getId).collect(Collectors.toSet());
        assertEquals(r.findAll().size(), ids.size(), "one Player object per id");
    }
}

class CsvPlayerRepositoryContractTest extends PlayerRepositoryContract {
    @Override protected PlayerRepository repository() { return fx.repo; }
}

class InMemoryPlayerRepositoryContractTest extends PlayerRepositoryContract {
    @Override protected PlayerRepository repository() { return new InMemoryPlayerRepository(fx.all()); }
}
