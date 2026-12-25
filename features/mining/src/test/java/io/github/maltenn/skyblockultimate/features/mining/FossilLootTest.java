package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FossilLootTest {
    private final FossilLoot reader = new FossilLoot();

    private Optional<FossilLoot.Dig> line(TextPattern pattern, String text) {
        var matcher = pattern.compiled().matcher(text);
        assertTrue(matcher.matches());
        return reader.accept(new TextMatch(pattern, text, matcher.toMatchResult()), Instant.EPOCH);
    }

    private Optional<FossilLoot.Dig> start() { return line(FossilPatterns.DONE, "  EXCAVATION COMPLETE"); }
    private Optional<FossilLoot.Dig> end() { return line(ChestPatterns.END, "▬".repeat(64)); }
    private void reward(String name) { assertTrue(line(NucleusProfitPatterns.REWARD, "    " + name).isEmpty()); }

    @Test
    void independentBlocks() {
        reward("Unrelated");
        assertTrue(end().isEmpty());
        start();
        reward("Tusk Fossil");
        reward("Fossil Essence x12");
        reward("Glacite Powder x400");
        assertEquals(new FossilLoot.Dig(List.of(new FossilLoot.Item("Tusk Fossil", 1)), 12, 400, false),
                end().orElseThrow());
        start();
        reward("2x Enchanted Book");
        assertEquals(new FossilLoot.Dig(List.of(new FossilLoot.Item("Enchanted Book", 2)), 0, 0, false),
                end().orElseThrow());
    }

    @Test
    void emptyImmediately() {
        assertTrue(line(FossilPatterns.EMPTY, "You didn't find anything. Maybe next time!").orElseThrow().empty());
        assertTrue(end().isEmpty());
    }

    @Test
    void headerAndDeadlineCloseExactlyOnce() {
        start();
        reward("+1,200 GLACITE POWDER");
        assertEquals(1200, start().orElseThrow().powder());
        reward("fossil dust x3");
        assertTrue(reader.expire(Instant.EPOCH.plusSeconds(2)).isEmpty());
        assertEquals(3, reader.expire(Instant.EPOCH.plusSeconds(3)).orElseThrow().dust());
        assertTrue(end().isEmpty());
    }
}
