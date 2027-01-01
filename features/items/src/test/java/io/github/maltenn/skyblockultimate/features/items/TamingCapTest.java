package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.GeorgeOfferTest.pet;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TamingCapTest {
    private static final String FIRST = "00000000-0000-0000-0000-000000000001";
    @TempDir Path folder;
    private ReplayHarness game;
    private Menu current;

    @BeforeEach
    void start() throws InterruptedException {
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        profile(1);
        // The bundled catalogue is read on the IO executor.
        for (int i = 0; i < 2000 && game.kernel().services().get(Recipes.class).size() == 0; i++) {
            game.ticks(1);
            Thread.sleep(5);
        }
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void profile(int n) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Profile" + n), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + n), false));
    }

    private MenuContents show(String type, String title, MenuItem button, SkyblockItem... items) {
        var menu = new Menu(type, title, Optional.empty(), 54, List.of(button));
        game.kernel().events().post(new MenuChanged(Optional.of(menu), Optional.ofNullable(current)));
        current = menu;
        return new MenuContents(Optional.of(menu), List.of(items));
    }

    private MenuContents george(String... lore) {
        return show("unknown", "Offer Pets", new MenuItem(41, "egg", Optional.empty(), 1, "Taming Cap", List.of(lore)));
    }

    private MenuContents skills(String name, String xp) {
        return show("your_skills", "Your Skills", new MenuItem(30, "bone", Optional.empty(), 1, name, List.of(
                "Progress to Level LII: 6,428.9%", "                          " + xp, "",
                "Increase your Taming level cap by", "visiting George at  Pet Care!")));
    }

    private String panel(MenuContents contents) {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(contents, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(220, 160);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private String hover(MenuContents contents) {
        var menu = contents.menu().orElseThrow();
        var panels = game.services().menuPanels();
        panels.hover(menu, menu.items().getFirst(), false, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(220, 100);
        panels.hoverDrawList().replay(canvas);
        return canvas.toString();
    }

    private void prices() {
        game.prices().lowestBin("ENDERMAN;5", 90_000_000).lowestBin("ENDERMAN;4", 40_000_000)
                .lowestBin("ENDERMAN;3", 5_000_000).lowestBin("BLACK_CAT;4", 30_000_000)
                .lowestBin("ENDERMAN_CORTEX_REWRITER", 3_000_000)
                .bazaar("ABSOLUTE_ENDER_PEARL", 10_000, 9_000);
    }

    private PetRoute.Search search(CraftPlanBook book) {
        var recipes = game.services().recipes();
        return new PetRoute.Search(game.prices(), recipes, KatTable.of(recipes.byKind(RecipeKind.KAT_UPGRADE)),
                new CraftAccess(PlayerProgress.NONE, book), Long.MAX_VALUE, Long.MAX_VALUE);
    }

    @Test
    void katIsUsedOnlyWhereItIsCheaper() {
        prices();
        var search = search(new CraftPlanBook());
        var bought = search.forGeorge("ENDERMAN", Rarity.MYTHIC, Set.of(), "");
        assertEquals(5_000_000 + 500_000 + 640_000 + 1_000_000 + 3_000_000, bought.coins().orElseThrow());
        assertEquals(2, bought.kat());
        var own = search.forGeorge("ENDERMAN", Rarity.MYTHIC, Set.of("ENDERMAN;4"), "");
        assertEquals(4_000_000, own.coins().orElseThrow());
        assertEquals(1, own.kat());
        assertFalse(own.ready());
        assertTrue(search.forGeorge("ENDERMAN", Rarity.MYTHIC, Set.of("ENDERMAN;5"), "").ready());
        game.prices().lowestBin("ENDERMAN;5", 6_000_000);
        assertEquals(0, search.forGeorge("ENDERMAN", Rarity.MYTHIC, Set.of(), "").kat());
        var rock = search.forGeorge("ROCK", Rarity.RARE, Set.of("ROCK;1"), "");
        assertTrue(rock.coins().isEmpty(), "Kat takes Andesite Chunks for it, not the old coins");
        // Without a market the auction house is no way, and an unknown price is not nothing.
        game.prices().valuation(Valuation.NPC);
        assertTrue(search.forGeorge("ENDERMAN", Rarity.MYTHIC, Set.of("ENDERMAN;4"), "").coins().isEmpty());
        assertTrue(search.forGeorge("SLUG", Rarity.EPIC, Set.of(), "").coins().isEmpty());
    }

    @Test
    void panelListsWhatGeorgeStillWants() {
        prices();
        var text = panel(george("Pets needed:", "  Mythic Enderman", "  Legendary Black Cat", "  Epic Rift Ferret"));
        assertTrue(text.contains("57/60"), text);
        assertTrue(text.contains("10.1M · Kat ×2"), text);
        assertTrue(text.contains("30M"), text);
        assertTrue(text.contains("Kat ×2, 7d 1h"), text);
        assertTrue(text.contains("Kat 7d 1h"), text);
        assertFalse(text.contains("no price"), text);
        assertTrue(text.contains("All 3"), text);
        assertTrue(text.contains("40.1M+"), text);
        assertTrue(text.indexOf("Mythic Enderman") < text.indexOf("Legendary Black Cat"), text);
        assertFalse(text.contains("Levels waiting"), text);
        game.kernel().settings().set(GeorgeSale.TAMING, false);
        assertFalse(panel(george("  Mythic Enderman")).contains("Taming cap"));
    }

    @Test
    void higherCopiesAndListingsStopAtMythic() {
        var search = search(new CraftPlanBook());
        var copies = Set.of("SLUG;3", "SLUG;4", "SLUG;5");
        assertEquals(Rarity.EPIC, search.forGeorge("SLUG", Rarity.EPIC, copies, "").start());
        assertEquals(Rarity.LEGENDARY, search.forGeorge("SLUG", Rarity.EPIC, Set.of("SLUG;4", "SLUG;5"), "").start());
        assertEquals(Rarity.MYTHIC, search.forGeorge("SLUG", Rarity.EPIC, Set.of("SLUG;5"), "").start());
        game.prices().lowestBin("SLUG;3", 500).lowestBin("SLUG;4", 400).lowestBin("SLUG;6", 1);
        String text = panel(george("  Epic Slug"));
        assertTrue(text.contains("Legendary 400"), text);
        game.prices().lowestBin("SLUG;4", 600);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        text = panel(george("  Epic Slug"));
        assertTrue(text.contains("500"), text);
        assertFalse(text.contains("Kat"), text);
        assertTrue(search.forGeorge("SLUG", Rarity.MYTHIC, Set.of("SLUG;6"), "").coins().isEmpty());
    }

    @Test
    void georgeTracksCollectionsWithoutTheRecipeBook() {
        CraftUnlockTest.withoutRecipeBook(game);
        game.prices().bazaar("ROTTEN_FLESH", 1, .5).bazaar("EGG", 36, 20).lowestBin("ZOMBIE;0", 500);
        var contents = george("  Common Zombie");
        assertTrue(panel(contents).contains("Craft"));
        CraftUnlockTest.category(game, "Combat");
        assertTrue(panel(contents).contains("500"), panel(contents));
        game.prices().valuation(Valuation.NPC).npc("ROTTEN_FLESH", 1).npc("EGG", 5);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertTrue(panel(george("  Common Zombie")).contains("Needs Rotten Flesh III"));
        var size = game.services().menuPanels().update(george("  Common Zombie"), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()), 120);
        assertTrue(size.width() <= 120);
        game.warp("mini2", "hub", "Apple", FIRST).ticks(2);
        assertTrue(panel(george("  Common Zombie")).contains("Needs Rotten Flesh III"));
        profile(2);
        assertTrue(panel(george("  Common Zombie")).contains("Craft"));
    }

    @Test
    void craftsLocksAndNpcMaterials() {
        var book = new CraftPlanBook();
        var search = search(book);
        game.prices().bazaar("ROTTEN_FLESH", 1, .5).bazaar("EGG", 36, 20).lowestBin("ZOMBIE;0", 102);
        assertEquals(100, search.forGeorge("ZOMBIE", Rarity.COMMON, Set.of(), "").coins().orElseThrow());
        book.replace("Rotten Flesh", List.of(new CraftPlanUnlocks.Unlock("Zombie Pet", "Rotten Flesh", "I",
                OptionalDouble.of(40), false, "", false)));
        assertEquals(102, search.forGeorge("ZOMBIE", Rarity.COMMON, Set.of(), "").coins().orElseThrow());
        game.prices().valuation(Valuation.NPC).npc("ROTTEN_FLESH", 1);
        String text = panel(george("  Rare Zombie", "  Common Bee"));
        assertTrue(text.contains("50+"), text);
        game.prices().npc("EGG", 5);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        var route = search(new CraftPlanBook()).forGeorge("ZOMBIE", Rarity.RARE, Set.of(), "");
        assertEquals(PetRoute.Source.CRAFT, route.source());
        assertEquals(69 + 500 + 2500 + 384, route.coins().orElseThrow());
        assertEquals(2, route.kat());
    }

    @Test
    void onlyConfirmedZooStockCounts() {
        game.prices().bazaar("ENCHANTED_ACACIA_LOG", 1, .5);
        var search = search(new CraftPlanBook());
        assertTrue(search.forGeorge("GIRAFFE", Rarity.EPIC, Set.of(), "").coins().isEmpty());
        assertTrue(search.forGeorge("GIRAFFE", Rarity.EPIC, Set.of(), "LION").coins().isEmpty());
        assertEquals(10_000_512, search.forGeorge("GIRAFFE", Rarity.EPIC, Set.of(), "GIRAFFE").coins().orElseThrow());
    }

    @Test
    void oldLabelsReserveTheExactSpareAcrossWarps() {
        var tracker = game.services().trackers().tracker(Id.of("items.george"));
        tracker.setLabel("spare_pets", "1/2=SLUG;4|2/2=BAL;5");
        tracker.setLabel("wanted_pets", "Epic Slug|Legendary Slug|Epic Bal");
        tracker.setLabel("taming", "59/57");
        game.warp("mini2A", "hub", "Profile1", FIRST);
        assertTrue(hover(skills("Taming LVII", "14,000,000/6.4M")).contains("All 3"));
        var text = panel(george("  Epic Slug", "  Legendary Slug", "  Epic Bal"));
        assertTrue(text.contains("have Mythic"), text);
        assertTrue(text.contains("no price"), text);
        assertFalse(text.contains("have Legendary"), text);
        assertTrue(text.contains("Cheapest 2"), text);
        profile(2);
        assertFalse(panel(george("  Epic Bal")).contains("have"));
    }

    @Test
    void narrowCardKeepsTimeAndSourceAndSkipsTrainedHigherCopy() {
        prices();
        var trained = ItemReader.read(ItemReader.parseJson("""
                {"id":"PET","petInfo":{"type":"SLUG","tier":"LEGENDARY","exp":25000000}}
                """), "Slug", List.of(), 1).orElseThrow();
        game.kernel().events().post(new InventorySnapshot(Map.of(0, trained)));
        var contents = george(wanted());
        var panels = game.services().menuPanels();
        var size = panels.update(contents, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()), 120);
        assertTrue(size.width() <= 120, size.toString());
        var canvas = new TextCanvas(120, 400);
        panels.drawList().replay(canvas);
        var text = canvas.toString();
        assertTrue(text.contains("Kat ×2"), text);
        assertTrue(text.contains("7d 1h"), text);
        assertTrue(text.contains("Rift Ferret"), text);
        assertEquals(2, text.split("Rift", -1).length - 1, text);
        assertFalse(text.contains("have"), text);
        assertTrue(text.contains("40.1M+"), text);
    }

    @Test
    void sparePetsCountAndTrainedOnesDoNot() {
        prices();
        game.kernel().events().post(new InventorySnapshot(Map.of(0, pet("BAL", ""))));
        assertTrue(panel(george("  Common Bal")).contains("have"));
        profile(2);
        assertFalse(panel(george("  Common Bal")).contains("have"));
        profile(1);
        var pets = show("pets", "(1/2) Pets", new MenuItem(4, "bone", Optional.empty(), 1, "Pets", List.of()),
                pet("SLUG", ""), pet("BEE", ",\"exp\":25000000"));
        panel(pets);
        assertTrue(panel(george("  Common Slug")).contains("have"));
        assertFalse(panel(george("  Common Bee")).contains("have"));
        game.warp("mini2A", "hub", "Profile1", FIRST);
        assertTrue(panel(george("  Common Slug")).contains("have"));
        profile(2);
        assertFalse(panel(george("  Common Slug")).contains("have"));
        profile(1);
        // The page no longer shows it.
        panel(show("pets", "(1/2) Pets", new MenuItem(4, "bone", Optional.empty(), 1, "Pets", List.of()), pet("BEE", ",\"exp\":25000000")));
        assertFalse(panel(george("  Common Slug")).contains("have"));
    }

    @Test
    void levelsWaitingFromYourSkills() {
        prices();
        var recorded = skills("Taming LI", "295,729,633/4.6M");
        assertTrue(hover(recorded).contains("Levels waiting"), hover(recorded));
        assertTrue(hover(recorded).contains("9"), hover(recorded));
        assertTrue(hover(recorded).contains("See George"), hover(recorded));
        // 4.6M and 4.9M are paid, 5.2M is not.
        skills("Taming LI", "9,600,000/4.6M");
        var text = panel(george(wanted()));
        assertTrue(text.contains("51/60"), text);
        assertTrue(text.contains("Levels waiting"), text);
        assertTrue(text.contains("Cheapest 2"), text);
        assertTrue(hover(skills("Taming LI", "9,600,000/4.6M")).contains("Cheapest 2"));
        assertFalse(hover(skills("Taming LI", "1,600,000/4.6M")).contains("waiting"));
        assertFalse(hover(skills("Taming XLIX", "9,600,000/4M")).contains("waiting"));
        assertFalse(hover(skills("Taming LX", "9,600,000")).contains("waiting"));
    }

    private static String[] wanted() {
        var lines = new ArrayList<String>(List.of("  Mythic Enderman", "  Legendary Black Cat"));
        for (String name : List.of("Rift Ferret", "Jellyfish", "Slug", "Spirit", "Giraffe", "Bal", "Baby Yeti"))
            lines.add("  Epic " + name);
        return lines.toArray(String[]::new);
    }

    @Test
    void namesAndCosts() {
        assertEquals("BABY_YETI", new TamingCap.Wanted("Baby Yeti", Rarity.EPIC).type());
        assertEquals("Legendary Black Cat", new TamingCap.Wanted("Black Cat", Rarity.LEGENDARY).label());
        assertEquals(4_600_000, TamingCap.cost(52));
        assertEquals(7_000_000, TamingCap.cost(60));
        assertTrue(GeorgePatterns.WANTED.compiled().matcher("  uncommon Bee").matches());
        assertFalse(GeorgePatterns.WANTED.compiled().matcher("Click to view!").matches());
        assertFalse(GeorgePatterns.PETS_PAGE.compiled().matcher("Pets: \"e\" (1/2)").matches());
        assertFalse(GeorgePatterns.PETS_PAGE.compiled().matcher("(6/6) Pets: \"e\"").matches());
        assertEquals("TYRANNOSAURUS", new TamingCap.Wanted("T-Rex", Rarity.LEGENDARY).type());
        assertEquals("GOLEM", new TamingCap.Wanted("Iron Golem", Rarity.EPIC).type());
        assertEquals("FRACTURED_MONTEZUMA_SOUL", new TamingCap.Wanted("Montezuma", Rarity.EPIC).type());
    }

    @Test
    void readsTheRecordedPetsPages() {
        var pages = new TreeSet<String>();
        Recording.read(Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz")).facts().forEach(f -> {
            if (!(f.fact() instanceof Facts.MenuOpened menu) || !menu.title().plain().matches(".*\\bPets\\b.*")) return;
            var page = GeorgePatterns.PETS_PAGE.compiled().matcher(menu.title().plain());
            assertTrue(page.matches(), menu.title().plain());
            pages.add(page.group("page") + "/" + page.group("pages"));
        });
        assertTrue(pages.containsAll(List.of("1/3", "2/3", "3/3")), pages.toString());
    }
}
