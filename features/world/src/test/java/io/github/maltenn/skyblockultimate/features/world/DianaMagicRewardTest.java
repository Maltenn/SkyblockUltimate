package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Locale;
import org.junit.jupiter.api.Test;

class DianaMagicRewardTest {
    @Test
    void wholeNames() {
        for (var reward : DianaMagicReward.values()) {
            if (reward == DianaMagicReward.LOOTING) continue;
            assertEquals(reward, DianaMagicReward.match(reward.title.toUpperCase(Locale.ROOT)).orElseThrow());
            assertTrue(DianaMagicReward.match(reward.title + " fragment").isEmpty());
        }
        for (String level : new String[]{"", " 1", " I", " ii", " 10", " IV"}) {
            assertEquals("chimera", DianaMagicReward.match("Chimera" + level).orElseThrow().key);
            assertEquals("chimera", DianaMagicReward.match("Enchanted Book (CHIMERA" + level + ")").orElseThrow().key);
        }
        for (String level : new String[]{"7", "vii"})
            assertEquals("looting", DianaMagicReward.match("enchanted book (Looting " + level + ")").orElseThrow().key);
        for (String other : new String[]{"", "Enchanted Book", "Enchanted Book (Looting 5)",
                "Enchanted Book (Looting VIII)", "Enchanted Book (Sharpness 7)", "Griffin Feather",
                "Enchanted Book (Minos Relic)", "Chimera 1 Extra", "Fake Chimera", "Looting 7", "Chimera IXI"})
            assertTrue(DianaMagicReward.match(other).isEmpty(), other);
    }
}
