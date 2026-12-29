package dev.universaladmin.minimotd;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Server;
import org.bukkit.command.CommandException;
import org.bukkit.plugin.Plugin;

/**
 * The plugin MiniMOTD, as far as it can be talked to: it has no API for other
 * plugins, only its command.
 */
final class MiniMotd {

    private static final String NAME = "MiniMOTD";
    private static final String RELOAD = "minimotd reload";

    private final Server server;

    MiniMotd(Server server) {
        this.server = server;
    }

    /** Its version, or empty if it is not running. */
    Optional<String> version() {
        Plugin plugin = server.getPluginManager().getPlugin(NAME);
        return plugin == null || !plugin.isEnabled() ? Optional.empty() : Optional.of(plugin.getPluginMeta().getVersion());
    }

    /**
     * Makes it read its files again. It keeps what it has if one of them has
     * a mistake. Main thread only.
     *
     * @return what it said, line by line
     */
    List<String> reload() {
        List<String> said = new ArrayList<>();
        try {
            server.dispatchCommand(
                    server.createCommandSender(line -> said.add(PlainTextComponentSerializer.plainText().serialize(line))), RELOAD);
        } catch (CommandException e) {
            said.add("Failed: " + e.getMessage());
        }
        return said;
    }
}
