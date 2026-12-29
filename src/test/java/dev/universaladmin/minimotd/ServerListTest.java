package dev.universaladmin.minimotd;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class ServerListTest {

    @Test
    void onlyWhoSeesVanishedPlayersLearnsHowManyThereAre() {
        ServerList list = new ServerList(null, null, () -> 2, null, null, null, null, null, null, false);

        assertEquals(OptionalInt.of(2), list.vanishedOnlineFor(node -> node.value().equals("universaladmin.bypass.vanish")));
        assertEquals(OptionalInt.empty(), list.vanishedOnlineFor(node -> node.value().startsWith("universaladmin.minimotd.")));
    }
}
