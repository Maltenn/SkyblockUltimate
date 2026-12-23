package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.LoreEdit;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.core.item.TooltipRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What the module writes on the cheap items a new player owns, with every feature as it comes out of
 * the box and every price known (#1118). A new feature that adds a line here should hold it back for
 * Shift ({@code TooltipLine.asDetail()}) or start switched off.
 */
class OrdinaryItemTooltipTest {
    private static final int MOST_LINES = 4;

    private ReplayHarness game;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.parse("2026-12-23T12:00:00Z"),
                new GeneratedModule().modules().iterator().next());
        game.prices()
                .bazaar("COBBLESTONE", 3, 2).npc("COBBLESTONE", 1)
                .bazaar("ENCHANTED_COBBLESTONE", 520, 480).npc("ENCHANTED_COBBLESTONE", 160)
                .bazaar("HOT_POTATO_BOOK", 90_000, 80_000).bazaar("RECOMBOBULATOR_3000", 7e6, 6.9e6)
                .bazaar("HAY_BLOCK", 30, 25).bazaar("ENCHANTED_EGG", 900, 800)
                .lowestBin("ROGUE_SWORD", 40_000).averageBin("ROGUE_SWORD", 45_000, 47_000).npc("ROGUE_SWORD", 20)
                .lowestBin("FARM_SUIT_CHESTPLATE", 30_000).averageBin("FARM_SUIT_CHESTPLATE", 32_000, 33_000)
                .npc("FARM_SUIT_CHESTPLATE", 40)
                .lowestBin("RABBIT;0", 20_000).averageBin("RABBIT;0", 22_000, 21_000)
                .lowestBin("RABBIT;0+100", 900_000).averageBin("RABBIT;0+100", 910_000, 905_000);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        game.accept(new Facts.MenuOpened(1, GameText.of("Mining Sack"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(11, "minecraft:cobblestone", "COBBLESTONE", 1,
                GameText.of("Cobblestone"), List.of(GameText.of("Stored: 4,000/20.1k"))))));
        game.accept(new Facts.MenuClosed(1));
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        game.ticks(40);
    }

    private static SkyblockItem item(String json, String name, int count, String... lore) {
        return ItemReader.read(ItemReader.parseJson(json), name, List.of(lore), count).orElseThrow();
    }

    private static Map<String, SkyblockItem> items() {
        Map<String, SkyblockItem> out = new LinkedHashMap<>();
        out.put("Rogue Sword", item("{\"id\":\"ROGUE_SWORD\",\"timestamp\":1750000000000}", "Rogue Sword", 1,
                "Damage: +20", "", "Ability: Speed Boost RIGHT CLICK", "Grants +100 Speed for 30s.", "Mana Cost: 50",
                "", "This item can be reforged!", "COMMON SWORD"));
        out.put("enchanted Rogue Sword", item("{\"id\":\"ROGUE_SWORD\",\"timestamp\":1750000000000,"
                + "\"modifier\":\"sharp\",\"enchantments\":{\"sharpness\":5,\"critical\":3}}", "Sharp Rogue Sword", 1,
                "Damage: +20", "", "Critical III", "Increases critical damage by 30%.", "Sharpness V",
                "Increases melee damage dealt by 30%.", "", "COMMON SWORD"));
        out.put("Enchanted Cobblestone", item("{\"id\":\"ENCHANTED_COBBLESTONE\"}", "Enchanted Cobblestone", 64,
                "Right-click to view recipes!", "", "UNCOMMON"));
        out.put("Cobblestone", item("{\"id\":\"COBBLESTONE\"}", "Cobblestone", 64, "COMMON"));
        out.put("Farm Suit", item("{\"id\":\"FARM_SUIT_CHESTPLATE\",\"timestamp\":1750000000000}",
                "Farm Suit Chestplate", 1, "Defense: +50", "Farming Fortune: +5", "",
                "This item can be reforged!", "COMMON CHESTPLATE"));
        out.put("Rabbit pet", item("{\"id\":\"PET\",\"petInfo\":{\"type\":\"RABBIT\",\"tier\":\"COMMON\",\"exp\":62}}",
                "[Lvl 1] Rabbit", 1, "Farming Pet", "", "Health: +1", "", "COMMON"));
        return out;
    }

    /** The lines in the styled card (which has the price in its corner) or in the game's own tooltip. */
    private List<String> lines(SkyblockItem item, boolean card, boolean shift) {
        TooltipRegistry tooltips = game.services().tooltips();
        List<String> out = new ArrayList<>();
        if (card) {
            tooltips.priceCard(item).ifPresent(p -> out.add("[" + p.label() + "]"));
        }
        for (var owned : card ? tooltips.ownedLinesBesideCard(item, shift) : tooltips.ownedLines(item, shift)) {
            if (shift || !owned.line().detail()) {
                out.add(owned.owner() + ": " + owned.line().text());
            }
        }
        for (LoreEdit edit : tooltips.loreEdits(item, shift)) {
            for (int i = edit.to() - edit.from(); i < edit.lines().size(); i++) {
                out.add("lore: " + edit.lines().get(i));
            }
        }
        return out;
    }

    @Test
    void atMostFourLinesOnTheItemsOfANewPlayer() {
        items().forEach((name, item) -> {
            for (boolean card : new boolean[] {true, false}) {
                List<String> shown = lines(item, card, false);
                assertTrue(shown.size() <= MOST_LINES, name + " gets " + shown.size() + " lines: " + shown);
            }
        });
        assertFalse(lines(items().get("Rogue Sword"), true, false).isEmpty(), "the price stays");
    }

    @Test
    void whatFewPlayersAskWaitsForShift() {
        List<String> few = List.of("items.upgrade_audit", "items.details", "items.craft_cost", "items.bazaar_graph",
                "items.reforge", "items.pet_leveling", "items.supercraft_presets");
        items().forEach((name, item) -> {
            for (boolean card : new boolean[] {true, false}) {
                List<String> early = lines(item, card, false).stream()
                        .filter(line -> few.contains(line.substring(0, Math.max(0, line.indexOf(':'))))).toList();
                assertEquals(List.of(), early, name);
            }
        });
        assertTrue(lines(items().get("Cobblestone"), true, false).toString().contains("sack"), "sack amounts stay");
        assertTrue(lines(items().get("Enchanted Cobblestone"), true, true).toString().contains("Craft cost"));
    }
}
