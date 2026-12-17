package io.github.maltenn.skyblockultimate.core.keys;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class KeyContextTest {
    @Test
    void aliasesAndModifiers() {
        var lookup = KeyContext.lookup(name -> name, new KeyContext.Modifiers(true, false, true));
        assertEquals(List.of("skyblock.island", "skyblock.area", "skyblock.server", "dungeon.team_my_class",
                "dungeon.floor", "mayor.name", "minister.name", "garden.plot", "skyblock.held_item",
                "mayor.perk.foo.active", "other", true, false, true),
                List.of("island", "area", "server", "class", "floor", "mayor", "minister", "plot",
                        "held", "mayor.perk.foo.active", "other", "shift", "ctrl", "alt")
                        .stream().map(lookup).toList());
        var item = KeyContext.lookup(name -> name.equals("skyblock.held_item") ? "RAGNAROCK_AXE" : null,
                KeyContext.Modifiers.NONE);
        assertEquals("RAGNAROCK_AXE", item.apply("held"));
        assertNull(item.apply("mayor"));
    }

    @Test
    void explainsEveryMatchButMarksOnlyTheWinner() {
        var plan = new KeyPlan(List.of(), "is").with(KeyVariant.parse("alt do pv"))
                .with(KeyVariant.parse("ctrl do warp hub")).with(KeyVariant.parse("true do wardrobe"));
        assertEquals(List.of("1 no", "2 yes → /warp hub", "3 yes", "otherwise /is"),
                KeyContext.explain(plan, name -> name.equals("ctrl")));
    }
}
