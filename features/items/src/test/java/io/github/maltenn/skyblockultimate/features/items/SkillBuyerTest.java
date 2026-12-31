package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.price.BazaarBook.Level;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.LevelBuyer;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage.Row;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.OptionalDouble;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code /sbu skill alchemy 50}: numbers against known ones, and a small market worked out by hand. */
class SkillBuyerTest {
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private static final String CANE = "ENCHANTED_SUGAR_CANE", COOKIE = "ENCHANTED_COOKIE";

    @TempDir Path folder;
    private ReplayHarness game;
    private RankedPage page;
    private OptionalDouble xp = OptionalDouble.of(0);

    @BeforeEach
    void start() {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().value().equals("items.skill_buyer")).toList()));
        game.services().installRankedPages(opened -> {
            page = opened;
            return true;
        });
        game.warp("mini1", "hub", "Apple", PROFILE);
        game.kernel().settings().set(BazaarTax.SETTING, 0L);
        trade(CANE, 48_361, 45_000, 1_000_000_000);
        trade("NETHER_STALK", 6.7, 5, 1_000_000_000);
        trade("GLOWSTONE_DUST", 33.5, 30, 1_000_000_000);
        game.prices().npc(CANE, 25_600);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    /** The same amount both ways each week, at one price. */
    private void trade(String id, double buy, double sell, long week) {
        game.prices().bazaar(id, buy, sell).bazaarBook(id, new BazaarBook(List.of(new Level(sell, week, 1)),
                List.of(new Level(buy, week, 1)), week, week, Instant.EPOCH));
    }

    private void open(String skill, int level) {
        assertTrue(game.session().values().get(LevelBuyer.BUYER).orElseThrow().open(skill, level, () -> xp));
    }

    private Row row(String id) {
        return page.rows(0).stream().filter(row -> row.id().equals(id)).findFirst().orElseThrow(() -> new AssertionError(page.rows(0).toString()));
    }

    private List<String> details(String id) { return AccessoryPages.text(page.details(id)); }

    private void has(String id, String line) { assertTrue(details(id).contains(line), line + " in " + details(id)); }

    private void press(String id, String label) {
        page.actions(id).stream().filter(a -> a.label().equals(label)).findFirst()
                .orElseThrow(() -> new AssertionError(page.actions(id).toString())).local().orElseThrow().run();
        page.version();
    }

    /** Minecraft Wiki, Skills: 55,172,425 XP and 17,259,100 coins to 50; the sum of both does not come from our rows. */
    @Test
    void theLevelTableAddsUp() {
        assertEquals(55_172_425, SkillLevelFacts.xp(50));
        assertEquals(17_259_100, SkillLevelFacts.coins(0, 50));
        assertEquals(49, SkillLevelFacts.level(55_172_424));
        assertEquals(50, SkillLevelFacts.level(1e12));
        assertEquals(20, SkillLevelFacts.BREWS.size());
    }

    /**
     * docs/game/guides/skills.md: 1,227 Enchanted Sugar Cane to Alchemy 50, on 2026-12-24 about 26M net at 48,361 each with
     * +45 Wisdom. Fandom: 45,000 XP from one cane. The bottles are three times as many.
     */
    @Test
    void sugarCaneMatchesTheKnownFigures() {
        open("Alchemy", 50);
        has(CANE, "XP each round : 45k");
        has(CANE, "Potions : 3,681× Speed VI");
        has(CANE, "1,227× Enchanted Sugar Cane : 59.3M");
        assertEquals("from level 0 · 55.2M XP · +17.3M for the levels", page.facts());

        game.kernel().settings().set(SkillBuyer.WISDOM, 45.0);
        has(CANE, "846× Enchanted Sugar Cane : 40.9M");
        // 846 x 17,499 = 14.8M of potions; 41M with bottles, dust and wart - 14.8M = 26.2M before the levels pay.
        has(CANE, "Potions sold : +14.8M");
        has(CANE, "Materials : 41M");
        assertEquals("8.9M", row(CANE).gain());
        // 85 fillings of ten stands, three steps of 20 seconds each.
        has(CANE, "Time with 10 stands : about 1h 25m");
    }

    /** docs/game/guides/skills.md: ingredients worth 12,500 at an NPC reach Carpentry 3, 1.84B reach 50 and 1.47B with a Cookie. */
    @Test
    void theCarpentryRuleMatchesTheKnownFigures() {
        double share = SkillLevelFacts.rule("carpentry_percent") / 100.0;
        assertEquals(12_500, SkillLevelFacts.xp(3) / share, 1);
        assertEquals(17.4e6, SkillLevelFacts.xp(20) / share, 0.05e6);
        assertEquals(100.7e6, SkillLevelFacts.xp(25) / share, 0.1e6);
        assertEquals(1.84e9, SkillLevelFacts.xp(50) / share, 0.005e9);
        assertEquals(1.47e9, SkillLevelFacts.xp(50) / share / (1 + SkillLevelFacts.rule("cookie_wisdom") / 100.0), 0.005e9);
    }

    @Test
    void aPriceOfOneWikiStandsApart() {
        trade(COOKIE, 100, 90, 1_000_000_000);
        trade("ENCHANTED_GLOWSTONE_DUST", 1e6, 1e6, 1_000_000_000);
        trade("ENCHANTED_GLOWSTONE", 1e8, 1e8, 1_000_000_000);
        open("Alchemy", 50);
        assertEquals("Only one source for the price", row(COOKIE).group());
        assertEquals(RankedPage.State.UNKNOWN, row(COOKIE).state());
        assertTrue(details(COOKIE).stream().anyMatch(line -> line.startsWith("Only one wiki gives this price: sell three first.")));
        assertTrue(row(COOKIE).gain().startsWith("+"), "It would even pay: " + row(COOKIE).gain());
        assertEquals(CANE, page.start().orElseThrow(), "but what is certain comes first");
    }

    /** 80 Fine Peridot at 12,800 of an NPC each are 1,024,000, of which 3% are 30,720 XP. */
    @Test
    void aCraftThatSellsSlowlyTakesItsDays() {
        String gem = "FLAWLESS_PERIDOT_GEM", fine = "FINE_PERIDOT_GEM";
        game.prices().npc(fine, 12_800).npc(gem, 1_024_000);
        trade(fine, 13_000, 12_000, 56_000); // 800 a day for one player: 10 crafts
        trade(gem, 1_100_000, 1_030_000, 1_000_000);
        xp = OptionalDouble.of(SkillLevelFacts.xp(30) - 20 * 30_720 + 1);
        open("Carpentry", 30);
        has(gem, "Crafts : 20");
        has(gem, "XP each craft : 30.7k");
        has(gem, "At daily limits : 2 days");
        // 20 x (80 x 13,000 - 1,030,000) = 200k lost, 0.33 for each XP.
        has(gem, "Per XP : 0.33/XP");
        assertEquals("Best first", row(gem).group());
        press(gem, "List one day");
        assertEquals("FINE_PERIDOT_GEM:800", game.kernel().settings().get(ShoppingList.ITEMS));
        press(gem, "Take off list");
        assertEquals("", game.kernel().settings().get(ShoppingList.ITEMS));

        trade(fine, 13_000, 12_000, 11_200); // two crafts a day
        page.version();
        open("Carpentry", 30);
        assertEquals("Takes over a week", row(gem).group());
        game.prices().valuation(Valuation.NPC);
        open("Carpentry", 30);
        assertTrue(page.facts().endsWith("NPC prices"));
        // At an NPC the parts are worth exactly what comes out, and no Bazaar slows it down.
        has(gem, "Per XP : 0.00/XP");
        assertEquals("Best first", row(gem).group());
    }

    @Test
    void severalSlowWaysTogetherReachTheGoal() {
        String[] stones = {"PERIDOT", "CITRINE"};
        for (String stone : stones) {
            game.prices().npc("FINE_" + stone + "_GEM", 12_800).npc("FLAWLESS_" + stone + "_GEM", 1_024_000);
            trade("FINE_" + stone + "_GEM", 13_000, 12_000, 56_000);
            trade("FLAWLESS_" + stone + "_GEM", 1_100_000, 1_030_000, 1_000_000);
        }
        xp = OptionalDouble.of(SkillLevelFacts.xp(30) - 100 * 30_720 + 1); // 70 crafts of each fit into a week
        open("Carpentry", 30);
        assertEquals("Takes over a week", row("FLAWLESS_PERIDOT_GEM").group());
        assertEquals(SkillPage.MIX, page.start().orElseThrow());
        has(SkillPage.MIX, "70× Flawless Citrine Gem : 700k");
        has(SkillPage.MIX, "30× Flawless Peridot Gem : 300k");
    }

    /** What nobody can buy at once is dearer than the first offer. */
    @Test
    void aLargeOrderGoesThroughTheOffers() {
        game.prices().bazaar("A", 10, 8).bazaarBook("A", new BazaarBook(List.of(new Level(8, 5, 1), new Level(4, 100, 1)),
                List.of(new Level(10, 5, 1), new Level(20, 100, 1)), 700, 1_400, Instant.EPOCH)).npc("A", 5);
        var market = new SkillMarket(game.prices(), game.services().recipes(), SaleFees.NONE, false);
        assertEquals(5 * 10 + 5 * 20, market.buy("A", 10), 1e-9);
        assertEquals(5 * 8 + 5 * 5, market.sell("A", 10), 1e-9, "an NPC pays more than the second order");
        assertEquals(20, market.supply("A"), 1e-9, "a tenth of 200 a day");
        assertEquals(10, market.demand("A"), 1e-9);
        assertEquals(80, new SkillMarket(game.prices(), game.services().recipes(), SaleFees.NONE, true).buy("A", 10), 1e-9);
        assertTrue(Double.isNaN(market.buy("NOTHING", 1)));
        assertTrue(Double.isNaN(new SkillMarket(game.prices().bazaar("B", 1, 1), game.services().recipes(), SaleFees.NONE, false).supply("B")));
    }

    /** The live menu: 49 for Alchemy, 28 for Carpentry. Kept over a warp. */
    @Test
    void wisdomComesFromTheStatsMenu() throws Exception {
        open("Alchemy", 50);
        assertEquals("Wisdom not seen", row(SkillPage.SETUP).note());
        var live = Recording.read(Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz"));
        game.play(new Recording(live.facts().stream().filter(t -> t.tick() >= 1300 && t.tick() <= 1310).toList()));
        game.warp("mini2", "garden", "Apple", PROFILE);
        open("Alchemy", 50);
        assertEquals("Wisdom 49", row(SkillPage.SETUP).note());
        open("Carpentry", 30);
        assertEquals("Wisdom 28", row(SkillPage.SETUP).note());
        for (String line : SkillBuyerPatterns.WISDOM.examples()) assertTrue(SkillBuyerPatterns.WISDOM.compiled().matcher(line).matches());
        for (String line : List.of(" ☯ Farming Wisdom 65.5", "Alchemy Wisdom", " ☯ Alchemy Wisdom 49 more")) {
            assertFalse(SkillBuyerPatterns.WISDOM.compiled().matcher(line).matches());
        }
    }

    @Test
    void anUnknownOrDoneLevelSaysSo() {
        xp = OptionalDouble.empty();
        open("Alchemy", 5);
        assertTrue(page.facts().startsWith("from level 0, open /skills once"), page.facts());
        xp = OptionalDouble.of(SkillLevelFacts.xp(5));
        page.version();
        assertEquals(List.of(), page.rows(0));
        assertEquals("You have this level", page.nothing(0));
        assertEquals(0, game.session().values().get(LevelBuyer.BUYER).orElseThrow().highest("Farming"));
    }

    @Test
    void aBoosterCookieIsWeighed() {
        game.prices().bazaar("BOOSTER_COOKIE", 12_000_000, 11_000_000);
        open("Alchemy", 50);
        assertFalse(details(SkillPage.SETUP).contains("Booster Cookie"), "nobody knows whether one is active");
        game.accept(new Facts.TabList(GameText.of(""), GameText.of("Cookie Buff\nNot active! Obtain booster cookies"),
                List.of(GameText.of("Info"))));
        game.ticks(25);
        page.version();
        has(SkillPage.SETUP, "Booster Cookie");
        // 1,227 - 981 = 246 fewer cane, each 48,420 with its dust, wart and bottles, less potions for 17,499.
        has(SkillPage.SETUP, "Saves here : 7.6M");
        has(SkillPage.SETUP, "Costs : 12M");
    }

    @Test
    void theBuyModeIsAPress() {
        open("Alchemy", 50);
        press(SkillPage.SETUP, "Buy by order");
        has(SkillPage.SETUP, "You buy : By buy order");
        has(CANE, "1,227× Enchanted Sugar Cane : 55.2M");
    }
}
