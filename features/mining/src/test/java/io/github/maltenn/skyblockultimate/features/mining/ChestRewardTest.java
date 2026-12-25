package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ChestRewardTest {
    private final ChestReward reader = new ChestReward();

    private Optional<ChestReward.Reward> feed(String text) {
        for (var pattern : ChestPatterns.ALL) {
            var matcher = pattern.compiled().matcher(text);
            if (matcher.matches()) return reader.accept(new TextMatch(pattern, text, matcher.toMatchResult()), 1);
        }
        return Optional.empty();
    }

    @Test
    void indentedLootRetainsModelNumbersAndStripsGemIcons() {
        feed("  CHEST LOCKPICKED ");
        feed("  REWARDS");
        feed("    FTX 3070");
        feed("    Pickonimbus 2000");
        feed("    Goblin Egg");
        feed("    ⸕ Rough Amber Gemstone x24");
        feed("    Mithril Powder x153");
        var reward = feed("▬".repeat(64)).orElseThrow();
        assertEquals(Map.of("FTX 3070", 1L, "Pickonimbus 2000", 1L, "Goblin Egg", 1L, "Rough Amber Gemstone", 24L),
                reward.items());
        assertEquals(Map.of("mithril", 153L), reward.powder());
    }

    @Test
    void separatesRewardBlocks() {
        feed("TREASURE CHEST OPENED!");
        feed("+1,234 Gemstone Powder");
        feed("Mithril Powder x36");
        feed("• 3 Fine Ruby");
        var reward = feed("------------").orElseThrow();
        assertFalse(reward.loot());
        assertEquals(Map.of("gemstone", 1234L, "mithril", 36L), reward.powder());
        assertEquals(Map.of("Fine Ruby", 3L), reward.items());
        assertTrue(reader.expire(9000).isEmpty());
    }

    @Test
    void lootDeadlineAndJunk() {
        feed("LOOT CHEST COLLECTED");
        feed("not a number");
        feed("99999999999999 Mithril Powder");
        feed("4 Azure Powder");
        assertTrue(reader.expire(3000).isEmpty());
        var reward = reader.expire(3001).orElseThrow();
        assertTrue(reward.loot());
        assertEquals(Map.of("azure", 4L), reward.powder());
        assertTrue(feed("+14 Ruby").isEmpty());
    }
}
