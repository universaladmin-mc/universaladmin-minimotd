package dev.universaladmin.minimotd;

import java.time.Instant;
import java.util.Optional;

/**
 * What is known about the maintenance that is going on, beyond the fact.
 *
 * @param reason as given when it was switched on, {@code null} if unknown
 * @param end    when it should be over, {@code null} if nobody has said
 */
record MaintenanceInfo(String reason, Instant end) {

    static final MaintenanceInfo NONE = new MaintenanceInfo(null, null);

    MaintenanceInfo {
        reason = reason == null || reason.isBlank() ? null : reason.strip();
    }

    MaintenanceInfo withReason(String newReason) {
        return new MaintenanceInfo(newReason, end);
    }

    MaintenanceInfo withEnd(Instant newEnd) {
        return new MaintenanceInfo(reason, newEnd);
    }

    /** The end, unless it has passed: maintenance that takes longer than announced ends at an unknown time again. */
    Optional<Instant> endAfter(Instant now) {
        return Optional.ofNullable(end).filter(announced -> announced.isAfter(now));
    }
}
