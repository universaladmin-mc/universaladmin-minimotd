package dev.universaladmin.minimotd;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class MaintenanceTextTest {

    private static final Instant NOW = Instant.parse("2026-12-29T12:00:00Z");
    private static final MaintenanceInfo NOTHING = MaintenanceInfo.NONE;

    private final MaintenanceText text = new MaintenanceText(Texts.in("en_US"), ZoneId.of("Europe/Berlin"));

    @Test
    void theSecondLineIsAnotherOneWhileTheEndIsKnown() {
        MaintenanceText.Texts texts = new MaintenanceText.Texts("<gold>Work", "Soon", "Back in <remaining>, at <end>", "");

        assertEquals("Work\nSoon", plain(texts, NOTHING));
        assertEquals("Work\nBack in 2 h 5 min, at 15:05", plain(texts, NOTHING.withEnd(NOW.plusSeconds(2 * 3600 + 5 * 60))));
        assertEquals("Work\nSoon", plain(texts, NOTHING.withEnd(NOW)), "it takes longer than announced");
    }

    @Test
    void withoutASecondLineForThatTheOtherOneStays() {
        MaintenanceText.Texts texts = new MaintenanceText.Texts("Work", "Back: <end>", "", "");

        assertEquals("Work\nBack: not known yet", plain(texts, NOTHING));
        assertEquals("Work\nBack: 2026-12-30, 13:00", plain(texts, NOTHING.withEnd(NOW.plusSeconds(86400))));
    }

    @Test
    void theReasonIsShownAsItWasTyped() {
        MaintenanceText.Texts texts = new MaintenanceText.Texts("<reason>", "", "", "");

        assertEquals("we are working on the server\n", plain(texts, NOTHING));
        assertEquals("<red>new</red> world\\\n", plain(texts, NOTHING.withReason("<red>new</red>\nworld\\")));
        assertEquals("cplain\n", plain(texts, NOTHING.withReason("\u00a7cplain")));
    }

    @Test
    void aColourEndsWithItsLine() {
        Component lines = text.lines(new MaintenanceText.Texts("<red>One", "Two", "", ""), NOTHING, NOW).orElseThrow();

        var split = TextLines.of(lines);
        assertEquals(NamedTextColor.RED, split.get(0).children().getFirst().color());
        assertEquals(null, split.get(1).children().getFirst().color());
    }

    @Test
    void withoutAnyTextTheUsualOneStays() {
        MaintenanceText.Texts empty = new MaintenanceText.Texts("", " ", "", "");

        assertEquals(Optional.empty(), text.lines(empty, NOTHING, NOW));
        assertEquals(Optional.empty(), text.insteadOfCount(empty, NOTHING, NOW));
    }

    @Test
    void whatStandsInPlaceOfTheCountHasColourCodes() {
        assertEquals(Optional.of("\u00a7cMaintenance"),
                text.insteadOfCount(new MaintenanceText.Texts("", "", "", "<red>Maintenance"), NOTHING, NOW));
    }

    /** The game refuses the whole answer for some of them, and the server looks as if it was off. */
    @Test
    void whatCannotBeClickedInAServerListIsLeftOut() {
        for (String tag : List.of("<click:open_file:/etc/passwd>", "<click:change_page:2>",
                "<click:open_url:'https://example.net'>", "<hover:show_item:nonsense_item:1>", "<hover:show_text:Hello>", "<insert:abc>",
                "<head:ANameThatIsTooLong>", "<lang:block.minecraft.stone:'<hover:show_item:nonsense_item:1>1'>")) {
            Component lines = text.lines(new MaintenanceText.Texts("<gold>" + tag + "New world", "<red>" + tag + "Soon", "", ""),
                    NOTHING, NOW).orElseThrow();

            String sent = GsonComponentSerializer.gson().serialize(lines);
            assertTrue(sent.contains("New world") && sent.contains("Soon") && sent.contains("gold") && sent.contains("red"), sent);
            for (String refused : List.of("click", "hover", "insert", "\"ANameThatIsTooLong\"")) {
                assertFalse(sent.contains(refused), sent);
            }
        }
        assertTrue(GsonComponentSerializer.gson().serialize(text.lines(new MaintenanceText.Texts("<head:Notch>", "", "", ""),
                NOTHING, NOW).orElseThrow()).contains("Notch"));
    }

    /** The game sends no more than 32,767 characters, the server's icon among them. */
    @Test
    void aTextThatIsTooLongForTheAnswerIsCut() {
        for (String long1 : List.of("x".repeat(40_000), "\u2764".repeat(40_000), "\"<&".repeat(5_000),
                "<gradient:red:blue><bold>" + "ab".repeat(700))) {
            MaintenanceText.Texts texts = new MaintenanceText.Texts(long1, long1, "", long1);

            Component lines = text.lines(texts, NOTHING, NOW).orElseThrow();
            String instead = text.insteadOfCount(texts, NOTHING, NOW).orElseThrow();
            int length = new Gson().toJson(GsonComponentSerializer.gson().serializeToTree(lines)).length() + new Gson().toJson(instead).length();
            assertTrue(length <= 10_000, length + " characters for " + long1.substring(0, 30));
            assertEquals(2, plain(texts, NOTHING).split("\n").length);
        }
        assertEquals(NamedTextColor.RED, TextLines.of(text.lines(new MaintenanceText.Texts("<gradient:red:blue>" + "ab".repeat(60), "", "", ""),
                NOTHING, NOW).orElseThrow()).getFirst().children().getFirst().color(), "this one fits");
    }

    @Test
    void theBundledTextsWorkInBothLanguages() {
        for (String language : new String[] {"en_US", "de_DE"}) {
            Texts bundled = Texts.in(language);
            MaintenanceText shown = new MaintenanceText(bundled, ZoneId.of("Europe/Berlin"));
            MaintenanceText.Texts texts = new MaintenanceText.Texts(bundled.texts().get("minimotd.default.line-1"),
                    bundled.texts().get("minimotd.default.line-2"), bundled.texts().get("minimotd.default.line-2-with-end"),
                    bundled.texts().get("minimotd.default.instead-of-player-count"));
            String lines = PlainTextComponentSerializer.plainText().serialize(
                    shown.lines(texts, NOTHING.withEnd(NOW.plusSeconds(1800)), NOW).orElseThrow());
            assertEquals(language.equals("en_US") ? "Maintenance\nBack in about 30 min" : "Wartungsarbeiten\nZurück in etwa 30 Min.", lines);
        }
    }

    private String plain(MaintenanceText.Texts texts, MaintenanceInfo info) {
        return PlainTextComponentSerializer.plainText().serialize(text.lines(texts, info, NOW).orElseThrow());
    }
}
