package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class UpgradeWorthTest {
    private static UpgradeWorth worth(String id, String... lore) {
        SkyblockItem item = ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"}"), id, List.of(lore), 1).orElseThrow();
        return UpgradeWorth.of(item, MissingUpgrades.type(item));
    }

    /** A new book in the list has to be judged, not forgotten: until then nobody can say where it stands. */
    @Test
    void everyBookIsJudged() {
        var missing = new HashSet<>(EnchantBooks.load().books().keySet());
        missing.removeAll(UpgradeWorth.books());
        assertEquals(new HashSet<String>(), missing);
        var gone = new HashSet<>(UpgradeWorth.books());
        gone.removeAll(EnchantBooks.load().books().keySet());
        assertEquals(new HashSet<String>(), gone);
        for (String stat : UpgradeWorth.bookStats()) assertTrue(UpgradeWorth.anyJobUses(stat), stat);
    }

    @Test
    void aStatCountsForItsJobAlone() {
        var bow = worth("X", "Damage: +100", "Strength: +50", "LEGENDARY BOW");
        assertEquals("+3.0% damage", bow.stat("hit", 15).text());
        assertFalse(bow.stat("farming_fortune", 100).useful());
        var hoe = worth("X", "LEGENDARY FARMING TOOL");
        assertTrue(hoe.stat("farming_fortune", 10).useful());
        assertFalse(hoe.stat("strength", 100).useful());
        assertEquals("a must-have", hoe.book("delicate", 0, 5).orElseThrow().text());
        var staff = worth("HYPERION", "Damage: +260", "Strength: +150", "Intelligence: +350", "LEGENDARY SWORD");
        assertTrue(staff.book("smite", 5, 6).orElseThrow().percent() > staff.book("sharpness", 5, 6).orElseThrow().percent(),
                "an ability takes nothing from Sharpness");
    }

    @Test
    void whatNobodyKnowsIsNotJudged() {
        assertFalse(worth("X", "EPIC ACCESSORY").known());
        assertFalse(worth("X", "EPIC NECKLACE").known(), "no stats, no job");
        assertTrue(worth("X", "Strength: +5", "EPIC NECKLACE").known());
        assertTrue(worth("X", "LEGENDARY SWORD").book("no_such_book", 0, 1).isEmpty());
        assertEquals("", worth("X", "LEGENDARY SWORD").stats(Map.of()).text());
    }
}
