package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RewardWindowTest {
    @Test
    void graceDoesNotRefreshOnUnrelatedMenus() {
        var window = new RewardWindow();
        assertEquals("", window.tier(0));
        window.menu("Obsidian Chest", 0);
        assertEquals("Obsidian", window.tier(10000));
        window.menu("", 10000);
        window.menu("Croesus", 11000);
        assertEquals("Obsidian", window.tier(12999));
        assertEquals("", window.tier(13000));
        window.menu("Bedrock", 14000);
        assertEquals("Bedrock", window.tier(14000));
        window.reset();
        assertEquals("", window.tier(14001));
    }
}
