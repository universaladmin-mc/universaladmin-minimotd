package dev.universaladmin.minimotd;

import com.destroystokyo.paper.event.server.PaperServerListPingEvent;
import com.destroystokyo.paper.event.server.PaperServerListPingEvent.ListedPlayerInfo;
import dev.universaladmin.settings.SettingsService;
import java.time.Instant;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import org.bukkit.Server;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Changes what the server answers to a server list, in two steps around
 * MiniMOTD, which does its work at the normal priority:
 *
 * <ol>
 *   <li>before it, vanished players are taken out of the count and the names -
 *       MiniMOTD works out its own count (fake players, "just x more") from
 *       what it finds there;
 *   <li>after it, the maintenance text replaces the one it has set.
 * </ol>
 *
 * Called on a network thread.
 */
final class ServerListListener implements Listener {

    /**
     * A protocol no client speaks. The client then shows the name of the
     * version where the player count is, and staff can still join.
     */
    static final int NO_CLIENTS_PROTOCOL = 1;

    private final Server server;
    private final SettingsService settings;
    private final Predicate<UUID> vanished;
    private final BooleanSupplier maintenance;
    private final MaintenanceText text;
    private final MaintenanceNotes notes;
    private final OwnIcon icon;

    ServerListListener(Server server, SettingsService settings, Predicate<UUID> vanished, BooleanSupplier maintenance,
            MaintenanceText text, MaintenanceNotes notes, OwnIcon icon) {
        this.server = server;
        this.settings = settings;
        this.vanished = vanished;
        this.maintenance = maintenance;
        this.text = text;
        this.notes = notes;
        this.icon = icon;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void leaveVanishedOut(PaperServerListPingEvent event) {
        if (!settings.get(MiniMotdSettings.HIDE_VANISHED)) {
            return;
        }
        VisiblePlayers players = VisiblePlayers.among(server.getOnlinePlayers().stream()
                .map(player -> new VisiblePlayers.Online(player.getUniqueId(), player.isAllowingServerListings()))
                .toList(), vanished);
        event.setNumPlayers(players.count(event.getNumPlayers()));
        players.keepIn(event.getListedPlayers(), ListedPlayerInfo::id);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void sayThereIsMaintenance(PaperServerListPingEvent event) {
        if (settings.get(MiniMotdSettings.HIDE_VANISHED)) {
            // Names another plugin has put in since.
            event.getListedPlayers().removeIf(player -> vanished.test(player.id()));
        }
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
