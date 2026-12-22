package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaSpadeSound.*;
import static io.github.maltenn.skyblockultimate.features.world.SpadeCheckTest.item;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DianaSpadeSoundTest {
    private static final SkyblockItem SPADE = item("ANCESTRAL_SPADE", "");
    private final List<Map<String, Integer>> requests = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private int open, reads;
    private long stopped;
    private boolean ready = true;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("world.diana_spade_sound"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, only);
        values = game.session().values();
        game.services().setSounds(new Sounds() {
            @Override public boolean available() { return true; }
            @Override public Subscription watch(Set<String> ids) { throw new AssertionError(); }
            @Override public boolean quietAvailable() { return ready; }
            @Override public long quieted(Set<String> ids) {
                assertEquals(SpadeMusic.rules(true).keySet(), ids);
                reads++;
                return stopped;
            }
            @Override public Subscription quiet(Map<String, Integer> gaps) {
                assertEquals(0, open);
                requests.add(gaps);
                open++;
                return () -> open--;
            }
        });
    }

    private void warp(String mode) {
        game.warp("mini1", mode, "Apple", "00000000-0000-0000-0000-000000000001");
    }

    private void backpack(SkyblockItem stack) {
        Map<Integer, SkyblockItem> slots = stack == null ? Map.of() : Map.of(23, stack);
        game.services().setInventory(match -> slots.values().stream().anyMatch(match));
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    @AfterEach
    void silentAndHealthy() {
        assertTrue(game.services().alerts().log().since(0).isEmpty());
        assertEquals(List.of(), game.alerts());
        assertEquals(List.of(), game.errors());
    }

    @Test
    void backpackAndRitual() {
        warp("hub");
        backpack(item("GARDEN_SPADE", "Garden Spade"));
        backpack(item("minecraft:iron_shovel", "Iron Shovel"));
        assertTrue(requests.isEmpty());
        var ritual = values.publish(DianaCreatures.RITUAL);
        for (String id : List.of("ANCESTRAL_SPADE", "ARCHAIC_SPADE", "DEIFIC_SPADE")) {
            backpack(item(id, ""));
            assertEquals(1, open);
            ritual.set(true);
            assertTrue(values.get(ACTIVE).orElseThrow());
            ritual.set(false);
            assertEquals(0, open);
            backpack(null);
            ritual.clear();
        }
        assertEquals(3, requests.size());
    }

    @Test
    void heldBeforeFirstSnapshot() {
        warp("hub");
        values.publish(SkyblockValues.HELD_ITEM).set(SPADE);
        assertEquals(1, open);
        backpack(SPADE);
        assertEquals(1, requests.size());
    }

    @Test
    void graceCancelsOnReturnAndDoesNotSlide() {
        warp("hub");
        backpack(SPADE);
        backpack(null);
        game.ticks(98);
        assertEquals(1, open);
        backpack(SPADE);
        game.ticks(5);
        assertEquals(1, open);
        assertEquals(1, requests.size());
        backpack(null);
        game.ticks(98);
        backpack(null);
        assertEquals(1, open);
        game.ticks(2);
        assertEquals(0, open);
        assertFalse(values.get(ACTIVE).orElseThrow());
    }

    @Test
    void discsReplaceOncePerChange() {
        warp("hub");
        backpack(SPADE);
        var settings = game.kernel().settings();
        settings.set(DISCS, true);
        settings.set(DISCS, true);
        backpack(SPADE);
        settings.set(DISCS, false);
        assertEquals(List.of(SpadeMusic.rules(false), SpadeMusic.rules(true), SpadeMusic.rules(false)), requests);
        assertEquals(1, open);
    }

    @Test
    void otherLiveModesNeverInstall() {
        backpack(SPADE);
        for (String mode : List.of("foraging_1", "combat_1", "dynamic", "mining_3")) {
            warp(mode);
            backpack(SPADE);
        }
        assertTrue(requests.isEmpty());
    }

    @Test
    void healthAndGameCount() {
        ready = false;
        warp("hub");
        backpack(SPADE);
        assertFalse(values.get(AVAILABLE).orElseThrow());
        assertFalse(values.get(ACTIVE).orElseThrow());
        assertTrue(values.get(MUTED).isEmpty());
        ready = true;
        stopped = 4;
        game.ticks(19);
        assertTrue(values.get(MUTED).isEmpty());
        game.ticks(1);
        assertTrue(values.get(AVAILABLE).orElseThrow());
        assertTrue(values.get(ACTIVE).orElseThrow());
        assertEquals(4L, values.get(MUTED).orElseThrow());
        stopped++;
        values.publish(DianaCreatures.RITUAL).set(false);
        assertEquals(5L, values.get(MUTED).orElseThrow());
        int idle = reads;
        game.ticks(40);
        assertEquals(idle, reads);
    }

    @Test
    void disablingClosesImmediately() {
        warp("hub");
        backpack(SPADE);
        assertEquals(1, open);
        game.kernel().settings().set(Setting.toggle("world.diana_spade_sound.enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(0, open);
    }

    @Test
    void warpDuringGraceAndLateInventory() {
        backpack(SPADE);
        warp("hub");
        assertEquals(1, open);
        stopped = 7;
        game.ticks(20);
        assertEquals(7L, values.get(MUTED).orElseThrow());
        backpack(null);
        warp("mining_3");
        assertEquals(0, open);
        warp("hub");
        assertEquals(0, open);
        backpack(SPADE);
        game.ticks(101);
        assertEquals(1, open);
        assertEquals(2, requests.size());
        assertEquals(7L, values.get(MUTED).orElseThrow());
    }
}
