package dev.universaladmin.minimotd;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Which of the players online the server list may know about: everybody who
 * is not vanished. A snapshot for one answer of the server.
 */
final class VisiblePlayers {

    /** The id of the entries that stand for players who do not want to be listed by name. */
    private static final UUID ANONYMOUS = new UUID(0, 0);

    /** @param namedInLists the player's own "Allow Server Listings"; without it they are listed as "Anonymous Player" */
    record Online(UUID id, boolean namedInLists) {
    }

    private final Set<UUID> visible = new HashSet<>();
    private final int online;
    /** Visible players who are listed as "Anonymous Player". */
    private int anonymous;

    private VisiblePlayers(int online) {
        this.online = online;
    }

    static VisiblePlayers among(Collection<Online> online, Predicate<UUID> vanished) {
        VisiblePlayers result = new VisiblePlayers(online.size());
        for (Online player : online) {
            if (!vanished.test(player.id())) {
                result.visible.add(player.id());
                if (!player.namedInLists()) {
                    result.anonymous++;
                }
            }
        }
        return result;
    }

    /**
     * What to show for {@code reported}, the count so far. If another plugin
     * has left the vanished players out already, they are not taken off
     * twice; if one has put the players of a whole network in, they are taken
     * off that number.
     */
    int count(int reported) {
        return reported <= online
                ? Math.min(reported, visible.size())
                : reported - (online - visible.size());
    }

    /**
     * Takes everybody out of the server's own {@code names} who is not here
     * for a visitor: vanished players, and players who have left - the server
     * draws up its names only every few seconds, and nobody can tell any more
     * whether somebody who is gone was vanished.
     */
    <T> void keepIn(List<T> names, Function<T, UUID> id) {
        int[] anonymousLeft = {anonymous};
        names.removeIf(name -> ANONYMOUS.equals(id.apply(name)) ? anonymousLeft[0]-- <= 0 : !visible.contains(id.apply(name)));
    }
}
