package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class AreaSamplerTest {
    private final AreaSampler sampler = new AreaSampler();
    private final Vec3 feet = new Vec3(-.2, 50, 0);

    @Test
    void baselineThenEntrance() {
        assertNull(sampler.change("hub", "Old", "Village", feet, 0));
        assertEquals(new AreaAtlas.Point(-1, 50, 0, "Village", true),
                sampler.change("hub", "Village", "Forest", feet, 1000));
        assertNull(sampler.change("hub", "Forest", "None", feet, 2000));
        assertEquals("", sampler.change("hub", "None", "Farm", feet, 3000).from());
        sampler.reset(4000);
        assertNull(sampler.change("hub", "Farm", "Village", feet, 8000));
    }

    @Test
    void jumpGuard() {
        sampler.sample("hub", "Village", feet, 0, true);
        Vec3 far = new Vec3(-.2, 91, 0);
        sampler.sample("hub", "Village", far, 1000, true);
        assertNull(sampler.change("hub", "Village", "Farm", far, 3999));
        assertNotNull(sampler.change("hub", "Farm", "Forest", far, 4000));
        Vec3 near = new Vec3(-.2, 52, 0);
        sampler.sample("hub", "Forest", near, 5000, true);
        assertNotNull(sampler.change("hub", "Forest", "Farm", near, 5100));
        sampler.sample("hub", "Farm", null, 6000, false);
        assertNull(sampler.change("hub", "Farm", "Village", near, 8900));
    }

    @Test
    void insideRequiresThreeStableSecondsAndNoPoint() {
        assertNull(sampler.sample("hub", "Farm", feet, 0, false));
        assertNull(sampler.sample("hub", "Farm", feet, 2999, false));
        assertFalse(sampler.sample("hub", "Farm", feet, 3000, false).entrance());
        assertNull(sampler.sample("hub", "Farm", feet, 5000, true));
    }

    @Test
    void exclusions() {
        assertFalse(AreaSampler.allowed("garden", "Plot - 12"));
        assertFalse(AreaSampler.allowed("crystal_hollows", "Jungle"));
        assertFalse(AreaSampler.allowed("crimson_isle", "Crimson Isle"));
        assertFalse(AreaSampler.allowed("spiders_den", "Spider's Den"));
        for (String name : new String[]{"None", "Hub", "A", "123", "A|B", "A;B", "a".repeat(33)})
            assertFalse(AreaSampler.allowed("hub", name));
    }
}
