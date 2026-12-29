package dev.universaladmin.minimotd;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class EndTimeTest {

    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");
    /** 13:00 in Berlin. */
    private static final Instant NOW = Instant.parse("2026-12-29T12:00:00Z");

    @Test
    void aDurationCountsFromNow() {
        assertEquals("2026-12-29T14:30:00Z", at("2h30m"));
        assertEquals("2026-12-29T14:30:00Z", at(" 2H 30m "));
        assertEquals("2026-12-30T12:00:00Z", at("1d"));
    }

    @Test
    void aTimeOfDayIsTheNextOneOnTheServersClock() {
        assertEquals("2026-12-29T17:30:00Z", at("18:30"));
        assertEquals("2026-12-30T07:05:00Z", at("8:05"), "already over today");
        assertEquals("2026-12-30T12:00:00Z", at("13:00"), "right now is not later");
    }

    @Test
    void itCanBeUnknown() {
        for (String typed : List.of("", " ", "none", "None", "-", "off")) {
            assertEquals(Optional.of(new EndTime(null)), EndTime.parse(typed, NOW, BERLIN), typed);
        }
    }

    @Test
    void anythingElseIsAMistake() {
        for (String typed : List.of("soon", "25:00", "12:75", "18:30 Uhr", "0m", "-5m", "perm", "5", "99999999999999d")) {
            assertEquals(Optional.empty(), EndTime.parse(typed, NOW, BERLIN), typed);
        }
    }

    private static String at(String typed) {
        return EndTime.parse(typed, NOW, BERLIN).orElseThrow().at().toString();
    }
}
