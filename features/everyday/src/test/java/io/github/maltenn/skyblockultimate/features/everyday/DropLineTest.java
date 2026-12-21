package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import org.junit.jupiter.api.Test;

class DropLineTest {
    static DropLine parse(String text) {
        var pattern = ChatAlerts.RARE_DROP;
        var matcher = pattern.compiled().matcher(text);
        assertTrue(matcher.matches(), text);
        return DropLine.of(new TextMatch(pattern, text, matcher));
    }

    @Test
    void allExamples() {
        var examples = ChatAlerts.RARE_DROP.examples().iterator();
        check(examples.next(), "rare", "Enchanted Ender Pearl", 1, 120, 0);
        check(examples.next(), "crazy_rare", "Judgement Core", 1, 0, 0);
        check(examples.next(), "very_rare", "Summoning Eye", 1, 0, 0);
        check(examples.next(), "rare", "Enchanted Book", 1, 0, 0);
        check(examples.next(), "rare", "Enchanted Book", 1, 208, 0);
        check(examples.next(), "rare", "Enchanted Book", 1, 208, 0);
        check(examples.next(), "rare", "Enchanted Book", 1, 208, 0);
        check(examples.next(), "rare", "Griffin Feather", 1, 0, 0);
        check(examples.next(), "rare", "Enchanted Melon Slice", 48, 0, 0);
        check(examples.next(), "rare", "Mutant Nether Wart", 9, 0, 134);
        check(examples.next(), "rare", "Wings of Harmony Vinyl", 1, 0, 139.5);
        check(examples.next(), "rare", "Not Just a Pest Vinyl (Cocoaleech)", 1, 0, 0);
        check(examples.next(), "rare", "DynaMITES Vinyl", 1, 0, 130);
        check(examples.next(), "rare", "Enchanted Book", 1, 208, 0);
        check(examples.next(), "rare", "Mutant Nether Wart", 9, 0, 134);
        check(examples.next(), "rare", "Wings of Harmony Vinyl", 1, 0, 139.5);
        check(examples.next(), "rare", "DynaMITES Vinyl", 1, 0, 130);
        check(examples.next(), "pet", "Baby Yeti", 1, 168, 0);
        check(examples.next(), "pet", "Baby Yeti", 1, 168, 0);
        check(examples.next(), "pet", "Slug", 1, 0, 1300);
        check(examples.next(), "pet", "Rat", 1, 0, 0);
        check(examples.next(), "rare", "Sorrow", 1, 183, 0);
        check(examples.next(), "rare", "Mythos Fragment", 1, 0, 0);
        check(examples.next(), "pray_to_rngesus", "Judgement Core", 1, 0, 0);
        check(examples.next(), "very_rare", "Foul Flesh", 2, 0, 0);
        check(examples.next(), "crazy_rare", "Scythe Blade", 1, 250, 0);
        check(examples.next(), "rare", "Revenant Viscera", 1, 124, 0);
        check(examples.next(), "insane", "Judgement Core", 1, 0, 0);
        check(examples.next(), "crazy_rare", "Brimstone Handle", 1, 140, 0);
        check(examples.next(), "rare", "Foul Flesh", 1, 208, 0);
        check(examples.next(), "rare", "Foul Flesh", 1, 0, 0);
        check(examples.next(), "rare", "Sorrow", 1, 210, 0);
        check(examples.next(), "rare", "Sorrow", 1, 210, 0);
        check(examples.next(), "rare", "Plasma", 1, 183, 0);
        check(examples.next(), "pet", "Slug", 1, 0, 78);
        check(examples.next(), "pet", "Slug", 1, 0, 140);
        assertFalse(examples.hasNext());
        check("RARE DROP! 1,234x Sorrow (+1,002 Magic Find)", "rare", "Sorrow", 1234, 1002, 0);
    }

    private void check(String text, String rarity, String item, long count, long mf, double bonus) {
        var line = parse(text);
        assertEquals(item, line.item(), text);
        assertEquals(rarity, line.rarity(), text);
        assertEquals(count, line.count(), text);
        assertEquals(mf, line.magicFind().orElse(0), text);
        assertEquals(bonus, line.bonus().orElse(0), text);
    }
}
