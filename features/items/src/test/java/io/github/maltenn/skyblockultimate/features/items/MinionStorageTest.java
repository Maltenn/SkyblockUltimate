package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.MinionStorage.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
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
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "private_island", null));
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
        assertTrue(text(-1).contains("Collect once to learn the XP"), text(-1));
        assertTrue(text(21).contains("XP not learned yet"));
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
        assertFalse(text(21).contains("XP not learned yet"));
        assertFalse(text(-1).contains("Collect once"));
        var enabled = Setting.toggle("items.minion_storage.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        for (var key : List.of(XP, SKILL, KNOWN, ACTIONS, ITEMS, COINS, MINUTES, LEARNED)) {
            assertTrue(values.get(key).isEmpty());
        }
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertEquals(actions * 2, values.get(ITEMS).orElseThrow());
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
                new SlotItem(22, "minecraft:stone", "STONE", 1, GameText.of("Stone"), List.of()))));
        assertFalse(values.get(KNOWN).orElseThrow());
        assertEquals(16, values.get(XP).orElseThrow());
        assertTrue(text(-1).contains("16 Mining XP+"), text(-1));
        assertTrue(values.get(ACTIONS).isEmpty());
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
}
