package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class BaitGuideTest {
    @Test
    void legend() {
        var all = BaitGuide.all();
        assertEquals(List.of("Dung", "Honey Jar", "Plant Matter", "Tasty Cheese", "Compost", "Jelly", "Moondew"),
                all.stream().map(BaitGuide.Bait::material).toList());
        assertTrue(all.subList(0, 6).stream().allMatch(BaitGuide.Bait::confirmed));
        assertFalse(all.getLast().confirmed());
        assertEquals("Attracts Firefly, Dragonfly, Praying Mantis",
                BaitGuide.attracts(BaitGuide.forId("JELLY").orElseThrow()));
        assertTrue(BaitGuide.forId("WHEAT").isEmpty());
    }

    private MenuItem item(int slot, String type, String id) {
        return new MenuItem(slot, "minecraft:" + type, Optional.ofNullable(id), 1, "", List.of());
    }

    @Test
    void uniqueBaitsInSlotOrderAndAnyMatchWins() {
        var baits = BaitGuide.inTrap(List.of(item(16, "hopper", null), item(4, "glass_pane", null),
                item(12, "paper", "CHEESE_FUEL"), item(11, "paper", "DUNG"), item(13, "paper", "DUNG")));
        assertEquals(List.of("DUNG", "CHEESE_FUEL"), baits.stream().map(BaitGuide.Bait::id).toList());
        var target = Optional.of(new SprayAdvice("Mite", "Mite", "Tasty Cheese", "Rat, Mite", OptionalDouble.empty()));
        assertEquals("ok", BaitGuide.match(baits, target));
        assertEquals("wrong", BaitGuide.match(List.of(baits.getFirst()), target));
        assertEquals("none", BaitGuide.match(List.of(), Optional.empty()));
        assertEquals("unknown", BaitGuide.match(baits, Optional.empty()));
    }
}
