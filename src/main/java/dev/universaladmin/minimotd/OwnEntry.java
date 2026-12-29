package dev.universaladmin.minimotd;

import dev.universaladmin.scheduler.TaskScheduler;
import java.time.Duration;
import java.time.Instant;
import java.util.function.Supplier;

/**
 * This server's entry in the server list as it is now, for the menu: asked
 * for only while somebody looks at it, and every two seconds at most.
 */
final class OwnEntry {

    static final Duration FRESH = Duration.ofSeconds(2);
    /** Older than this it is from somebody who looked earlier, and says nothing about now. */
    static final Duration WORTHLESS = Duration.ofSeconds(10);

    interface Ping {
        ListEntry ask() throws Exception;
    }

    /** @param entry {@code null} if the server did not answer; {@code problem} says why then */
    record Answer(ListEntry entry, String problem) {
    }

    private final Ping ping;
    private final TaskScheduler scheduler;
    private final Supplier<Instant> clock;

    private Answer latest;
    private Instant answeredAt = Instant.EPOCH;
    private Instant askedAt = Instant.EPOCH;
    private boolean asking;

    OwnEntry(Ping ping, TaskScheduler scheduler, Supplier<Instant> clock) {
        this.ping = ping;
        this.scheduler = scheduler;
        this.clock = clock;
    }

    /** The last answer, {@code null} while there is none yet. Asks again if it is not quite new any more. */
    synchronized Answer latest() {
        Instant now = clock.get();
        if (answeredAt.plus(WORTHLESS).isBefore(now)) {
            latest = null;
        }
        if (!asking && !askedAt.plus(FRESH).isAfter(now)) {
            asking = true;
            askedAt = now;
            scheduler.runAsync(this::ask);
        }
        return latest;
    }

    /** Something has changed: the next look asks again. */
    synchronized void outdated() {
        askedAt = Instant.EPOCH;
    }

    private void ask() {
        Answer answer;
        try {
            answer = new Answer(ping.ask(), null);
        } catch (Exception e) {
            answer = new Answer(null, String.valueOf(e.getMessage()));
        }
        synchronized (this) {
            latest = answer;
            answeredAt = clock.get();
            asking = false;
        }
    }
}
