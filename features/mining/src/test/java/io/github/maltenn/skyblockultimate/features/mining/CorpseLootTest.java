package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.CorpsePatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CorpseLootTest {
    private final CorpseLoot reader = new CorpseLoot();
    private Instant now = Instant.EPOCH;
    private static final String END = "  " + "▬".repeat(24);
    private static final String SAVED = "LUCKY! Your Resourceful perk saved your key from being consumed!";

    private Optional<CorpseLoot.Looted> line(String text) {
        var patterns = CorpsePatterns.ALL.stream().filter(p -> p.compiled().matcher(text).matches()).toList();
        assertEquals(1, patterns.size(), text);
        var pattern = patterns.getFirst();
        var matcher = pattern.compiled().matcher(text);
        assertTrue(matcher.matches());
        return reader.accept(new TextMatch(pattern, text, matcher.toMatchResult()), now);
    }

    @Test
    void rewardsAndCurrenciesStaySeparate() {
        assertTrue(line("    Outside x3").isEmpty());
        assertTrue(line("  LAPIS CORPSE LOOT! ").isEmpty());
        line("    ☠ Fine Onyx Gemstone x2");
        line("    ❈ Enchanted Book (Ice Cold I)");
        line("    ◆ Umber Plate x5,000");
        line("    Glacite Powder x5,000");
        line("    +1,000 HotM Experience");
        assertEquals(new CorpseLoot.Looted(CorpseType.LAPIS, List.of(
                new CorpseLoot.Item("Fine Onyx Gemstone", 2),
                new CorpseLoot.Item("Enchanted Book (Ice Cold I)", 1),
                new CorpseLoot.Item("Umber Plate", 5000)), 5000, 1000, false), line(END).orElseThrow());
        assertTrue(line(END).isEmpty());
    }

    @Test
    void nextHeaderAndDeadlineFinishIncompleteBlocks() {
        line("  NEW CORPSE LOOT!");
        line("    Jewel");
        var first = line("  VANGUARD CORPSE LOOT!").orElseThrow();
        assertEquals(CorpseType.UNKNOWN, first.type());
        assertEquals("Jewel", first.items().getFirst().name());
        line("    Second");
        assertTrue(reader.expire(now.plusSeconds(2)).isEmpty());
        var second = reader.expire(now.plusSeconds(3)).orElseThrow();
        assertEquals(CorpseType.VANGUARD, second.type());
        assertEquals("Second", second.items().getFirst().name());
        assertTrue(line(END).isEmpty());
    }

    @Test
    void resourcefulExpiresAndAppliesOnce() {
        line(SAVED);
        now = now.plusSeconds(9);
        line("  UMBER CORPSE LOOT!");
        assertTrue(line(END).orElseThrow().keySaved());
        line("  UMBER CORPSE LOOT!");
        assertFalse(line(END).orElseThrow().keySaved());
        line(SAVED);
        now = now.plusSeconds(11);
        line("  TUNGSTEN CORPSE LOOT!");
        assertFalse(line(END).orElseThrow().keySaved());
    }

    @Test
    void typeKeys() {
        assertTrue(CorpseType.of("lapis").orElseThrow().key().isEmpty());
        assertEquals("UMBER_KEY", CorpseType.of("Umber").flatMap(CorpseType::key).orElseThrow());
        assertEquals("TUNGSTEN_KEY", CorpseType.of("TUNGSTEN").flatMap(CorpseType::key).orElseThrow());
        assertEquals("SKELETON_KEY", CorpseType.of("Vanguard").flatMap(CorpseType::key).orElseThrow());
        assertTrue(CorpseType.of("Future").isEmpty());
    }
}
