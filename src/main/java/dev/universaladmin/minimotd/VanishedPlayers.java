package dev.universaladmin.minimotd;

import com.destroystokyo.paper.event.server.PaperServerListPingEvent;
import com.destroystokyo.paper.event.server.PaperServerListPingEvent.ListedPlayerInfo;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.bukkit.Server;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Leaves vanished players out of what the server answers to a server list,
 * the count as well as the names - with UniversalAdmin 2.0 to 2.4, newer ones
 * do it themselves. Before MiniMOTD, which starts from what it finds there.
 *
 * <p>The question comes in on a network thread.
 */
final class VanishedPlayers implements Listener {

    /** The server draws up the names every five seconds: for that long it still names players who have left. */
    private static final long NAMED_AFTER_LEAVING = Duration.ofSeconds(10).toNanos();
    /** More than an answer takes: the server has counted already when it gets here. */
    private static final long COUNTED_AFTER_LEAVING = Duration.ofSeconds(1).toNanos();

    private final Server server;
    private final Predicate<UUID> vanished;
    private final LongSupplier clock;
    /** Who left while vanished, and when - UniversalAdmin no longer knows it then. */
    private final Map<UUID, Long> left = new ConcurrentHashMap<>();
    /** How many players there were before somebody left, vanished or not. */
    private volatile Crowd before;

    private record Crowd(int players, long until) {
    }

    /** @param clock nanoseconds from any point in time */
    VanishedPlayers(Server server, Predicate<UUID> vanished, LongSupplier clock) {
        this.server = server;
        this.vanished = vanished;
        this.clock = clock;
    }

    boolean hidden(UUID player) {
        return vanished.test(player) || left.containsKey(player);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPing(PaperServerListPingEvent event) {
        if (event.shouldHidePlayers()) {
            return;
        }
        List<ListedPlayerInfo> names = event.getListedPlayers();
        forget(names.stream().map(ListedPlayerInfo::id).collect(Collectors.toSet()));
        // A copy first: somebody may leave in the middle of it.
        VisiblePlayers players = VisiblePlayers.among(List.copyOf(server.getOnlinePlayers()).stream()
                .map(player -> new VisiblePlayers.Online(player.getUniqueId(), player.getName(), player.isAllowingServerListings()))
                .toList(), beforeSomebodyLeft(clock.getAsLong()), this::hidden);
        event.setNumPlayers(players.count(event.getNumPlayers()));
        players.replaceHidden(names, ListedPlayerInfo::id, ListedPlayerInfo::name, ListedPlayerInfo::new);
    }

    /** Not whom the server still names: it does not draw up new names while it is empty and paused. */
    private void forget(Set<UUID> named) {
        long now = clock.getAsLong();
        left.entrySet().removeIf(gone -> now - gone.getValue() > NAMED_AFTER_LEAVING && !named.contains(gone.getKey()));
    }

    /** Before UniversalAdmin forgets that they are vanished: the server still counts them for a moment after that. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        long now = clock.getAsLong();
        before = new Crowd(Math.max(server.getOnlinePlayers().size(), beforeSomebodyLeft(now)), now + COUNTED_AFTER_LEAVING);
        UUID player = event.getPlayer().getUniqueId();
        if (vanished.test(player)) {
            left.put(player, now);
        }
    }

    private int beforeSomebodyLeft(long now) {
        Crowd crowd = before;
        return crowd != null && now - crowd.until() <= 0 ? crowd.players() : 0;
    }

    /** UniversalAdmin starts first and listens at the same priority: it has vanished them again by now. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        left.remove(event.getPlayer().getUniqueId());
    }
}
