package dev.universaladmin.minimotd;

import dev.universaladmin.permission.PermissionNode;
import dev.universaladmin.settings.SettingsService;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;

/**
 * All there is to show about this server's entry in the server list - what
 * the menu page and the command draw from.
 *
 * @param behindProxy players connect through a proxy: they see the proxy's entry instead
 */
record ServerList(SettingsService settings, BooleanSupplier maintenance, IntSupplier vanishedOnline, MaintenanceNotes notes,
        MaintenanceText text, TimeWords words, OwnEntry entry, OwnIcon icon, MiniMotd miniMotd, boolean behindProxy) {

    /** UniversalAdmin's own. */
    private static final PermissionNode SEES_VANISHED = PermissionNode.of("universaladmin.bypass.vanish");

    /** The lines visitors would see if there were maintenance now. */
    Optional<Component> maintenanceLines() {
        return text.lines(MiniMotdSettings.texts(settings), notes.current(), Instant.now());
    }

    /** How many players are vanished, for whoever sees them anyway: UniversalAdmin keeps it from everybody else. */
    OptionalInt vanishedOnlineFor(Predicate<PermissionNode> permitted) {
        return permitted.test(SEES_VANISHED) ? OptionalInt.of(vanishedOnline.getAsInt()) : OptionalInt.empty();
    }

    Optional<String> insteadOfCount() {
        return text.insteadOfCount(MiniMotdSettings.texts(settings), notes.current(), Instant.now());
    }
}
