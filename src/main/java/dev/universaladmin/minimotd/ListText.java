package dev.universaladmin.minimotd;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/**
 * Makes texts fit for the server list. If the game does not accept a part of
 * one, the server sends no answer at all and looks as if it was off.
 */
final class ListText {

    /**
     * An answer has room for 32,767 characters, and up to 22,000 of them are
     * the server's icon. Two lines with a colour for every letter stay well
     * below this.
     */
    private static final int LONGEST = 8_000;
    private static final int LONGEST_WITH_CODES = 1_000;
    /** More than fits into a line of the server list. */
    private static final int LETTERS_OF_A_LINE = 150;
    private static final Pattern PLAYER_NAME = Pattern.compile("[!-~]{1,16}");

    private ListText() {
    }

    /** Two lines; without colours, and only their beginning, if they are too long. */
    static Component lines(Component first, Component second) {
        Component lines = below(accepted(first), accepted(second));
        // As it is sent, or a little more: some versions of the game write "<" and the like with six characters.
        int length = new Gson().toJson(GsonComponentSerializer.gson().serializeToTree(lines)).length();
        return length <= LONGEST ? lines : below(Component.text(beginning(first)), Component.text(beginning(second)));
    }

    /** One line as a plain text with colour codes. */
    static String withCodes(Component line) {
        String text = LegacyComponentSerializer.legacySection().serialize(line);
        return text.length() <= LONGEST_WITH_CODES ? text : beginning(line);
    }

    private static Component below(Component first, Component second) {
        return Component.textOfChildren(first, Component.newline(), second);
    }

    /**
     * Without what nobody can click there anyway: an address with a space or
     * an unknown item would be refused, and so would the head of a player
     * nobody can be.
     */
    private static Component accepted(Component part) {
        if (isHeadOfNobody(part)) {
            return Component.empty();
        }
        Component result = part.clickEvent(null).hoverEvent(null).insertion(null);
        if (result instanceof TranslatableComponent translatable) {
            result = translatable.arguments(translatable.arguments().stream().map(argument -> accepted(argument.asComponent())).toList());
        }
        return result.children(result.children().stream().map(ListText::accepted).toList());
    }

    /** Read from what is sent: Minecraft 1.21.8 and older have no class for heads. */
    private static boolean isHeadOfNobody(Component part) {
        if (part instanceof TextComponent || part instanceof TranslatableComponent) {
            return false;
        }
        JsonElement sent = GsonComponentSerializer.gson().serializeToTree(part.children(List.of()));
        JsonElement player = sent instanceof JsonObject object ? object.get("player") : null;
        JsonElement name = player instanceof JsonObject profile ? profile.get("name") : player;
        return name != null && !PLAYER_NAME.matcher(name.getAsString()).matches();
    }

    private static String beginning(Component line) {
        return PlainTextComponentSerializer.plainText().serialize(line).codePoints().limit(LETTERS_OF_A_LINE)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
    }
}
