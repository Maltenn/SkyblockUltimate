package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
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
                        || s.contains(" becomes ") || s.startsWith("Upgrade,") || s.endsWith(" Pet Score")).toList();
    }

    private String panel(String type, String title, SkyblockItem... items) {
        var panels = game.services().menuPanels();
        panels.refresh();
        panels.update(new MenuContents(Optional.of(new Menu(type, title, Optional.empty(), 54, List.of())), List.of(items)),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(320, 300);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    @Test void costTimeAndProfitOfAFreshPet() {
        double gain = AuctionFees.afterBin(5e6, .01) - AuctionFees.afterBin(1.5e6, .01) - 498_500 - 64_000;
        assertEquals(List.of("Kat: Legendary for 498.5k coins · 7d", "+ 64 Enchanted Raw Fish",
                "Upgrade, then sell: +" + Format.coins(Math.round(gain)) + " (" + Format.coins(Math.round(gain / 7)) + " a day)"),
                lines(pet("FLYING_FISH", "EPIC", 0)));
        assertTrue(game.services().tooltips().lines(pet("FLYING_FISH", "EPIC", 0), true).stream()
                .filter(l -> l.text().startsWith("Kat")).allMatch(TooltipLine::detail), "waits for Shift");
        settings.set(KatUpgrade.TOOLTIP, false);
        assertEquals(List.of(), lines(pet("FLYING_FISH", "EPIC", 0)));
    }

    @Test void aTrainedPetPaysLessKeepsItsXpAndGetsNoGuess() {
        // 30% off at level 100; the same XP is level 96 as a Legendary.
        assertEquals(List.of("Kat: Legendary for 350k coins · 7d", "+ 64 Enchanted Raw Fish", "Level 100 becomes 96"),
                lines(pet("FLYING_FISH", "EPIC", 18_608_500)));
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
        // Epic 4, Common 1 and a second Lion that does not count; a Legendary at its top level 5 + 1.
        var fish = pet("FLYING_FISH", "EPIC", 0);
        var lions = new SkyblockItem[] {pet("LION", "COMMON", 0), pet("LION", "COMMON", 0), pet("BEE", "LEGENDARY", 30_000_000)};
        assertEquals(List.of("14 more to reach +2 Magic Find", "Turn every page for a cheap way"), pets("(1/2) Pets", 11, fish));
        assertEquals(List.of(), score(fish), "not before the pets add up");
        assertEquals(List.of("14 more to reach +2 Magic Find", "Cheap way: Lion to Uncommon at Kat · 15k · +1 score"),
                pets("(2/2) Pets", 11, lions));
        assertEquals(List.of("+1 Pet Score"), score(fish));
        game.prices().lowestBin("LION;2", 20_000);
        assertEquals("Cheap way: buy Rare Lion · 20k · +2 score", pets("(2/2) Pets", 11, lions).getLast());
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
