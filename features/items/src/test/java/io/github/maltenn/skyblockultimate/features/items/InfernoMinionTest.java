package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.InfernoMinion.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.domain.menu.GuardMenus;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InfernoMinionTest {
    private ReplayHarness game;
    private Values values;
    private long now = 1000;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.showEveryCard();
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dynamic", null));
        profile(1);
        game.prices().bazaar(HOT, 100, 90).bazaar("BLAZE_ROD", 4, 4).bazaar("CRUDE_GABAGOOL", 2, 2);
        game.services().triggers().listen(ADDED, added::add);
        game.services().triggers().listen(COLLECTED, collected::add);
        game.services().triggers().listen(GUARDED, guarded::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void profile(int n) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Profile" + n), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + n), false));
    }

    private static final String HOT = "INFERNO_HYPERGOLIC_BLAZE_ROD";
    private final List<Map<String, Object>> added = new ArrayList<>();
    private final List<Map<String, Object>> collected = new ArrayList<>();
    private final List<Map<String, Object>> guarded = new ArrayList<>();

    private void open() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Inferno Minion XI"), 54));
    }

    private void contents(String id, int amount, int stored) {
        var slots = new ArrayList<SlotItem>();
        slots.add(new SlotItem(1, "minecraft:player_head", null, 1, GameText.of("Info"),
                List.of(GameText.of("Time Between Actions: 250s"))));
        if (amount > 0) slots.add(new SlotItem(19, "minecraft:player_head", id, amount,
                GameText.of("Fuel"), List.of()));
        if (stored > 0) slots.add(new SlotItem(21, "minecraft:blaze_rod", "BLAZE_ROD", stored,
                GameText.of("Blaze Rod"), List.of()));
        slots.add(new SlotItem(53, "minecraft:paper", null, 1, GameText.of("Take this minion"), List.of()));
        game.accept(new Facts.MenuContents(1, slots));
    }

    private String panel() {
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        var panels = game.services().menuPanels();
        var canvas = new TextCanvas(400, 240);
        panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    @Test void onlyInfernoAndNoMisleadingCoins() {
        open();
        contents(null, 0, 5);
        assertTrue(panel().contains("None"), panel());
        contents(HOT, 3, 5);
        assertTrue(panel().contains("Hypergolic"), panel());
        assertTrue(panel().contains("Profit per day"), panel());
        assertTrue(panel().contains("Rare"), panel());
        assertEquals(HOT, values.get(FUEL).orElseThrow());
        assertEquals(3L, values.get(COUNT).orElseThrow());
        assertEquals(100.0, values.get(COST).orElseThrow());
        assertEquals(values.get(LOW), values.get(HIGH));
        assertTrue(values.get(LOW).isPresent());
        assertTrue(values.get(MinionStorage.COINS).isEmpty());
        game.accept(new Facts.MenuClosed(1));
        assertTrue(values.get(FUEL).isEmpty());
        assertTrue(values.get(LOW).isEmpty());
        game.accept(new Facts.MenuOpened(1, GameText.of("Cobblestone Minion V"), 54));
        contents(HOT, 3, 5);
        assertFalse(panel().contains("Inferno"), panel());
        assertTrue(values.get(MinionStorage.COINS).isPresent());
    }

    @Test void npcAndUnpriced() {
        game.prices().valuation(Valuation.NPC);
        open();
        contents(HOT, 1, 5);
        contents(HOT, 2, 0);
        String text = panel();
        for (String label : List.of("Cost", "Profit per day", "Profit", "Per fuel")) assertFalse(text.contains(label), text);
        assertTrue(values.get(PROFIT).isEmpty());
        assertTrue(values.get(COST).isEmpty());
        assertEquals(1L, values.get(USED).orElseThrow());
        assertFalse(added.getFirst().containsKey("cost"));
    }

    @Test void chargesFrozenLootLiveAndCardExpires() {
        open();
        contents(HOT, 1, 5);
        assertTrue(values.get(USED).isEmpty());
        contents(HOT, 3, 2);
        assertEquals(List.of(Map.of("fuel", HOT, "count", 2L, "cost", 200.0)), added);
        assertEquals(List.of(Map.of("items", 3L, "value", 12.0)), collected);
        assertEquals(-188.0, values.get(PROFIT).orElseThrow());
        assertTrue(values.get(RECENT).orElse(false));
        game.prices().bazaar(HOT, 200, 190).bazaar("BLAZE_ROD", 6, 6);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(-182.0, values.get(PROFIT).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
        game.ticks(200);
        assertTrue(values.get(RECENT).isEmpty());
        game.services().trackers().tracker(Id.of("inferno_minion")).resetSession();
        open();
        contents(HOT, 2, 2);
        assertTrue(values.get(USED).isEmpty());
        assertTrue(values.get(PROFIT).isEmpty());
    }

    @Test void baselineOnIslandReturnAndProfileChange() {
        open();
        contents(HOT, 1, 5);
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dynamic", null));
        open();
        contents(HOT, 2, 1);
        assertTrue(added.isEmpty() && collected.isEmpty());
        assertTrue(values.get(PROFIT).isEmpty());
        assertTrue(values.get(RECENT).isEmpty());
        contents(HOT, 3, 0);
        assertTrue(values.get(PROFIT).isPresent());
        profile(2);
        open();
        contents(HOT, 4, 1);
        assertTrue(values.get(PROFIT).isEmpty());
        assertTrue(values.get(RECENT).isEmpty());
        assertEquals(1, added.size());
        assertEquals(1, collected.size());
    }

    @Test void collectionSharesMinionsEvenWhenHelperIsDisabled() {
        var enabled = io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("items.minion_helper.enabled", true);
        var id = Id.of("items.minion_helper");
        game.kernel().settings().set(enabled, false);
        game.kernel().features().refresh();
        open();
        contents(HOT, 1, 5);
        assertFalse(game.hud().widgets().contains(id));
        contents(HOT, 1, 4);
        assertTrue(game.hud().widgets().contains(id));
        game.hud().frame(new TextCanvas(200, 100), new HudSpace(1200, 900, 1, 1), Map.of(), null);
        assertTrue(game.hud().live(id));
        game.kernel().settings().set(enabled, true);
        game.kernel().features().refresh();
        assertTrue(game.hud().widgets().contains(id));
        game.kernel().settings().set(enabled, false);
        game.kernel().features().refresh();
        assertTrue(game.hud().widgets().contains(id));
        game.ticks(200);
        assertFalse(game.hud().widgets().contains(id));
    }

    @Test void partialOpeningAndSwitches() {
        open();
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(19, "minecraft:player_head", HOT, 1,
                GameText.of("Fuel"), List.of()))));
        contents(HOT, 3, 4);
        assertTrue(added.isEmpty());
        game.kernel().settings().set(AFTER, false);
        game.kernel().settings().set(EXPECTED, false);
        game.kernel().settings().set(RARE, false);
        contents(HOT, 3, 2);
        assertFalse(panel().contains("Profit per day"));
        assertFalse(panel().contains("Rare"));
        assertTrue(values.get(RECENT).isEmpty());
        assertEquals(8.0, values.get(PROFIT).orElseThrow());
        game.kernel().settings().set(PANEL, false);
        assertFalse(panel().contains("Hypergolic"));
    }

    @Test void eyedropsOnlyAtHome() {
        game.prices().bazaar("CAPSAICIN_EYEDROPS_NO_CHARGES", 20, 10);
        var message = new Facts.Chat(GameText.of(InfernoPatterns.EMPTY.examples().getFirst()), false);
        game.accept(message);
        assertEquals(-20.0, values.get(PROFIT).orElseThrow());
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        game.accept(message);
        assertEquals(-20.0, values.get(PROFIT).orElseThrow());
    }

    /** The session goes on after a warp, so its profit must show again without opening a minion. */
    @Test void profitIsBackAfterAWarp() {
        String id = "00000000-0000-0000-0000-000000000001";
        open();
        contents(HOT, 1, 5);
        contents(HOT, 3, 2);
        assertEquals(-188.0, values.get(PROFIT).orElseThrow());
        game.warp("mini2", "hub", "Profile1", id);
        game.warp("mini3", "dynamic", "Profile1", id);
        assertEquals(-188.0, values.get(PROFIT).orElseThrow());
        assertEquals(2L, values.get(USED).orElseThrow());
        profile(2);
        assertTrue(values.get(PROFIT).isEmpty());
    }

    @Test void onByDefaultRepeatAndOnlyMenu() {
        var guard = game.services().itemGuard();
        var fuel = ItemReader.read(Map.of("id", HOT), "Fuel", List.of(), 1).orElseThrow();
        var pickup = GuardMenus.iconItem(new GuardMenus.Icon("Take this minion", List.of()), 1);
        var collect = GuardMenus.iconItem(new GuardMenus.Icon("Collect All", List.of()), 1);
        open();
        contents(HOT, 1, 5);
        for (var action : List.of(Action.MOVE, Action.DROP, Action.SELL)) assertTrue(guard.check(fuel, action).isEmpty());
        assertTrue(guard.check(collect, Action.MENU).isEmpty());
        for (var item : List.of(fuel, pickup)) {
            assertEquals("fuel worth ~100", guard.check(item, Action.MENU).orElseThrow());
            assertTrue(guard.check(item, Action.MENU).isEmpty());
        }
        assertEquals(List.of(Map.of("what", "fuel"), Map.of("what", "minion")), guarded);
    }

    /** The guard is on for everybody, so it has to stay out of every other menu, and of this one without fuel. */
    @Test void quietWithoutAFuelledInfernoMinion() {
        var guard = game.services().itemGuard();
        var fuel = ItemReader.read(Map.of("id", HOT), "Fuel", List.of(), 1).orElseThrow();
        var coal = ItemReader.read(Map.of("id", "COAL"), "Coal", List.of("Minion Fuel", ""), 64).orElseThrow();
        var pickup = GuardMenus.iconItem(new GuardMenus.Icon("Take this minion", List.of()), 1);
        Runnable silent = () -> {
            for (var item : List.of(fuel, coal, pickup)) {
                for (var action : Action.values()) {
                    // The Quick Craft guard speaks up for coal, wherever it is.
                    if (action != Action.CRAFT) assertTrue(guard.check(item, action).isEmpty(), item.name() + " " + action);
                }
            }
        };
        silent.run();
        game.accept(new Facts.MenuOpened(1, GameText.of("Cobblestone Minion V"), 54));
        contents(HOT, 1, 1);
        silent.run();
        open();
        silent.run();
        contents(null, 0, 1);
        silent.run();
        contents(HOT, 1, 1);
        game.accept(new Facts.MenuClosed(1));
        silent.run();
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        open();
        contents(HOT, 1, 1);
        silent.run();
        assertTrue(guarded.isEmpty());
    }

    /** A redraw between the two clicks changes nothing, and each stop is worth one click. */
    @Test void theSecondClickAlwaysWorks() {
        var guard = game.services().itemGuard();
        var pickup = GuardMenus.iconItem(new GuardMenus.Icon("Take this minion", List.of()), 1);
        open();
        contents(HOT, 1, 5);
        for (int round = 0; round < 3; round++) {
            assertTrue(guard.check(pickup, Action.MENU).isPresent());
            contents(HOT, 1, 5 + round);
            now += 2_900;
            assertTrue(guard.check(pickup, Action.MENU).isEmpty());
        }
    }

    @Test void whoTurnedTheGuardOffKeepsItOff() {
        var guard = game.services().itemGuard();
        var pickup = GuardMenus.iconItem(new GuardMenus.Icon("Take this minion", List.of()), 1);
        game.kernel().settings().set(GUARD, false);
        open();
        contents(HOT, 1, 5);
        assertTrue(guard.check(pickup, Action.MENU).isEmpty());
        game.warp("mini2", "dynamic", "Profile1", "00000000-0000-0000-0000-000000000001");
        open();
        contents(HOT, 1, 5);
        assertTrue(guard.check(pickup, Action.MENU).isEmpty());
    }

    @Test void aShiftClickWithAnotherFuelAsksFirst() {
        var guard = game.services().itemGuard();
        var same = ItemReader.read(Map.of("id", HOT), "Fuel", List.of("Minion Fuel", ""), 1).orElseThrow();
        var coal = ItemReader.read(Map.of("id", "COAL"), "Coal", List.of("Minion Fuel", "Brewing Ingredient"), 64).orElseThrow();
        var stone = ItemReader.read(Map.of("id", "COBBLESTONE"), "Cobblestone", List.of("Collection Item"), 64).orElseThrow();
        open();
        contents(HOT, 1, 5);
        assertTrue(guard.check(same, Action.MOVE).isEmpty());
        assertTrue(guard.check(stone, Action.MOVE).isEmpty());
        assertEquals("would replace fuel worth ≈ 100", guard.check(coal, Action.MOVE).orElseThrow());
        assertTrue(guard.check(coal, Action.MOVE).isEmpty(), "the repeat goes through");
        assertEquals(List.of(Map.of("what", "replace")), guarded);
        game.accept(new Facts.MenuClosed(1));
        assertTrue(guard.check(coal, Action.MOVE).isEmpty());
    }

    @Test void gradeAndMenuScope() {
        var guard = game.services().itemGuard();
        var pickup = GuardMenus.iconItem(new GuardMenus.Icon("Take this minion", List.of()), 1);
        open();
        contents(null, 0, 1);
        assertTrue(guard.check(pickup, Action.MENU).isEmpty());
        contents("ENCHANTED_LAVA_BUCKET", 1, 1);
        assertTrue(guard.check(pickup, Action.MENU).isEmpty());
        game.kernel().settings().set(GRADE, "legendary");
        contents("INFERNO_HEAVY_BLAZE_ROD", 1, 1);
        assertTrue(guard.check(pickup, Action.MENU).isEmpty());
        game.kernel().settings().set(GRADE, "epic");
        assertEquals("Inferno fuel inside", guard.check(pickup, Action.MENU).orElseThrow());
        assertTrue(guard.check(pickup, Action.MENU).isEmpty());
        game.accept(new Facts.MenuOpened(1, GameText.of("Cobblestone Minion V"), 54));
        contents(HOT, 1, 1);
        assertTrue(guard.check(pickup, Action.MENU).isEmpty());
    }
}
