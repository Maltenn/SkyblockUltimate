package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.Breaker.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.BreakerReadingTest.tool;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class BreakerTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> hand;
    private Instant now = Instant.EPOCH;
    private final List<Map<String, Object>> events = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path path) {
        game = ReplayHarness.withServices(path, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        hand = values.publish(SkyblockValues.HELD_ITEM);
        game.services().triggers().listen(EMPTY, events::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("dungeon");
    }

    private void location(String mode) {
        game.accept(new Facts.Location("m1", "SKYBLOCK", null, mode, null));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
        assertEquals(List.of(), game.alerts());
    }

    private Optional<SlotDecoration> hotbar(SkyblockItem item) {
        return game.services().slotOverlays().playerSlotDecoration(0, Optional.of(item), SlotSurface.HOTBAR);
    }

    @Test
    void fullAndAway() {
        var pick = tool("Charges: 17/20⸕");
        hand.set(pick);
        assertEquals(new BreakerCard(17, 20, OptionalLong.empty()), values.get(DISPLAY).orElseThrow());
        var yellow = Optional.of(SlotDecoration.text("17", 0xFFFF55));
        assertEquals(yellow, hotbar(pick));
        assertEquals(yellow, game.services().slotOverlays().decoration(pick, Optional.empty()));
        var full = tool("Charges: 20/20");
        hand.set(full);
        assertTrue(hotbar(full).isEmpty());
        assertTrue(values.get(DISPLAY).isEmpty());
        settings.set(SHOW_FULL, true);
        assertTrue(values.get(DISPLAY).isPresent());
        hand.clear();
        assertTrue(values.get(DISPLAY).isEmpty());
        location("hub");
        hand.set(pick);
        assertTrue(values.get(DISPLAY).isEmpty());
        assertTrue(hotbar(pick).isEmpty());
        settings.set(SLOT_EVERYWHERE, true);
        assertEquals(yellow, hotbar(pick));
        settings.set(Setting.toggle("dungeons.breaker_slots.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(hotbar(pick).isEmpty());
    }

    @Test
    void chatOverridesUntilLoreAndDoesNotRepeat() {
        var pick = tool("Charges: 17/20");
        hand.set(pick);
        var chat = DungeonsTest.chat(BreakerPatterns.EMPTY.examples().getFirst());
        game.accept(chat);
        game.accept(chat);
        assertTrue(values.get(Id.of("sbu.alert.line")).isEmpty());
        assertEquals(0L, values.get(CHARGES).orElseThrow());
        assertEquals(Optional.of(SlotDecoration.text("0", 0xFF5555)), hotbar(pick));
        hand.set(tool("Charges: 0/20"));
        location("hub");
        hand.clear();
        location("dungeon");
        hand.set(tool("Charges: 0/20"));
        assertEquals(List.of(Map.of("source", "chat", "max", 20L)), events);
        hand.set(pick);
        assertEquals(17L, values.get(CHARGES).orElseThrow());
    }

    @Test
    void optionalLineOnlyOnTransition() {
        settings.set(EMPTY_LINE, true);
        var zero = tool("Charges: 0/20");
        hand.set(zero);
        assertTrue(values.get(Id.of("sbu.alert.line")).isEmpty());
        hand.set(tool("Charges: 1/20"));
        hand.set(zero);
        game.accept(DungeonsTest.chat(BreakerPatterns.EMPTY.examples().getFirst()));
        assertEquals("Dungeonbreaker is empty", values.get(Id.of("sbu.alert.line")).orElseThrow());
        assertEquals(1L, values.get(Id.of("sbu.alert.line_count")).orElseThrow());
        assertEquals(1, events.size());
    }

    @Test
    void inventoryRefillsAndRemoval() {
        hand.set(tool("Charges: 2/20"));
        for (int i = 0; i <= 3; i++) {
            now = now.plusSeconds(2);
            game.kernel().events().post(new InventorySnapshot(Map.of(5, tool("Charges: " + i + "/20"))));
        }
        assertEquals(List.of(Map.of("source", "lore", "max", 20L)), events);
        assertEquals(34L, values.get(FULL_SECONDS).orElseThrow());
        assertEquals(34L, values.get(DISPLAY).orElseThrow().seconds().orElseThrow());
        game.kernel().events().post(new InventorySnapshot(Map.of()));
        for (var key : List.of(CHARGES, MAX, FULL_SECONDS, DISPLAY)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void ownChatLinesCanBeHidden() {
        var filter = game.services().chatFilter();
        for (String line : BreakerPatterns.FORBIDDEN.examples()) assertFalse(filter.decide(line).hide());
        settings.set(HIDE_LINES, true);
        for (String line : BreakerPatterns.FORBIDDEN.examples()) assertTrue(filter.decide(line).hide());
        assertTrue(filter.decide(BreakerPatterns.EMPTY.examples().getFirst()).hide());
        assertFalse(filter.decide("Party > Bob: A mystical force prevents you digging there!").hide());
    }
}
