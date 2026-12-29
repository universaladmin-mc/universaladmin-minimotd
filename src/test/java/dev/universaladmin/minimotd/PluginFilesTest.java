package dev.universaladmin.minimotd;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.universaladmin.action.ActionId;
import dev.universaladmin.settings.SettingKey;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class PluginFilesTest {

    private final Map<String, String> english = Texts.bundled("en_US");
    private final Map<String, String> german = Texts.bundled("de_DE");

    @Test
    void bothLanguagesHaveTheSameTextsWithTheSamePlaceholders() {
        assertEquals(new TreeSet<>(english.keySet()), new TreeSet<>(german.keySet()));
        Pattern placeholder = Pattern.compile("\\{\\d}|<reason>|<end>|<remaining>");
        english.forEach((key, text) -> assertEquals(
                placeholder.matcher(text).results().map(found -> found.group()).sorted().toList(),
                placeholder.matcher(german.get(key)).results().map(found -> found.group()).sorted().toList(), key));
    }

    @Test
    void everySettingHasANameAndADescription() {
        for (SettingKey<?> key : MiniMotdSettings.ALL) {
            assertTrue(english.containsKey("settings.entry." + key.configPath() + ".name"), key.configPath());
            assertTrue(english.containsKey("settings.entry." + key.configPath() + ".description"), key.configPath());
        }
    }

    @Test
    void everyActionHasASentenceForTheAuditLog() {
        for (ActionId action : List.of(MiniMotdActions.SHOW_MAINTENANCE, MiniMotdActions.SET_TEXTS, MiniMotdActions.SET_END,
                MiniMotdActions.HIDE_VANISHED, MiniMotdActions.RELOAD)) {
            String entry = "audit.entry.minimotd." + action.key().name().replace('.', '-');
            assertTrue(english.containsKey(entry + ".title"), entry);
            assertTrue(english.containsKey(entry + ".text"), entry);
        }
    }

    /** Keys put together from parts are not found here - they are all of the kind "….on" and "….off". */
    @Test
    void everyTextTheCodeNamesExists() throws Exception {
        Pattern named = Pattern.compile("\"(minimotd\\.(?:gui|result|error|word|time|command)\\.[a-z0-9.-]*[a-z0-9])\"");
        try (Stream<Path> sources = Files.walk(Path.of("src/main/java"))) {
            for (Path source : sources.filter(file -> file.toString().endsWith(".java")).toList()) {
                named.matcher(Files.readString(source)).results().map(found -> found.group(1))
                        .forEach(key -> assertTrue(english.containsKey(key), key + " in " + source.getFileName()));
            }
        }
        for (String state : List.of("on", "off")) {
            for (String key : List.of("minimotd.gui.maintenance.", "minimotd.gui.vanished.", "minimotd.audit.",
                    "minimotd.result.maintenance-", "minimotd.result.vanished-")) {
                assertTrue(english.containsKey(key + state), key + state);
            }
        }
    }

    @Test
    void comparesVersions() {
        assertTrue(ApiVersion.compare("1.10.0", "2.0") < 0);
        assertEquals(0, ApiVersion.compare("2.0.0", "2.0"));
        assertTrue(ApiVersion.compare("2.4.0-SNAPSHOT", "2.0") > 0);
        assertTrue(ApiVersion.compare("2.10", "2.9") > 0);
    }
}
