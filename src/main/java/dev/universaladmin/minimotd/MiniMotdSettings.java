package dev.universaladmin.minimotd;

import dev.universaladmin.localization.MessageKey;
import dev.universaladmin.localization.MessageService;
import dev.universaladmin.settings.SettingDefinition;
import dev.universaladmin.settings.SettingKey;
import dev.universaladmin.settings.SettingTypes;
import dev.universaladmin.settings.SettingsService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The settings, in UniversalAdmin's {@code config.yml} and settings menu. */
final class MiniMotdSettings {

    static final SettingKey<Boolean> MAINTENANCE = key("minimotd.maintenance.show");
    static final SettingKey<String> LINE_1 = key("minimotd.maintenance.line-1");
    static final SettingKey<String> LINE_2 = key("minimotd.maintenance.line-2");
    static final SettingKey<String> LINE_2_WITH_END = key("minimotd.maintenance.line-2-with-end");
    static final SettingKey<String> INSTEAD_OF_COUNT = key("minimotd.maintenance.instead-of-player-count");
    static final SettingKey<Boolean> HIDE_VANISHED = key("minimotd.hide-vanished");

    static final List<SettingKey<?>> ALL =
            List.of(MAINTENANCE, LINE_1, LINE_2, LINE_2_WITH_END, INSTEAD_OF_COUNT, HIDE_VANISHED);

    private MiniMotdSettings() {
    }

    private static <T> SettingKey<T> key(String path) {
        return SettingKey.of("minimotd", path);
    }

    /** The texts start in the server's language: visitors read them before anybody has set them up. */
    static List<SettingDefinition<?>> definitions(MessageService messages) {
        return List.of(
                SettingDefinition.builder(MAINTENANCE, SettingTypes.BOOLEAN, true)
                        .description("The server list shows the maintenance text for as long as maintenance is on.")
                        .build(),
                text(LINE_1, messages, "line-1", "The first line during maintenance (MiniMessage). <reason>, <end> and "
                        + "<remaining> are filled in."),
                text(LINE_2, messages, "line-2", "The second line during maintenance (MiniMessage)."),
                text(LINE_2_WITH_END, messages, "line-2-with-end", "The second line while the expected end is known. "
                        + "Empty: always the other one."),
                text(INSTEAD_OF_COUNT, messages, "instead-of-player-count", "Stands where the player count is during "
                        + "maintenance. Empty: the player count stays."),
                SettingDefinition.builder(HIDE_VANISHED, SettingTypes.BOOLEAN, true)
                        .description("Vanished players are neither counted nor listed by name in the server list.")
                        .build());
    }

    private static SettingDefinition<String> text(SettingKey<String> key, MessageService messages, String name, String description) {
        return SettingDefinition.builder(key, SettingTypes.STRING, messages.get(MessageKey.of("minimotd.default." + name)))
                .description(description)
                .build();
    }

    static MaintenanceText.Texts texts(SettingsService settings) {
        return new MaintenanceText.Texts(settings.get(LINE_1), settings.get(LINE_2), settings.get(LINE_2_WITH_END),
                settings.get(INSTEAD_OF_COUNT));
    }

    /** By config path, in the order of the menu. */
    static Map<String, String> values(MaintenanceText.Texts texts) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put(LINE_1.configPath(), texts.line1());
        values.put(LINE_2.configPath(), texts.line2());
        values.put(LINE_2_WITH_END.configPath(), texts.line2WithEnd());
        values.put(INSTEAD_OF_COUNT.configPath(), texts.insteadOfCount());
        return values;
    }
}
