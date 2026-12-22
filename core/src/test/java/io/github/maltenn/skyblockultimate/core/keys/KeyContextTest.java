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
    @Test
    void gardenSetup() {
        var plan = new KeyPlan(List.of(), "warp garden").with(
                KeyVariant.parse("garden.pest_warp_pests > 0 do plottp {garden.pest_warp}"));
        assertEquals("warp garden", plan.choose(n -> null).orElseThrow().command());
        assertEquals("1 yes → /plottp 14", KeyContext.explain(plan, n -> n.endsWith("pests") ? 2L : "14").getFirst());
        assertEquals("1 yes → /plottp {garden.pest_warp} (no value now)",
                KeyContext.explain(plan, n -> n.endsWith("pests") ? 2L : null).getFirst());
    }
}
