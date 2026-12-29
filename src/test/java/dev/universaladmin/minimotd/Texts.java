package dev.universaladmin.minimotd;

import dev.universaladmin.localization.MessageBundles;
import dev.universaladmin.localization.MessageKey;
import dev.universaladmin.localization.MessageService;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.Map;
import java.util.Set;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.entity.Player;

/** The bundled texts of one language, as UniversalAdmin hands them out. */
record Texts(Map<String, String> texts) implements MessageService {

    static Texts in(String locale) {
        return new Texts(bundled(locale));
    }

    static Map<String, String> bundled(String locale) {
        try (var in = Texts.class.getResourceAsStream("/lang/" + locale + ".yml")) {
            return MessageBundles.read(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InvalidConfigurationException e) {
            throw new AssertionError(locale + ".yml is broken", e);
        }
    }

    @Override
    public String get(MessageKey key, Object... args) {
        String text = texts.get(key.value());
        if (text == null) {
            throw new AssertionError("No text " + key.value());
        }
        return args.length == 0 ? text : MessageFormat.format(text, args);
    }

    @Override
    public String get(String locale, MessageKey key, Object... args) {
        return get(key, args);
    }

    @Override
    public boolean has(MessageKey key) {
        return texts.containsKey(key.value());
    }

    @Override
    public String localeOf(Player player) {
        return "en_US";
    }

    @Override
    public Set<String> availableLocales() {
        return Set.of("en_US", "de_DE");
    }
}
