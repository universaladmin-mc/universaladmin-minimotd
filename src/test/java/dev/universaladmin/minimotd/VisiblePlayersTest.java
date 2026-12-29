package dev.universaladmin.minimotd;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.universaladmin.minimotd.VisiblePlayers.Online;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class VisiblePlayersTest {

    private static final UUID ANONYMOUS = new UUID(0, 0);

    private final UUID player = UUID.randomUUID();
    private final UUID shy = UUID.randomUUID();
    private final UUID admin = UUID.randomUUID();

    @Test
    void vanishedPlayersAreNotCounted() {
        assertEquals(2, among(admin).count(3));
        assertEquals(3, among().count(3));
    }

    @Test
    void aCountSomebodyElseHasCorrectedAlreadyStays() {
        assertEquals(2, among(admin).count(2));
        assertEquals(0, among(admin).count(0));
    }

    @Test
    void theyAreAlsoTakenOffTheCountOfAWholeNetwork() {
        assertEquals(119, among(admin).count(120));
    }

    @Test
    void vanishedPlayersAreNotNamed() {
        assertEquals(List.of(player), kept(List.of(player, admin), admin));
    }

    @Test
    void somebodyWhoHasLeftIsNotNamedEither() {
        // The server's names are a few seconds old, and whoever has left is not vanished any more.
        assertEquals(List.of(player), kept(List.of(player, UUID.randomUUID()), admin));
    }

    @Test
    void asManyPlayersWithoutANameStayAsThereAreForVisitors() {
        assertEquals(List.of(player, ANONYMOUS), kept(List.of(player, ANONYMOUS), admin));
        assertEquals(List.of(player), kept(List.of(player, ANONYMOUS), admin, shy));
        assertEquals(List.of(ANONYMOUS), kept(List.of(ANONYMOUS, ANONYMOUS), admin));
    }

    /** {@code player} and {@code admin} may be named, {@code shy} does not want to. */
    private VisiblePlayers among(UUID... vanished) {
        return VisiblePlayers.among(List.of(new Online(player, true), new Online(shy, false), new Online(admin, true)),
                Set.of(vanished)::contains);
    }

    private List<UUID> kept(List<UUID> names, UUID... vanished) {
        List<UUID> kept = new ArrayList<>(names);
        among(vanished).keepIn(kept, Function.identity());
        return kept;
    }
}
