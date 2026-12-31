package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;

class BestiaryPageTest {
    static MenuItem item(int slot, String name, String... lore) {
        return new MenuItem(slot, "stone", Optional.empty(), 1, name, List.of(lore), false);
    }

    static Optional<BestiaryPage> page(String title, MenuItem... items) {
        return BestiaryPage.read(new Menu("unknown", title, Optional.empty(), 54, List.of(items)), 1);
    }

    @Test
    void areaCountsAndSearchEvidence() {
        var root = page("Bestiary", item(11, "Fishing", "Families Found 9/10", "Families Completed: 60%",
                "                    6/10"), item(12, "Bestiary Milestone CCCXX")).orElseThrow();
        assertEquals(BestiaryPage.Kind.AREAS, root.kind());
        assertEquals(320, root.milestone().orElseThrow());
        assertEquals(9, root.areas().getFirst().found().orElseThrow());
        assertEquals(6, root.areas().getFirst().completed().orElseThrow());
        assertEquals(10, root.areas().getFirst().total());
        // SkyHanni reads the count from the bar line under a bare "Families Found" line, by its last word.
        var bare = page("Bestiary", item(11, "Fishing", "Families Found", "                    9/10",
                "Families Completed", "━━━━━━━━━━━━━━━━━━━━ 6/10")).orElseThrow();
        assertEquals(9, bare.areas().getFirst().found().orElseThrow());
        assertEquals(6, bare.areas().getFirst().completed().orElseThrow());
        assertEquals(10, bare.areas().getFirst().total());
        assertTrue(page("Farming ➜ Wheat", item(1, "Wheat", "9/10")).isEmpty());
        assertTrue(page("Search Results", item(1, "Book", "Overall Progress: 55.2%")).isEmpty());
        assertTrue(page("Search Results", item(1, "Squid", "Kills: 3")).isPresent());
    }

    @Test
    void families() {
        var page = page("(1/2) Bestiary ➜ The Catacombs",
                item(4, "The Catacombs", "Families Completed 6/10", "Kills: 1,234"),
                item(10, "Cave Spider V", "Kills: 1,234", "Progress to Tier VI: 26%", "   9/21",
                        "Overall Progress: 55.2%", "  1.2k/2k", "+54 ★ Magic Find", "Capped at Tier 20"),
                item(11, "Bat", "You haven't unlocked this Family yet!"),
                item(12, "Zombie", "Kills: 0", "Progress to Tier I: 0%", "0/5"),
                item(13, "Spider IV", "Overall Progress: 100% (MAX!)", "6/6"),
                item(14, "Broken", "Kills: 999999999999999999999999"),
                item(15, "Junk", "Kills: lots", "6/6")).orElseThrow();
        assertEquals(BestiaryPage.Kind.FAMILIES, page.kind());
        assertEquals(4, page.families().size());
        Family f = page.families().getFirst();
        assertEquals(12, f.leftToNext().orElseThrow());
        assertEquals(766, f.leftToMax().orElseThrow());
        assertFalse(f.exact());
        assertEquals(20, f.cap().orElseThrow());
        assertEquals(54, f.magicFind().orElseThrow());
        assertTrue(page.families().get(1).locked());
        assertEquals(0, page.families().get(2).tier().orElseThrow());
        assertTrue(page.families().getLast().complete());
        assertTrue(page.families().getLast().leftToMax().isEmpty());
    }

    @Test
    void liveLoreLosesTheMagicFindIcon() {
        // Shape of a page in a live recording (2026-12-14). The icon is gone and leaves two spaces.
        var page = page("Bestiary ➜ Your Island", item(10, "Creeper II", "Kills: 14", "+6  Magic Find",
                "Progress to Tier III: 28%", "                    14/50", "Capped at Tier V")).orElseThrow();
        var family = page.families().getFirst();
        assertEquals(6, family.magicFind().orElseThrow());
        assertEquals(5, family.cap().orElseThrow());
        assertEquals(36, family.leftToNext().orElseThrow());
    }

    @Test
    void hiddenAndVariants() {
        var f = item(4, "Blobfish XIV", "Kills: 29,614", "Progress to Tier XV: 57.1%", "  29.6k/40,000",
                "Overall Progress: HIDDEN");
        var page = page("Fishing ➜ Spooky", f).orElseThrow();
        assertTrue(page.progressHidden());
        assertEquals(10386, page.families().getFirst().leftToNext().orElseThrow());
        assertTrue(page.families().getFirst().leftToMax().isEmpty());
        var single = page("Fishing ➜ Blobfish", f, item(12, "[Lv40] Endermite", "Kills: 10")).orElseThrow();
        assertEquals(BestiaryPage.Kind.VARIANTS, single.kind());
        assertEquals(1, single.families().size());
    }

    @Test
    void goalsOfTheSkyBlockGuideAreNoFamilies() {
        // From a live recording (2026-12-14): the guide's title and goals have the shape of a Bestiary page.
        assertTrue(page("(1/3) Guide ➜ Professional", item(41, "✖ Inferno Demonlord Tier IV",
                "Defeat Inferno Demonlord Tier IV.", "", "Total Worth: +100 XP", "", "Progress to Tier IV: 0%",
                "                    0/4"), item(42, "✖ Dungeon Floors", "2 tasks")).isEmpty());
        // What was saved from it before goes.
        assertThrows(IllegalArgumentException.class, () -> BestiaryMemory.decode("inferno_demonlord_tier",
                "1;5;3;-1;true;4;-1;-1;-1;false;false;Professional;✖ Inferno Demonlord Tier"));
    }
}
