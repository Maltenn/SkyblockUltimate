package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.WornSnapshot;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DamageUpgradesTest {
    private static final SkyblockItem SWORD = item("TEST_SWORD", "Damage: +150", "Strength: +100", "This item can be reforged!", "LEGENDARY SWORD");
    private static final SkyblockItem HOE = item("TEST_HOE", "Farming Fortune: +50", "RARE HOE");
    private static final SkyblockItem CHEST = item("TEST_CHESTPLATE", "Strength: +40", "Crit Damage: +20%", "This item can be reforged!", "LEGENDARY CHESTPLATE");
    private static final SkyblockItem FARM = item("FARM_CHESTPLATE", "Farming Fortune: +40", "LEGENDARY CHESTPLATE");

    @TempDir Path folder;
    private ReplayHarness game;
    private RankedPage page;

    private static SkyblockItem item(String id, String... lore) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"}"), id, List.of(lore), 1).orElseThrow();
    }

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, InstantSource.system(), new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.prices().bazaar("HOT_POTATO_BOOK", 50_000, 40_000).bazaar("RECOMBOBULATOR_3000", 9e6, 8e6);
        game.services().installRankedPages(opened -> {
            page = opened;
            return true;
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Purse: 20,000,000"))));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private String type(String input) {
        return game.services().modCommands().run(input).text();
    }

    private void carry(SkyblockItem tool, SkyblockItem chest) {
        game.kernel().events().post(new WornSnapshot(Map.of(38, chest)));
        game.kernel().events().post(new InventorySnapshot(Map.of(0, tool)));
    }

    @Test
    void thePageRanksWhatThePlayerCarries() {
        carry(SWORD, CHEST);
        assertEquals("", type("damage"));
        assertEquals("TEST_SWORD", page.facts());
        var rows = page.rows(0);
        assertTrue(rows.stream().anyMatch(row -> row.name().contains("Hot Potato") && row.gain().startsWith("+")), rows.toString());
        for (int tab = 0; tab < page.tabs().size(); tab++) {
            for (var row : page.rows(tab)) {
                assertFalse(page.details(row.id()).isEmpty());
                page.actions(row.id());
            }
        }
        assertTrue(page.summary().toString().contains("/equipment"), page.summary().toString());
        assertTrue(page.summary().toString().contains("With your purse"), page.summary().toString());
        // The groups stand together, as the page asks for.
        var groups = rows.stream().map(RankedPage.Row::group).toList();
        assertEquals(groups.stream().distinct().count(), java.util.stream.IntStream.range(0, groups.size())
                .filter(i -> i == 0 || !groups.get(i).equals(groups.get(i - 1))).count(), groups.toString());
    }

    @Test
    void whatIsWornBeforeTheProfileIsKnownCounts() {
        carry(SWORD, CHEST);
        type("damage");
        var before = page.rows(1).stream().map(RankedPage.Row::id).toList();
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000002"), false));
        type("damage");
        assertEquals(before, page.rows(1).stream().map(RankedPage.Row::id).toList());
    }

    @Test
    void thePetSeenBeforeTheProfileIsKnownCounts() {
        carry(SWORD, CHEST);
        game.accept(new Facts.Chat(GameText.of("Autopet equipped your [Lvl 85] Tiger! VIEW RULE"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000002"), false));
        game.services().trackers().tracker(io.github.maltenn.skyblockultimate.api.Id.of("items.damage")).setLabel("pets", "TIGER;EPIC;85");
        type("damage");
        assertTrue(page.rows(4).stream().anyMatch(row -> row.name().equals("Tiger to level 100")), page.rows(4).toString());
    }

    @Test
    void theFirstLookAtThePageIsUpToDate() {
        carry(SWORD, CHEST);
        type("damage");
        assertTrue(page.summary(0).toString().contains("With your purse"), page.summary(0).toString());
    }

    private void statsMenu(String health) {
        game.accept(new Facts.MenuOpened(7, GameText.of("Stats & Equipment"), 54));
        var lore = java.util.stream.Stream.of("Health " + health, "Defense 400", "Strength 300", "Crit Chance 50%", "Crit Damage 200%").map(GameText::of).toList();
        game.accept(new Facts.MenuContents(7, List.of(new io.github.maltenn.skyblockultimate.domain.fact.SlotItem(20, "minecraft:diamond_sword",
                null, 1, GameText.of("Combat Stats"), lore))));
        game.accept(new Facts.MenuClosed(7));
    }

    @Test
    void aWarpInFarmingArmorDoesNotChangeItEither() {
        carry(SWORD, CHEST);
        type("damage");
        var before = page.rows(1).stream().map(RankedPage.Row::id).toList();
        game.warp("mini2B", "garden", "Apple", "00000000-0000-0000-0000-000000000001");
        carry(SWORD, FARM);
        type("damage");
        assertEquals(before, page.rows(1).stream().map(RankedPage.Row::id).toList());
    }

    /** The list and the line above it ask for the same thing. */
    @Test
    void anEmptyListAsksForWhatIsReallyMissing() {
        carry(SWORD, CHEST);
        game.services().trackers().tracker(io.github.maltenn.skyblockultimate.api.Id.of("items.damage")).setLabel("pets", "WOLF;EPIC;40");
        type("damage");
        assertEquals(List.of(), page.rows(4));
        assertEquals("Take out your pet, open every Pets page", page.nothing(4));
        assertEquals("Open every page of the Attribute Menu", page.nothing(2));
    }

    @Test
    void somebodyWithoutArmorHasHealthToo() {
        game.kernel().events().post(new WornSnapshot(Map.of()));
        game.kernel().events().post(new InventorySnapshot(Map.of(0, SWORD)));
        statsMenu("1,000");
        type("damage alive");
        int alive = page.tabs().size() - 1;
        assertTrue(page.summary(alive).toString().contains("1,000 Health"), page.summary(alive).toString());
    }

    @Test
    void theStatsOfTheNextProfileDoNotGoToTheLastOne() {
        game.forgetProfiles(true); // the id says it, not the name
        carry(SWORD, CHEST);
        statsMenu("1,000");
        game.warp("mini3C", "hub", "Apple", null);
        carry(SWORD, CHEST);
        statsMenu("5,000");
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000002"), false));
        game.warp("mini4D", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        carry(SWORD, CHEST);
        type("damage alive");
        int alive = page.tabs().size() - 1;
        assertTrue(page.summary(alive).toString().contains("1,000 Health"), page.summary(alive).toString());
    }

    @Test
    void theRiftHasStatsOfItsOwn() {
        carry(SWORD, CHEST);
        statsMenu("1,000");
        game.warp("mini3C", "rift", "Apple", "00000000-0000-0000-0000-000000000001");
        carry(SWORD, CHEST);
        statsMenu("20");
        type("damage alive");
        int alive = page.tabs().size() - 1;
        assertTrue(page.summary(alive).toString().contains("1,000 Health"), page.summary(alive).toString());
    }

    @Test
    void farmingInBetweenDoesNotChangeIt() {
        carry(SWORD, CHEST);
        type("damage");
        int before = page.rows(1).size();
        carry(SWORD, FARM);
        type("damage");
        assertEquals(before, page.rows(1).size());
        carry(HOE, FARM);
        type("damage");
        assertEquals("", page.facts());
        assertEquals("Hold your weapon once", page.nothing(0));
    }

    @Test
    void aPartGoesOnTheShoppingListAndOffAgain() {
        carry(SWORD, CHEST);
        type("damage");
        String id = page.rows(0).stream().filter(row -> row.name().contains("Hot Potato")).findFirst().orElseThrow().id();
        long version = page.version();
        press(id, "Shopping list");
        assertTrue(game.kernel().settings().get(ShoppingList.ITEMS).contains("HOT_POTATO_BOOK"));
        assertTrue(page.version() != version);
        press(id, "Off the shopping list");
        assertFalse(game.kernel().settings().get(ShoppingList.ITEMS).contains("HOT_POTATO_BOOK"));
        assertEquals("Bazaar", page.actions(id).getLast().label());
    }

    private void press(String id, String label) {
        page.actions(id).stream().filter(action -> action.label().equals(label)).findFirst().orElseThrow().local().orElseThrow().run();
    }

    @Test
    void theFightIsChosenByWordAndByButton() {
        carry(SWORD, CHEST);
        type("damage voidgloom");
        assertEquals(List.of("Melee", "Voidgloom"), page.options().stream().map(RankedPage.Action::label).toList());
        page.options().getFirst().local().orElseThrow().run();
        assertEquals("Arrows", page.options().getFirst().label());
        type("damage auto");
        assertEquals("Melee", page.options().getFirst().label());
        assertTrue(type("damage cows").startsWith("Type one of: anything, catacombs"), type("damage cows"));
    }

    /** What everything together comes to is in the menu; what is worn is counted apart. */
    @Test
    void theStatsMenuOfTheLiveServerIsRead() {
        carry(SWORD, CHEST);
        var live = Recording.read(Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz"));
        live.facts().stream().filter(fact -> fact.tick() >= 1523 && fact.tick() <= 1530).forEach(fact -> game.accept(fact.fact()));
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        assertTrue(DamageStats.BREAKDOWN.compiled().matcher(menu.title()).matches());
        var totals = DamageStats.read(menu).orElseThrow();
        assertTrue(totals.get("strength") > 500 && totals.get("crit_damage") > 500, totals.toString());
        type("damage");
        assertFalse(page.summary().toString().contains("Hold your weapon"));
        var body = DamageStats.Body.decode(game.services().trackers().tracker(io.github.maltenn.skyblockultimate.api.Id.of("items.damage"))
                .label("body").orElseThrow()).orElseThrow();
        assertEquals(totals.get("strength") - 40, body.stats().get("strength"), .01);
        // It is still known after a warp.
        game.warp("mini2B", "combat_3", "Apple", "00000000-0000-0000-0000-000000000001");
        carry(SWORD, CHEST);
        double known = strength();
        assertTrue(known > totals.get("strength"), "The sword comes on top: " + known);
    }

    private static SkyblockItem tiger(String id, boolean active) {
        String json = """
                {"id":"PET","petInfo":{"type":"TIGER","tier":"EPIC","heldItem":"%s","active":%s}}
                """.formatted(id, active);
        return ItemReader.read(ItemReader.parseJson(json), "[Lvl 85] Tiger", List.of(), 1).orElseThrow();
    }

    private void pets(SkyblockItem... pets) {
        var panels = game.services().menuPanels();
        panels.refresh();
        var menu = new Menu("pets", "Pets", Optional.empty(), 54, List.of());
        panels.update(new MenuContents(Optional.of(menu), List.of(pets)), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
    }

    @Test
    void activeCopyAndSavedItemSurviveWarpAndRestart() {
        carry(SWORD, CHEST);
        var share = tiger("PET_ITEM_EXP_SHARE", true);
        pets(tiger("PET_ITEM_SPOOKY_CUPCAKE", false), share);
        statsMenu("1,000");
        double base = strength();
        game.prices().lowestBin("CROCHET_TIGER_PLUSHIE", 1000);
        type("damage");
        var row = page.rows(4).stream().filter(r -> r.name().equals("Crochet Tiger Plushie")).findFirst().orElseThrow();
        assertTrue(page.details(row.id()).toString().contains("Replaces Exp Share"));
        page.actions(row.id());
        game.kernel().events().post(new InventorySnapshot(Map.of(0, SWORD, 3, item("CROCHET_TIGER_PLUSHIE"))));
        type("damage");
        assertTrue(page.rows(4).stream().anyMatch(r -> r.id().equals(row.id()) && r.price().equals("Free")));
        assertTrue(page.actions(row.id()).isEmpty());
        pets(tiger("PET_ITEM_SPOOKY_CUPCAKE", true), tiger("PET_ITEM_EXP_SHARE", false));
        assertEquals(base + 30, strength());
        game.warp("mini2B", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        carry(SWORD, CHEST);
        assertEquals(base + 30, strength());
        pets(tiger("PET_ITEM_SPOOKY_CUPCAKE", true));
        var tracker = game.services().trackers().tracker(io.github.maltenn.skyblockultimate.api.Id.of("items.damage"));
        tracker.setLabel("pets", "bad;label," + tracker.label("pets").orElseThrow() + ",LION;EPIC;0;-");
        game.services().flush();
        healthy();
        start();
        carry(SWORD, CHEST);
        game.accept(new Facts.Chat(GameText.of("Autopet equipped your [Lvl 85] Tiger! VIEW RULE"), false));
        assertEquals(base + 30, strength());
    }

    private double strength() {
        type("damage");
        var line = page.summary().stream().map(Object::toString).filter(text -> text.contains("Strength")).findFirst().orElseThrow();
        var number = java.util.regex.Pattern.compile("([\\d,]+) Strength").matcher(line);
        assertTrue(number.find(), line);
        return Double.parseDouble(number.group(1).replace(",", ""));
    }

    @Test
    void thePetThatIsOutIsKnownFromChatOnceTheMenuSaidItsRarity() {
        carry(SWORD, CHEST);
        game.prices().lowestBin("GRIFFIN;2+100", 10e6);
        game.accept(new Facts.Chat(GameText.of("Autopet equipped your [Lvl 85] Tiger! VIEW RULE"), false));
        type("damage");
        assertEquals(List.of(), page.rows(4));
        var tracker = game.services().trackers().tracker(io.github.maltenn.skyblockultimate.api.Id.of("items.damage"));
        tracker.setLabel("pets", "TIGER;EPIC;85,WOLF;EPIC;40");
        type("damage");
        assertTrue(page.rows(4).stream().anyMatch(row -> row.name().equals("Tiger to level 100")), page.rows(4).toString());
        // It gives something, but its page was never open: it is not taken for nothing.
        tracker.setLabel("pets", "WOLF;EPIC;40");
        type("damage");
        assertEquals(List.of(), page.rows(4));
        assertEquals(1.2e9, DamageUpgrades.coins("1.2B"));
        assertEquals(1_250_000, DamageUpgrades.coins("1,250,000"));
        assertEquals(0, DamageUpgrades.coins("Hidden"));
    }

    @Test
    void aMenuNobodyReadsIsNotAskedFor() {
        carry(SWORD, CHEST);
        type("damage");
        assertTrue(page.nothing(2).contains("Attribute Menu"), page.nothing(2));
        game.kernel().settings().set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("foraging.attributes.enabled", true), false);
        assertEquals(DamageUpgrades.TURN_ON, page.nothing(2));
    }

    @Test
    void damagedNotesAreForgotten() {
        assertTrue(DamagePets.Pet.decode("TIGER;SHINY;5").isEmpty());
        assertEquals(Map.of("Bane", 3), DamageUpgrades.levels("Bane=3;x;=4;Strength Essence=a;"));
        assertEquals(Map.of("strength", 34, "crit_damage", 20), DamageUpgrades.tuning("34 Strength, 20 Crit Damage"));
        assertEquals(Map.of(), DamageUpgrades.tuning(""));
        assertTrue(DamageStats.Body.decode("1|a|b|c").isEmpty());
        assertTrue(DamageStats.Body.decode("1|5||strength=NaN,").isEmpty());
    }

    @Test
    void theViewForStayingAliveNeedsTheStatsMenuAndSaysWhatItLeavesOut() {
        carry(SWORD, CHEST);
        type("damage alive");
        int alive = page.tabs().size() - 1;
        assertEquals("Stay alive", page.tabs().get(alive));
        assertEquals(alive, page.startTab());
        assertEquals(List.of(), page.rows(alive));
        assertTrue(page.summary(alive).toString().contains("Your Health is not known yet"), page.summary(alive).toString());
        var live = Recording.read(Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz"));
        live.facts().stream().filter(fact -> fact.tick() >= 1523 && fact.tick() <= 1530).forEach(fact -> game.accept(fact.fact()));
        type("damage alive");
        String top = page.summary(alive).toString();
        assertTrue(top.contains("5,205 Health, 924 Defense") && top.contains("true damage"), top);
        var rows = page.rows(alive);
        assertTrue(rows.stream().anyMatch(row -> row.name().contains("Hot Potato")), rows.toString());
        assertTrue(rows.stream().anyMatch(row -> row.name().equals("Heavy reforge") && row.note().startsWith("−0.4% damage")), rows.toString());
        for (var row : rows) {
            assertTrue(page.details(row.id()).toString().contains("Effective health"), row.toString());
            page.actions(row.id());
        }
        type("damage");
        assertEquals(0, page.startTab());
    }
}
