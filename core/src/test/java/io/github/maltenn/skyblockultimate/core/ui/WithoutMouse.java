package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.Modifiers;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Role;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * What every page of ours owes a player without a mouse or with the narrator: Tab reaches every control, each one
 * has a name and a role to read out, and the one with the keyboard stands on the screen, also on the smallest one
 * the game allows (a large GUI scale).
 */
public final class WithoutMouse {
    private WithoutMouse() {
    }

    private static Component first(UiRoot root) {
        List<Component> order = root.focusOrder();
        return order.size() == 1 ? order.getFirst() : null;
    }

    public static void check(UiRoot root) {
        Set<String> problems = new TreeSet<>();
        for (Rect screen : List.of(new Rect(0, 0, 640, 360), new Rect(0, 0, 480, 270), new Rect(0, 0, 320, 240))) {
            root.resize(screen);
            root.render(new RecordingPainter());
            String size = " at " + (int) screen.width() + "x" + (int) screen.height();
            root.focus(null);
            Set<Component> reached = new LinkedHashSet<>();
            for (int i = 0; i < 400; i++) {
                root.key(new KeyEvent(Key.TAB, Modifiers.NONE));
                Component c = root.focused();
                if (c == null || !reached.add(c)) {
                    break;
                }
                root.render(new RecordingPainter());
                String name = c.getClass().getSimpleName() + " \"" + c.label() + "\"";
                if (c.label() == null || c.label().isBlank()) {
                    problems.add(name + " under " + c.parent().getClass().getSimpleName() + " has no name");
                }
                // A page that takes the keys itself says in its label what is chosen.
                if (c.role() == Role.LABEL || c.role() == Role.GROUP && c != first(root)) {
                    problems.add(name + " has no role to read out: " + c.role());
                }
                Rect at = c.bounds();
                if (at.x() < -1 || at.y() < -1 || at.right() > screen.right() + 1 || at.bottom() > screen.bottom() + 1) {
                    problems.add(name + size + " is off the screen: " + at);
                }
            }
            assertTrue(!reached.isEmpty(), "Tab reaches nothing" + size);
            Set<Component> missed = new LinkedHashSet<>(root.focusOrder());
            missed.removeAll(reached);
            missed.forEach(c -> problems.add("Tab" + size + " never reaches \"" + c.label() + "\""));
        }
        assertEquals(Set.of(), problems, String.join("\n", problems));
    }
}
