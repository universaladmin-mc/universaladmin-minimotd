package dev.universaladmin.minimotd;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.universaladmin.minimotd.VisiblePlayers.Online;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class VisiblePlayersTest {

    private static final Online ANONYMOUS = new Online(new UUID(0, 0), "Anonymous Player", true);

    private final Online player = new Online(UUID.randomUUID(), "Player", true);
    private final Online shy = new Online(UUID.randomUUID(), "Shy", false);
    private final Online admin = new Online(UUID.randomUUID(), "Admin", true);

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
    void theCountOfAWholeNetworkStays() {
        assertEquals(120, among(admin).count(120));
    }

    @Test
    void vanishedPlayersAreNotNamed() {
        assertEquals(List.of(player, ANONYMOUS), shown(List.of(player, admin, ANONYMOUS), admin));
    }

    @Test
    void asManyPlayersWithoutANameStayAsThereAreForVisitors() {
        assertEquals(List.of(player, ANONYMOUS), shown(List.of(player, ANONYMOUS), admin));
        assertEquals(List.of(player), shown(List.of(player, ANONYMOUS), admin, shy));
        assertEquals(List.of(ANONYMOUS, player), shown(List.of(ANONYMOUS, ANONYMOUS), admin));
    }

    /** Names that are missing for another reason are none of our business. */
    @Test
    void namesAreOnlyAddedForTheOnesTakenAway() {
        Online line = new Online(ANONYMOUS.id(), "discord.example.net", true);

        assertEquals(List.of(), shown(List.of(), admin));
        assertEquals(List.of(line), shown(List.of(line), admin));
        assertEquals(List.of(line, player), shown(List.of(line, admin), admin));
    }

    /** {@code player} and {@code admin} may be named, {@code shy} does not want to. */
    private VisiblePlayers among(Online... vanished) {
        Set<Online> hidden = Set.of(vanished);
        return VisiblePlayers.among(List.of(player, shy, admin), 0, id -> hidden.stream().anyMatch(one -> one.id().equals(id)));
    }

    private List<Online> shown(List<Online> names, Online... vanished) {
        List<Online> shown = new ArrayList<>(names);
        among(vanished).replaceHidden(shown, Online::id, Online::name, (name, id) -> new Online(id, name, true));
        return shown;
    }
}
