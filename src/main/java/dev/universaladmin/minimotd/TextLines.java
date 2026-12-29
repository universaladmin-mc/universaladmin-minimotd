package dev.universaladmin.minimotd;

import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.Style;

/** Splits a text at its line breaks, as an item's description needs it; every line keeps its colours. */
final class TextLines {

    private final List<Component> lines = new ArrayList<>();
    private Component line = Component.empty();

    private TextLines() {
    }

    static List<Component> of(Component text) {
        TextLines split = new TextLines();
        split.walk(text, Style.empty());
        split.lines.add(split.line);
        return List.copyOf(split.lines);
    }

    private void walk(Component part, Style inherited) {
        Style style = part.style().merge(inherited, Style.Merge.Strategy.IF_ABSENT_ON_TARGET);
        if (part instanceof TextComponent text) {
            String[] pieces = text.content().split("\n", -1);
            for (int i = 0; i < pieces.length; i++) {
                if (i > 0) {
                    lines.add(line);
                    line = Component.empty();
                }
                if (!pieces[i].isEmpty()) {
                    line = line.append(Component.text(pieces[i], style));
                }
            }
        } else {
            line = line.append(part.children(List.of()).style(style));
        }
        part.children().forEach(child -> walk(child, style));
    }
}
