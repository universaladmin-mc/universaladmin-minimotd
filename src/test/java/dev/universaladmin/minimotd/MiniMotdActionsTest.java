package dev.universaladmin.minimotd;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import dev.universaladmin.action.ActionResult;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MiniMotdActionsTest {

    private static final Instant NOW = Instant.parse("2026-12-29T12:00:00Z");

    @TempDir
    private Path folder;
    private boolean maintenance = true;

    @Test
    void theEndIsOnlyTakenDuringMaintenance() {
        MaintenanceNotes notes = new MaintenanceNotes(folder.resolve("maintenance.yml"), new Now(), Logger.getAnonymousLogger(), NOW);
        Clock clock = Clock.fixed(NOW, ZoneId.of("Europe/Berlin"));
        var setEnd = new MiniMotdActions.SetEnd(notes, () -> maintenance, new TimeWords(Texts.in("en_US"), clock.getZone()), clock);

        assertEquals(List.of("15:00", "2 h"),
                assertInstanceOf(ActionResult.Success.class, setEnd.execute(null, "2h").join()).messageArgs());
        assertEquals(NOW.plusSeconds(7200), notes.current().end());

        assertFailure("minimotd.error.end", setEnd.execute(null, "soon").join());
        assertEquals(NOW.plusSeconds(7200), notes.current().end());

        assertInstanceOf(ActionResult.Success.class, setEnd.execute(null, "none").join());
        assertEquals(null, notes.current().end());

        maintenance = false;
        assertFailure("minimotd.error.no-maintenance", setEnd.execute(null, "2h").join());
    }

    @Test
    void whatMiniMotdSaysDecidesWhetherTheReloadWorked() {
        assertInstanceOf(ActionResult.Success.class,
                MiniMotdActions.result(List.of("[MiniMOTD] Reloading configuration...", "[MiniMOTD] Done reloading configuration.")));
        assertFailure("minimotd.error.reload",
                MiniMotdActions.result(List.of("[MiniMOTD] Failed to reload MiniMOTD. Ensure there are no errors in your config files.")));
        assertFailure("minimotd.error.reload", MiniMotdActions.result(List.of()));
    }

    private static void assertFailure(String key, ActionResult<?> result) {
        assertEquals(key, assertInstanceOf(ActionResult.Failure.class, result).messageKey().value());
    }
}
