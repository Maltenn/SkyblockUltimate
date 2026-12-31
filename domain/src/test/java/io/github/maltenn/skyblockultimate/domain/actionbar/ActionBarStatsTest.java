package io.github.maltenn.skyblockultimate.domain.actionbar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class ActionBarStatsTest {
    private final PatternCatalog catalog = new PatternCatalog();

    ActionBarStatsTest() {
        ActionBarState.register(catalog);
    }

    @Test
    void readsTheLiveBarAndItsSpans() {
        // From testkit recordings/live/2026-12-14-guide-1.jsonl.
        String plain = "7,440/7,065     1,092     858/858 780     124/124     ";
        ActionBarState.Stats stats = ActionBarState.stats(catalog, plain);
        assertEquals(7440, stats.health());
        assertEquals(7065, stats.maxHealth());
        assertEquals(1092, stats.defense());
        assertEquals(858, stats.mana());
        assertEquals(858, stats.maxMana());
        assertEquals(780, stats.overflowMana());
        assertEquals(3, stats.spans().size());
        assertEquals("7,440/7,065", slice(plain, stats.spans().get(0)));
        assertEquals("1,092", slice(plain, stats.spans().get(1)));
        assertEquals("858/858 780", slice(plain, stats.spans().get(2)));
    }

    @Test
    void skillGainInPlaceOfDefence() {
        String plain = "8,540/7,140     +14.9 Combat (720,909,385/0)     707/1,438     ";
        ActionBarState.Stats stats = ActionBarState.stats(catalog, plain);
        assertTrue(stats.hasHealth() && stats.hasMana());
        assertFalse(stats.hasDefense());
        assertEquals(0, stats.overflowMana());
        assertEquals(List.of("8,540/7,140", "707/1,438"),
                stats.spans().stream().map(span -> slice(plain, span)).toList());
    }

    @Test
    void nothingToReadIsNone() {
        assertSame(ActionBarState.Stats.NONE, ActionBarState.stats(catalog, "§aKeep it up!"));
        assertSame(ActionBarState.Stats.NONE, ActionBarState.stats(catalog, "   "));
        assertSame(ActionBarState.Stats.NONE, ActionBarState.stats(catalog, "1450/1450     612 Defense"));
    }

    @Test
    void readsLegacyStatsAndLeavesAbilityTextAlone() {
        var stats = ActionBarState.stats(catalog, "1450/1450❤     612❈ Defense");
        assertEquals(1450, stats.health());
        assertEquals(612, stats.defense());
        String bar = "2259/2259❤     -20 Mana (Instant Transmission)     549/2676✎ Mana";
        assertEquals(List.of("2259/2259❤", "549/2676✎ Mana"),
                ActionBarState.stats(catalog, bar).spans().stream().map(span -> slice(bar, span)).toList());
    }

    @Test
    void smallStatsLeaveTheTextAndTheRestStays() {
        String bar = "5,232/5,232\uE010     10\u1750     -20 Mana (Instant Transmission)     3\uE050     +12 Undead Essence     "
                + "+2 SkyBlock XP (Pet Score) (20/100)     138/138\uE028     1,000s\uE020 Left     TREASURE: 5.2m     761/1,161\uE003 400\uE017";
        assertEquals(List.of("10\u1750", "-20 Mana (Instant Transmission)", "3\uE050", "+12 Undead Essence", "+2 SkyBlock XP (Pet Score) (20/100)"),
                ActionBarState.stats(catalog, bar, false, true, false).spans().stream().map(span -> slice(bar, span)).toList());
        String secrets = "5,232/5,232\uE010     3/7 Secrets";
        assertEquals(List.of("5,232/5,232\uE010"),
                ActionBarState.stats(catalog, secrets, true, true, true).spans().stream().map(span -> slice(secrets, span)).toList());
    }

    private static String slice(String plain, ActionBarState.Span span) {
        return plain.substring(span.start(), span.end());
    }
}
