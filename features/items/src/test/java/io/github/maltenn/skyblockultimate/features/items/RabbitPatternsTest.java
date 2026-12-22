package io.github.maltenn.skyblockultimate.features.items;

import java.time.*;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.RabbitPatterns.*;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

class RabbitPatternsTest {
    @Test
    void examplesAreExclusive() throws IllegalAccessException {
        var all = new ArrayList<TextPattern>();
        for (var field : RabbitPatterns.class.getDeclaredFields()) {
            if (field.getType() == TextPattern.class) all.add((TextPattern) field.get(null));
        }
        assertEquals(22, all.size());
        for (var pattern : all) for (var line : pattern.examples()) {
            assertEquals(List.of(pattern), all.stream().filter(p -> p.compiled().matcher(line).matches()).toList(), line);
        }
        assertFalse(STRAY_GOLDEN.compiled().matcher("Golden Rabbit CAUGHT!").matches());
        assertFalse(HITMAN_EGG.compiled().matcher(
                "HOPPITY'S HUNT You found a Chocolate Lunch Egg near the Diamond Essence Shop!").matches());
    }

    @Test
    void glyphsAndAmounts() {
        var m = STRAY_REWARD.compiled().matcher("You caught a stray Mandy and gained +283,574 \uE001 Chocolate!");
        assertTrue(m.matches());
        assertEquals(283574, ChocolateRead.number(m.group("amount")));
        assertTrue(MILESTONE_ALL_TIME.compiled().matcher("Reach 1.5B \uE001Chocolate all-time to unlock").matches());
        assertEquals(1000, OrderPatterns.number("1k"));
        assertEquals(2000000, OrderPatterns.number("2M"));
        assertEquals(1500000000, OrderPatterns.number("1.5B"));
        assertEquals(300000000000L, OrderPatterns.number("300B"));
    }

    @Test
    void cooldowns() {
        Map.of("8m 6s", 486, "8h 8m 6s", 29286, "7h59m58s", 28798, "1d 2h", 93600).forEach((text, seconds) -> {
            assertTrue(HITMAN_SLOT_COOLDOWN.compiled().matcher("Slot cooldown: " + text).matches());
            assertEquals(seconds.longValue(), HitmanState.seconds(text).orElseThrow());
        });
        for (var text : List.of("soon", "1", "m", "1x", "2m 4", "")) {
            assertFalse(HITMAN_ALL_SLOTS.compiled().matcher("All slots in: " + text).matches());
            assertTrue(HitmanState.seconds(text).isEmpty());
        }
    }
}
