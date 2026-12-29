package dev.universaladmin.minimotd;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/** What is in Paper's own configuration and cannot be asked for otherwise. */
final class PaperFile {

    private PaperFile() {
    }

    /**
     * Whether the server only talks to a proxy that speaks the PROXY protocol,
     * and nobody else gets an answer. Reads the file.
     */
    static boolean onlyForProxies(Path file) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(Files.readString(file));
        } catch (IOException | InvalidConfigurationException e) {
            return false;
        }
        return yaml.getBoolean("proxies.proxy-protocol");
    }
}
