package dev.universaladmin.minimotd;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.universaladmin.action.Actor;
import dev.universaladmin.action.Source;
import dev.universaladmin.audit.AuditEvent;
import dev.universaladmin.audit.AuditEventType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.logging.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MaintenanceNotesTest {

    private static final Instant START = Instant.parse("2026-12-29T12:00:00Z");
    private static final Instant END = START.plusSeconds(7200);

    @TempDir
    private Path folder;
    private Path file;
    private MaintenanceNotes notes;

    @BeforeEach
    void start() {
        file = folder.resolve("data").resolve("maintenance.yml");
        notes = started();
    }

    @Test
    void survivesARestart() {
        notes.change(info -> info.withReason("new world: \"part 2\"").withEnd(END));

        assertEquals(new MaintenanceInfo("new world: \"part 2\"", END), started().current());
    }

    @Test
    void isForgottenWhenTheMaintenanceIsOver() {
        notes.watch(() -> true, START.plusSeconds(1));
        notes.change(info -> info.withEnd(END));
        notes.watch(() -> true, START.plusSeconds(2));
        assertEquals(END, notes.current().end());

        notes.watch(() -> false, START.plusSeconds(3));

        assertEquals(MaintenanceInfo.NONE, notes.current());
        assertFalse(Files.exists(file));
    }

    @Test
    void waitsAfterAStartUntilItIsClearWhetherThereIsMaintenance() {
        notes.change(info -> info.withEnd(END));
        MaintenanceNotes again = started();

        again.watch(() -> false, START.plusSeconds(1));
        assertEquals(END, again.current().end(), "still loading");

        again.watch(() -> false, START.plus(MaintenanceNotes.PATIENCE).plusSeconds(1));
        assertEquals(MaintenanceInfo.NONE, again.current(), "it was switched off while the server was down");
    }

    @Test
    void aBrokenFileIsAsGoodAsNone() throws Exception {
        Files.createDirectories(file.getParent());
        Files.writeString(file, "maintenance:\n  end: tomorrow\n");

        assertEquals(MaintenanceInfo.NONE, started().current());
    }

    @Test
    void takesTheReasonFromUniversalAdminsAuditLog() {
        MiniMotdModule.follow(notes, () -> true, event("server.maintenance.enable", "new world", true));
        assertEquals("new world", notes.current().reason());

        MiniMotdModule.follow(notes, () -> true, event("server.maintenance.enable", null, true));
        assertEquals("new world", notes.current().reason(), "none given: UniversalAdmin keeps the last one");

        MiniMotdModule.follow(notes, () -> true, event("server.restart", "update", true));
        MiniMotdModule.follow(notes, () -> true, event("server.maintenance.network.enable", "other", false));
        assertEquals("new world", notes.current().reason());

        MiniMotdModule.follow(notes, () -> true, event("server.maintenance.network.enable", "", true));
        assertEquals(null, notes.current().reason());
        assertTrue(Files.notExists(file));
    }

    @Test
    void switchingItOffIsTheEndUnlessTheNetworkIsStillInMaintenance() {
        // Also right after a start, when nobody has seen it on yet.
        notes.change(info -> info.withEnd(END));

        MiniMotdModule.follow(notes, () -> true, event("server.maintenance.disable", null, true));
        assertEquals(END, notes.current().end());

        MiniMotdModule.follow(notes, () -> false, event("server.maintenance.disable", null, true));
        assertEquals(MaintenanceInfo.NONE, notes.current());
    }

    /** Off and on again within a second: when the news of the first arrive, there is maintenance already. */
    @Test
    void whatWasSaidAboutTheLastOneDoesNotHoldForTheNext() {
        MiniMotdModule.follow(notes, () -> true, event("server.maintenance.enable", "first", true));
        notes.change(info -> info.withEnd(END));
        notes.watch(() -> true, START.plusSeconds(1));

        MiniMotdModule.follow(notes, () -> true, event("server.maintenance.disable", null, true));
        MiniMotdModule.follow(notes, () -> true, event("server.maintenance.enable", null, true));
        assertEquals(MaintenanceInfo.NONE, notes.current());

        notes.change(info -> info.withEnd(END));
        MiniMotdModule.follow(notes, () -> true, event("server.maintenance.disable", null, true));
        MiniMotdModule.follow(notes, () -> true, event("server.maintenance.enable", "second", true));
        assertEquals(new MaintenanceInfo("second", null), notes.current());
    }

    @Test
    void theSameAlsoHoldsForOneFromBeforeARestart() {
        notes.change(info -> info.withReason("first").withEnd(END));
        MaintenanceNotes again = started();
        again.watch(() -> true, START.plusSeconds(1));
        assertEquals("first", again.current().reason());

        MiniMotdModule.follow(again, () -> true, event("server.maintenance.disable", null, true));
        MiniMotdModule.follow(again, () -> true, event("server.maintenance.enable", null, true));

        assertEquals(MaintenanceInfo.NONE, again.current());
    }

    @Test
    void whileThereIsMaintenanceAnyWayItStays() {
        MaintenanceInfo said = new MaintenanceInfo("first", END);
        MiniMotdModule.follow(notes, () -> true, event("server.maintenance.enable", "first", true));
        notes.change(info -> info.withEnd(END));

        // Switched on once more, then the network as well, then this server off and on again.
        MiniMotdModule.follow(notes, () -> true, event("server.maintenance.enable", null, true));
        assertEquals(said, notes.current());
        MiniMotdModule.follow(notes, () -> true, event("server.maintenance.network.enable", null, true));
        assertEquals(said, notes.current());
        MiniMotdModule.follow(notes, () -> true, event("server.maintenance.disable", null, true));
        MiniMotdModule.follow(notes, () -> true, event("server.maintenance.enable", null, true));
        assertEquals(said, notes.current());
    }

    /** Nothing tells about that here, it only shows. */
    @Test
    void theNetworkMayHaveBeenPutIntoMaintenanceOnAnotherServer() {
        notes.watch(() -> true, START.plusSeconds(1));
        notes.change(info -> info.withEnd(END));

        MiniMotdModule.follow(notes, () -> true, event("server.maintenance.enable", null, true));

        assertEquals(END, notes.current().end());
    }

    private MaintenanceNotes started() {
        MaintenanceNotes started = new MaintenanceNotes(file, new Now(), Logger.getAnonymousLogger(), START);
        started.load();
        return started;
    }

    private static AuditEvent event(String type, String reason, boolean success) {
        return AuditEvent.builder(AuditEventType.core(type), Actor.system("test"), Source.COMMAND, "test")
                .reason(reason).success(success).build();
    }
}
