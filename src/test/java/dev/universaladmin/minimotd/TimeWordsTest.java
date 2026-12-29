package dev.universaladmin.minimotd;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TimeWordsTest {

    private static final Instant NOW = Instant.parse("2026-12-29T12:00:00Z");

    private final TimeWords words = new TimeWords(Texts.in("en_US"), ZoneId.of("Europe/Berlin"));

    @Test
    void roundsUpToWholeMinutes() {
        assertEquals("1 min", words.remaining(Duration.ofSeconds(1)));
        assertEquals("5 min", words.remaining(Duration.ofMinutes(5)));
        assertEquals("6 min", words.remaining(Duration.ofSeconds(301)));
        assertEquals("1 h", words.remaining(Duration.ofSeconds(3599)));
    }

    @Test
    void saysHoursAndDays() {
        assertEquals("2 h", words.remaining(Duration.ofHours(2)));
        assertEquals("2 h 10 min", words.remaining(Duration.ofMinutes(130)));
        assertEquals("1 d", words.remaining(Duration.ofHours(24)));
        assertEquals("1 d 3 h", words.remaining(Duration.ofMinutes(26 * 60 + 1)));
        assertEquals("1200 d", words.remaining(Duration.ofDays(1200)), "without a thousands separator");
    }

    @Test
    void theDateIsOnlyThereIfItIsNotToday() {
        assertEquals("23:59", words.moment(Instant.parse("2026-12-29T22:59:00Z"), NOW));
        assertEquals("2026-12-30, 00:00", words.moment(Instant.parse("2026-12-29T23:00:00Z"), NOW));
    }

    @Test
    void aBrokenPatternInTheLanguageFileDoesNotEmptyTheServerList() {
        Map<String, String> changed = new HashMap<>(Texts.bundled("en_US"));
        changed.put("minimotd.time.clock", "clock HH:mm");

        assertEquals("2026-12-29 14:00", new TimeWords(new Texts(changed), ZoneId.of("Europe/Berlin"))
                .moment(NOW.plusSeconds(3600), NOW));
    }
}
