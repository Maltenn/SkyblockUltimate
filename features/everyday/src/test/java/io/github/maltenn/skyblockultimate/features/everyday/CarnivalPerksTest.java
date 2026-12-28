package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class CarnivalPerksTest {
    @TempDir Path folder;
    /** Early Spring of year 534: Harvest Feast comes before Spooky Festival, then Season of Jerry. */
    private Instant now = Instant.parse("2026-12-25T14:00:00Z");
    private ReplayHarness game;
    private Values values;
    private int window;

    @BeforeEach void setup() {
        game = ReplayHarness.withServices(folder, () -> now, f -> f.id().value().startsWith("everyday.carnival"),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        island();
        profile("Apple", 1);
    }

    private void mayorPerk(String name) {
        var term = Election.Term.at(now);
        game.election(Optional.of(new Election.Snapshot("Foxy", "", List.of(new Election.Perk(name, "")), Optional.empty(),
                term.year(), now, List.of(), term.open(now))));
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void island() { game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null)); }
    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private void profile(String name, int id) {
        chat("You are playing on profile: " + name);
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private static SlotItem icon(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:paper", null, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private static SlotItem tokens(String count) {
        return icon(32, "Carnival Tokens", "", "Your Tokens: " + count);
    }

    private void open(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(++window, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(window, List.of(items)));
    }

    /** What the panel beside the open menu says, without going through a renderer. */
    private String panel() {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(new MenuContents(Optional.of(menu), List.of()),
                Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(260, 200);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private void fishing(String owned) {
        open("Fishing Festival", icon(11, "Fishing Prodigy III", "Cost", "150 Carnival Tokens"),
                icon(12, "Shark Sonar V", "UNLOCKED"), icon(13, "Denture Collector I", "Cost", "100 Carnival Tokens"),
                icon(14, "Elasmobranchii Affinity II", "Cost", "1,000 Carnival Tokens"), tokens(owned));
    }

    @Test void theBundledListIsTheOneTheGuideDescribes() {
        assertEquals(6, PerkShops.SHOPS.size());
        for (var shop : PerkShops.SHOPS) {
            assertEquals(3300, shop.perks().stream().flatMap(p -> p.costs().stream()).mapToInt(i -> i).sum(), shop.name());
            assertTrue(shop.event().isPresent() || !shop.mayorPerk().isEmpty(), shop.name());
        }
        assertNotNull(PerkShops.class.getResource("/data/everyday/carnival_perks.LICENSE.txt"));
    }

    @Test void aShopShowsWhatIsLeftAndTheOverviewKeepsIt() {
        fishing("180");
        String shop = panel();
        for (String text : List.of("Fishing Prodigy 2/5", "150 of 600", "Denture Collector 0/3", "100 of 700",
                "Elasmobranchii Affinity 1/2", "Missing", "2,120")) assertTrue(shop.contains(text), text + "\n" + shop);
        assertFalse(shop.contains("Shark Sonar"), shop);
        assertFalse(shop.contains("games"), "no games played yet\n" + shop);

        open("Carnival Perks", icon(11, "Fishing Festival", "Click to view!"));
        String all = panel();
        assertTrue(all.contains("2,300"), all);
        assertTrue(all.contains("Spooky Festival: open once"), all);
        assertTrue(all.contains("Buy Denture Collector I"), all);
        assertFalse(all.contains("Buy Fishing Prodigy"), "80 tokens are left after the first\n" + all);
        assertTrue(all.contains("2,120+"), all);
        assertTrue(values.get(CarnivalPerks.LEFT).isEmpty(), "part of the sum is not the sum");
    }

    @Test void buyingWarpingAndProfiles() {
        fishing("180");
        fishing("30");
        assertTrue(panel().contains("2,270"));
        game.warp("mini2B", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        open("Souvenir Shop");
        assertTrue(panel().contains("2,270+"), panel());
        profile("Pear", 2);
        open("Souvenir Shop");
        assertTrue(panel().contains("Fishing Festival: open once"), panel());
        profile("Apple", 1);
        open("Souvenir Shop");
        assertTrue(panel().contains("2,270+"), panel());
    }

    @Test void theGamesPriceWinsAndNewPerksCount() {
        open("Mining Fiesta", icon(11, "Refined Mind V", "Cost: 300 Carnival Tokens"),
                icon(12, "Fortunate Festivity V", "UNLOCKED"), icon(13, "Powder Hoarder III", "UNLOCKED"),
                icon(14, "Titanium Tenacity II", "UNLOCKED"), icon(15, "Brand New Perk I", "Cost", "75 Carnival Tokens"),
                tokens("0"));
        String shop = panel();
        assertTrue(shop.contains("Refined Mind 4/5") && shop.contains("300"), shop);
        assertTrue(shop.contains("Brand New Perk 0") && shop.contains("75+") && shop.contains("375+"), shop);
    }

    @Test void nextEventFirstAndAMayorsEventNow() {
        for (var shop : PerkShops.SHOPS) {
            open(shop.name(), shop.perks().stream().map(p -> icon(p.name().length(), p.name() + " I", "Cost",
                    p.costs().getFirst() + " Carnival Tokens")).toArray(SlotItem[]::new));
        }
        assertEquals(6 * 3300L, values.get(CarnivalPerks.LEFT).orElseThrow());
        open("Carnival Perks", tokens("120"));
        String all = panel();
        assertTrue(all.indexOf("Harvest Feast") < all.indexOf("Spooky Festival"), all);
        assertTrue(all.indexOf("Spooky Festival") < all.indexOf("Season of Jerry"), all);
        assertTrue(all.contains("Buy Natural Talent I") && all.contains("Buy Fortunate Feasting I"), all);
        mayorPerk("Mythological Ritual");
        all = panel();
        assertTrue(all.indexOf("Mythological Ritual") < all.indexOf("Harvest Feast"), all);
        assertTrue(all.contains("now · 3,300"), all);
    }

    @Test void aThousandTokenTierWaitsForTheCheapOnesOfOtherShops() {
        open("Harvest Feast", icon(11, "Natural Talent V", "UNLOCKED"), icon(12, "Fortunate Feasting V", "UNLOCKED"),
                icon(13, "Feast Crashers III", "UNLOCKED"), icon(14, "Leftovers II", "Cost", "1,000 Carnival Tokens"));
        open("Spooky Festival", icon(11, "Candy Scavenger I", "Cost", "50 Carnival Tokens"),
                icon(12, "Spooky Savant V", "UNLOCKED"), icon(13, "Purple Vogue III", "UNLOCKED"),
                icon(14, "Trick or Treat Enthusiast II", "UNLOCKED"));
        open("Carnival Perks", tokens("1,200"));
        String all = panel();
        assertTrue(all.contains("Buy Candy Scavenger I"), all);
        assertFalse(all.contains("Buy Leftovers"), all);
        open("Spooky Festival", icon(11, "Candy Scavenger V", "UNLOCKED"));
        open("Carnival Perks", tokens("1,200"));
        assertTrue(panel().contains("Buy Leftovers II"), panel());
    }

    @Test void gamesLeftComeFromYourOwnGames() {
        mayorPerk("Chivalrous Carnival");
        for (int score : new int[] {2000, 3000}) {
            chat("[NPC] Carnival Cowboy: Good luck, pal!");
            game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Carnival"),
                    GameText.of("Zombie Shootout"), GameText.of("Score: " + score))));
            chat("                             Zombie Shootout");
        }
        assertEquals(25L, values.get(Carnival.TOKENS_PER_GAME).orElseThrow());
        fishing("180");
        assertTrue(panel().contains("2,120 · ~85 games"), panel());
    }

    @Test void otherMenusStayQuiet() {
        open("Harvest Feast", icon(11, "Milestone I", "Cost", "5 Seasoning"));
        assertFalse(panel().contains("Harvest"));
        open("Bank", tokens("5"));
        assertFalse(panel().contains("Tokens"));
        for (var shop : PerkShops.SHOPS) {
            open(shop.name(), shop.perks().stream().map(p -> icon(p.name().length(), p.name() + " I", "UNLOCKED"))
                    .toArray(SlotItem[]::new));
            assertTrue(panel().contains("Done"), shop.name());
        }
        assertEquals(0L, values.get(CarnivalPerks.LEFT).orElseThrow());
        open("Carnival Perks");
        assertTrue(panel().contains("All shops"), panel());
    }

    @Test void damagedSavesStartOver() {
        for (String saved : List.of("", "x", "1", "1;x", "2;5", "1;5;Fishing Festival=1,2", "1;5;Fishing Festival=9,0,0,0",
                "1;5;Fishing Festival=-1,0,0,0", "1;5;Fishing Festival=a,b,c,d", "1;5;Nowhere=1", "1;5;=;=")) {
            var book = PerkShops.Book.decode(saved);
            assertTrue(PerkShops.SHOPS.stream().allMatch(shop -> book.left(shop).isEmpty()), saved);
        }
        var good = "1;5;Fishing Festival=2,5,0,1";
        assertEquals(good, PerkShops.Book.decode(good).encode());
        for (String saved : List.of("", ":", "0:0", "5:0", "-5:3", "100:11", "a:b", "100:2:3")) {
            assertEquals(0, TokenRate.decode(saved).perGame(), saved);
        }
        var rate = new TokenRate();
        rate.add(0);
        rate.add(23);
        assertEquals(23, TokenRate.decode(rate.encode()).perGame());
    }

    @Test void patternsReadTheirExamplesOnly() {
        for (var pattern : PerkShops.ALL_PATTERNS) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches(), example);
        }
        assertFalse(PerkShops.OVERVIEW.compiled().matcher("Carnival Goals").matches());
        assertFalse(PerkShops.COST.compiled().matcher("5 Carnival Tickets").matches());
        assertFalse(PerkShops.OWNED.compiled().matcher("Your Tokens: none").matches());
    }
}
