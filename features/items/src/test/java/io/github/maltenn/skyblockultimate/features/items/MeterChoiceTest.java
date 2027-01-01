package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Replay only the items module so neither combat nor dungeon helpers can supply the readings. */
class MeterChoiceTest {
    private static final String TITLE = "Crystal Nucleus RNG Meter";
    private ReplayHarness game;

    @BeforeEach
    void start(@TempDir Path folder) {
        var now = Instant.parse("2026-12-31T12:00:00Z");
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1A", "hub", "Apple", "11111111-1111-1111-1111-111111111111");
        game.prices().bazaar("A", 100_000, 100_000).bazaar("B", 200_000, 200_000);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private static SlotItem item(int slot, String id, String name, String... lore) {
        return new SlotItem(slot, "minecraft:stone", id, 1, GameText.of(name), Stream.of(lore).map(GameText::of).toList());
    }

    private String page(String title, SlotItem... drops) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(drops)));
        return draw(300);
    }

    private String draw(int width) {
        var panels = game.services().menuPanels();
        var size = panels.update(new MenuContents(game.kernel().services().get(SkyblockState.class).menu(), List.of()),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()), width);
        assertTrue(size.width() <= width);
        List<String> drawn = new ArrayList<>();
        panels.drawList().replay(new Painter() {
            public void text(String s, float x, float y, TextStyle style, int color, TextShadow shadow) {
                drawn.add(s);
            }
            public void fillRect(float x, float y, float w, float h, float radius, int color) {}
            public void strokeRect(float x, float y, float w, float h, float line, float radius, int color) {}
            public void item(String id, float x, float y, float size) {
                drawn.add("item " + id);
            }
            public void pushClip(float x, float y, float w, float h) {}
            public void popClip() {}
            public void pushTransform(float x, float y, float scale) {}
            public void popTransform() {}
        });
        return String.join(" ", drawn);
    }

    @Test void observed() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni TestCopyRngMeterValues.kt rngscore", MeterChoice.XP);
        for (var line : MeterChoice.XP.examples()) assertTrue(MeterChoice.XP.compiled().matcher(line).matches());
        assertFalse(MeterChoice.XP.compiled().matcher("Slayer XP: 20,625/7,917").matches());
    }

    @Test void dungeonCostsAndLimits() {
        game.prices().bazaar("NECRON_HANDLE", 400_000_000, 400_000_000)
                .bazaar("IMPLOSION_SCROLL", 40_000_000, 40_000_000)
                .bazaar("FIFTH_MASTER_STAR", 10_000_000, 10_000_000);
        String card = page("M7 RNG Meter",
                item(10, "NECRON_HANDLE", "Necron's Handle", "Dungeon Score: 0/231,566", "Click to select!"),
                item(11, "IMPLOSION_SCROLL", "Implosion", "Dungeon Score: 489,850/75,000", "▶ SELECTED!"),
                item(12, "FIFTH_MASTER_STAR", "Fifth Master Star", "Dungeon Score: 0/150", "Click to select!"),
                item(13, "B", "Unknown", "Dungeon Score: 300/300", "Click to select!"));
        assertTrue(card.contains("S+ runs Per run"), card);
        assertTrue(card.contains("Necron's Handle 772 +382.2k"), card);
        assertTrue(card.contains("Fifth Master Star 1 +875k"), card);
        assertTrue(card.contains("▶ Implosion 1 −42k"), card);
        assertTrue(card.contains("Unknown 1 *+197.5k"), card);
        assertTrue(card.contains("Before the chest price"), card);
        assertFalse(draw(120).isBlank());
    }

    @Test void masterPricesStayOnMasterFloors() {
        game.prices().bazaar("GIANTS_SWORD", 40_000_000, 40_000_000);
        var sword = item(10, "GIANTS_SWORD", "Giant's Sword", "Dungeon Score: 0/300", "Click to select!");
        for (String title : List.of("M6 RNG Meter", "Catacombs (M6) RNG Meter")) {
            String card = page(title, sword);
            assertTrue(card.contains("Giant's Sword 1 +14.5M"), card);
        }
        for (String title : List.of("F6 RNG Meter", "Catacombs (F6) RNG Meter", "Dungeon RNG Meter")) {
            String card = page(title, sword);
            assertTrue(card.contains("Giant's Sword 1 *+39.5M"), card);
            assertTrue(card.contains("Before the chest price"), card);
        }
    }

    @Test void selectedFirstWithoutLabelAndUpdates() {
        String card = page(TITLE,
                item(10, "A", "Alpha", "SELECTED", "    1.5k/2M   "),
                item(11, "B", "Beta", "Nucleus XP: 202,105/320,000", "NOT SELECTED", "Click to select!"),
                item(12, "C", "Missing", "Nucleus XP: 100/200", "Click to select!"),
                item(13, "B", "Invalid", "Nucleus XP: 0/0", "Click to select!"));
        assertTrue(card.contains("Beta 118 +617 ▶ Alpha 1,999 +49 No price: 1"), card);
        assertFalse(card.contains("▶ Beta"), card);
        assertFalse(card.contains("Invalid"), card);
        game.accept(new Facts.MenuContents(1, List.of(item(11, "B", "Beta", "Nucleus XP: 100/100", "SELECTED"))));
        String next = draw(300);
        assertTrue(next.contains("▶ Beta 1 +197.5k"), next);
        assertFalse(next.contains("Alpha"), next);
        game.warp("mini2B", "hub", "Apple", "11111111-1111-1111-1111-111111111111");
        assertFalse(draw(300).contains("Worth choosing"));
    }

    @Test void tableBookByNameAndPage() {
        game.prices().bazaar("ENCHANTMENT_SMITE_6", 150_000, 150_000)
                .bazaar("ENCHANTED_BOOK", 1, 1);
        String card = page("(1/2) Experimentation Table RNG",
                item(10, "ENCHANTED_BOOK", "Enchanted Book (Smite VI)", "Experimental XP: 20,105/150,000", "SELECTED"));
        assertTrue(card.contains("XP left Per 10k XP ▶ Smite VI 129,895 +9,900"), card);
        assertTrue(card.contains("This page only"), card);
        assertFalse(card.contains("round"), card);
    }

    @Test void nextCorpseAndIronman() {
        var first = item(10, "A", "Alpha", "Frozen Corpse XP: 20,625/60,000", "Click to select!");
        var second = item(11, "B", "Beta", "Frozen Corpse XP: 20,625/10,000", "SELECTED");
        String card = page("Frozen Corpse RNG Meter", first, second);
        assertTrue(card.contains("Alpha 17 +4,100"), card);
        assertTrue(card.contains("Tungsten or Umber"), card);
        game.prices().valuation(Valuation.NPC);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        String iron = draw(300);
        assertTrue(iron.contains("Corpses ▶ Beta 1 Alpha 17"), iron);
        assertFalse(iron.contains("+"), iron);
        assertFalse(iron.contains("Per corpse"), iron);
    }

    @Test void genericIconsUseSpecificPrices() {
        game.prices().bazaar("MUSIC_RUNE;1", 100_000, 100_000)
                .bazaar("SHARD_SEA_ARCHER", 200_000, 200_000)
                .name("DYE_MATCHA", "Matcha Dye").bazaar("DYE_MATCHA", 300_000, 300_000)
                .bazaar("GUARDIAN;4", 400_000, 400_000);
        String xp = "Nucleus XP: 0/1k";
        String click = "Click to select!";
        String card = page(TITLE, item(10, "RUNE", "◆ Music Rune I", xp, click),
                item(11, "ATTRIBUTE_SHARD", "Bogged Shard", xp, click),
                item(12, "DYE", "Matcha Dye", xp, click),
                new SlotItem(13, "minecraft:player_head", "PET", 1,
                        new GameText("[Lvl 1] Guardian", "§6[Lvl 1] Guardian"), List.of(GameText.of(xp), GameText.of(click))));
        assertTrue(card.contains("Music Rune I 1 +98.8k"), card);
        assertTrue(card.contains("Bogged Shard 1 +197.5k"), card);
        assertTrue(card.contains("Matcha Dye 1 +296.3k"), card);
        assertTrue(card.contains("Guardian 1 +395k"), card);
    }

    @Test void fiveBestPlusUnpricedChoice() {
        var drops = new ArrayList<SlotItem>();
        for (int i = 1; i <= 6; i++) drops.add(item(i, "A", "Drop " + i, "Nucleus XP: 0/" + i + "k", "Click to select!"));
        drops.add(item(10, "PET", "Mystery", "Nucleus XP: 0/7k", "SELECTED"));
        String card = page(TITLE, drops.toArray(SlotItem[]::new));
        assertTrue(card.contains("Drop 5"), card);
        assertFalse(card.contains("Drop 6"), card);
        assertTrue(card.contains("▶ Mystery 7 – No price: 1"), card);
    }

    @Test void unpricedOnlyAndClose() {
        String card = page(TITLE, item(10, "MISSING", "Mystery", "Nucleus XP: 10/100", "Click to select!"));
        assertTrue(card.contains("No price: 1"), card);
        assertFalse(card.contains("Mystery"), card);
        game.accept(new Facts.MenuClosed(1));
        assertFalse(draw(120).contains("No price"));
    }

    @Test void excludesOverviewSlayersAndUnprovenPages() {
        var score = item(10, "A", "Alpha", "Dungeon Score: 489,850/75,000", "Click to select!");
        assertFalse(page("Catacombs RNG Meter", score).contains("Worth choosing"));
        assertFalse(page("Other", score).contains("Worth choosing"));
        assertFalse(page("Revenant Horror RNG Meter",
                item(10, "A", "Alpha", "Slayer XP: 20,625/7,917", "Click to select!"),
                item(11, "B", "Beta", "SELECTED", "     100/200")).contains("Worth choosing"));
    }
}
