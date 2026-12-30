package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.GeorgeOfferTest.pet;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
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
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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

    @Test
    void katIsUsedOnlyWhereItIsCheaper() {
        prices();
        var recipes = game.kernel().services().get(Recipes.class);
        var bought = PetRoute.find("ENDERMAN", Rarity.MYTHIC, Set.of(), game.prices(), recipes);
        assertEquals(5_000_000 + 500_000 + 640_000 + 1_000_000 + 3_000_000, bought.coins().orElseThrow());
        assertEquals(2, bought.kat());
        var own = PetRoute.find("ENDERMAN", Rarity.MYTHIC, Set.of("ENDERMAN;4"), game.prices(), recipes);
        assertEquals(4_000_000, own.coins().orElseThrow());
        assertEquals(1, own.kat());
        assertFalse(own.ready());
        assertTrue(PetRoute.find("ENDERMAN", Rarity.MYTHIC, Set.of("ENDERMAN;5"), game.prices(), recipes).ready());
        game.prices().lowestBin("ENDERMAN;5", 6_000_000);
        assertEquals(0, PetRoute.find("ENDERMAN", Rarity.MYTHIC, Set.of(), game.prices(), recipes).kat());
        var rock = PetRoute.find("ROCK", Rarity.RARE, Set.of("ROCK;1"), game.prices(), recipes);
        assertTrue(rock.coins().isEmpty(), "Kat takes Andesite Chunks for it, not the old coins");
        // Without a market the auction house is no way, and an unknown price is not nothing.
        game.prices().valuation(Valuation.NPC);
        assertTrue(PetRoute.find("ENDERMAN", Rarity.MYTHIC, Set.of("ENDERMAN;4"), game.prices(), recipes).coins().isEmpty());
        assertTrue(PetRoute.find("SLUG", Rarity.EPIC, Set.of(), game.prices(), recipes).coins().isEmpty());
    }

    @Test
    void panelListsWhatGeorgeStillWants() {
        prices();
        var text = panel(george("Pets needed:", "  Mythic Enderman", "  Legendary Black Cat", "  Epic Rift Ferret"));
        assertTrue(text.contains("57/60"), text);
        assertTrue(text.contains("10.1M · Kat ×2"), text);
        assertTrue(text.contains("30M"), text);
        assertTrue(text.contains("no price"), text);
        assertTrue(text.contains("All 3"), text);
        assertTrue(text.contains("40.1M+"), text);
        assertTrue(text.indexOf("Mythic Enderman") < text.indexOf("Legendary Black Cat"), text);
        assertFalse(text.contains("Levels waiting"), text);
        game.kernel().settings().set(GeorgeSale.TAMING, false);
        assertFalse(panel(george("  Mythic Enderman")).contains("Taming cap"));
    }

    @Test
    void sparePetsCountAndTrainedOnesDoNot() {
        prices();
        game.kernel().events().post(new InventorySnapshot(Map.of(0, pet("BAL", ""))));
        assertTrue(panel(george("  Common Bal")).contains("have"));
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
