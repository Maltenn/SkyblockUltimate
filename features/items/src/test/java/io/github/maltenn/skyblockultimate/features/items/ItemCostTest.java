package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.EssencePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ItemCostTest {
    @Test
    void repeatedRowsUseCurrentSettingsAndPattern() {
        var memo = new TextMemo<>(MinionStatus::entry);
        var widget = new TabWidget("Minions", "Minions: 3/26", List.of("2x Snow XI [BLOCKED]"), true);
        assertEquals(1, MinionStatus.read(widget, memo).orElseThrow().attention("ACTIVE").size());
        assertTrue(MinionStatus.read(widget, memo).orElseThrow().attention("active, blocked").isEmpty());
        try {
            TextPattern.applyRemote(Map.of(), MinionPatterns.ENTRY.key()::equals);
            assertTrue(MinionStatus.read(widget, memo).orElseThrow().entries().isEmpty());
        } finally {
            TextPattern.applyRemote(Map.of(), ignored -> false);
        }
        assertEquals(1, MinionStatus.read(widget, memo).orElseThrow().entries().size());
    }

    @Test
    void remoteWordingCanDropTheLiteral() {
        var label = EssencePatterns.LABEL;
        for (String example : label.examples()) assertTrue(ItemMatches.matches(label, example, "Cost"));
        try {
            var replacement = new PatternOverride("Replacement", List.of("Replacement"));
            TextPattern.applyRemote(Map.of(label.key(), replacement), ignored -> false);
            assertTrue(ItemMatches.matches(label, "Replacement", "Cost"));
            assertFalse(ItemMatches.matches(label, "Cost", "Cost"));
        } finally {
            TextPattern.applyRemote(Map.of(), ignored -> false);
        }
    }

    @Test
    void consecutiveNumbersKeepRoundingAndSigns() {
        assertEquals("1.3M", Format.coins(1_250_000));
        assertEquals("−42.8", Format.coins(-42.75));
        assertEquals("1M", Format.shortNumber(999_990));
        assertEquals("0", Format.coins(0));
    }
}
