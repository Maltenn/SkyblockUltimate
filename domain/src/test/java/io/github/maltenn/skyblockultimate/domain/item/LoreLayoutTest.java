package io.github.maltenn.skyblockultimate.domain.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.item.LoreLayout.Kind;
import io.github.maltenn.skyblockultimate.domain.item.LoreLayout.Section;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Lore wording from Skyblocker's ItemUtilsTest.java and SkyHanni's PetStoragePatterns.kt. */
class LoreLayoutTest {
    private static LoreLayout read(List<String> lines, int... enchants) {
        LoreLayout layout = LoreLayout.of(lines, i -> IntStream.of(enchants).anyMatch(e -> e == i), TextPattern::compiled);
        // Whatever the lore says: every line once, in order, except the rarity line.
        int next = 0;
        for (Section section : layout.sections()) {
            if (layout.rarityLine().isPresent() && layout.rarityLine().getAsInt() == next) next++;
            assertEquals(next, section.from(), section.toString());
            assertTrue(section.to() > section.from());
            next = section.to();
        }
        if (layout.rarityLine().isPresent() && layout.rarityLine().getAsInt() == next) next++;
        assertEquals(lines.size(), next);
        return layout;
    }

    private static List<Kind> kinds(LoreLayout layout) {
        return layout.sections().stream().map(Section::kind).toList();
    }

    @Test
    void sword() {
        var layout = read(List.of("Gear Score: 1851 (5000)", "Damage: +377 (+30) (+2,205)",
                "Bonus Attack Speed: +7% (+7%) (+10.85%)", " [☤] [⚔]", "", "Ultimate Wise V, Champion X, Cleave VI",
                "Critical VI, Cubism V", "", "Deals +50% damage to Withers.", "Grants +1 ❁ Damage and +2 ❈",
                "Defense per Catacombs level.", "", "Scroll Abilities:", "Ability: Wither Impact  RIGHT CLICK",
                "Teleport 10 blocks ahead of you.", "Mana Cost: 150", "", "a MYTHIC DUNGEON SWORD a"), 5, 6);
        assertEquals(List.of(Kind.STATS, Kind.GEMS, Kind.GAP, Kind.ENCHANTS, Kind.GAP, Kind.TEXT, Kind.GAP, Kind.TEXT,
                Kind.ABILITY, Kind.GAP), kinds(layout));
        assertEquals(Optional.of(Rarity.MYTHIC), layout.rarity());
        assertEquals("DUNGEON SWORD", layout.type());
        var ability = layout.sections().get(8);
        assertEquals("Wither Impact", ability.title());
        assertEquals("RIGHT · 150 Mana", ability.side());
        assertEquals(List.of(15), ability.costs());
    }

    @Test
    void drillFuelAndCooldown() {
        var layout = read(List.of("Breaking Power 10", "", "Mining Speed: +1,810 [+50] (+60) (+100)", "", "Fuel: 5,395/10k", "",
                "Ability: Mining Speed Boost  RIGHT CLICK", "Grants +300% ⸕ Mining Speed for", "20s.", "Cooldown: 120s", "",
                "a MYTHIC DRILL a"));
        assertEquals(List.of(Kind.TEXT, Kind.GAP, Kind.STATS, Kind.GAP, Kind.PROGRESS, Kind.GAP, Kind.ABILITY, Kind.GAP), kinds(layout));
        assertEquals(.5395, layout.sections().get(4).fraction(), 1e-9);
        assertEquals("RIGHT · 120s", layout.sections().get(6).side());
    }

    @Test
    void auctionLinesStayBelowTheRarity() {
        var layout = read(List.of("Health: +300 (+1,005)", "", "Full Set Bonus: Witherborn (2/4)",
                "Spawns a wither minion every 30", "", "This item can be reforged!", "SHINY LEGENDARY DUNGEON CHESTPLATE",
                "-----------------", "Seller: [MVP+] Someone", "Buy it now: 21,000,000 coins", "", "Click to inspect!"));
        assertEquals(6, layout.rarityLine().orElseThrow());
        assertEquals(Optional.of(Rarity.LEGENDARY), layout.rarity());
        assertEquals(List.of(Kind.STATS, Kind.GAP, Kind.ABILITY, Kind.GAP, Kind.TEXT, Kind.RULE, Kind.TEXT, Kind.GAP, Kind.TEXT),
                kinds(layout));
        assertEquals("2/4 worn", layout.sections().get(2).side());
    }

    @Test
    void petProgress() {
        var layout = read(List.of("Combat Pet", "", "Strength: +45", "", "Held Item: Antique Remedies", "",
                "Progress to Level 183: 63.2%", "                    1.2M/1.9M", "", "LEGENDARY"));
        var progress = layout.sections().get(6);
        assertEquals(Kind.PROGRESS, progress.kind());
        assertEquals(.632, progress.fraction(), 1e-9);
        assertEquals(8, progress.to());
        assertEquals(1, read(List.of("MAX LEVEL", "▸ 29,079,797 XP")).sections().getFirst().fraction());
    }

    @Test
    void unknownTextIsKeptAndMenusHaveNoRarity() {
        var layout = read(List.of("View your equipment, stats,", "and more!", "", "Combat: 12 of 30", "Something: +new",
                "Click to view!"));
        assertTrue(layout.rarity().isEmpty());
        assertEquals(List.of(Kind.TEXT, Kind.GAP, Kind.TEXT), kinds(layout));
        assertTrue(read(List.of()).sections().isEmpty());
    }

    /** SkyHanni's captured dungeon sword labels its gem slots. */
    @Test
    void labelledGemSlots() {
        var layout = read(List.of("Gear Score: 615", "Damage: +260", "Gemstones: [✎] [⚔]", "", "LEGENDARY DUNGEON SWORD"));
        assertEquals(List.of(Kind.STATS, Kind.GEMS, Kind.GAP), kinds(layout));
    }

    @Test
    void starsInNames() {
        assertEquals(new LoreLayout.Name("Heroic Astraea", 5, 5), LoreLayout.name("Heroic Astraea ✪✪✪✪✪➎", TextPattern::compiled));
        assertEquals(new LoreLayout.Name("Hyperion", 3, 0), LoreLayout.name("Hyperion ✪✪✪", TextPattern::compiled));
        assertEquals(new LoreLayout.Name("Enchanted Book", 0, 0), LoreLayout.name("Enchanted Book", TextPattern::compiled));
    }
}
