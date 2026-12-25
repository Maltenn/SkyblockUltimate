package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GiftPatternsTest {
    @Test
    void catalogue() {
        for (var pattern : GiftPatterns.ALL) {
            for (var line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches(), line);
        }
        for (String line : List.of("RARE DROP! Enchanted Book", "SPOOKY! A Trick or Treat Chest has appeared!",
                "TREE GIFT", "☺ There is a Green Jerry!", "[VIP] Alex: COMMON! +500 Combat XP gift with Steve!")) {
            assertFalse(GiftPatterns.REWARD.compiled().matcher(line).matches());
        }
    }

    static TextMatch match(String text) {
        var matcher = GiftPatterns.REWARD.compiled().matcher(text);
        assertTrue(matcher.matches(), text);
        return new TextMatch(GiftPatterns.REWARD, text, matcher);
    }

    static GiftPatterns.Reward parse(String prefix) {
        return GiftPatterns.reward(match(prefix + " gift with [MVP++] Alex!"), name -> Optional.empty());
    }

    @Test
    void kindsAndAmounts() {
        assertEquals("santa", parse("SANTA! Something").rarity());
        assertEquals("party", parse("PARTY TIER! Something").rarity());
        assertEquals("Alex", parse("PARTY! Something").partner());
        assertEquals(5000, parse("RARE! +5,000 Coins").amount());
        assertEquals("Some Skill", parse("COMMON! +1,500 Some Skill XP").item());
        assertEquals("POTION_FORAGING_XP_BOOST;3", parse("RARE! Foraging XP Boost III Potion").item());
        assertEquals("ENCHANTMENT_LOOTING_NEW_4", parse("RARE! Looting IV").item());
        assertEquals("ENCHANTMENT_LUCK_6", parse("RARE! Luck VI").item());
        assertEquals("ICE_RUNE;1", parse("RARE! ◆ Ice Rune").item());
        assertEquals("item", parse("SWEET! Looting IV").kind());
        assertEquals("item", GiftPatterns.reward(match("RARE! Looting IV gift with Alex!"),
                name -> Optional.of("KNOWN")).kind());
        for (var stack : List.of("2x Snow", "Snow x2")) {
            var item = parse("COMMON! " + stack);
            assertEquals(2, item.amount());
            assertEquals("Snow", item.item());
        }
    }

    @Test
    void namesAndMenu() {
        for (var prefix : List.of("", "[VIP] ")) {
            var m = GiftPatterns.UNIQUE.compiled().matcher("+1 Unique Gift given! To " + prefix + "oBlazin!");
            assertTrue(m.matches());
            assertEquals("oBlazin", m.group("player"));
        }
        for (var n : List.of("123", "1,234")) {
            var m = GiftPatterns.PLAYERS.compiled().matcher("Unique Players Gifted: " + n);
            assertTrue(m.matches());
            assertEquals(n, m.group("amount"));
        }
        assertTrue(GiftPatterns.STARS.compiled().matcher("EXTRA! +1 North Star").matches());
    }
}
