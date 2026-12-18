package io.github.maltenn.skyblockultimate.features.items;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.NpcShopPatterns.*;

class NpcShopPatternsTest {
    @Test
    void wholeLines() {
        for (var pattern : ALL) for (String example : pattern.examples()) {
            assertTrue(pattern.compiled().matcher(example).matches(), example);
        }
        for (String line : new String[]{"Coins", "1,500 Bits", "Purse: 1,000 Coins"}) {
            assertFalse(COST_COINS.compiled().matcher(line).matches());
        }
        for (String line : new String[]{"250 Copper", "Cost:", "Mana Cost: 50"}) {
            assertFalse(COST_ITEM.compiled().matcher(line).matches());
        }
        for (String line : new String[]{"Right Click to preview!", "Click to unlock!", "Right-Click for more trading options!"}) {
            assertFalse(CLICK.compiled().matcher(line).matches());
        }
        var currency = COST_CURRENCY.compiled().matcher("250 Copper");
        assertTrue(currency.matches());
        assertEquals("Copper", currency.group("name"));
        assertEquals("250", currency.group("amount"));
    }

    @Test
    void quantities() {
        item("Green Candy x80", "Green Candy", 80);
        item("Hunk of Blue Ice x32", "Hunk of Blue Ice", 32);
        item("Bat Talisman", "Bat Talisman", 1);
        item("10x Glacite Jewel", "Glacite Jewel", 10);
        item("Rusty Coin x1,024", "Rusty Coin", 1024);
        item("Gold medal x2", "Gold medal", 2);
    }

    private void item(String line, String name, long count) {
        var m = COST_ITEM.compiled().matcher(line);
        assertTrue(m.matches());
        assertEquals(name, m.group("name"));
        String n = m.group("before") == null ? m.group("after") : m.group("before");
        assertEquals(count, n == null ? 1 : Long.parseLong(n.replace(",", "")));
    }
}
