package dev.universaladmin.minimotd;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.destroystokyo.paper.event.server.PaperServerListPingEvent;
import com.destroystokyo.paper.event.server.PaperServerListPingEvent.ListedPlayerInfo;
import com.destroystokyo.paper.network.StatusClient;
import com.google.common.collect.Lists;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.kyori.adventure.text.Component;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.Test;

class VanishedPlayersTest {

    private static final UUID NO_ID = new UUID(0, 0);

    private final Set<UUID> vanished = new HashSet<>();
    /** Changed as the server does it, and handed out as it does: a view of its own list. */
    private final List<Player> online = new CopyOnWriteArrayList<>();
    /** What happens in the middle of an answer: while the player with this id is looked at. */
    private final Map<UUID, Runnable> meanwhile = new HashMap<>();
    private long now = -1;
    private final Server server = fake(Server.class, (proxy, method, arguments) -> method.getName().equals("getOnlinePlayers")
            ? Collections.unmodifiableList(Lists.transform(online, player -> player)) : null);
    private final VanishedPlayers players = new VanishedPlayers(server, vanished::contains, () -> now);

    private final Player admin = player("Admin", true);
    private final Player guest = player("Guest", true);
    private final Player shy = player("Shy", false);

    @Test
    void theyAreNeitherCountedNorNamed() {
        online.addAll(List.of(admin, guest));
        vanished.add(admin.getUniqueId());

        PaperServerListPingEvent answer = ping(entry(admin), entry(guest));

        assertEquals(1, answer.getNumPlayers());
        assertEquals(List.of("Guest"), names(answer));
    }

    /** Between the moment UniversalAdmin forgets that they are vanished and the one the server takes them off its list. */
    @Test
    void whoLeavesWhileVanishedIsNeitherCountedNorNamed() {
        online.addAll(List.of(admin, guest));
        vanished.add(admin.getUniqueId());
        players.onQuit(new PlayerQuitEvent(admin, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED));
        vanished.remove(admin.getUniqueId());

        PaperServerListPingEvent stillThere = ping(entry(admin), entry(guest));
        assertEquals(1, stillThere.getNumPlayers());
        assertEquals(List.of("Guest"), names(stillThere));
        assertEquals(true, players.hidden(admin.getUniqueId()));

        online.remove(admin);
        now += Duration.ofSeconds(5).toNanos();
        assertEquals(List.of("Guest"), names(ping(entry(admin), entry(guest))));

        // Back, and not vanished any more.
        players.onJoin(new PlayerJoinEvent(admin, Component.empty()));
        online.add(admin);
        PaperServerListPingEvent back = ping(entry(admin), entry(guest));
        assertEquals(2, back.getNumPlayers());
        assertEquals(List.of("Admin", "Guest"), names(back));
    }

    /** An empty server is paused ("pause-when-empty-seconds") and does not draw up its names again. */
    @Test
    void whoLeavesLastIsNotNamedForAsLongAsTheServerIsPaused() {
        vanished.add(admin.getUniqueId());
        players.onQuit(new PlayerQuitEvent(admin, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED));
        vanished.remove(admin.getUniqueId());

        for (int minute = 0; minute < 5; minute++) {
            now += Duration.ofMinutes(1).toNanos();
            assertEquals(List.of(), names(ping(entry(admin))), "after " + minute + " minutes");
        }

        ping();
        assertEquals(false, players.hidden(admin.getUniqueId()));
    }

    @Test
    void whoLeavesVisiblyStaysAsMinecraftHasIt() {
        online.add(guest);
        players.onQuit(new PlayerQuitEvent(shy, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED));

        assertEquals(List.of("Shy", "Guest"), names(ping(entry(shy), entry(guest))));
    }

    @Test
    void theNameOfAnotherPlayerTakesTheFreePlace() {
        Player second = player("Second", true);
        Player third = player("Third", true);
        online.addAll(List.of(admin, guest, shy, second, third));
        vanished.add(admin.getUniqueId());

        // The server names three of five.
        assertEquals(List.of("Second", "Guest", "Third"), names(ping(entry(second), entry(admin), entry(guest))));
        assertEquals(List.of("Second", "Guest", "Third", "Anonymous Player"),
                names(ping(entry(second), entry(admin), entry(guest), entry(third))), "nobody is left who wants to be named");
    }

    @Test
    void theAnswerIsWorkedOutWithoutWhoeverLeavesInTheMiddleOfIt() {
        online.addAll(List.of(admin, guest, shy));
        vanished.add(admin.getUniqueId());
        meanwhile.put(admin.getUniqueId(), () -> online.remove(shy));

        assertEquals(List.of("Guest"), names(ping(entry(guest))));
    }

    @Test
    void itComesBeforeMiniMotdAndBeforeVanishIsForgotten() throws NoSuchMethodException {
        for (var method : List.of(VanishedPlayers.class.getMethod("onPing", PaperServerListPingEvent.class),
                VanishedPlayers.class.getMethod("onQuit", PlayerQuitEvent.class))) {
            assertEquals(EventPriority.LOWEST, method.getAnnotation(EventHandler.class).priority());
        }
    }

    /** The server counts as soon as the question comes in, on another thread than the one players leave on. */
    @Test
    void whoLeavesWhileAnAnswerIsUnderWayDoesNotGiveTheVanishedAway() {
        online.addAll(List.of(admin, guest, shy));
        vanished.add(admin.getUniqueId());
        players.onQuit(new PlayerQuitEvent(shy, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED));
        online.remove(shy);
        assertEquals(1, pingBegunWith(3).getNumPlayers());

        players.onQuit(new PlayerQuitEvent(admin, Component.empty(), PlayerQuitEvent.QuitReason.DISCONNECTED));
        vanished.remove(admin.getUniqueId());
        online.remove(admin);
        assertEquals(1, pingBegunWith(3).getNumPlayers());
        assertEquals(1, pingBegunWith(2).getNumPlayers());

        // Such an answer is long out by now: a number of another plugin's own.
        now += Duration.ofSeconds(2).toNanos();
        assertEquals(2, pingBegunWith(2).getNumPlayers());
    }

    /** The server's own answer: everybody online is counted. */
    private PaperServerListPingEvent ping(ListedPlayerInfo... names) {
        return pingBegunWith(online.size(), names);
    }

    private PaperServerListPingEvent pingBegunWith(int counted, ListedPlayerInfo... names) {
        PaperServerListPingEvent event = new PaperServerListPingEvent(
                fake(StatusClient.class, (proxy, method, arguments) ->
                        method.getName().equals("getAddress") ? new InetSocketAddress("127.0.0.1", 1) : 774), Component.empty(), counted, 20, "", 774, null);
        event.getListedPlayers().addAll(List.of(names));
        players.onPing(event);
        return event;
    }

    private static List<String> names(PaperServerListPingEvent answer) {
        return answer.getListedPlayers().stream().map(ListedPlayerInfo::name).toList();
    }

    private static ListedPlayerInfo entry(Player player) {
        return new ListedPlayerInfo(player.getName(), player.isAllowingServerListings() ? player.getUniqueId() : NO_ID);
    }

    private Player player(String name, boolean listed) {
        UUID id = UUID.randomUUID();
        return fake(Player.class, (proxy, method, arguments) -> switch (method.getName()) {
            case "getName", "toString" -> name;
            case "getUniqueId" -> {
                meanwhile.getOrDefault(id, () -> { }).run();
                yield id;
            }
            case "isAllowingServerListings" -> listed;
            case "equals" -> proxy == arguments[0];
            case "hashCode" -> id.hashCode();
            default -> null;
        });
    }

    private static <T> T fake(Class<T> type, InvocationHandler answers) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, answers));
    }
}
