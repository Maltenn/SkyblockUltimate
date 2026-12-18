package io.github.maltenn.skyblockultimate.api.item;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.State;
import org.junit.jupiter.api.Test;

class MenuButtonTest {
    @Test void validatesBeforeNormalizing() {
        var b = new MenuButton("a_b", "Pets", "minecraft:bone", " /pets ", State.NORMAL, false);
        assertEquals("pets", b.command());
        for (String bad : new String[]{"", "/", "//pets", "x;y", "x&&y", "x§a", "x\n", "\rx", "x".repeat(257), null})
            assertThrows(IllegalArgumentException.class, () -> new MenuButton("a", "A", "A", bad, State.NORMAL, true));
        for (String bad : new String[]{"", "x".repeat(25), "§a", "x\n", null})
            assertThrows(IllegalArgumentException.class, () -> new MenuButton("a", bad, "A", "a", State.NORMAL, true));
        assertThrows(IllegalArgumentException.class, () -> new MenuButton("A", "A", "A", "a", State.NORMAL, true));
        assertThrows(IllegalArgumentException.class, () -> new MenuButton("a", "A", "bad:id", "a", State.NORMAL, true));
        assertThrows(IllegalArgumentException.class, () -> new MenuButton("a", "A", "A", "a", null, true));
    }
}
