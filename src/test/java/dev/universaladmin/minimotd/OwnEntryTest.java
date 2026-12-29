package dev.universaladmin.minimotd;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OwnEntryTest {

    private int asked;
    private Instant now = Instant.parse("2026-12-29T12:00:00Z");
    private boolean answers = true;
    private boolean onlyForProxies;
    private final OwnEntry entry = new OwnEntry(() -> {
        asked++;
        if (!answers) {
            throw new IOException("timed out");
        }
        return new ListEntry(Component.empty(), "", 774, asked, 20, List.of(), false);
    }, () -> onlyForProxies, new Now(), () -> now);

    @Test
    void asksOnlyIfTheLastAnswerIsNotNewAnyMore() {
        assertEquals(1, entry.latest().entry().online());
        now = now.plusSeconds(1);
        assertEquals(1, entry.latest().entry().online());
        now = now.plus(OwnEntry.FRESH);
        assertEquals(2, entry.latest().entry().online());
    }

    @Test
    void asksAgainAfterAChange() {
        entry.latest();
        entry.outdated();
        assertEquals(2, entry.latest().entry().online());
    }

    @Test
    void doesNotShowWhatWasThereWhenSomebodyLookedLongAgo() {
        Queue<Runnable> waiting = new ArrayDeque<>();
        OwnEntry slow = new OwnEntry(() -> new ListEntry(Component.empty(), "", 774, ++asked, 20, List.of(), false), () -> false, new Now() {
            @Override
            public CompletableFuture<Void> runAsync(Runnable task) {
                waiting.add(task);
                return null;
            }
        }, () -> now);
        assertNull(slow.latest());
        waiting.remove().run();
        assertEquals(1, slow.latest().entry().online());

        now = now.plusSeconds(3600);

        assertNull(slow.latest());
        waiting.remove().run();
        assertEquals(2, slow.latest().entry().online());
    }

    @Test
    void saysWhyThereIsNoAnswer() {
        answers = false;

        assertNull(entry.latest().entry());
        assertEquals("timed out", entry.latest().problem());
        assertFalse(entry.latest().onlyForProxies());
    }

    /** With "proxy-protocol: true" nobody gets an answer but a proxy that speaks it - nothing is wrong then. */
    @Test
    void saysIfItOnlyTalksToAProxy() {
        answers = false;
        onlyForProxies = true;

        assertTrue(entry.latest().onlyForProxies());
    }

    @Test
    void paperSaysWhetherItOnlyTalksToAProxy(@TempDir Path folder) throws IOException {
        Path file = folder.resolve("paper-global.yml");
        assertFalse(PaperFile.onlyForProxies(file), "no file");

        Files.writeString(file, "proxies:\n  bungee-cord:\n    online-mode: true\n  proxy-protocol: true\n");
        assertTrue(PaperFile.onlyForProxies(file));
        Files.writeString(file, "proxies:\n  proxy-protocol: false\n");
        assertFalse(PaperFile.onlyForProxies(file));
        Files.writeString(file, "proxies: [\n");
        assertFalse(PaperFile.onlyForProxies(file), "broken");
    }
}
