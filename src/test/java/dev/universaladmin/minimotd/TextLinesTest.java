package dev.universaladmin.minimotd;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.junit.jupiter.api.Test;

class TextLinesTest {

    @Test
    void everyLineKeepsItsColours() {
        assertEquals(List.of(
                        line(Component.text("One", NamedTextColor.RED)),
                        line(Component.text("Two ", NamedTextColor.RED),
                                Component.text("big", Style.style(NamedTextColor.RED, TextDecoration.BOLD))),
                        line()),
                TextLines.of(MiniMessage.miniMessage().deserialize("<red>One<newline>Two <bold>big</bold></red><newline>")));
    }

    @Test
    void aTextWithoutBreaksIsOneLine() {
        assertEquals(List.of(line(Component.text("plain"))), TextLines.of(Component.text("plain")));
        assertEquals(List.of(line()), TextLines.of(Component.empty()));
    }

    @Test
    void otherPartsThanTextStay() {
        assertEquals(List.of(line(Component.text("a")), line(Component.keybind("key.jump"), Component.text("b"))),
                TextLines.of(Component.text("a\n").append(Component.keybind("key.jump").append(Component.text("b")))));
    }

    private static Component line(Component... parts) {
        return Component.empty().children(List.of(parts));
    }
}
