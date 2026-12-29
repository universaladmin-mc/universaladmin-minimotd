package dev.universaladmin.minimotd;

import dev.universaladmin.settings.SettingsService;
import java.time.Instant;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import net.kyori.adventure.text.Component;

/**
 * All there is to show about this server's entry in the server list - what
 * the menu page and the command draw from.
 *
 * @param behindProxy players connect through a proxy: they see the proxy's entry instead
 */
record ServerList(SettingsService settings, BooleanSupplier maintenance, IntSupplier vanishedOnline, MaintenanceNotes notes,
        MaintenanceText text, TimeWords words, OwnEntry entry, OwnIcon icon, MiniMotd miniMotd, boolean behindProxy) {

    /** The lines visitors would see if there were maintenance now. */
    Optional<Component> maintenanceLines() {
        return text.lines(MiniMotdSettings.texts(settings), notes.current(), Instant.now());
    }

    Optional<String> insteadOfCount() {
        return text.insteadOfCount(MiniMotdSettings.texts(settings), notes.current(), Instant.now());
    }
}
