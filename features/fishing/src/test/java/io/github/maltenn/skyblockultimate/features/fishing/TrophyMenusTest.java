package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.features.fishing.TrophyCollection.Rank;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;

class TrophyMenusTest {
    private static MenuItem item(int slot, String name, List<String> lines) {
        return new MenuItem(slot, "minecraft:player_head", Optional.empty(), 1, name, lines);
    }

    @Test
    void caughtTiersHaveACheckNotOnlyAColor() {
        String row = TrophyMenus.row("Moldfin", 0b0101, TrophyCollection.Rank.NONE).toString();
        assertTrue(row.contains("text=B✓") && row.contains("text= S,") && row.contains("text= G✓") && row.contains("text= D,"), row);
    }

    /** The menu shows every fish and frog already: the panel names the ones that count next (docs/quiet-screen.md). */
    @Test
    void thePanelsNameOnlyWhatCountsNext() {
        var none = new TrophyInventory.Totals(0, 0, 0, 0, OptionalDouble.empty(), Map.of());
        String fish = TrophyMenus.panel(new TrophyCollection(), none, 3, null).toString();
        assertEquals(6, fish.split("text=B,", -1).length - 1, fish);
        assertTrue(fish.contains("+12 more") && !fish.contains("Missing"), fish);
        String frogs = FrogMenus.panel(new FrogBook()).toString();
        assertEquals(6, frogs.split("text=B,", -1).length - 1, frogs);
        assertTrue(frogs.contains("+6 more"), frogs);
    }

    @Test
    void filletButtonCanAppearAndDisappearUnderTheSameTitle() {
        var menus = new TrophyMenus();
        var empty = new Menu("unknown", "Odger", Optional.empty(), 54, List.of());
        var loaded = new Menu("unknown", "Odger", Optional.empty(), 54,
                List.of(item(3, "Fillet Trophy Fish", List.of())));
        assertFalse(menus.relevant(empty));
        assertTrue(menus.relevant(loaded));
        assertTrue(menus.relevant(loaded));
        try {
            TextPattern.applyRemote(Map.of(), TrophyMenus.FILLET.key()::equals);
            assertFalse(menus.relevant(loaded));
        } finally {
            TextPattern.applyRemote(Map.of(), id -> false);
        }
        assertTrue(menus.relevant(loaded));
        assertFalse(menus.relevant(empty));
    }

    @Test
    void onlyCompleteRowsCanReplaceHistory() {
        var lines = List.of(" Bronze ✔ (12)", "silver ✖", "Gold ✔ (1,204)", "Diamond ✖");
        for (String title : List.of("Trophy Fish", "Trophy Fishing")) {
            var menu = new Menu("unknown", title, Optional.empty(), 54, List.of(
                    item(0, "Moldfin", lines),
                    item(1, "Vanille", lines.subList(0, 3)),
                    new MenuItem(2, "minecraft:gray_dye", Optional.empty(), 1, "Blobfish", lines),
                    item(3, "Adept Trophy Fisher", List.of("Caught 14 / 18"))));
            assertEquals(Map.of("moldfin", Map.of(TrophyTier.BRONZE, 12L, TrophyTier.SILVER, 0L,
                    TrophyTier.GOLD, 1204L, TrophyTier.DIAMOND, 0L)), TrophyMenus.read(menu));
            assertEquals(new TrophyMenus.Progress(Rank.ADEPT, 14, 18),
                    TrophyMenus.progress(menu, Rank.ADEPT).orElseThrow());
        }
    }

    @Test
    void compactCountsAndHyphenatedNames() {
        var menu = new Menu("unknown", "Trophy Fish", Optional.empty(), 54, List.of(
                item(0, "Obfuscated-1", List.of(" Bronze ✔ (1.2k)", "Silver ✖", "Gold ✔ (1)", "Diamond ✖"))));
        assertEquals(1200L, TrophyMenus.read(menu).get("obfuscated_1").get(TrophyTier.BRONZE));
    }

    @Test
    void patternsAreWholeLines() {
        for (var pattern : List.of(TrophyMenus.TITLE, TrophyMenus.TIER, TrophyMenus.RANK, TrophyMenus.CAUGHT, TrophyMenus.FILLET)) {
            for (String line : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(line).matches());
                assertFalse(pattern.compiled().matcher(line + "!").matches());
            }
            assertFalse(pattern.compiled().matcher("Bronze Hunter Helmet").matches());
        }
        assertFalse(TrophyMenus.TIER.compiled().matcher("Caught 3 / 18").matches());
        assertFalse(TrophyMenus.TIER.compiled().matcher("Gold ✔ (1,2)").matches());
        assertTrue(TrophyMenus.CAUGHT.compiled().matcher("Caught 3/18").matches());
    }
}
