package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraProfit.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.track.Trackers;

class KuudraProfitTest {
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<String> profile;
    private Settings settings;
    private long time;
    private final List<Map<String, Object>> claims = new ArrayList<>(), views = new ArrayList<>();
    private static final String KEY = "KUUDRA_INFERNAL_TIER_KEY";

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochSecond(time),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        // What a sale costs has its own test: the others count whole prices.
        settings.set(BazaarTax.SETTING, 0L);
        game.services().triggers().listen(Id.of("combat.kuudra_run_profit"), claims::add);
        game.services().triggers().listen(Id.of("combat.kuudra_chest_value"), views::add);
        game.prices().bazaar(KeyFaction.BARBARIAN.id, 100, 90).lowestBin(KeyTier.STAR, 10)
                .name("REWARD", "Reward").bazaar("REWARD", 4_000_000, 4_000_000).lowestBin("WHEEL_OF_FATE", 500);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("kuudra");
        profile = values.publish(SkyblockValues.PROFILE_ID);
        profile.set("first");
    }

    @AfterEach
    void noErrors() { assertEquals(List.of(), game.errors()); }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m1A"),
                GameText.of(" ⏣ Kuudra's Hollow (T5)"))));
    }

    private SkyblockItem stack(String id, String name) {
        return new SkyblockItem(id, Optional.empty(), name, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private void stock(boolean held) {
        game.kernel().events().post(new InventorySnapshot(held ? Map.of(1, stack(KEY, KEY)) : Map.of()));
    }

    private SlotItem icon(int slot, String name, String drop, String cost, String status) {
        return new SlotItem(slot, "minecraft:chest", null, 1, GameText.of(name),
                List.of(GameText.of("Contents"), GameText.of(drop), GameText.EMPTY, GameText.of("Cost"),
                        GameText.of(cost), GameText.of(status)));
    }

    private void menu(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
    }

    private String open(String kind, String status) {
        menu(kind + " Chest Chest", icon(31, "Open Reward Chest", "Unmapped", kind.equals("Paid")
                ? "Infernal Kuudra Key" : "FREE", status));
        return panel();
    }

    private String panel() {
        var panels = game.services().menuPanels();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        panels.update(new MenuContents(menu, List.of(stack("REWARD", "Unmapped"),
                stack("WHEEL_OF_FATE", "Reroll Shard"), stack("WHEEL_OF_FATE", "Reroll Chest"))),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var text = new StringBuilder();
        panels.drawList().replay(new Painter() {
            public void text(String s, float x, float y, TextStyle style, int color, TextShadow shadow) { text.append(s); }
            public void fillRect(float x, float y, float w, float h, float radius, int color) {}
            public void strokeRect(float x, float y, float w, float h, float line, float radius, int color) {}
            public void item(String id, float x, float y, float size) {}
            public void pushClip(float x, float y, float w, float h) {}
            public void popClip() {}
            public void pushTransform(float x, float y, float scale) {}
            public void popTransform() {}
        });
        return text.toString();
    }


    private SlotDecoration mark(int index) {
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        var item = menu.orElseThrow().items().get(index);
        return game.services().slotOverlays().iconDecoration(item.name(), item.lore(), menu).orElseThrow();
    }

    @Test
    void exactStacksClaimOnceAndBaselineAfterTravel() {
        stock(true);
        assertTrue(values.get(RECENT).isEmpty());
        assertTrue(open("Paid", "Click to open!").contains("after key"), this::panel);
        panel();
        assertEquals(1, views.size());
        assertEquals(4_000_000L, values.get(CHEST_VALUE).orElseThrow());
        assertEquals(3_008_020L, values.get(COST_VALUE).orElseThrow());
        assertEquals(991_980L, values.get(CHEST).orElseThrow());
        assertTrue(values.get(RECENT).orElseThrow());
        stock(false);
        for (var key : List.of(LAST_RUN, SESSION, PER_RUN, TOTAL))
            assertEquals(991_980L, values.get(key).orElseThrow());
        assertEquals(1L, values.get(SESSION_RUNS).orElseThrow());
        assertTrue(values.get(PER_HOUR).isEmpty());
        assertEquals(991_980L, claims.getFirst().get("profit"));
        open("Paid", "Already opened!");
        location("crimson_isle");
        stock(false);
        assertTrue(values.get(RECENT).isEmpty());
        assertEquals(1, claims.size());
        location("hub");
        location("kuudra");
        stock(false);
        assertEquals(1L, values.get(SESSION_RUNS).orElseThrow());
        assertEquals(1, claims.size());
    }

    @Test
    void cancelAndTimeout() {
        stock(true);
        open("Paid", "Click to open!");
        game.accept(new Facts.Chat(GameText.of("You cannot afford this!"), false));
        stock(false);
        assertTrue(claims.isEmpty());
        stock(true);
        open("Paid", "Click to open!");
        time = 11;
        stock(false);
        assertTrue(claims.isEmpty());
        time = 31;
        game.ticks(21);
        assertTrue(values.get(RECENT).isEmpty());
    }

    @Test
    void freeNeedsTransitionAndComparisonUsesBoth() {
        open("Free", "Already opened!");
        assertTrue(claims.isEmpty());
        open("Free", "Click to open!");
        assertTrue(open("Paid", "Click to open!").contains("Paid"));
        open("Free", "Already opened!");
        open("Free", "Already opened!");
        assertEquals(1, claims.size());
        assertEquals(5, claims.getFirst().get("tier"));
        assertEquals(4_000_000L, values.get(SESSION).orElseThrow());
    }

    @Test
    void vesuviusComparesNet() {
        location("crimson_isle");
        menu("Kuudra - Infernal Tier", icon(1, "Free Chest", "Reward", "FREE", ""),
                icon(2, "Paid", "Reward", "Infernal Kuudra Key", ""));
        assertEquals("4M", mark(0).text().orElseThrow());
        assertEquals(0x403adf86, mark(0).highlight().orElseThrow());
        assertEquals("992k", mark(1).text().orElseThrow());
        assertTrue(mark(1).highlight().isEmpty());
        assertTrue(panel().contains("Free") && panel().contains("Paid"), this::panel);
        assertTrue(values.get(RECENT).isEmpty());
        settings.set(KEY_COST, "off");
        assertTrue(mark(1).highlight().isPresent());
        assertEquals(3, views.size());
    }

    @Test
    void tiesLossesUnknownsRepricingAndMenuChanges() {
        location("crimson_isle");
        var book = new KeyBook();
        book.learn(new KeyShop.Reading(KeyFaction.BARBARIAN, Map.of(
                KeyTier.BASIC, new KeyShop.Offer(330, 2, 2, true),
                KeyTier.HOT, new KeyShop.Offer(630, 4, 2, true))));
        game.kernel().services().get(Trackers.class).tracker(Id.of("combat.kuudra_keys")).setLabel("book", book.encode());
        game.prices().bazaar("REWARD", 500, 500).npc("REWARD", 100);
        var one = icon(1, "Paid Chest", "Reward", "Kuudra Key", "");
        var two = icon(2, "Paid", "Reward x2", "Hot Kuudra Key", "");
        menu("Kuudra - Hot", one, two, icon(3, "Free", "Unknown", "FREE", ""));
        assertEquals("−50", mark(0).text().orElseThrow());
        assertTrue(mark(0).highlight().isPresent());
        assertTrue(mark(1).highlight().isPresent());
        assertTrue(mark(2).highlight().isEmpty());
        assertTrue(mark(2).text().isEmpty());
        assertTrue(panel().contains("skip"));
        game.prices().valuation(Valuation.NPC);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        assertTrue(mark(1).highlight().isEmpty());
        game.prices().npc("REWARD", 600);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        assertTrue(mark(0).highlight().isEmpty());
        menu("Kuudra - Hot", one);
        assertTrue(mark(0).highlight().isPresent());
    }

    @Test
    void laterOpenedInSameVesuviusMenuCountsOnce() {
        location("crimson_isle");
        var opened = icon(1, "Free", "Reward", "FREE", "Already opened!");
        menu("Kuudra - Infernal", opened);
        assertTrue(claims.isEmpty());
        menu("Kuudra - Infernal", icon(1, "Free", "Reward", "FREE", "Click to open!"));
        game.accept(new Facts.MenuContents(1, List.of(opened)));
        game.accept(new Facts.MenuContents(1, List.of(opened)));
        assertEquals(1, claims.size());
        assertTrue(values.get(RECENT).isEmpty());
    }

    @Test
    void profileSwitchRestoresOnlyLifetime() {
        stock(true);
        open("Paid", "Click to open!");
        stock(false);
        assertEquals(1, claims.size());
        profile.clear();
        game.kernel().events().post(new ProfileChanged(Optional.of("Apple"), "Pear"));
        assertTrue(values.get(TOTAL).isEmpty());
        assertTrue(values.get(SESSION).isEmpty());
        profile.set("second");
        assertTrue(values.get(TOTAL).isEmpty());
        assertTrue(values.get(SESSION).isEmpty());
        profile.set("first");
        assertTrue(values.get(SESSION).isEmpty());
        assertEquals(991980L, values.get(TOTAL).orElseThrow());
    }

    @Test
    void partialStacksDoNotArmOrUseLorePrice() {
        stock(true);
        menu("Paid Chest", new SlotItem(31, "minecraft:chest", null, 1, GameText.of("Open Reward Chest"),
                List.of(GameText.of("Contents"), GameText.of("Unmapped"), GameText.of("Reward"),
                        GameText.of("Cost"), GameText.of("Infernal Kuudra Key"))));
        assertTrue(panel().contains("No price"));
        assertTrue(values.get(INCOMPLETE).orElseThrow());
        assertTrue(values.get(CHEST).isEmpty());
        assertTrue(values.get(CHEST_VALUE).isEmpty());
        stock(false);
        assertTrue(claims.isEmpty());
    }

    @Test
    void historyBonusAndSettingsRepriceVirtualEssenceWithoutRecounting() {
        profile.set("pear");
        game.kernel().services().get(PetHistory.class).remember("pear",
                new PetReading("Kuudra", 100, Rarity.LEGENDARY, 0, 0, 0, null, true, false));
        game.prices().bazaar("ESSENCE_CRIMSON", 10, 10);
        menu("Free Chest", icon(31, "Open Reward Chest", "Crimson Essence x250", "FREE", ""),
                new SlotItem(13, "minecraft:player_head", null, 1,
                        new GameText("Crimson Essence x250", "§dCrimson Essence §8x250"), List.of()));
        panel();
        assertEquals(4_003_000L, values.get(CHEST).orElseThrow());
        settings.set(EXTRA, 10L);
        assertEquals(4_003_250L, values.get(CHEST).orElseThrow());
        settings.set(PET_BONUS, false);
        assertEquals(4_002_750L, values.get(CHEST).orElseThrow());
        settings.set(ESSENCE, false);
        assertEquals(4_000_000L, values.get(CHEST).orElseThrow());
        assertTrue(claims.isEmpty());
    }

    /** An Infernal Key for 3,008,020 and a drop that sells for a little more than that. */
    @Test
    void aChestThatOnlyPaysBeforeTheFeesIsALoss() {
        settings.set(BazaarTax.SETTING, 125L);
        game.prices().bazaar("REWARD", 3_100_000, 3_030_000);
        assertTrue(open("Paid", "Click to open!").contains("skip"), this::panel);
        assertEquals(2_992_125L, values.get(CHEST_VALUE).orElseThrow());
        assertEquals(3_008_020L, values.get(COST_VALUE).orElseThrow(), "what you buy costs its whole price");
        assertEquals(-15_895L, values.get(CHEST).orElseThrow());
        settings.set(BazaarTax.SETTING, 0L);
        assertEquals(21_980L, values.get(CHEST).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
    }

    /** The choice counts what a sale leaves, the tracker the price, as every other tracker in Earnings. */
    @Test
    void theTrackerCountsLootAtItsPrice() {
        settings.set(BazaarTax.SETTING, 125L);
        game.prices().bazaar("REWARD", 3_100_000, 3_030_000);
        stock(true);
        open("Paid", "Click to open!");
        assertEquals(-15_895L, values.get(CHEST).orElseThrow());
        stock(false);
        for (var key : List.of(LAST_RUN, SESSION, TOTAL)) assertEquals(21_980L, values.get(key).orElseThrow());
        assertEquals(21_980L, claims.getFirst().get("profit"));
    }

    @Test
    void salvageSavesPaidButDoesNotMoveMarksOrClaims() {
        location("crimson_isle");
        settings.set(KEY_COST, "coins");
        game.prices().name("CRIMSON_HELMET", "Crimson Helmet").bazaar("CRIMSON_HELMET", 100_000, 100_000)
                .bazaar("REWARD", 10_000, 10_000);
        var free = icon(1, "Free", "Reward", "FREE", "");
        var paid = icon(2, "Paid", "Crimson Helmet", "Kuudra Key", "Click to open!");
        var opened = icon(2, "Paid", "Crimson Helmet", "Kuudra Key", "Already opened!");
        menu("Kuudra - Basic", free, opened);
        assertTrue(claims.isEmpty());
        menu("Kuudra - Basic", free, paid);
        assertTrue(panel().contains("120 essence"), this::panel);
        assertTrue(values.get(SALVAGE_NET).isEmpty());
        game.prices().bazaar("ESSENCE_CRIMSON", 2000, 2000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        assertTrue(panel().contains("only if salvaged"), this::panel);
        assertTrue(panel().contains("With salvage"));
        assertTrue(panel().contains("sell 100k"));
        assertTrue(panel().contains("salvage ~240k"));
        assertEquals(-100_000L, values.get(CHEST).orElseThrow());
        assertEquals(40_000L, values.get(SALVAGE_NET).orElseThrow());
        assertEquals(140_000L, values.get(SALVAGE_GAIN).orElseThrow());
        assertEquals(40_000L, views.getLast().get("salvage_profit"));
        var best = mark(0);
        assertTrue(best.highlight().isPresent());
        settings.set(SALVAGE, "off");
        assertEquals(best, mark(0));
        assertTrue(panel().contains("skip"));
        assertTrue(values.get(SALVAGE_NET).isEmpty());
        assertTrue(values.get(SALVAGE_GAIN).isEmpty());
        assertFalse(views.getLast().containsKey("salvage_profit"));
        settings.set(SALVAGE, "compare");
        game.accept(new Facts.MenuContents(1, List.of(free, opened)));
        assertEquals(-100_000L, claims.getFirst().get("profit"));
        assertFalse(claims.getFirst().containsKey("salvage_profit"));
        settings.set(SALVAGE, "off");
        for (var key : List.of(SESSION, TOTAL, LAST_RUN)) assertEquals(-100_000L, values.get(key).orElseThrow());
        assertEquals(1, claims.size());
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("combat.kuudra_profit"));
        assertEquals(new KuudraLedger.Stats(1, -100_000, -100_000), KuudraLedger.load(tracker).stats(KeyTier.BASIC));
        game.accept(new Facts.MenuClosed(1));
        menu("Kuudra - Basic", free, paid);
        game.accept(new Facts.MenuContents(1, List.of(free, opened)));
        assertEquals(2, claims.size());
        assertEquals(claims.getFirst().get("profit"), claims.getLast().get("profit"));
        assertEquals(-200_000L, values.get(SESSION).orElseThrow());
        assertEquals(new KuudraLedger.Stats(2, -200_000, -100_000), KuudraLedger.load(tracker).stats(KeyTier.BASIC));
        settings.set(SALVAGE, "compare");
        profile.clear();
        assertTrue(values.get(SALVAGE_NET).isEmpty());
        game.warp("mini2A", "kuudra", "Pear", "second");
        assertTrue(values.get(SALVAGE_GAIN).isEmpty());
        assertEquals(2, claims.size());
    }

    @Test
    void lavaLeechUsesHigherEnabledPercentAndRepricesWhileOpen() {
        location("crimson_isle");
        game.prices().bazaar("ESSENCE_CRIMSON", 10, 10);
        menu("Kuudra - Hot", icon(1, "Free", "Crimson Essence x250", "FREE", ""));
        assertEquals(2500L, values.get(CHEST).orElseThrow());
        var table = values.publish(ATTR);
        table.set(leech(9, false));
        assertEquals(2500L, values.get(CHEST).orElseThrow());
        table.set(leech(9, true));
        assertEquals(2725L, values.get(CHEST).orElseThrow());
        settings.set(EXTRA, 5L);
        assertEquals(2725L, values.get(CHEST).orElseThrow());
        table.set(leech(13, true));
        assertEquals(2750L, values.get(CHEST).orElseThrow());
        settings.set(EXTRA, 11L);
        assertEquals(2775L, values.get(CHEST).orElseThrow());
        table.clear();
        assertEquals(2775L, values.get(CHEST).orElseThrow());
    }

    private AttributeLevels leech(int level, boolean enabled) {
        return new AttributeLevels(Map.of("SHARD_LAVA_LEECH",
                new AttributeLevels.Level("Essence of Crimson", level, 0, 0, enabled)), false, 1);
    }

    @Test
    void disabled() {
        settings.set(Setting.toggle("combat.kuudra_profit.enabled", true), false);
        game.kernel().features().refresh();
        stock(true);
        assertFalse(open("Paid", "Click to open!").contains("after key"));
        stock(false);
        assertTrue(views.isEmpty());
        assertTrue(claims.isEmpty());
        for (var key : List.of(CHEST, CHEST_VALUE, COST_VALUE, SESSION, LAST_RUN, TOTAL, INCOMPLETE, RECENT))
            assertTrue(values.get(key).isEmpty());
    }

    private SlotItem rerollButton(boolean used) {
        return new SlotItem(50, "minecraft:feather", null, 1, GameText.of("Reroll Chest"),
                List.of(GameText.of(used ? "You already rerolled a chest!" : "Click to reroll this chest!")));
    }

    /** The Bazaar sells one for 2.4M and pays 2M for one: a used feather was bought. */
    @Test
    void aFeatherCostsWhatBuyingOneCosts() {
        location("crimson_isle");
        game.prices().bazaar("KISMET_FEATHER", 2_400_000, 2_000_000);
        var paid = icon(31, "Open Reward Chest", "Unmapped", "Infernal Kuudra Key", "Click to open!");
        menu("Paid Chest", paid, rerollButton(true));
        assertTrue(panel().contains("Kismet−2.4M"), this::panel);
        assertEquals(991_980L - 2_400_000, values.get(CHEST).orElseThrow());
        assertEquals(2_400_000L, views.getLast().get("kismet_cost"));
    }

    @Test
    void aRerollCostsItsFeatherButNeverDecidesWhichChest() {
        location("crimson_isle");
        game.prices().lowestBin("KISMET_FEATHER", 2_000_000);
        settings.set(REROLL_BELOW, 1_500_000L);
        var paid = icon(31, "Open Reward Chest", "Unmapped", "Infernal Kuudra Key", "Click to open!");
        menu("Paid Chest", paid, rerollButton(false));
        assertTrue(panel().contains("Reroll?−2M"), this::panel);
        assertEquals(991_980L, values.get(CHEST).orElseThrow());
        menu("Paid Chest", paid, rerollButton(true));
        assertTrue(panel().contains("Kismet−2M"), this::panel);
        assertFalse(panel().contains("Reroll?"));
        assertFalse(panel().contains("skip"), "The chest itself is still worth its key");
        assertEquals(991_980L - 2_000_000, values.get(CHEST).orElseThrow());
        assertEquals(2_000_000L, views.getLast().get("kismet_cost"));
        menu("Free Chest", icon(31, "Open Reward Chest", "Unmapped", "FREE", "Click to open!"), rerollButton(true));
        assertFalse(panel().contains("Kismet"), "One feather, paid once");
        menu("Paid Chest", paid, rerollButton(true));
        assertTrue(panel().contains("Kismet−2M"), this::panel);
        settings.set(KISMET_COST, false);
        assertEquals(991_980L, values.get(CHEST).orElseThrow());
    }

    @Test
    void favoritesAreStarredWithThePinKeyAndNeverSkipped() {
        location("crimson_isle");
        game.prices().bazaar("REWARD", 500, 500);
        var paid = new Facts.MenuContents(1, List.of(icon(31, "Open Reward Chest", "Unmapped", "Infernal Kuudra Key", ""),
                new SlotItem(13, "minecraft:stick", null, 1, GameText.of("Unmapped"), List.of())));
        game.accept(new Facts.MenuOpened(1, GameText.of("Paid Chest"), 54));
        game.accept(paid);
        assertTrue(panel().contains("skip"), this::panel);
        var state = game.kernel().services().get(SkyblockState.class);
        assertTrue(KuudraProfit.chestMenu(state.menu().orElseThrow()));
        press("Reroll Chest");
        assertEquals("", settings.get(FAVORITES));
        press("Unmapped");
        assertEquals("Unmapped", settings.get(FAVORITES));
        assertTrue(panel().contains("★ Unmapped"), this::panel);
        assertFalse(panel().contains("skip"));
        var menu = state.menu().orElseThrow();
        assertEquals("★", game.services().slotOverlays().menuSlotDecoration(menu.item(13).orElseThrow(), menu)
                .orElseThrow().corner().orElseThrow());
        press("Unmapped");
        assertEquals("", settings.get(FAVORITES));
        settings.set(FAVORITES, "aurora staff, fatal tempo");
        menu("Kuudra - Infernal Tier", icon(1, "Free Chest", "Enchanted Book (Fatal Tempo I)", "FREE", ""));
        assertEquals("★", mark(0).corner().orElseThrow());
        assertTrue(panel().contains("★ Enchanted Book (Fatal Tempo I)"), this::panel);
    }

    private void press(String name) {
        game.kernel().events().post(new ItemKeyPressed(STAR, Optional.empty(), name, List.of(), Optional.of("Paid Chest")));
    }

    @Test
    void finishedRunsAtVesuviusStepBack() {
        location("crimson_isle");
        menu("Vesuvius", run(10, "Kuudra's Hollow", "No more chests to open!"), run(11, "Kuudra's Hollow", "Tier: Hot"),
                run(12, "Close", "No more chests to open!"));
        assertTrue(dimmed(10));
        assertFalse(dimmed(11));
        assertFalse(dimmed(12));
        settings.set(KuudraProfit.DIM_FINISHED, false);
        assertFalse(dimmed(10));
        settings.set(KuudraProfit.DIM_FINISHED, true);
        menu("(2/2) Vesuvius", run(11, "Kuudra's Hollow", "No more chests to open!"));
        assertTrue(dimmed(11));
        menu("Backpack", run(11, "Kuudra's Hollow", "No more chests to open!"));
        assertFalse(dimmed(11));
    }

    private static SlotItem run(int slot, String name, String line) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name), List.of(GameText.of(line)));
    }

    private boolean dimmed(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu)
                .filter(d -> d.highlight().isPresent()).isPresent();
    }

    @Test
    void trackerResetStartsANewSession() {
        time = 1_000_000;
        stock(true);
        open("Paid", "Click to open!");
        stock(false);
        assertEquals(1L, values.get(SESSION_RUNS).orElseThrow());
        game.kernel().services().get(Trackers.class).tracker(Id.of("combat.kuudra_profit")).resetSession();
        game.ticks(20);
        for (var key : List.of(SESSION, SESSION_RUNS, LAST_RUN, PER_RUN)) assertTrue(values.get(key).isEmpty());
        assertEquals(991_980L, values.get(TOTAL).orElseThrow());

        location("crimson_isle");
        location("kuudra");
        stock(true);
        open("Paid", "Click to open!");
        stock(false);
        assertEquals(1L, values.get(SESSION_RUNS).orElseThrow());
        assertEquals(991_980L, values.get(SESSION).orElseThrow());
        assertEquals(1_983_960L, values.get(TOTAL).orElseThrow());
        location("crimson_isle");
        location("kuudra");
        time += 1800;
        game.ticks(20);
        assertEquals(1_983_960L, values.get(PER_HOUR).orElseThrow());
    }

    void aChestClaimedBeforeTheProfileIsKnownIsSavedOnce() {
        profile.clear();
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m1A"),
                GameText.of(" ⏣ Kuudra's Hollow (T5) "))));
        stock(true);
        open("Paid", "Click to open!");
        stock(false);
        assertEquals(1, claims.size());
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("combat.kuudra_profit"));
        assertNull(KuudraLedger.load(tracker).stats(KeyTier.INFERNAL), "nobody's yet");
        profile.set("first");
        assertEquals(new KuudraLedger.Stats(1, 991_980, 991_980), KuudraLedger.load(tracker).stats(KeyTier.INFERNAL));
        assertEquals(991_980L, values.get(SESSION).orElseThrow());
        assertEquals(1L, values.get(SESSION_RUNS).orElseThrow());
        profile.clear();
        profile.set("first");
        assertEquals(new KuudraLedger.Stats(1, 991_980, 991_980), KuudraLedger.load(tracker).stats(KeyTier.INFERNAL));
    }

    private String card(boolean expanded) {
        var details = values.publish(io.github.maltenn.skyblockultimate.api.hud.HudWidget.EXPANDED);
        details.set(expanded);
        String text = io.github.maltenn.skyblockultimate.core.ui.ElementText.of(
                game.hud().widget(Id.of("combat.kuudra_profit")).content().apply(values));
        details.close();
        return text;
    }

    @Test
    void theCardShowsTheChestThenTheLifetime() {
        assertEquals("", card(true));
        stock(true);
        open("Paid", "Click to open!");
        stock(false);
        String text = card(false);
        for (String part : List.of("Kuudra T5", "+992k", "Chest value  4M", "Key cost  ~3M", "Session profit  +992k · 1 run"))
            assertTrue(text.contains(part), part + " in " + text);
        assertFalse(text.contains("All time"), text);
        text = card(true);
        assertTrue(text.contains("All time  +992k | Best run  +992k"), text);
        settings.set(CARD, false);
        assertEquals("", card(true));
    }
}
