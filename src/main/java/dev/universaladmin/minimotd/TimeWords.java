package dev.universaladmin.minimotd;

import dev.universaladmin.localization.MessageKey;
import dev.universaladmin.localization.MessageService;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/** Times in words, from the language files. */
final class TimeWords {

    private static final long HOUR = 60;
    private static final long DAY = 24 * HOUR;

    private final MessageService messages;
    private final ZoneId zone;

    TimeWords(MessageService messages, ZoneId zone) {
        this.messages = messages;
        this.zone = zone;
    }

    ZoneId zone() {
        return zone;
    }

    /** "2 h 10 min" - rounded up, so it never says that there are 0 minutes left. */
    String remaining(Duration left) {
        long minutes = Math.max(1, Math.ceilDiv(left.toSeconds(), 60L));
        if (minutes < HOUR) {
            return text("minimotd.time.minutes", minutes);
        }
        if (minutes < DAY) {
            return minutes % HOUR == 0
                    ? text("minimotd.time.hours", minutes / HOUR)
                    : text("minimotd.time.hours-minutes", minutes / HOUR, minutes % HOUR);
        }
        long hours = Math.ceilDiv(minutes, HOUR);
        return hours % 24 == 0
                ? text("minimotd.time.days", hours / 24)
                : text("minimotd.time.days-hours", hours / 24, hours % 24);
    }

    /** "18:30", with the date if it is not today. */
    String moment(Instant moment, Instant now) {
        ZonedDateTime at = moment.atZone(zone);
        boolean today = at.toLocalDate().equals(now.atZone(zone).toLocalDate());
        return format(at, today ? "minimotd.time.clock" : "minimotd.time.date");
    }

    /** The same, always with the date. */
    String date(Instant moment) {
        return format(moment.atZone(zone), "minimotd.time.date");
    }

    private String format(ZonedDateTime at, String pattern) {
        try {
            return DateTimeFormatter.ofPattern(text(pattern)).format(at);
        } catch (IllegalArgumentException changedByHand) {
            return DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(at);
        }
    }

    /** Numbers go in as text, or they would get thousands separators. */
    private String text(String key, long... numbers) {
        Object[] arguments = new Object[numbers.length];
        for (int i = 0; i < numbers.length; i++) {
            arguments[i] = Long.toString(numbers[i]);
        }
        return messages.get(MessageKey.of(key), arguments);
    }
}
