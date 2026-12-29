package dev.universaladmin.minimotd;

import com.destroystokyo.paper.event.server.PaperServerListPingEvent;
import com.destroystokyo.paper.event.server.PaperServerListPingEvent.ListedPlayerInfo;
import dev.universaladmin.settings.SettingsService;
import java.time.Instant;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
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
 * UniversalAdmin 2.5 and newer do the first themselves, and before MiniMOTD
 * they put in a maintenance text of their own. That one is taken out again:
 * with this extension its settings say what is shown, whatever the version.
 *
 * <p>Called on a network thread, all steps of one answer on the same one.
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
    private final boolean universalAdminDoesItToo;
    /** The answer of this thread before UniversalAdmin has put its maintenance text in. */
    private final ThreadLocal<Usual> usual = new ThreadLocal<>();

    private record Usual(Component text, String version, int protocol) {
    }

    /** @param universalAdminDoesItToo it is version 2.5 or newer */
    ServerListListener(Server server, SettingsService settings, Predicate<UUID> vanished, BooleanSupplier maintenance,
            MaintenanceText text, MaintenanceNotes notes, OwnIcon icon, boolean universalAdminDoesItToo) {
        this.server = server;
        this.settings = settings;
        this.vanished = vanished;
        this.maintenance = maintenance;
        this.text = text;
        this.notes = notes;
        this.icon = icon;
        this.universalAdminDoesItToo = universalAdminDoesItToo;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void leaveVanishedOut(PaperServerListPingEvent event) {
        if (universalAdminDoesItToo) {
            usual.set(new Usual(event.motd(), event.getVersion(), event.getProtocolVersion()));
            return;
        }
        if (event.shouldHidePlayers()) {
            return;
        }
        VisiblePlayers players = VisiblePlayers.among(server.getOnlinePlayers().stream()
                .map(player -> new VisiblePlayers.Online(player.getUniqueId(), player.isAllowingServerListings()))
                .toList(), vanished);
        event.setNumPlayers(players.count(event.getNumPlayers()));
        players.keepIn(event.getListedPlayers(), ListedPlayerInfo::id);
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
        event.getListedPlayers().removeIf(player -> vanished.test(player.id()));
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
