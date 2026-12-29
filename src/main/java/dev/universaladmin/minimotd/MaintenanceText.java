package dev.universaladmin.minimotd;

import dev.universaladmin.localization.ComponentMessages;
import dev.universaladmin.localization.LocaleScope;
import dev.universaladmin.localization.MessageKey;
import dev.universaladmin.localization.MessageService;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

/**
 * What the server list says during maintenance: the lines from the settings
 * (MiniMessage) with {@code <reason>}, {@code <end>} and {@code <remaining>}
 * filled in. Always in the server's language, also in a menu that is in
 * another one: nobody knows the language of somebody who has not joined yet.
 */
final class MaintenanceText {

    /**
     * The settings.
     *
     * @param line2WithEnd   the second line while the end is known; empty for {@code line2} then, too
     * @param insteadOfCount stands where the player count is; empty to leave the count
     */
    record Texts(String line1, String line2, String line2WithEnd, String insteadOfCount) {
    }

    private final MessageService messages;
    private final TimeWords words;

    MaintenanceText(MessageService messages, ZoneId zone) {
        this.messages = messages;
        this.words = new TimeWords(messages, zone);
    }

    /** Both lines, or empty if both are empty: whatever would be there anyway stays then. */
    Optional<Component> lines(Texts texts, MaintenanceInfo info, Instant now) {
        boolean endKnown = info.endAfter(now).isPresent();
        String second = endKnown && !texts.line2WithEnd().isBlank() ? texts.line2WithEnd() : texts.line2();
        if (texts.line1().isBlank() && second.isBlank()) {
            return Optional.empty();
        }
        // Line by line: a colour the first one does not close ends with it.
        return Optional.of(Component.textOfChildren(
                line(texts.line1(), info, now), Component.newline(), line(second, info, now)));
    }

    /** A plain text with colour codes: the client takes nothing else in this place. */
    Optional<String> insteadOfCount(Texts texts, MaintenanceInfo info, Instant now) {
        return texts.insteadOfCount().isBlank()
                ? Optional.empty()
                : Optional.of(LegacyComponentSerializer.legacySection().serialize(line(texts.insteadOfCount(), info, now)));
    }

    private Component line(String text, MaintenanceInfo info, Instant now) {
        return LocaleScope.call(null, () -> filledIn(text, info, now));
    }

    private Component filledIn(String text, MaintenanceInfo info, Instant now) {
        Optional<Instant> end = info.endAfter(now);
        return ComponentMessages.render(text
                .replace("<reason>", info.reason() == null ? word("minimotd.word.no-reason") : harmless(info.reason()))
                .replace("<end>", end.map(at -> words.moment(at, now)).orElseGet(() -> word("minimotd.word.no-end")))
                .replace("<remaining>", end.map(at -> words.remaining(Duration.between(now, at)))
                        .orElseGet(() -> word("minimotd.word.no-end"))));
    }

    private String word(String key) {
        return messages.get(MessageKey.of(key));
    }

    /** A reason is text somebody typed, not formatting, and stays on its line. */
    private static String harmless(String reason) {
        return MiniMessage.miniMessage().escapeTags(reason.replace("\u00a7", "").replaceAll("\\s+", " "));
    }
}
