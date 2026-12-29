package dev.universaladmin.minimotd;

import com.destroystokyo.paper.event.server.PaperServerListPingEvent;
import dev.universaladmin.settings.SettingsService;
import java.time.Instant;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Changes what the server answers to a server list, in two steps around
 * MiniMOTD, which does its work at the normal priority:
 *
 * <ol>
 *   <li>before it, the maintenance text that UniversalAdmin 2.5 and newer put
 *       in is taken out again: with this extension its settings say what is
 *       shown, whatever the version;
 *   <li>after it, the maintenance text replaces the one it has set.
 * </ol>
 *
 * Vanished players have been left out before that, by UniversalAdmin or by
 * {@link VanishedPlayers}: MiniMOTD works out its own count (fake players,
 * "just x more", the maximum) from the one it finds in the answer, and either
 * leaves the server's names there or clears them. It never touches the
 * version (2.2.5).
 *
 * <p>Called on a network thread, all steps of one answer on the same one.
 */
final class ServerListListener implements Listener {

    /**
     * A protocol no client speaks. The client then shows the name of the
     * version where the player count is, and staff can still join.
     */
    static final int NO_CLIENTS_PROTOCOL = 1;

    private final SettingsService settings;
    private final Predicate<UUID> hidden;
    private final BooleanSupplier maintenance;
    private final MaintenanceText text;
    private final MaintenanceNotes notes;
    private final OwnIcon icon;
    private final boolean universalAdminHasItsOwnText;
    /** The answer of this thread before UniversalAdmin has put its maintenance text in. */
    private final ThreadLocal<Usual> usual = new ThreadLocal<>();

    private record Usual(Component text, String version, int protocol) {
    }

    /**
     * @param hidden                      who may not be named in the server list
     * @param universalAdminHasItsOwnText it is version 2.5 or newer
     */
    ServerListListener(SettingsService settings, Predicate<UUID> hidden, BooleanSupplier maintenance,
            MaintenanceText text, MaintenanceNotes notes, OwnIcon icon, boolean universalAdminHasItsOwnText) {
        this.settings = settings;
        this.hidden = hidden;
        this.maintenance = maintenance;
        this.text = text;
        this.notes = notes;
        this.icon = icon;
        this.universalAdminHasItsOwnText = universalAdminHasItsOwnText;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void rememberTheUsual(PaperServerListPingEvent event) {
        if (universalAdminHasItsOwnText) {
            usual.set(new Usual(event.motd(), event.getVersion(), event.getProtocolVersion()));
        }
    }

    /** Right after UniversalAdmin, which starts before this extension and listens at the same priority. */
    @EventHandler(priority = EventPriority.LOW)
    public void takeOver(PaperServerListPingEvent event) {
        Usual before = usual.get();
        usual.remove();
        if (before != null && maintenance.getAsBoolean()) {
            event.motd(before.text());
            event.setVersion(before.version());
            event.setProtocolVersion(before.protocol());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void sayThereIsMaintenance(PaperServerListPingEvent event) {
        // Names another plugin has put in since.
        event.getListedPlayers().removeIf(player -> hidden.test(player.id()));
        if (!maintenance.getAsBoolean() || !settings.get(MiniMotdSettings.MAINTENANCE)) {
            return;
        }
        MaintenanceText.Texts texts = MiniMotdSettings.texts(settings);
        MaintenanceInfo info = notes.current();
        Instant now = Instant.now();
        text.lines(texts, info, now).ifPresent(event::motd);
        icon.current().ifPresent(event::setServerIcon);
        text.insteadOfCount(texts, info, now).ifPresent(instead -> {
            event.setVersion(instead);
            event.setProtocolVersion(NO_CLIENTS_PROTOCOL);
            event.getListedPlayers().clear();
        });
    }
}
