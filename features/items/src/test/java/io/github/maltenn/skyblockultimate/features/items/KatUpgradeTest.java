package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KatUpgradeTest {
    private static final String KAT = "Can be upgraded at Kat in The Hub!";
    private ReplayHarness game;
    private Settings settings;
    private Instant now = Instant.EPOCH;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        game.prices().name("ENCHANTED_RAW_FISH", "Enchanted Raw Fish").bazaar("ENCHANTED_RAW_FISH", 1000, 900)
                .lowestBin("FLYING_FISH;3", 1.5e6).averageBin("FLYING_FISH;3", 1.4e6, 0)
                .lowestBin("FLYING_FISH;4", 6e6).averageBin("FLYING_FISH;4", 5e6, 0);
        warp(1);
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), () -> game.errors().toString());
    }

    private void warp(int server) {
        game.warp("mini" + server, "hub", "Apple", "00000000-0000-0000-0000-000000000001").ticks(2);
    }

    private static SkyblockItem pet(String type, String tier, long exp, String more, String... lore) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"PET\",\"petInfo\":{\"type\":\"" + type + "\",\"tier\":\""
                + tier + "\",\"exp\":" + exp + more + "}}"), "[Lvl 1] " + type, List.of(lore), 1).orElseThrow();
    }

    private static SkyblockItem pet(String type, String tier, long exp) {
        return pet(type, tier, exp, "", KAT);
    }

    private List<String> lines(SkyblockItem item) {
        now = now.plusSeconds(2);
        return game.services().tooltips().lines(item, true).stream().map(TooltipLine::text)
                .filter(s -> s.startsWith("Kat") || s.startsWith("+ ") || s.startsWith("Needs Taming")
                        || s.startsWith("With items") || s.startsWith("Buy one")
                        || s.contains(" becomes ") || s.startsWith("Upgrade,") || s.endsWith(" Pet Score")).toList();
    }

    private final Set<PanelPart> hits = new java.util.LinkedHashSet<>();

    private String panel(String type, String title, SkyblockItem... items) {
        var panels = game.services().menuPanels();
        panels.refresh();
        var size = panels.update(new MenuContents(Optional.of(new Menu(type, title, Optional.empty(), 54, List.of())), List.of(items)),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        hits.clear();
        for (float y = 0; y < size.height(); y++) {
            for (float x = 0; x < size.width(); x += 4) panels.partAt(x, y).ifPresent(hits::add);
        }
        var canvas = new TextCanvas(320, 300);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private String sitter(SkyblockItem... pets) {
        var slots = new TreeMap<Integer, SkyblockItem>();
        for (var pet : pets) slots.put(slots.size(), pet);
        game.kernel().events().post(new InventorySnapshot(slots));
        return panel("pet_sitter", "Pet Sitter");
    }

    private PanelPart fishRow() {
        return fishRow(0);
    }

    private PanelPart fishRow(int which) {
        return hits.stream().filter(hit -> hit.card().isPresent()
                && hit.card().get().show(false).toString().contains("Flying Fish")).skip(which).findFirst().orElseThrow();
    }

    private void clickFish() {
        click(fishRow());
    }

    private static int marks(String card) {
        return card.split("✓", -1).length - 1;
    }

    private static void click(PanelPart row) {
        assertTrue(row.click().isEmpty() && row.press().isEmpty());
        row.local().orElseThrow().run();
    }

    @Test void fullAmountOnTheRealListAndOnlyTheRestToBuy() {
        sack(12);
        var fish = pet("FLYING_FISH", "EPIC", 0);
        sitter(fish);
        String hover = fishRow().card().orElseThrow().show(false).toString();
        for (String text : List.of("12 in sacks", "64", "498.5k", "7d", "add to the shopping list"))
            assertTrue(hover.contains(text), hover);
        clickFish();
        assertEquals("ENCHANTED_RAW_FISH:64", settings.get(ShoppingList.ITEMS));
        game.ticks(21);
        var values = game.session().values();
        assertEquals(52, values.get(ShoppingList.UNITS).orElseThrow());
        var card = values.get(ShoppingList.CARD).orElseThrow().normal().toString();
        assertTrue(card.contains("52"), card);
        settings.set(KatUpgrade.PETS_PANEL, true);
        assertTrue(panel("pets", "Pets", fish).contains("✓"));
        clickFish();
        assertEquals("", settings.get(ShoppingList.ITEMS));
        assertFalse(sitter(fish).contains("✓"));
    }

    @Test void sharedFishAndTypedAmountsSurviveRepricingAndWarp() {
        var first = pet("FLYING_FISH", "EPIC", 0);
        var second = pet("FLYING_FISH", "EPIC", 18_608_500);
        settings.set(ShoppingList.ITEMS, "Enchanted Raw Fish:90");
        assertEquals(0, marks(sitter(first, second)));
        clickFish();
        game.prices().bazaar("ENCHANTED_RAW_FISH", 500, 400);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(1, marks(sitter(first, second)));
        click(fishRow(1));
        assertEquals("Enchanted Raw Fish:218", settings.get(ShoppingList.ITEMS));
        warp(2);
        assertEquals(2, marks(sitter(first, second)));
        click(fishRow(1));
        assertEquals("Enchanted Raw Fish:154", settings.get(ShoppingList.ITEMS));
        assertEquals(1, marks(sitter(first, second)));
        clickFish();
        assertEquals("Enchanted Raw Fish:90", settings.get(ShoppingList.ITEMS));
    }

    @Test void aPetThatGainedLevelsKeepsItsMark() {
        sitter(pet("FLYING_FISH", "EPIC", 0));
        clickFish();
        assertEquals(1, marks(sitter(pet("FLYING_FISH", "EPIC", 18_608_500))));
        clickFish();
        assertEquals("", settings.get(ShoppingList.ITEMS));
    }

    @Test void latePricesKeepTheSameRowAndManualRemovalClearsIt() {
        var fish = pet("FLYING_FISH", "EPIC", 0);
        game.prices().bazaar("ENCHANTED_RAW_FISH", 0, 0);
        assertTrue(sitter(fish).contains("+ items"));
        clickFish();
        game.prices().bazaar("ENCHANTED_RAW_FISH", 1000, 900);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        String priced = sitter(fish);
        assertTrue(priced.contains("✓") && !priced.contains("+ items"), priced);
        settings.set(ShoppingList.ITEMS, "");
        settings.set(ShoppingList.ITEMS, "ENCHANTED_RAW_FISH:64");
        assertFalse(sitter(fish).contains("✓"));
    }

    @Test void sharesFollowTheSavedProfile(@TempDir Path saved) {
        start(saved);
        var fish = pet("FLYING_FISH", "EPIC", 0);
        sitter(fish);
        clickFish();
        game.services().flush();
        healthy();
        start(saved);
        assertTrue(sitter(fish).contains("✓"));
        game.warp("mini3", "hub", "Pear", "00000000-0000-0000-0000-000000000002").ticks(2);
        settings.set(ShoppingList.ITEMS, "ENCHANTED_RAW_FISH:64");
        assertFalse(sitter(fish).contains("✓"));
        warp(4);
        assertTrue(sitter(fish).contains("✓"));
        clickFish();
        assertEquals("", settings.get(ShoppingList.ITEMS));
    }

    @Test void noClickWhenRefusedCoinsOnlyOrDisabled() {
        var fish = pet("FLYING_FISH", "EPIC", 0);
        game.prices().valuation(Valuation.NPC);
        sitter(fish);
        clickFish();
        settings.set(UpgradeList.ENABLED, false);
        assertFalse(sitter(fish).contains("✓"));
        assertTrue(fishRow().local().isEmpty());
        settings.set(UpgradeList.ENABLED, true);
        skills("Taming XIX");
        sitter(fish, pet("LION", "COMMON", 0), pet("FLYING_FISH", "EPIC", 0, ",\"heldItem\":\"PET_ITEM_TIER_BOOST\"", KAT));
        assertTrue(hits.stream().noneMatch(hit -> hit.local().isPresent()));
    }

    @Test void noRoomLeavesTheWholeListAlone() {
        String full = String.join("; ", java.util.stream.IntStream.range(0, 24).mapToObj(i -> "Item " + i).toList());
        settings.set(ShoppingList.ITEMS, full);
        var fish = pet("FLYING_FISH", "EPIC", 0);
        sitter(fish);
        clickFish();
        assertTrue(sitter(fish).contains("holds 24 items"));
        assertEquals(full, settings.get(ShoppingList.ITEMS));
    }

    @Test void gearOnlyGetsTheRemainderAndPunctuationRoundTrips() {
        var tracker = game.services().trackers().tracker(io.github.maltenn.skyblockultimate.api.Id.of("shopping_list"));
        var needs = Map.of("PET;3", 1L, "INK_SACK:4", 4L);
        var gear = Map.of("INK_SACK:4", 4L);
        var list = new UpgradeList(tracker, game.prices(), "");
        String almost = String.join("; ", java.util.stream.IntStream.range(0, 23).mapToObj(i -> "Item " + i).toList());
        settings.set(ShoppingList.ITEMS, almost);
        assertFalse(new UpgradeList(tracker, game.prices(), almost).buy(settings, "step", needs, false));
        assertEquals(almost, settings.get(ShoppingList.ITEMS));
        settings.set(ShoppingList.ITEMS, "");
        assertTrue(list.buy(settings, "step", needs, false));
        String text = settings.get(ShoppingList.ITEMS);
        assertEquals(1, ShoppingListBook.amount(text, "PET;3", ""));
        list = new UpgradeList(tracker, game.prices(), text);
        assertFalse(list.allot(gear));
        assertTrue(list.buy(settings, null, gear, false));
        list = new UpgradeList(tracker, game.prices(), settings.get(ShoppingList.ITEMS));
        assertTrue(list.allot(gear));
        assertTrue(list.listed("step", needs));
        assertTrue(list.buy(settings, "step", needs, true));
        assertEquals("INK_SACK%3A4:4", settings.get(ShoppingList.ITEMS));
    }

    @Test void costTimeAndProfitOfAFreshPet() {
        double gain = AuctionFees.afterBin(5e6, .01) - AuctionFees.afterBin(1.5e6, .01) - 498_500 - 64_000;
        assertEquals(List.of("Kat: Legendary for 498.5k coins · 7d", "+ 64 Enchanted Raw Fish", "With items: 562.5k",
                "Upgrade, then sell: +" + Format.coins(Math.round(gain)) + " (" + Format.coins(Math.round(gain / 7)) + " a day)"),
                lines(pet("FLYING_FISH", "EPIC", 0)));
        assertTrue(game.services().tooltips().lines(pet("FLYING_FISH", "EPIC", 0), true).stream()
                .filter(l -> l.text().startsWith("Kat")).allMatch(TooltipLine::detail), "waits for Shift");
        settings.set(KatUpgrade.TOOLTIP, false);
        assertEquals(List.of(), lines(pet("FLYING_FISH", "EPIC", 0)));
    }

    @Test void aTrainedPetPaysLessKeepsItsXpAndGetsNoGuess() {
        // 30% off at level 100; the same XP is level 96 as a Legendary.
        assertEquals(List.of("Kat: Legendary for 350k coins · 7d", "+ 64 Enchanted Raw Fish", "With items: 414k", "Level 100 becomes 96"),
                lines(pet("FLYING_FISH", "EPIC", 18_608_500)));
    }

    @Test void compareOnlyLowLevelsAndGuardAgainstAnOutlier() {
        sack(64);
        game.prices().lowestBin("FLYING_FISH;4", 10_000);
        var fish = pet("FLYING_FISH", "EPIC", 0);
        assertFalse(lines(fish).getLast().startsWith("Buy one"), "median still high");
        game.prices().averageBin("FLYING_FISH;4", 550_000, 0);
        assertEquals("Buy one instead: 550k", lines(fish).getLast());
        assertFalse(lines(fish).stream().anyMatch(s -> s.startsWith("Upgrade,")));
        var curve = new io.github.maltenn.skyblockultimate.api.item.PetLeveling("LION", Rarity.COMMON);
        game.prices().lowestBin("LION;1", 1000);
        assertEquals("Buy one instead (level 1): ~1k",
                lines(pet("LION", "COMMON", curve.totalFor(19))).getLast());
        assertFalse(lines(pet("LION", "COMMON", curve.totalFor(20))).getLast().startsWith("Buy"));
    }

    @Test void sacksTamingAndTierBoost() {
        sack(12);
        assertTrue(lines(pet("FLYING_FISH", "EPIC", 0)).contains("+ 64 Enchanted Raw Fish · 12 in sacks"));
        sack(64);
        assertTrue(lines(pet("FLYING_FISH", "EPIC", 0)).contains("+ 64 Enchanted Raw Fish · in sacks"));
        assertFalse(lines(pet("FLYING_FISH", "EPIC", 0)).contains("Needs Taming 20"), "an unread level is no warning");
        skills("Taming XIX");
        assertTrue(lines(pet("FLYING_FISH", "EPIC", 0)).contains("Needs Taming 20"));
        warp(2);
        assertTrue(lines(pet("FLYING_FISH", "EPIC", 0)).contains("Needs Taming 20"), "kept across a warp");
        skills("Taming XX");
        assertFalse(lines(pet("FLYING_FISH", "EPIC", 0)).contains("Needs Taming 20"));
        assertEquals(List.of("Kat: take Tier Boost off first"),
                lines(pet("FLYING_FISH", "EPIC", 0, ",\"heldItem\":\"PET_ITEM_TIER_BOOST\"", KAT)));
    }

    private void kat(String line) {
        game.accept(new Facts.Chat(GameText.of("[NPC] Kat: " + line), false));
    }

    private long told(String pet) {
        return game.said().stream().filter(line -> line.contains("Kat is done: " + pet)).count();
    }

    private void go(int server, String mode) {
        game.warp("mini" + server, mode, "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(100);
    }

    @Test void herCallInARunIsToldOnceAfterIt() {
        String call = "✆ Hi! I've finished training your Guardian!";
        go(30, "hub");
        kat("✆ Hi! I've finished training your Black Cat!");
        go(31, "dungeon");
        kat(call);
        kat(call);
        assertEquals(0, told(""), "her own line is in chat");
        go(32, "hub");
        assertEquals(1, told("Guardian"));
        assertEquals(0, told("Black Cat"), "heard outside the run");
        go(33, "dungeon");
        kat(call);
        go(34, "hub");
        assertEquals(1, told("Guardian"), "not again");
        kat("I was able to upgrade your pet Guardian to LEGENDARY.");
        go(35, "dungeon");
        kat(call);
        kat("I was able to upgrade your pet Guardian to LEGENDARY.");
        go(36, "hub");
        assertEquals(1, told("Guardian"), "collected meanwhile");
        go(37, "dungeon");
        kat(call);
        go(38, "hub");
        assertEquals(2, told("Guardian"), "the next Guardian is news");
    }

    @Test void onlyKatSaysSoAndOnlyWhenWanted() {
        String call = "[NPC] Kat: ✆ Hi! I've finished training your Guardian!";
        go(40, "dungeon");
        for (String fake : List.of("[MVP+] Alex: " + call, "Party > Alex: " + call, "From Alex: " + call,
                "[NPC] Kat: I'm currently taking care of your Guardian!")) {
            game.accept(new Facts.Chat(GameText.of(fake), false));
        }
        go(41, "hub");
        assertEquals(0, told("Guardian"));
        go(42, "dungeon");
        settings.set(KatUpgrade.DONE, false);
        kat("✆ Hi! I've finished training your Guardian!");
        go(43, "hub");
        assertEquals(0, told("Guardian"));
    }

    private void sack(int count) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Fishing Sack"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(11, "minecraft:cod", "ENCHANTED_RAW_FISH", 1,
                GameText.of("Enchanted Raw Fish"), List.of(GameText.of("Stored: " + count + "/20.1k"))))));
        game.accept(new Facts.MenuClosed(1));
    }

    private void skills(String taming) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Your Skills"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(30,
                "minecraft:bone", null, 1, GameText.of(taming), List.of()))));
        game.accept(new Facts.MenuClosed(1));
    }

    @Test void silentWithoutAStep() {
        assertEquals(List.of(), lines(pet("FLYING_FISH", "EPIC", 0, "")), "the pet does not say Kat takes it");
        assertEquals(List.of(), lines(pet("KUUDRA", "EPIC", 0)));
        assertEquals(List.of(), lines(pet("ROCK", "EPIC", 0)), "Kat no longer takes coins for it");
    }

    @Test void missingPricesAndIronmanLeaveProfitOut() {
        game.prices().lowestBin("GIRAFFE;0", 1e5).lowestBin("GIRAFFE;1", 9e5);
        assertEquals(2, lines(pet("GIRAFFE", "COMMON", 0)).size(), "the acacia has no price");
        game.prices().lowestBin("LION;0", 1e5).lowestBin("LION;1", 9e5);
        assertTrue(lines(pet("LION", "COMMON", 0)).getLast().startsWith("Upgrade, then sell: ~+"), "no median yet");
        game.prices().valuation(Valuation.NPC);
        assertEquals(List.of("Kat: Uncommon for 15k coins · 1d"), lines(pet("LION", "COMMON", 0)));
    }

    @Test void besideKatTheBestUseOfHerTimeComesFirst() {
        game.prices().lowestBin("LION;0", 1e5).lowestBin("LION;1", 5e5).averageBin("LION;1", 5e5, 0)
                .lowestBin("ELEPHANT;0", 5e5).lowestBin("ELEPHANT;1", 1e5).averageBin("ELEPHANT;1", 1e5, 0);
        var fish = pet("FLYING_FISH", "EPIC", 0);
        // More coins in all, but a week of her time.
        var slots = Map.of(0, fish, 1, pet("LION", "COMMON", 0), 2, pet("ELEPHANT", "COMMON", 0),
                3, pet("LION", "COMMON", 0), 4, pet("MONKEY", "COMMON", 0), 5, pet("KUUDRA", "EPIC", 0));
        assertFalse(panel("pet_sitter", "Pet Sitter").contains("Kat"), "nothing to raise, nothing to show");
        game.kernel().events().post(new InventorySnapshot(slots));
        String text = panel("pet_sitter", "Pet Sitter");
        assertTrue(text.indexOf("Flying Fish") > 0 && text.indexOf("Flying Fish") < text.indexOf("Lion"), text);
        assertTrue(text.indexOf("Lion") < text.indexOf("Monkey") && text.indexOf("Monkey") < text.indexOf("Elephant"), text);
        assertEquals(text.indexOf("Lion"), text.lastIndexOf("Lion"), "twins share a row");
        assertFalse(text.contains("Kuudra"));
        settings.set(KatUpgrade.ROWS, 1L);
        assertTrue(panel("pet_sitter", "Pet Sitter").contains("+3 more"));
        settings.set(KatUpgrade.PANEL, false);
        assertFalse(panel("pet_sitter", "Pet Sitter").contains("Flying Fish"));
    }

    @Test void thePetsMenuCollectsItsPages() {
        var fish = pet("FLYING_FISH", "EPIC", 0);
        assertFalse(panel("pets", "(1/2) Pets", fish).contains("Kat"), "off by default");
        settings.set(KatUpgrade.PETS_PANEL, true);
        panel("pets", "(1/2) Pets", fish);
        String both = panel("pets", "(2/2) Pets", pet("LION", "COMMON", 0));
        assertTrue(both.contains("Flying Fish") && both.contains("Lion"), both);
        String search = panel("pets", "Pets: \"lion\"", pet("LION", "COMMON", 0));
        assertFalse(search.contains("Flying Fish"), search);
        assertFalse(panel("pets", "(1/2) Pets").contains("Flying Fish"), "a page read again replaces the old one");
    }

    private List<String> pets(String title, int score, SkyblockItem... items) {
        now = now.plusSeconds(1);
        var icon = new MenuItem(47, "minecraft:diamond", Optional.empty(), 1, "Pet Score Rewards", List.of("10 Score: +1 Magic Find «",
                "25 Score: +2 Magic Find", "50 Score: +3 Magic Find", "", "Your Pet Score: " + score));
        var menu = new Menu("pets", title, Optional.empty(), 54, List.of(icon));
        var panels = game.services().menuPanels();
        panels.refresh();
        panels.update(new MenuContents(Optional.of(menu), List.of(items)), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        return game.services().tooltips().menuLines(menu, icon).stream().map(line -> {
            assertEquals(4, line.after());
            return line.line().text();
        }).toList();
    }

    @Test void theNextPetScoreRewardAndACheapWay() {
        // Epic 4, Common 1 and a second Lion that does not count; a Legendary 5 and a Common Rock 1.
        var fish = pet("FLYING_FISH", "EPIC", 0);
        var lions = new SkyblockItem[] {pet("LION", "COMMON", 0), pet("LION", "COMMON", 0), pet("BEE", "LEGENDARY", 0), pet("ROCK", "COMMON", 0)};
        assertEquals(List.of("14 more to reach +2 Magic Find", "Turn every page for a cheap way"), pets("(1/2) Pets", 11, fish));
        assertEquals(List.of(), score(fish), "not before the pets add up");
        assertEquals(List.of("14 more to reach +2 Magic Find", "Cheap way: Lion to Uncommon at Kat · 15k · +1 score"),
                pets("(2/2) Pets", 11, lions));
        assertEquals(List.of("+1 Pet Score"), score(fish));
        game.prices().lowestBin("LION;2", 20_000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertEquals("Cheap way: Buy Rare Lion · 20k · +2 score", pets("(2/2) Pets", 11, lions).getLast());
        game.prices().valuation(Valuation.NPC);
        assertEquals("Cheap way: Lion to Uncommon at Kat · 15k · +1 score", pets("(2/2) Pets", 11, lions).getLast());
        warp(2);
        assertEquals(List.of("+1 Pet Score"), score(fish), "kept across a warp");
        assertEquals(1, pets("(1/2) Pets", 12, fish).size(), "a pet we have not seen: no advice");
        assertEquals(List.of(), pets("(1/2) Pets", 50, fish), "every reward is there");
        settings.set(KatUpgrade.SCORE, false);
        assertEquals(List.of(), pets("(1/2) Pets", 11, fish));
        assertEquals(List.of(), score(fish));
    }

    private List<String> score(SkyblockItem item) {
        return lines(item).stream().filter(line -> line.endsWith(" Pet Score")).toList();
    }

    @Test void planValuesFollowThePagesWarpAndProfile() {
        var values = game.session().values();
        var whale = pet("BLUE_WHALE", "LEGENDARY", 0);
        var lion = pet("LION", "EPIC", 0);
        pets("(1/2) Pets", 9, whale);
        assertTrue(values.get(KatUpgrade.MISSING).isEmpty());
        assertEquals(List.of("1 more to reach +1 Magic Find", "Cheapest way: 50 · 1 pet",
                "Buy Common Bee from NPC · 50 · +1"), pets("(2/2) Pets", 9, lion));
        assertEquals(50L, values.get(KatUpgrade.PLAN_COINS).orElseThrow());
        assertEquals(1L, values.get(KatUpgrade.PLAN_PETS).orElseThrow());
        assertEquals(1L, values.get(KatUpgrade.MISSING).orElseThrow());
        warp(2);
        assertEquals(50L, game.session().values().get(KatUpgrade.PLAN_COINS).orElseThrow());
        game.prices().lowestBin("ZOMBIE;0", 30);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertEquals(30L, game.session().values().get(KatUpgrade.PLAN_COINS).orElseThrow());
        game.warp("mini3", "hub", "Pear", "00000000-0000-0000-0000-000000000002").ticks(2);
        assertTrue(game.session().values().get(KatUpgrade.PLAN_COINS).isEmpty());
        assertEquals(2, pets("(2/2) Pets", 9, lion).size());
        assertTrue(game.session().values().get(KatUpgrade.MISSING).isEmpty());
    }

    @Test void aCheaperRatioCanOvershootAndTwoRaresBeatFinishingOnePet() {
        game.prices().lowestBin("ARMADILLO;2", 30).lowestBin("RAT;3", 38)
                .lowestBin("ZOMBIE;2", 30).lowestBin("ZOMBIE;4", 120)
                .lowestBin("POTION_SPEED;1", 1).lowestBin("NEW_YEAR_CAKE;3", 1);
        var search = search(new CraftPlanBook(), 20, 3600);
        var score = new PetScore();
        var three = PetScorePlan.find(score, 3, search);
        assertEquals(30, three.coins(), "the Rat is cheaper per point but costs more");
        var six = PetScorePlan.find(score, 6, search);
        assertEquals(60, six.coins());
        assertEquals(2, six.actions().size());
        assertTrue(six.actions().stream().allMatch(a -> a.tier() == Rarity.RARE));
        assertTrue(search.routes("DOLPHIN", Rarity.COMMON, Set.of(), null).getFirst().coins().isEmpty());
        assertTrue(search.routes("BLACK_CAT", Rarity.LEGENDARY, Set.of(), null).getLast().coins().isEmpty());
    }

    private PetRoute.Search search(CraftPlanBook book, long taming, long seconds) {
        var recipes = game.services().recipes();
        return new PetRoute.Search(game.prices(), recipes, KatTable.of(recipes.byKind(RecipeKind.KAT_UPGRADE)),
                new CraftAccess(PlayerProgress.NONE, book), taming, seconds);
    }

    @Test void scoreRepricesTheSamePetsWhenProgressChanges() {
        CraftUnlockTest.withoutRecipeBook(game);
        game.prices().bazaar("ROTTEN_FLESH", 1, .5).bazaar("EGG", 36, 20).lowestBin("ZOMBIE;0", 500);
        var values = game.session().values();
        var pets = new SkyblockItem[]{pet("LION", "LEGENDARY", 0), pet("BEE", "EPIC", 0)};
        assertTrue(pets("Pets", 9, pets).toString().contains("Craft Zombie"));
        assertEquals(100L, values.get(KatUpgrade.PLAN_COINS).orElseThrow());
        CraftUnlockTest.category(game, "Combat");
        assertEquals(500L, values.get(KatUpgrade.PLAN_COINS).orElseThrow());
        warp(2);
        assertEquals(500L, values.get(KatUpgrade.PLAN_COINS).orElseThrow());
        game.warp("mini3", "hub", "Pear", CraftUnlockTest.OTHER).ticks(2);
        assertTrue(values.get(KatUpgrade.PLAN_COINS).isEmpty());
        assertTrue(pets("Pets", 9, pets).toString().contains("Craft Zombie"));
    }

    @Test void craftingLockNearTieAndKatSteps() {
        var book = new CraftPlanBook();
        var search = search(book, 5, 20);
        game.prices().bazaar("ROTTEN_FLESH", 1, .5);
        assertTrue(search.routes("ZOMBIE", Rarity.COMMON, Set.of(), null).getFirst().coins().isEmpty());
        game.prices().bazaar("EGG", 36, 20).lowestBin("ZOMBIE;0", 106);
        var routes = search.routes("ZOMBIE", Rarity.EPIC, Set.of(), null);
        assertEquals(PetRoute.Source.CRAFT, routes.getFirst().source());
        assertEquals(100 + 498 + 2492 + 384, routes.get(2).coins().orElseThrow());
        assertEquals(30, routes.get(2).time().toSeconds(), "each step fits even though the sum does not");
        assertTrue(routes.get(3).coins().isEmpty());
        game.prices().lowestBin("ZOMBIE;0", 105);
        assertEquals(PetRoute.Source.BUY, search.routes("ZOMBIE", Rarity.COMMON, Set.of(), null).getFirst().source());
        game.prices().lowestBin("ZOMBIE;0", 500);
        book.replace("Rotten Flesh", List.of(new CraftPlanUnlocks.Unlock("Zombie Pet", "Rotten Flesh", "I",
                OptionalDouble.of(40), false, "", false)));
        assertEquals(500, search.routes("ZOMBIE", Rarity.COMMON, Set.of(), null).getFirst().coins().orElseThrow());
        assertTrue(search(book, 4, 3600).routes("ZOMBIE", Rarity.RARE, Set.of(), null).getLast().coins().isEmpty());
    }

    @Test void fourPetsShowThreeActionsAndRepriceOnlyOnChange() {
        game.prices().lowestBin("ARMADILLO;2", 30).lowestBin("ZOMBIE;2", 45)
                .lowestBin("GUARDIAN;2", 60).lowestBin("RAT;0", 5);
        var lines = pets("Pets", 0);
        assertEquals(5, lines.size());
        assertEquals("Cheapest way: 140 · 4 pets", lines.get(1));
        assertEquals("Buy Common Rat · 5 · +1", lines.get(2));
        assertEquals("Buy Rare Armadillo · 30 · +3", lines.get(3));
        assertEquals("Buy Rare Zombie · 45 · +3", lines.get(4));
        game.prices().lowestBin("RAT;0", 10);
        assertEquals(lines, pets("Pets", 0), "a new frame or second does not rerun the search");
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertEquals("Cheapest way: 145 · 4 pets", pets("Pets", 0).get(1));
        settings.set(KatUpgrade.SCORE, false);
        assertTrue(game.session().values().get(KatUpgrade.PLAN_COINS).isEmpty());
    }

    @Test void noMarketUsesOnlyKnownCostsAndRespectsTheTimeLimit() {
        game.prices().valuation(Valuation.NPC).lowestBin("RAT;4", 1);
        var lion = pet("LION", "COMMON", 0);
        assertEquals(2, pets("Pets", 1, lion).size());
        assertTrue(game.session().values().get(KatUpgrade.PLAN_COINS).isEmpty());
        settings.set(KatUpgrade.SCORE_TIME, "hour");
        assertEquals(List.of("9 more to reach +1 Magic Find"), pets("Pets", 1, lion));
        settings.set(KatUpgrade.SCORE_TIME, "any");
        assertEquals(2, pets("Pets", 1, lion).size());
        assertEquals(1, pets("Pets", 1, pet("LION", "COMMON", 0, ",\"heldItem\":\"PET_ITEM_TIER_BOOST\"", KAT)).size());
        settings.set(KatUpgrade.SCORE_TIME, "day");
        assertEquals(1, pets("Pets", 2, pet("LION", "COMMON", 6_000_000)).size(),
                "a max Common falls below max at Uncommon and adds no point");
        var own = PetScore.Copy.of(pet("LION", "COMMON", 30_000_000).pet().orElseThrow(), true);
        game.prices().npc("EGG", 5).npc("ROTTEN_FLESH", 1);
        var zombie = search(new CraftPlanBook(), 1, 60).routes("ZOMBIE", Rarity.COMMON, Set.of(), null).getFirst();
        assertEquals(PetRoute.Source.CRAFT, zombie.source());
        assertEquals(69, zombie.coins().orElseThrow());
        assertEquals(10_500, search(new CraftPlanBook(), 1, 86400)
                .routes("LION", Rarity.UNCOMMON, Set.of(), own).getLast().coins().orElseThrow());
    }

    @Test void dragonsCountTheirTopLevelAt200() {
        assertEquals(5, PetScore.points("GOLDEN_DRAGON", Rarity.LEGENDARY, 100));
        assertEquals(6, PetScore.points("GOLDEN_DRAGON", Rarity.LEGENDARY, 200));
        assertEquals(7, PetScore.points("BEE", Rarity.MYTHIC, 100));
        assertEquals(0, PetScore.points("BEE", Rarity.SPECIAL, 100));
    }

    /** Hypixel's own line and our table agree on every pet of the recorded Pets menu. */
    @Test void theTableKnowsThePetsKatTakes() {
        var table = KatTable.of(List.copyOf(game.services().recipes().byKind(RecipeKind.KAT_UPGRADE)));
        assertTrue(table.steps().size() > 230, "" + table.steps().size());
        var name = Pattern.compile("\\[Lvl \\d+].*?§(?<colour>[fa956dc])(?<name>[A-Z][A-Za-z -]+)");
        var pets = new TreeMap<String, Boolean>();
        boolean[] open = {false};
        Recording.read(Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz")).facts().forEach(f -> {
            if (f.fact() instanceof Facts.MenuOpened menu) open[0] = menu.title().plain().endsWith(" Pets");
            if (!open[0] || !(f.fact() instanceof Facts.MenuContents contents)) return;
            for (var slot : contents.items()) {
                var pet = name.matcher(slot.name().formatted());
                if (!pet.find()) continue;
                int tier = "fa956d".indexOf(pet.group("colour"));
                // The item calls the Iron Golem a GOLEM.
                String type = pet.group("name").strip().toUpperCase(java.util.Locale.ROOT).replace(' ', '_').replace("IRON_GOLEM", "GOLEM");
                pets.put(type + ";" + tier, slot.lore().stream().anyMatch(line -> line.plain().equals(KAT)));
            }
        });
        assertTrue(pets.size() > 55, pets.toString());
        var wrong = new ArrayList<String>();
        pets.forEach((pet, takes) -> {
            if (table.steps().containsKey(pet) != takes) wrong.add(pet);
        });
        assertEquals(List.of(), wrong);
        assertEquals(Rarity.LEGENDARY, table.steps().get("ENDER_DRAGON;3").tier());
    }
}
