package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.NucleusProfitPatterns.*;
import static io.github.maltenn.skyblockultimate.features.mining.NucleusProfitPatternsTest.match;
import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NucleusLootTest {
    private final NucleusLoot reader = new NucleusLoot();
    private final Instant now = Instant.EPOCH;

    private void reward(String item) {
        assertTrue(reader.accept(match(REWARD, "    " + item), now).isEmpty());
    }

    @Test
    void readsOnlyIndentedRewardsWithinBlock() {
        reward("Ignored");
        reader.accept(match(LOOT, LOOT.examples().getFirst()), now);
        for (String line : List.of("10x ⸕ Fine Amber Gemstone", "Fine Amber Gemstone x2", "FTX 3070",
                "Mithril Powder x2,500", "3x Gemstone Powder", "+800 HOTM Experience",
                "Enchanted Book (Fortune IV)", "Enchanted Book x2", "0x Nothing", "Huge x2147483648")) reward(line);
        var block = reader.accept(match(ChestPatterns.END, "▬".repeat(64)), now).orElseThrow();
        assertEquals(List.of(new NucleusLoot.Item("Fine Amber Gemstone", 12), new NucleusLoot.Item("FTX 3070", 1),
                new NucleusLoot.Item("Enchanted Book (Fortune IV)", 1)), block.items());
        assertEquals(Map.of("mithril", 2500L, "gemstone", 3L), block.powder());
        assertEquals(800, block.hotmXp());
        assertEquals(2, block.untypedBooks());
    }

    @Test
    void headerExpiryAndEmptyBlock() {
        var header = match(LOOT, LOOT.examples().getFirst());
        reader.accept(header, now);
        reward("Treasurite");
        assertEquals(1, reader.accept(header, now).orElseThrow().items().size());
        assertTrue(reader.expire(now.plusSeconds(2)).isEmpty());
        assertTrue(reader.expire(now.plusSeconds(3)).orElseThrow().items().isEmpty());
        assertTrue(reader.expire(now.plusSeconds(4)).isEmpty());
        reader.accept(header, now);
        assertTrue(reader.accept(match(ChestPatterns.END, "▬".repeat(64)), now).orElseThrow().items().isEmpty());
    }
}
