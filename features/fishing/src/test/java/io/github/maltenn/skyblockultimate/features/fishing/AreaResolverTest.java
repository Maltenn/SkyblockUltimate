package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class AreaResolverTest {
    private final AreaResolver resolver = new AreaResolver(2);
    private final Instant now = Instant.EPOCH;

    private String key(String island, String liquid, Instant hotspot) {
        return resolver.resolve(island, liquid, hotspot, now).orElseThrow().key();
    }

    @Test
    void hotspotWindowAndLiquid() {
        assertEquals("hub", key("hub", "water", null));
        assertEquals("hotspot", key("hub", null, now.minusSeconds(119)));
        assertEquals("hub", key("hub", "water", now.minusSeconds(120)));
        assertEquals("hub", key("hub", "water", now.plusSeconds(1)));
        assertEquals("hotspot", key("fishing_1", "water", now));
        assertEquals("crimson", key("crimson_isle", "lava", now));
        assertEquals("hollows_lava", key("crystal_hollows", "lava", null));
        assertEquals("hollows_water", key("crystal_hollows", "water", null));
        assertEquals("hollows_water", key("crystal_hollows", null, null));
    }

    @Test
    void rawModesAndIds() {
        // The Hub has its own creatures. The other islands with water only have the common ones.
        for (String island : List.of("garden", "foraging_1", "farming_1", "mining_3", "combat_1", "dynamic")) {
            assertEquals("water", key(island, "water", null), island);
        }
        assertEquals("hotspot", key("foraging_1", "water", now));
        assertEquals("water", key("garden", "water", now));
        assertEquals("jerry", key("winter", null, null));
        assertEquals("jerry", key("jerrys_workshop", null, null));
        assertEquals("moonglade", key("galatea", null, null));
        assertEquals("moonglade", key("foraging_2", null, null));
        assertTrue(resolver.resolve("unknown", "water", now, now).isEmpty());
        assertTrue(resolver.resolve(null, null, null, null).isEmpty());
    }
}
