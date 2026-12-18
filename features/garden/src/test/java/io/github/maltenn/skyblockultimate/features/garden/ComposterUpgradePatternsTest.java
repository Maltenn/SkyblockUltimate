package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.ComposterUpgradePatterns.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ComposterUpgradePatternsTest {
    @Test void examples() {
        for (var pattern : ALL) for (String line : pattern.examples()) {
            assertTrue(pattern.compiled().matcher(line).matches());
        }
        for (String line : CURRENCY.examples()) {
            var match = CURRENCY.compiled().matcher(line);
            assertTrue(match.matches());
            assertEquals(line.split(" ")[0], match.group("amount"));
        }
        check("Jacob's Ticket x32", null, "Jacob's Ticket", "32");
        check("1x Enchanted Sugar Cane", "1", "Enchanted Sugar Cane", null);
        check("Hoe of Greatest Tilling", null, "Hoe of Greatest Tilling", null);
        check("Enchanted Hay Bale x1,024", null, "Enchanted Hay Bale", "1,024");
        assertFalse(COST.compiled().matcher("Upgrade Cost").matches());
        assertFalse(READY.compiled().matcher("Right Click to upgrade!").matches());
        assertFalse(CURRENCY.compiled().matcher("Copper").matches());
        assertFalse(ITEM.compiled().matcher("1x Cactus x2").matches());
    }

    private void check(String line, String before, String item, String after) {
        var match = ITEM.compiled().matcher(line);
        assertTrue(match.matches());
        assertEquals(before, match.group("before"));
        assertEquals(item, match.group("item"));
        assertEquals(after, match.group("after"));
    }
}
