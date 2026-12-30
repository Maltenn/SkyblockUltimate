package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.api.item.LoreLine;
import io.github.maltenn.skyblockultimate.api.item.LoreSpan;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.WornSnapshot;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ItemCompareTest {
    private static final SkyblockItem WORN = item("NECRON_CHESTPLATE", "Necron's Chestplate", "worn",
            ",\"enchantments\":{\"growth\":5,\"rejuvenate\":5},\"upgrade_level\":5",
            "Health: +335 (+75) (+1,005)", "Defense: +150 (+700)", "Strength: +40 (+184)", "Crit Damage: +30% (+138%)", "",
            "Growth V, Rejuvenate V", "", "Full Set Bonus: Witherborn (4/4)", "", "LEGENDARY DUNGEON CHESTPLATE");
    private static final SkyblockItem SWORD = item("LIVID_DAGGER", "Livid Dagger", "sword", "",
            "Damage: +210", "Strength: +60", "Crit Chance: +100%", "LEGENDARY DUNGEON SWORD");

    @TempDir Path folder;
    private ReplayHarness game;
    private Instant now = Instant.parse("2026-12-30T12:00:00Z");

    private static SkyblockItem item(String id, String name, String uuid, String fields, String... lore) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\",\"uuid\":\"" + uuid + "\"" + fields + "}"), name,
                List.of(lore), 1).orElseThrow();
    }

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        game.kernel().events().post(new WornSnapshot(Map.of(38, WORN)));
        game.kernel().events().post(new InventorySnapshot(Map.of(2, SWORD)));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private List<LoreLine> lines(SkyblockItem item) {
        return game.services().tooltips().comparison(item);
    }

    private List<String> text(SkyblockItem item) {
        return lines(item).stream().map(LoreLine::plain).toList();
    }

    private void pin(SkyblockItem item) {
        game.kernel().events().post(new ItemKeyPressed("compare_pin", Optional.of(item), item.name(), item.lore(), Optional.empty()));
    }

    @Test
    void aCopyWithOtherUpgradesSaysWhatItChanges() {
        var other = item("NECRON_CHESTPLATE", "Ancient Necron's Chestplate", "other",
                ",\"enchantments\":{\"growth\":6,\"ultimate_legion\":5},\"upgrade_level\":7",
                "Health: +350 (+90) (+1,400)", "Defense: +150 (+850)", "Strength: +75 (+35) (+345)", "Crit Damage: +30% (+165%)",
                "Speed: +5", "", "Growth VI, Legion V", "", "Full Set Bonus: Witherborn (0/4)", "", "LEGENDARY DUNGEON CHESTPLATE");
        assertEquals(List.of("Compared with: Necron's Chestplate",
                "Overall: +6.7% damage, +3.9% defense",
                "Stars: 7 +2",
                "Health: 350 +15 (+395)",
                "Defense: 150 ±0 (+150)",
                "Strength: 75 +35 (+161)",
                "Crit Damage: 30% ±0 (+27%)",
                "Speed: 5 +5",
                "Gained: Legion V, Growth VI (was V)",
                "Lost: Rejuvenate V",
                "Shift: pin this one"), text(other));
    }

    @Test
    void anotherPieceNamesTheBonusesAndLossesAreRed() {
        var other = item("SHADOW_ASSASSIN_CHESTPLATE", "Shadow Assassin Chestplate", "sa", ",\"enchantments\":{\"growth\":5}",
                "Health: +200 (+600)", "Defense: +95 (+300)", "Strength: +25 (+80)", "Crit Damage: +25% (+80%)", "Speed: +7",
                "Full Set Bonus: Shadow Assassin (0/4)", "EPIC DUNGEON CHESTPLATE");
        var said = text(other);
        assertEquals("Without bonuses: −8.4% defense, −1.8% damage", said.get(1));
        assertTrue(said.contains("Health: 200 −135 (−405)"), said.toString());
        assertTrue(said.contains("Bonus lost: Witherborn (had 1 of 4)"), said.toString());
        assertTrue(said.contains("Bonus gained: Shadow Assassin (1 of 4)"), said.toString());
        var health = lines(other).stream().filter(line -> line.plain().startsWith("Health")).findFirst().orElseThrow();
        assertEquals(List.of(TooltipLine.GRAY, 0xFFFFFF, TooltipLine.RED, 0x808080),
                health.spans().stream().map(LoreSpan::rgb).toList());
    }

    @Test
    void inADungeonTheDungeonNumbersCount() {
        game.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "dungeon", null));
        game.kernel().events().post(new WornSnapshot(Map.of(38, WORN)));
        var other = item("NECRON_CHESTPLATE", "Necron's Chestplate", "other", ",\"upgrade_level\":5",
                "Health: +260 (+905)", "Defense: +150 (+700)", "Strength: +40 (+184)", "Crit Damage: +30% (+138%)",
                "LEGENDARY DUNGEON CHESTPLATE");
        var said = text(other);
        assertTrue(said.contains("Health: 905 −100"), said.toString());
        assertFalse(said.toString().contains("Overall"), "the tables are not made for dungeon numbers");
    }

    @Test
    void weaponsAreComparedWithTheHotbarAndDifferentOnesAreNotJudged() {
        var axe = item("GIANTS_SWORD", "Giant's Sword", "gs", "", "Damage: +500", "Ability: Giant's Slam  RIGHT CLICK",
                "LEGENDARY DUNGEON SWORD");
        assertEquals(List.of("Compared with: Livid Dagger", "Damage: 500 +290", "Strength: 0 −60", "Crit Chance: 0% −100%",
                "Ability gained: Giant's Slam", "Shift: pin this one"), text(axe));
        assertEquals(List.of(), text(SWORD), "the only sword stands beside nothing");
        assertEquals(List.of("Nothing like it in the hotbar"),
                text(item("RUNAANS_BOW", "Runaan's Bow", "bow", "", "Damage: +160", "LEGENDARY BOW")));
        assertEquals(List.of(), text(item("SPEED_TALISMAN", "Speed Talisman", "t", "", "Speed: +1", "COMMON ACCESSORY")));
        assertEquals(List.of(), text(item("COAL", "Coal", "c", "", "COMMON")));
    }

    @Test
    void aToolWithTheSameJobStandsBeforeTheOneInTheHand() {
        var hyperion = item("HYPERION", "Hyperion", "h1", "", "Damage: +260", "Intelligence: +350", "LEGENDARY DUNGEON SWORD");
        game.kernel().events().post(new InventorySnapshot(Map.of(0, SWORD, 5, hyperion)));
        var scylla = item("VALKYRIE", "Valkyrie", "v", "", "Damage: +270", "Strength: +145", "Intelligence: +60",
                "LEGENDARY DUNGEON SWORD");
        var astraea = item("HYPERION", "Heroic Hyperion", "h2", "", "Damage: +260", "Intelligence: +425", "LEGENDARY DUNGEON SWORD");
        assertEquals("Compared with: Hyperion", text(astraea).getFirst());
        assertEquals("Overall: +2.7% damage", text(astraea).get(1));
        assertFalse(text(scylla).toString().contains("Overall"));
    }

    @Test
    void wornPieceAndMissingOnes() {
        assertEquals(List.of(), text(WORN));
        var boots = item("FARMER_BOOTS", "Farmer Boots", "b", "", "Health: +100", "Speed: +2", "RARE BOOTS");
        assertEquals(List.of("Nothing worn there yet", "Health: 100 +100", "Speed: 2 +2", "Shift: pin this one"), text(boots));
        var belt = item("ADAPTIVE_BELT", "Adaptive Belt", "a", "", "Health: +10", "RARE BELT");
        assertEquals(List.of("Open the Equipment menu once to compare"), text(belt));
    }

    @Test
    void equipmentComesFromTheMenu() {
        var lore = List.of("Health: +50", "Defense: +30 (+10)", "Strength: +10", "", "EPIC BELT").stream().map(GameText::of).toList();
        game.accept(new Facts.MenuOpened(4, GameText.of("Your Equipment and Stats"), 54));
        game.accept(new Facts.MenuContents(4, List.of(
                new SlotItem(19, "minecraft:leather", "MOLTEN_BELT", 1, GameText.of("Molten Belt"), lore),
                new SlotItem(49, "minecraft:barrier", null, 1, GameText.of("Close"), List.of()))));
        var said = text(item("ADAPTIVE_BELT", "Adaptive Belt", "a", "", "Health: +10", "Defense: +45", "RARE BELT"));
        assertEquals("Compared with: Molten Belt", said.getFirst());
        assertTrue(said.containsAll(List.of("Health: 10 −40", "Defense: 45 +15", "Strength: 0 −10")), said.toString());
        assertEquals(List.of(), text(item("MOLTEN_BELT", "Molten Belt", "m", "", "Health: +50", "Defense: +30 (+10)",
                "Strength: +10", "EPIC BELT")), "the worn one itself");
    }

    @Test
    void aPinnedPieceTakesThePlaceUntilItIsPinnedAgain() {
        var one = item("AMBER_NECKLACE", "Ring One", "1", "", "Speed: +5", "RARE ACCESSORY");
        var two = item("OTHER_RING", "Ring Two", "2", "", "Speed: +8", "EPIC ACCESSORY");
        assertEquals(List.of(), text(two));
        pin(one);
        assertEquals("Pinned to compare with", text(one).getFirst());
        assertEquals(List.of("Compared with: Ring One (pinned)", "Speed: 8 +3", "Shift: pin this one"), text(two));
        pin(one);
        assertEquals(List.of(), text(two));
        pin(one);
        now = now.plusSeconds(601);
        assertEquals(List.of(), text(two), "forgotten when nobody used it");
        pin(item("COAL", "Coal", "c", "", "COMMON"));
        assertEquals(List.of(), text(two));
    }

    @Test
    void theAuctionPriceStandsAgainstWhatYoursIsWorth() {
        game.prices().lowestBin("NECRON_CHESTPLATE", 10e6);
        var worn = item("NECRON_CHESTPLATE", "Necron's Chestplate", "plain", "", "Health: +260", "LEGENDARY DUNGEON CHESTPLATE");
        game.kernel().events().post(new WornSnapshot(Map.of(38, worn)));
        var offer = item("NECRON_CHESTPLATE", "Necron's Chestplate", "offer", "", "Health: +335", "LEGENDARY DUNGEON CHESTPLATE",
                "-----------------", "Buy it now: 45,000,000 coins");
        assertTrue(text(offer).contains("Price: about 35M more"), text(offer).toString());
        game.prices().valuation(Valuation.NPC);
        assertFalse(text(offer).toString().contains("Price"));
        game.prices().valuation(Valuation.MARKET);
        game.kernel().settings().set(ItemCompare.PRICE, false);
        assertFalse(text(offer).toString().contains("Price"));
    }

    @Test
    void oneHoverIsWorkedOutOnce() {
        var other = item("NECRON_CHESTPLATE", "Necron's Chestplate", "other", "", "Health: +300", "LEGENDARY DUNGEON CHESTPLATE");
        var first = lines(other);
        assertSame(first, lines(other));
        game.kernel().events().post(new WornSnapshot(Map.of()));
        assertEquals("Nothing worn there yet", text(other).getFirst());
        game.kernel().settings().set(Setting.toggle("items.compare.enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(List.of(), lines(other));
    }

    @Test
    void statsOfToolsAndBrackets() {
        var drill = item("DRILL", "Drill", "d", "", "Breaking Power 9", "Mining Speed: +1,810 [+50] (+60) (+100)", "LEGENDARY DRILL");
        var facts = GearFacts.of(drill);
        assertEquals(new ArrayList<>(List.of("Breaking Power", "Mining Speed")), new ArrayList<>(facts.stats().keySet()));
        assertEquals(1810, facts.stats().get("Mining Speed").dungeon(), "no dungeon item, no dungeon number");
        var claymore = GearFacts.of(item("DARK_CLAYMORE", "Dark Claymore", "k", "", "Damage: +580 (+30) (+3,339)",
                "Strength: +30 (+30)", "LEGENDARY DUNGEON LONGSWORD"));
        assertEquals(new GearFacts.Stat(580, 3339, ""), claymore.stats().get("Damage"));
        assertEquals(30, claymore.stats().get("Strength").dungeon());
        assertEquals("crop THEORETICAL_HOE_WHEAT", GearFacts.kind(item("THEORETICAL_HOE_WHEAT_3", "Hoe", "w", "", "MYTHIC FARMING TOOL")));
    }
}
