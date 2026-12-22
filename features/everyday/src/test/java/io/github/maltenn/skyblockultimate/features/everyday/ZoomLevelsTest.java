package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ZoomLevelsTest {
    @Test
    void canonicalAndTolerant() {
        var levels = ZoomLevels.parse("HUB=4;broken;=4;bad key=5;other=oops;x=NaN;y=17;z=1;crystal_hollows=8.5");
        assertEquals("hub=4;crystal_hollows=8.5", ZoomLevels.format(levels));
        assertEquals(levels, ZoomLevels.parse(ZoomLevels.format(levels)));
        assertEquals(4, ZoomLevels.level(levels, "dungeon", 4));
        assertEquals("private_island=6.3", ZoomLevels.format(ZoomLevels.parse("dynamic=4;private_island=6.25")));
    }

    @Test
    void dropsOldest() {
        var levels = ZoomLevels.parse("");
        for (int i = 0; i < 65; i++) ZoomLevels.put(levels, "island_" + i, 5);
        assertEquals(64, levels.size());
        assertEquals(4, ZoomLevels.level(levels, "island_0", 4));
        assertEquals(levels, ZoomLevels.parse(ZoomLevels.format(levels)));
    }
}
