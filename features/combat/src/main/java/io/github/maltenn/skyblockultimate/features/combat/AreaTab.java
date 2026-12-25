package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import java.util.List;
import java.util.function.Consumer;

/**
 * The boss lines of the tab list. Live they are lines under "Area: The End" and "Area: Spider's Den"
 * (recording 2026-12-17), not widgets of their own. Each line is handed over as a widget, once until it changes:
 * the lines beside it change often, and an old line must not undo what chat said since.
 */
final class AreaTab {
    private List<String> seen = List.of();

    void read(TabWidget widget, Consumer<TabWidget> reader) {
        if (!widget.name().equals("Area")) {
            reader.accept(widget);
            return;
        }
        var before = seen;
        seen = widget.lines();
        for (String line : seen) {
            if (before.contains(line)) continue;
            String text = line.strip();
            int colon = text.indexOf(':');
            reader.accept(new TabWidget(colon < 0 ? text : text.substring(0, colon), text, List.of(), false));
        }
    }

    /** Another server says the same lines about other bosses. */
    void forget() {
        seen = List.of();
    }
}
