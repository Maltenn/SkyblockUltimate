package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.MinionStorage.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.EntityUsed;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MinionStorageTest {
    private ReplayHarness game;
    private Values values;
    private long now = 1000;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dynamic", null));
        profile(1);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void profile(int n) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Profile" + n), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + n), false));
    }

    private void open() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Cobblestone Minion V"), 54));
        contents(3);
    }

    private void contents(int stacks) {
        var slots = new ArrayList<SlotItem>();
        slots.add(new SlotItem(1, "minecraft:player_head", null, 1, GameText.of("Info"),
                List.of(GameText.of("Time Between Actions: 14s"), GameText.of("Max Storage: 256"))));
        for (int i = 0; i < stacks; i++) {
            slots.add(new SlotItem(21 + i, "minecraft:cobblestone", "COBBLESTONE", 64,
                    GameText.of("Cobblestone"), List.of()));
        }
        game.accept(new Facts.MenuContents(1, slots));
    }

    private String text(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        var panels = game.services().menuPanels();
        var layout = new ElementLayout(new FixedWidthMeasurer());
        var canvas = new TextCanvas(200, 100);
        if (slot < 0) {
            panels.update(new MenuContents(menu, List.of()), Themes.MODERN, layout);
            panels.drawList().replay(canvas);
        } else {
            var view = menu.orElseThrow();
            panels.hover(view, view.item(slot).orElseThrow(), false, Themes.MODERN, layout);
            panels.hoverDrawList().replay(canvas);
        }
        return canvas.toString();
    }

    @Test
    void sameWindowCollectionLearnsAndRestoresPerProfile() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("items.minion_xp_learned"), events::add);
        open();
        assertEquals(3600.0 / 28, values.get(ACTIONS).orElseThrow());
        assertEquals(values.get(ACTIONS), values.get(ITEMS));
        assertEquals(30L, values.get(MINUTES).orElseThrow());
        assertFalse(values.get(KNOWN).orElseThrow());
        // The table tells the XP before anything was collected, marked and apart from the learned value.
        assertTrue(text(-1).contains("~19.2 Mining XP base"), text(-1));
        assertTrue(text(-1).contains("~12.9 Mining XP/h base"), text(-1));
        assertFalse(text(-1).contains("Collect once"));
        assertTrue(text(21).contains("~6.4 base"), text(21));
        assertEquals(19.2, values.get(ESTIMATE).orElseThrow(), 1e-9);
        assertTrue(values.get(XP).isEmpty());
        assertFalse(text(1).contains("XP not learned yet"));
        contents(2);
        now += 250;
        game.accept(new Facts.Chat(GameText.of("+16 Mining (1,234/5,000)"), true));
        assertTrue(events.isEmpty());
        now += 2500;
        game.ticks(20);
        assertEquals(List.of(Map.of("item", "COBBLESTONE", "skill", "Mining", "xp_per_item", 0.25)), events);
        assertEquals(32, values.get(XP).orElseThrow());
        assertTrue(values.get(KNOWN).orElseThrow());
        assertEquals("Mining", values.get(SKILL).orElseThrow());
        assertTrue(text(-1).contains("32 Mining XP"), text(-1));
        assertFalse(text(-1).contains("base"), text(-1));
        assertEquals(32, values.get(ESTIMATE).orElseThrow());
        assertTrue(text(21).contains("16"), text(21));
        game.kernel().settings().set(XP_RATE, false);
        assertFalse(text(-1).contains("XP rate"));
        game.accept(new Facts.MenuClosed(1));
        assertTrue(values.get(XP).isEmpty());
        assertEquals(1L, values.get(LEARNED).orElseThrow());
        profile(2);
        open();
        assertEquals(0L, values.get(LEARNED).orElseThrow());
        assertTrue(values.get(XP).isEmpty());
        assertFalse(values.get(KNOWN).orElseThrow());
        profile(1);
        assertEquals(48, values.get(XP).orElseThrow());
        assertEquals(1L, values.get(LEARNED).orElseThrow());
        assertEquals(1, events.size());
    }

    @Test
    void theNextTierShowsWhenItPaysBack() {
        game.prices().bazaar("COBBLESTONE", 2, 1).bazaar("ENCHANTED_COBBLESTONE", 400, 160);
        open();
        assertTrue(text(-1).contains("Tier VII"), "VI only adds storage: " + text(-1));
        assertTrue(text(-1).contains("/day"), text(-1));
        assertTrue(text(-1).contains("Pays back in"), text(-1));
        assertFalse(text(-1).contains("One more"), "slots unknown: " + text(-1));
        double days = values.get(PAYBACK_DAYS).orElseThrow();
        try (var turbo = values.publish(TURBO)) {
            turbo.set(true);
            assertEquals(days, values.get(PAYBACK_DAYS).orElseThrow(), 1e-9, "Derpy leaves after five days");
        }
        game.prices().bazaar("COBBLESTONE", 2, 2);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(days / 2, values.get(PAYBACK_DAYS).orElseThrow(), days / 10);
        game.kernel().settings().set(PAYBACK, false);
        assertFalse(text(-1).contains("Pays back"));
        assertTrue(values.get(PAYBACK_DAYS).isEmpty());
        game.kernel().settings().set(PAYBACK, true);
        game.accept(new Facts.MenuClosed(1));
        assertTrue(values.get(PAYBACK_DAYS).isEmpty());
    }

    /** A tier and a bucket are paid back by what a sale leaves; the Coins row stays at the price. */
    @Test
    void paybackCountsIncomeAfterTheBazaarTax() {
        var settings = game.kernel().settings();
        settings.set(BazaarTax.SETTING, 0L);
        game.prices().bazaar("COBBLESTONE", 2, 1).bazaar("ENCHANTED_COBBLESTONE", 400, 160).npc("COBBLESTONE", 1);
        open();
        double untaxed = values.get(PAYBACK_DAYS).orElseThrow();
        double coins = values.get(COINS).orElseThrow();
        assertFalse(text(-1).contains("after tax"), text(-1));
        settings.set(BazaarTax.SETTING, 200L);
        open();
        assertEquals(untaxed / 0.98, values.get(PAYBACK_DAYS).orElseThrow(), 1e-6);
        assertEquals(coins, values.get(COINS).orElseThrow(), "the Coins row is at the price");
        assertTrue(text(-1).contains("Payback after tax"), text(-1));
        settings.set(PRICE, "npc");
        assertEquals(untaxed, values.get(PAYBACK_DAYS).orElseThrow(), 1e-6, "an NPC takes no tax");
        assertEquals(coins, values.get(COINS).orElseThrow());
        assertFalse(text(-1).contains("after tax"), text(-1));
        game.accept(new Facts.MenuClosed(1));
    }

    private String withFuel(String id, String name) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Cobblestone Minion V"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(1, "minecraft:player_head", null, 1, GameText.of("Info"),
                        List.of(GameText.of("Time Between Actions: 9s"), GameText.of("Max Storage: 256"))),
                new SlotItem(19, "minecraft:paper", id, 1, GameText.of(name), List.of()))));
        return text(-1);
    }

    @Test
    void anEmptyFuelSlotAsksForABucket() {
        game.prices().bazaar("COBBLESTONE", 20, 10);
        assertFalse(withFuel(null, "Fuel").contains("Lava"), "no price");
        game.prices().bazaar("ENCHANTED_LAVA_BUCKET", 100_000, 90_000);
        String card = withFuel(null, "Fuel");
        assertTrue(card.contains("Add Lava Bucket") && card.contains("/day"), card);
        assertFalse(withFuel("ENCHANTED_LAVA_BUCKET", "Enchanted Lava Bucket").contains("Add Lava"));
        assertFalse(withFuel(null, "Something else").contains("Add Lava"), "a slot we cannot read says nothing");
        contents(3);
        assertFalse(text(-1).contains("Add Lava"), "no slot, no advice");
        game.prices().bazaar("ENCHANTED_LAVA_BUCKET", 100_000_000, 90_000);
        assertFalse(withFuel(null, "Fuel").contains("Add Lava"), "years to pay back");
        game.prices().bazaar("ENCHANTED_LAVA_BUCKET", 100_000, 90_000).valuation(Valuation.NPC);
        assertFalse(withFuel(null, "Fuel").contains("Add Lava"));
    }

    private String oneMoreAt(String seconds) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Cobblestone Minion V"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(1, "minecraft:player_head", null, 1, GameText.of("Info"),
                List.of(GameText.of("Time Between Actions: " + seconds), GameText.of("Max Storage: 256"))))));
        var row = java.util.regex.Pattern.compile("One more V[\\s.]+(~[\\d.,]+ ?\\w+)").matcher(text(-1));
        assertTrue(row.find(), text(-1));
        return row.group(1);
    }

    @Test
    void oneMoreMinionStartsWithoutThisOnesFuel() {
        game.prices().bazaar("COBBLESTONE", 2, 1).bazaar("ENCHANTED_COBBLESTONE", 400, 390);
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Guests (1)"),
                GameText.of("Minions: 20/25"), GameText.of(" 2x Snow Minion XI [ACTIVE]"))));
        String plain = oneMoreAt("10s");
        double days = values.get(PAYBACK_DAYS).orElseThrow();
        assertEquals(plain, oneMoreAt("5s"), "fuel doubles this minion, not the new one");
        assertEquals(days / 2, values.get(PAYBACK_DAYS).orElseThrow(), 1e-9);
    }

    @Test
    void livePricesTurboSettingsAndDeactivation() {
        game.prices().lowestBin("COBBLESTONE", 3).npc("COBBLESTONE", 1);
        open();
        double actions = 3600.0 / 28;
        assertEquals(actions * 3, values.get(COINS).orElseThrow());
        game.prices().bazaar("COBBLESTONE", 5, 4);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(actions * 4, values.get(COINS).orElseThrow());
        var settings = game.kernel().settings();
        settings.set(PRICE, "bazaar_buy");
        assertEquals(actions * 5, values.get(COINS).orElseThrow());
        settings.set(PRICE, "npc");
        assertEquals(actions, values.get(COINS).orElseThrow());
        try (var turbo = values.publish(TURBO)) {
            turbo.set(true);
            assertEquals(actions * 2, values.get(ITEMS).orElseThrow());
            assertTrue(text(-1).contains("Derpy: output doubled"));
            settings.set(ITEMS_PER_ACTION, 2.0);
            assertEquals(actions * 4, values.get(ITEMS).orElseThrow());
        }
        settings.set(HOVER, false);
        settings.set(PANEL, false);
        assertFalse(text(21).contains("Mining XP"));
        assertFalse(text(-1).contains("Mining XP"));
        var enabled = Setting.toggle("items.minion_storage.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        for (var key : List.of(XP, ESTIMATE, SKILL, KNOWN, ACTIONS, ITEMS, COINS, MINUTES, LEARNED)) {
            assertTrue(values.get(key).isEmpty());
        }
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertEquals(actions * 2, values.get(ITEMS).orElseThrow());
    }

    private void valuation(Valuation next) {
        game.prices().valuation(next);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
    }

    @Test
    void automaticFollowsTheProfileAndAChosenOrSavedPriceWins() {
        game.prices().bazaar("COBBLESTONE", 5, 4).lowestBin("COBBLESTONE", 3).npc("COBBLESTONE", 1);
        open();
        double actions = 3600.0 / 28;
        assertEquals(actions * 4, values.get(COINS).orElseThrow());
        valuation(Valuation.NPC);
        assertEquals(actions, values.get(COINS).orElseThrow());
        game.warp("mini2", "dynamic", "Profile1", "00000000-0000-0000-0000-000000000001");
        open();
        assertEquals(actions, values.get(COINS).orElseThrow());
        game.prices().npc("COBBLESTONE", 0);
        valuation(Valuation.NPC);
        assertTrue(values.get(COINS).isEmpty(), "unknown, neither 0 nor the market");
        assertFalse(text(-1).contains("Coins"), text(-1));
        game.kernel().settings().set(PRICE, "bazaar_buy");
        assertEquals(actions * 5, values.get(COINS).orElseThrow());
        game.kernel().settings().loadJson("{\"_version\":1,\"items.minion_storage.price\":\"bazaar_sell\"}");
        valuation(Valuation.NPC);
        assertEquals(actions * 4, values.get(COINS).orElseThrow());
        game.kernel().settings().reset(PRICE);
        valuation(Valuation.MARKET);
        assertEquals(actions * 4, values.get(COINS).orElseThrow());
    }

    @Test
    void shortenedWindowRefreshesPartialEstimateAndEarlyCloseCancelsLearning() {
        open();
        contents(2);
        game.accept(new Facts.Chat(GameText.of("+16 Mining (1,234/5,000)"), true));
        now += 600;
        game.kernel().settings().set(WINDOW, 500L);
        assertEquals(1L, values.get(LEARNED).orElseThrow());
        game.accept(new Facts.MenuContents(1, List.of(
                new SlotItem(21, "minecraft:cobblestone", "COBBLESTONE", 64, GameText.of("Cobblestone"), List.of()),
                new SlotItem(22, "minecraft:stone", "DERELICT_ASHE", 1, GameText.of("Derelict Ashe"), List.of()))));
        assertFalse(values.get(KNOWN).orElseThrow());
        assertEquals(16, values.get(XP).orElseThrow());
        assertTrue(text(-1).contains("16 Mining XP+"), text(-1));
        assertFalse(text(-1).contains("base"), text(-1));
        assertTrue(text(22).contains("XP not learned yet"), "the table has no Derelict Ashe");
        // Without the menu's own line the tier's table speed stands in.
        assertEquals(3600 / (2 * MinionTable.find("Cobblestone Minion").orElseThrow().seconds()[4]),
                values.get(ACTIONS).orElseThrow());
        assertTrue(text(-1).contains("without fuel"));
        game.accept(new Facts.Chat(GameText.of("+32 Mining (1,266/5,000)"), true));
        game.accept(new Facts.MenuClosed(1));
        now += 1000;
        game.ticks(20);
        open();
        assertEquals(48, values.get(XP).orElseThrow());
    }

    @Test
    void fullEventAndOptionalLineOnceAcrossReopens() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("items.minion_storage_full"), events::add);
        game.kernel().settings().set(FULL_ALERT, true);
        open();
        contents(4);
        assertEquals(0L, values.get(MINUTES).orElseThrow());
        assertEquals("Cobblestone Minion V storage full", values.get(Id.of("sbu.alert.line")).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
        open();
        contents(4);
        assertEquals(List.of(Map.of("minion", "Cobblestone Minion", "tier", 5L)), events);
    }

    private void minion(String title, SlotItem... slots) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(slots)));
    }

    private SlotItem stack(int slot, String id, int count) {
        return new SlotItem(slot, "minecraft:stone", id, count, GameText.of(id), List.of());
    }

    private void clickMinion(String beside) {
        game.kernel().events().post(new EntityUsed(7, new Vec3(10.5, 70, 10.5),
                List.of("minecraft:air", beside, "minecraft:air", "minecraft:air"), now));
    }

    private void chest(String title, SlotItem... slots) {
        game.kernel().events().post(new BlockUsed("minecraft:chest", new Vec3(11, 70, 10), now));
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 27));
        game.accept(new Facts.MenuContents(1, List.of(slots)));
    }

    @Test
    void aSvenMinionIsNotSaidToMakeWolfTeeth() {
        game.prices().name("WOLF_TOOTH", "Wolf Tooth").bazaar("WOLF_TOOTH", 300, 290);
        minion("Sven Minion V", stack(3, "", 1));
        assertTrue(values.get(COINS).isEmpty());
        assertFalse(text(-1).contains("Wolf Tooth"), text(-1));
        // How much it makes has no source, so nothing is said about it, not even one item an action.
        assertTrue(values.get(ITEMS).isEmpty());
        assertTrue(values.get(MINUTES).isEmpty());
        assertFalse(text(-1).contains("Items"), text(-1));
        // The player's own number still counts.
        game.kernel().settings().set(MinionStorage.ITEMS_PER_ACTION, 3.0);
        double harvests = 3600 / (2 * MinionTable.find("Sven Minion").orElseThrow().seconds()[4]);
        assertEquals(harvests * 3, values.get(ITEMS).orElseThrow(), 1e-6);
    }

    @Test
    void anEmptyNewMinionHasAnEstimateAtOnce() {
        game.prices().name("SNOW_BALL", "Snowball").bazaar("SNOW_BALL", 2, 1);
        game.kernel().settings().set(MinionHelper.PANEL, false);
        minion("Snow Minion XI", stack(3, "", 1));
        // 4 snowballs a block, 6.5 s between actions, 960 storage.
        double items = 3600 / 13.0 * 4;
        assertEquals(items, values.get(ITEMS).orElseThrow(), 1e-6);
        assertEquals(items, values.get(COINS).orElseThrow(), 1e-6);
        assertEquals((long) Math.ceil(960 / items * 60), values.get(MINUTES).orElseThrow());
        var card = text(-1);
        assertTrue(card.contains("Makes") && card.contains("Snowball") && card.contains("without fuel"), card);
        assertFalse(values.get(KNOWN).orElseThrow());
        assertTrue(values.get(XP).isEmpty());
        assertTrue(card.contains("Mining XP/h base"), card);
        assertFalse(card.contains("Collect once"), card);
        game.kernel().settings().set(XP_RATE, false);
        assertFalse(text(-1).contains("Collect once"), text(-1));
    }

    private void collect(int xp) {
        game.accept(new Facts.MenuContents(1, List.of(stack(1, "", 1))));
        game.accept(new Facts.Chat(GameText.of("+" + xp + " Mining (1,234/5,000)"), true));
        now += 3000;
        game.ticks(20);
    }

    @Test
    void tableAndLearnedSharesAddUpAndSayBase() {
        // Never seen: raw and compacted, at the table's 0.1, 16 and 0.4.
        minion("Cobblestone Minion V", stack(21, "COBBLESTONE", 10), stack(22, "ENCHANTED_COBBLESTONE", 2),
                stack(23, "DIAMOND", 5));
        assertEquals(35, values.get(ESTIMATE).orElseThrow(), 1e-9);
        assertTrue(text(-1).contains("~35 Mining XP base"), text(-1));
        assertTrue(text(22).contains("~32 base"), text(22));
        assertFalse(values.get(KNOWN).orElseThrow());
        assertTrue(values.get(XP).isEmpty());
        assertTrue(values.get(LEARNED).filter(n -> n > 0).isEmpty());

        game.accept(new Facts.MenuClosed(1));
        minion("Cobblestone Minion V", stack(21, "COBBLESTONE", 64));
        collect(16);
        minion("Cobblestone Minion V", stack(21, "COBBLESTONE", 10), stack(22, "ENCHANTED_COBBLESTONE", 2),
                stack(23, "DIAMOND", 5));
        // The player's 0.25 replaces the table for both cobblestones, the diamonds keep its 0.4.
        assertEquals(82.5, values.get(XP).orElseThrow(), 1e-9);
        assertEquals(84.5, values.get(ESTIMATE).orElseThrow(), 1e-9);
        assertTrue(text(-1).contains("~84.5 Mining XP base"), text(-1));
        assertFalse(text(21).contains("base"), text(21));
        assertFalse(values.get(KNOWN).orElseThrow());

        minion("Cobblestone Minion V", stack(21, "COBBLESTONE", 10), stack(22, "DERELICT_ASHE", 5), stack(23, "DIAMOND", 5));
        assertTrue(text(-1).contains("~4.5 Mining XP+ base"), text(-1));
        assertTrue(text(-1).contains("1 item type not learned yet"), text(-1));
    }

    @Test
    void anItemWithoutXpIsNotUnknown() {
        minion("Creeper Minion V", stack(21, "SULPHUR_ORE", 64));
        assertTrue(values.get(ESTIMATE).isEmpty());
        assertFalse(values.get(KNOWN).orElseThrow());
        assertFalse(text(-1).contains("learn"), text(-1));
        assertFalse(text(-1).contains(" XP"), text(-1));
        assertFalse(text(21).contains("XP"), text(21));

        minion("Cobblestone Minion V", stack(21, "COBBLESTONE", 64), stack(22, "GLASS", 3));
        // Glass gives nothing, so the whole gain teaches the cobblestone.
        collect(16);
        minion("Cobblestone Minion V", stack(21, "COBBLESTONE", 64), stack(22, "GLASS", 3));
        assertEquals(16, values.get(XP).orElseThrow());
        assertTrue(values.get(KNOWN).orElseThrow());
        assertEquals(1L, values.get(LEARNED).orElseThrow());
    }

    @Test
    void mayorPerkRaisesTheTableOnly() {
        open();
        try (var perk = values.publish(MOAR_SKILLZ)) {
            perk.set(true);
            assertEquals(28.8, values.get(ESTIMATE).orElseThrow(), 1e-9);
            assertTrue(text(-1).contains("~28.8 Mining XP base"), text(-1));
            collect(48);
            open();
            assertEquals(48, values.get(ESTIMATE).orElseThrow());
        }
        assertEquals(48, values.get(ESTIMATE).orElseThrow());
    }

    @Test
    void collectAllWithAChestStartsFromTheTable() {
        chest("Minion Chest", stack(0, "COBBLESTONE", 64), stack(1, "COBBLESTONE", 64));
        assertTrue(text(-1).contains("~12.8 Mining XP base"), text(-1));
        assertTrue(text(0).contains("~6.4 base"), text(0));
        game.accept(new Facts.MenuClosed(1));
        clickMinion("minecraft:chest");
        open();
        assertEquals(32, values.get(ESTIMATE).orElseThrow(), 1e-9);
        assertTrue(values.get(XP).isEmpty());
        collect(80);
        contents(3);
        assertEquals(48, values.get(XP).orElseThrow());
        assertEquals(48, values.get(ESTIMATE).orElseThrow());
    }

    @Test
    void ironmanSeesTheSameXp() {
        game.prices().bazaar("COBBLESTONE", 5, 4).npc("COBBLESTONE", 1)
                .valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.NPC);
        open();
        assertEquals(19.2, values.get(ESTIMATE).orElseThrow(), 1e-9);
        assertTrue(text(-1).contains("~19.2 Mining XP base"), text(-1));
    }

    @Test
    void aWarpKeepsTheLearnedRateAndADamagedSaveFallsBackToTheTable() {
        open();
        collect(48);
        game.accept(new Facts.MenuClosed(1));
        game.warp("mini2", "dynamic", "Profile1", "00000000-0000-0000-0000-000000000001");
        open();
        assertEquals(48, values.get(XP).orElseThrow());
        assertFalse(text(-1).contains("base"), text(-1));
        var damaged = new XpRates();
        damaged.restore("COBBLESTONE=Mining:oops:1");
        assertTrue(damaged.rate("COBBLESTONE").isEmpty());
        game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class)
                .tracker(Id.of("items.minion_storage")).setLabel("rates", "COBBLESTONE=Mining:oops:1");
        game.accept(new Facts.MenuClosed(1));
        game.warp("mini3", "dynamic", "Profile1", "00000000-0000-0000-0000-000000000001");
        open();
        assertTrue(values.get(XP).isEmpty());
        assertEquals(19.2, values.get(ESTIMATE).orElseThrow(), 1e-9);
    }

    @Test
    void oneLearnedFormTellsTheOthersAndACompactorIsCounted() {
        game.prices().bazaar("ENCHANTED_COBBLESTONE", 900, 480);
        open();
        contents(2);
        game.accept(new Facts.Chat(GameText.of("+16 Mining (1,234/5,000)"), true));
        now += 3000;
        game.ticks(20);
        game.accept(new Facts.MenuClosed(1));
        minion("Cobblestone Minion V", new SlotItem(1, "minecraft:player_head", null, 1, GameText.of("Info"),
                List.of(GameText.of("Time Between Actions: 14s"), GameText.of("Max Storage: 256"))),
                stack(21, "ENCHANTED_COBBLESTONE", 2));
        assertEquals(0.25 * 320, values.get(XP).orElseThrow());
        assertFalse(values.get(KNOWN).orElseThrow());
        assertTrue(text(-1).contains("~80 Mining XP"), text(-1));
        assertTrue(text(21).contains("80"));
        double cobblestone = 3600.0 / 28;
        assertEquals(cobblestone, values.get(ITEMS).orElseThrow());
        assertEquals(cobblestone / 160 * 480, values.get(COINS).orElseThrow(), 1e-6);
        assertEquals((long) Math.ceil(254 * 160 / cobblestone * 60), values.get(MINUTES).orElseThrow());
    }

    @Test
    void theChestBesideTheMinionCounts() {
        var learned = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("items.minion_xp_learned"), learned::add);
        clickMinion("minecraft:chest");
        open();
        assertTrue(text(-1).contains("Open its chest"), text(-1));
        // Nobody looked inside, so this collection cannot teach a rate.
        contents(0);
        game.accept(new Facts.Chat(GameText.of("+500 Mining (1,234/5,000)"), true));
        now += 3000;
        game.ticks(20);
        assertTrue(learned.isEmpty());
        game.accept(new Facts.MenuClosed(1));

        chest("Minion Chest", stack(0, "COBBLESTONE", 64), stack(1, "COBBLESTONE", 64));
        assertTrue(text(-1).contains("Minion chest") && text(-1).contains("25 free"), text(-1));
        assertTrue(values.get(XP).isEmpty());
        game.accept(new Facts.MenuClosed(1));
        clickMinion("minecraft:chest");
        open();
        assertTrue(text(-1).contains("128 items"), text(-1));
        assertFalse(text(-1).contains("Open its chest"));
        contents(0);
        game.accept(new Facts.Chat(GameText.of("+80 Mining (1,234/5,000)"), true));
        now += 3000;
        game.ticks(20);
        // 192 in the minion and 128 in the chest.
        assertEquals(0.25, learned.getFirst().get("xp_per_item"));
        contents(3);
        assertEquals(48, values.get(XP).orElseThrow());
        game.accept(new Facts.MenuClosed(1));

        chest("Minion Chest", stack(0, "COBBLESTONE", 64));
        assertTrue(text(-1).contains("16 Mining XP"), text(-1));
        assertTrue(text(0).contains("16"));
        clickMinion("minecraft:chest");
        open();
        assertEquals(64, values.get(XP).orElseThrow());
        assertTrue(values.get(KNOWN).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
        // Another minion, or a chest that is not a minion's, has nothing to do with it.
        now += 60_000;
        open();
        assertEquals(48, values.get(XP).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
        chest("Chest", stack(0, "COBBLESTONE", 64));
        assertFalse(text(-1).contains("Minion chest"));
        game.accept(new Facts.MenuClosed(1));
        now += MinionChests.KEEP;
        clickMinion("minecraft:chest");
        open();
        assertTrue(text(-1).contains("Open its chest"));
    }

    @Test
    void theChestIsRememberedOnTheWayBackFromAnotherPage() {
        clickMinion("minecraft:chest");
        open();
        now += 20_000;
        game.accept(new Facts.MenuOpened(1, GameText.of("Minion Skins"), 54));
        open();
        assertTrue(text(-1).contains("Open its chest"), text(-1));
        game.accept(new Facts.MenuClosed(1));
        open();
        assertFalse(text(-1).contains("Open its chest"), "opened without a click on a minion");
    }

    @Test
    void stacksTakenByHandLeaveTheChestOut() {
        var learned = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("items.minion_xp_learned"), learned::add);
        chest("Minion Chest", stack(0, "COBBLESTONE", 64), stack(1, "COBBLESTONE", 64));
        game.accept(new Facts.MenuClosed(1));
        clickMinion("minecraft:chest");
        open();
        for (int left = 2; left >= 0; left--) {
            contents(left);
            game.accept(new Facts.Chat(GameText.of("+16 Mining (1,234/5,000)"), true));
            now += 400;
        }
        now += 3000;
        game.ticks(20);
        assertTrue(learned.stream().allMatch(e -> e.get("xp_per_item").equals(0.25)), learned.toString());
    }
}
