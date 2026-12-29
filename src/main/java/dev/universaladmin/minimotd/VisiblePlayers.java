package dev.universaladmin.minimotd;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Which of the players online the server list may know about: everybody who
 * is not hidden. A snapshot for one answer of the server.
 *
 * @param online  how many players are on this server, or were a moment ago:
 *                the server may have counted before somebody left
 * @param visible those of them who are not hidden
 */
record VisiblePlayers(int online, List<Online> visible, Predicate<UUID> hidden) {

    private static final UUID NO_ID = new UUID(0, 0);
    /** What the server lists for each player who has switched "Allow Server Listings" off. */
    private static final String ANONYMOUS = "Anonymous Player";

    /** @param namedInLists the player's own "Allow Server Listings" */
    record Online(UUID id, String name, boolean namedInLists) {
    }

    static VisiblePlayers among(Collection<Online> online, int aMomentAgo, Predicate<UUID> hidden) {
        return new VisiblePlayers(Math.max(online.size(), aMomentAgo), online.stream().filter(player -> !hidden.test(player.id())).toList(), hidden);
    }

    /**
     * What to show for {@code reported}, the count so far. Worked out from
     * who is here, so nobody is taken off twice if something else has left
     * the hidden players out already. More than there are on this server is a
     * number of another plugin's own, the network's for example, and stays.
     */
    int count(int reported) {
        return reported > online ? reported : Math.min(reported, visible.size());
    }

    /**
     * Takes the hidden players out of {@code names} and puts others in their
     * place: the server names only some of many players, and one name less
     * than usual would tell that somebody is hidden. Whatever else another
     * plugin has put there stays.
     *
     * @param entry makes an entry of a name and an id
     */
    <T> void replaceHidden(List<T> names, Function<T, UUID> id, Function<T, String> name, BiFunction<String, UUID, T> entry) {
        int before = names.size();
        int[] anonymous = {(int) visible.stream().filter(player -> !player.namedInLists()).count()};
        names.removeIf(listed -> NO_ID.equals(id.apply(listed))
                ? ANONYMOUS.equals(name.apply(listed)) && anonymous[0]-- <= 0
                : hidden.test(id.apply(listed)));

        Set<UUID> listed = names.stream().map(id).collect(Collectors.toSet());
        Stream<T> others = visible.stream()
                .filter(player -> player.namedInLists() && !listed.contains(player.id()))
                .map(player -> entry.apply(player.name(), player.id()));
        Stream<T> moreAnonymous = Stream.generate(() -> entry.apply(ANONYMOUS, NO_ID)).limit(Math.max(0, anonymous[0]));
        names.addAll(Stream.concat(others, moreAnonymous).limit(before - names.size()).toList());
    }
}
