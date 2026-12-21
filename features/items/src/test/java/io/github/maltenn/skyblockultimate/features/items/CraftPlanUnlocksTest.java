package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;

class CraftPlanUnlocksTest {
    private Menu menu(String collection, String tier, String... lore) {
        return new Menu("collection", collection + " Collection", Optional.of(collection), 54,
                List.of(new MenuItem(1, "minecraft:ice", Optional.empty(), 1, tier, List.of(lore))));
    }

    @Test
    void iceAndDetailGuard() {
        var ice = menu("Ice", "Ice X", "", "Progress: 70.8%", "       176,942/250k", "", "Rewards:",
                "  Frozen Scythe Recipe", "  +4 SkyBlock XP", "", "Click to view rewards!", "  Other Recipe");
        var rewards = CraftPlanUnlocks.read(ice);
        assertEquals(1, rewards.size());
        var u = rewards.getFirst();
        assertEquals("Frozen Scythe", u.recipe());
        assertEquals("Ice X · 70.8%", u.label());
        assertEquals("176,942/250k", u.progress());
        assertFalse(u.reached());
        assertTrue(CraftPlanUnlocks.read(new Menu("unknown", ice.title(), ice.titleDetail(), 54, ice.items())).isEmpty());
        assertTrue(CraftPlanUnlocks.read(menu("Ice", "Glacite VIII", "Rewards:", "  Fake Recipe")).isEmpty());
    }

    @Test
    void reachedAndNoClickLine() {
        var cactus = CraftPlanUnlocks.read(menu("Cactus", "Cactus II", "Progress: 100%", " 1,371,960/100",
                "Rewards:", "  Enchanted Cactus Green Recipe")).getFirst();
        assertTrue(cactus.reached());
        assertEquals("Cactus II · reached", cactus.label());
        assertEquals("Enchanted Cactus Green", cactus.recipe());
        var glacite = CraftPlanUnlocks.read(menu("Glacite", "Glacite VIII", "Progress: 62%", "Rewards:",
                "  Forge Recipe")).getFirst();
        assertEquals(62, glacite.percent().orElseThrow());
        assertFalse(glacite.reached());
    }

    @Test
    void wrapsOnlyUnfinishedRewardsAndCoversMinionTiers() {
        var rewards = CraftPlanUnlocks.read(menu("Hard Stone", "Hard Stone I", "Rewards:", "  Recipe",
                "  Personal Farming Compactor 4000", "  Recipe", "  Hard Stone Minion Recipes", "  Recipe"));
        assertEquals(2, rewards.size());
        assertEquals("Personal Farming Compactor 4000", rewards.getFirst().recipe());
        assertTrue(rewards.getLast().plural());
        assertTrue(rewards.getLast().covers("Hard Stone Minion I"));
    }
}
