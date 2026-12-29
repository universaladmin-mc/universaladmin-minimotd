package dev.universaladmin.minimotd;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;

/**
 * This server as a player sees it in the server list, from the server's own
 * answer.
 *
 * @param version  what the client shows in place of the count if it does not speak {@code protocol}
 * @param online   -1 if the server keeps the count to itself
 * @param names    what appears when the mouse is over the count
 */
record ListEntry(Component text, String version, int protocol, int online, int max, List<String> names, boolean icon) {

    static final int HIDDEN = -1;

    /** @throws JsonParseException if this is not the answer of a Minecraft server */
    static ListEntry of(String answer) {
        try {
            JsonObject json = JsonParser.parseString(answer).getAsJsonObject();
            JsonElement description = json.get("description");
            Component text = description == null
                    ? Component.empty() : GsonComponentSerializer.gson().deserializeFromTree(description);
            JsonObject version = json.getAsJsonObject("version");
            JsonObject players = json.getAsJsonObject("players");
            return new ListEntry(text,
                    version == null ? "" : version.get("name").getAsString(),
                    version == null ? 0 : version.get("protocol").getAsInt(),
                    players == null ? HIDDEN : players.get("online").getAsInt(),
                    players == null ? HIDDEN : players.get("max").getAsInt(),
                    names(players),
                    json.has("favicon"));
        } catch (IllegalStateException | ClassCastException | NullPointerException | NumberFormatException e) {
            throw new JsonParseException("Unexpected answer: " + answer, e);
        }
    }

    private static List<String> names(JsonObject players) {
        JsonArray sample = players == null ? null : players.getAsJsonArray("sample");
        List<String> names = new ArrayList<>();
        if (sample != null) {
            sample.forEach(player -> names.add(player.getAsJsonObject().get("name").getAsString()));
        }
        return List.copyOf(names);
    }
}
