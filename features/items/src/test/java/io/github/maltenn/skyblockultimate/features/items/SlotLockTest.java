package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.ItemLocks;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotKeyPressed;
import io.github.maltenn.skyblockultimate.api.item.SlotSurface;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.item.ItemGuardRegistry.Slotted;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SlotLockTest {
    private ReplayHarness harness;
    private Settings settings;
    private final List<Map<String, Object>> events = new ArrayList<>();
    private final SkyblockItem stack = ItemReader.read(Map.of("id", "STONE"), "Stone", List.of(), 1).orElseThrow();
    private final SlotKeyPressed key = new SlotKeyPressed(3, Optional.of(stack), false);

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.parse("2026-12-14T12:00:00Z")),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.prices().lowestBin("STONE", 1);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        settings = harness.kernel().settings();
        harness.kernel().services().get(Triggers.class).listen(SlotLock.STOPPED, events::add);
    }

    @Test
    void toggleAndConfirm() {
        var toggles = new ArrayList<Map<String, Object>>();
        harness.kernel().services().get(Triggers.class).listen(SlotLock.TOGGLED, toggles::add);
        harness.kernel().events().post(key);
        var values = harness.session().values();
        assertEquals("3", settings.get(SlotLock.SLOTS));
        assertEquals(1L, values.get(SlotLock.COUNT).orElseThrow());
        assertEquals("Locked hotbar slot 4", values.get(ValueKey.of("sbu.alert.line", String.class)).orElseThrow());
        assertEquals(Map.of("slot", 3L, "item", "Stone", "locked", true), toggles.getFirst());
        var guard = harness.services().itemGuard();
        assertEquals(Optional.of("locked hotbar slot 4"), guard.check(stack, Action.DROP, 3));
        assertEquals(Map.of("slot", 3L, "item", "Stone", "action", "drop"), events.getFirst());
        assertTrue(guard.check(stack, Action.DROP, 3).isEmpty());
        assertTrue(guard.check(stack, Action.DROP, 4).isEmpty());
        assertTrue(guard.check(stack, Action.DROP).isEmpty());
        assertEquals(1L, values.get(SlotLock.BLOCKED).orElseThrow());
        harness.kernel().events().post(key);
        assertEquals("", settings.get(SlotLock.SLOTS));
        assertEquals(false, toggles.getLast().get("locked"));
        assertTrue(guard.check(stack, Action.MOVE, 3).isEmpty());
        ItemLocks.toggle(settings, stack);
        assertEquals(Optional.of("locked"), guard.check(stack, Action.DROP, 5));
        assertTrue(guard.check(stack, Action.MOVE, 3).isEmpty());
    }

    @Test
    void switchesAndBulk() {
        settings.set(SlotLock.SLOTS, "3, 12");
        var guard = harness.services().itemGuard();
        for (Action action : List.of(Action.MOVE, Action.SELL, Action.SALVAGE, Action.TRADE, Action.FRAME)) {
            assertTrue(guard.check(stack, action, 3).isPresent());
        }
        var batch = List.of(new Slotted(stack, 1), new Slotted(stack, 3));
        assertEquals(1, guard.checkAll(batch, Action.SELL).orElseThrow().protectedStacks());
        assertTrue(guard.check(stack, Action.CRAFT, 3).isEmpty());
        assertTrue(guard.check(stack, Action.USE, 3).isEmpty());
        settings.set(SlotLock.MOVE, false);
        settings.set(SlotLock.SELL, false);
        settings.set(SlotLock.DROP, false);
        for (Action action : Action.values()) {
            assertTrue(guard.check(stack, action, 12).isEmpty(), action.name());
        }
    }

    @Test
    void emptyMarksAndLifecycle() {
        harness.kernel().events().post(new SlotKeyPressed(3, Optional.empty(), true));
        var overlays = harness.services().slotOverlays();
        assertTrue(overlays.playerSlotDecoration(3, Optional.empty(), SlotSurface.HOTBAR).isPresent());
        assertFalse(overlays.playerSlotDecoration(4, Optional.empty(), SlotSurface.HOTBAR).isPresent());
        settings.set(SlotLock.TINT, false);
        assertTrue(overlays.playerSlotDecoration(3, Optional.empty(), SlotSurface.INVENTORY)
                .orElseThrow().highlight().isEmpty());
        settings.set(SlotLock.MARKS, false);
        assertTrue(overlays.playerSlotDecoration(3, Optional.empty(), SlotSurface.HOTBAR).isEmpty());
        settings.set(SlotLock.MARKS, true);
        settings.set(Setting.toggle("items.slot_lock.enabled", true), false);
        harness.kernel().features().refresh();
        assertTrue(overlays.playerSlotDecoration(3, Optional.empty(), SlotSurface.HOTBAR).isEmpty());
        assertTrue(harness.services().itemGuard().check(stack, Action.MOVE, 3).isEmpty());
    }

    @Test
    void shiningCoinsMayBeThrownInTheHauntedBiome() {
        settings.set(SlotLock.SLOTS, "3");
        var biome = new String[] {"hypixel:forest"};
        harness.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.empty(); }
            @Override public Optional<String> biome() { return Optional.of(biome[0]); }
        });
        var coin = ItemReader.read(Map.of("id", "SHINING_COIN"), "Shining Coin", List.of(), 1).orElseThrow();
        var guard = harness.services().itemGuard();
        assertTrue(guard.check(coin, Action.DROP, 3).isPresent());
        biome[0] = "hypixel:haunted";
        assertTrue(guard.check(coin, Action.DROP, 3).isEmpty());
        assertTrue(guard.check(stack, Action.DROP, 3).isPresent(), "only the coin");
        assertTrue(guard.check(coin, Action.SELL, 3).isPresent(), "only a drop");
    }

    @Test
    void eachProfileCanHaveItsOwnLocks() {
        String apple = "00000000-0000-0000-0000-000000000001";
        String pear = "00000000-0000-0000-0000-000000000002";
        settings.set(SlotLock.SLOTS, "5");
        settings.set(SlotLock.PER_PROFILE, true);
        harness.warp("mini2", "hub", "Apple", apple);
        var guard = harness.services().itemGuard();
        harness.kernel().events().post(key);
        assertEquals("5", settings.get(SlotLock.SLOTS), "the shared set stays");
        assertTrue(guard.check(stack, Action.MOVE, 3).isPresent());
        harness.warp("mini3", "hub", "Pear", pear);
        assertTrue(guard.check(stack, Action.MOVE, 3).isEmpty());
        assertTrue(guard.check(stack, Action.MOVE, 5).isPresent());
        harness.warp("mini4", "garden", "Apple", apple);
        assertEquals(2L, harness.session().values().get(SlotLock.COUNT).orElseThrow());
        settings.set(SlotLock.PER_PROFILE, false);
        assertEquals(1L, harness.session().values().get(SlotLock.COUNT).orElseThrow());
    }

    @Test
    void aLockSetBeforeTheProfileIsKnownStays() {
        String apple = "00000000-0000-0000-0000-000000000001";
        settings.set(SlotLock.SLOTS, "5");
        settings.set(SlotLock.PER_PROFILE, true);
        var guard = harness.services().itemGuard();
        // The first seconds on SkyBlock, and then those after a warp.
        for (int slot : List.of(3, 4)) {
            harness.accept(new Facts.Connection(true));
            harness.accept(new Facts.HypixelHello("PRODUCTION"));
            harness.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
            harness.kernel().events().post(new SlotKeyPressed(slot, Optional.of(stack), false));
            assertTrue(guard.check(stack, Action.MOVE, slot).isPresent());
            harness.warp("mini3", "hub", "Apple", apple);
            assertTrue(guard.check(stack, Action.MOVE, slot).isPresent(), "slot " + slot);
        }
        assertEquals(3L, harness.session().values().get(SlotLock.COUNT).orElseThrow());
        assertEquals("5", settings.get(SlotLock.SLOTS), "the shared set is not meant");
    }
}
