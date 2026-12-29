package dev.universaladmin.minimotd;

import dev.universaladmin.core.time.DurationParseException;
import dev.universaladmin.core.time.DurationParser;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * When maintenance should be over, as staff type it: a duration
 * ({@code 2h30m}), a time of day ({@code 18:30}), or that it is not known.
 *
 * @param at {@code null} if it is not known
 */
record EndTime(Instant at) {

    static final String UNKNOWN = "none";

    private static final Set<String> NOT_KNOWN = Set.of("", "-", UNKNOWN, "off", "unknown");
    private static final DateTimeFormatter TIME_OF_DAY = DateTimeFormatter.ofPattern("H:mm");

    /** Empty if {@code typed} makes no sense. */
    static Optional<EndTime> parse(String typed, Instant now, ZoneId zone) {
        String text = typed == null ? "" : typed.strip().toLowerCase(Locale.ROOT);
        if (NOT_KNOWN.contains(text)) {
            return Optional.of(new EndTime(null));
        }
        if (text.contains(":")) {
            return timeOfDay(text).map(time -> new EndTime(next(time, now.atZone(zone))));
        }
        try {
            return DurationParser.parse(text).map(duration -> new EndTime(now.plus(duration)));
        } catch (DurationParseException e) {
            return Optional.empty();
        }
    }

    private static Optional<LocalTime> timeOfDay(String text) {
        try {
            return Optional.of(LocalTime.parse(text, TIME_OF_DAY));
        } catch (DateTimeException e) {
            return Optional.empty();
        }
    }

    /** Today, or tomorrow if that time has passed. */
    private static Instant next(LocalTime time, ZonedDateTime now) {
        ZonedDateTime today = now.with(time);
        return (today.isAfter(now) ? today : now.plusDays(1).with(time)).toInstant();
    }
}
