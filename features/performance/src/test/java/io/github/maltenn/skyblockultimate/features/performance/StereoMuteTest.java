package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StereoMuteTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.stereo.enabled", false);
    private final List<Sounds.WornSource> requests = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private int open;
    private boolean ready;
    private long stopped = 50;

    private final Sounds fake = new Sounds() {
        @Override public boolean available() { return true; }
        @Override public Subscription watch(Set<String> ids) { throw new AssertionError(); }
        @Override public boolean quietWornAvailable() { return ready; }
        @Override public long quietedWorn(String leggings) {
            assertEquals("MUSIC_PANTS", leggings);
            return stopped;
        }
        @Override public Subscription quietWorn(WornSource rule) {
            assertEquals(0, open);
            requests.add(rule);
            open++;
            return () -> open--;
        }
    };

    @BeforeEach
    void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(),
                m.dependsOn(), m.features().stream().filter(f -> f.id().equals(Id.of("performance.stereo"))).toList()));
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, modules.toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.services().setSounds(fake);
        game.warp("mini1", "hub", "Apple", "abc");
    }

    private void enable(boolean on) {
        game.kernel().settings().set(ENABLED, on);
        game.kernel().features().refresh();
    }

    @AfterEach
    void healthy() {
        assertTrue(game.alerts().isEmpty());
        assertEquals(List.of(), game.errors());
    }

    @Test
    void settingsReplaceOneRuleOnlyOnChange() {
        assertTrue(requests.isEmpty());
        enable(true);
        assertEquals(1, open);
        var notes = Set.of("minecraft:block.note_block.harp", "minecraft:block.note_block.bass",
                "minecraft:block.note_block.hat", "minecraft:block.note_block.snare", "minecraft:block.note_block.basedrum");
        assertEquals(List.of(new Sounds.WornSource(notes, "MUSIC_PANTS", 5, true, false)), requests);
        var settings = game.kernel().settings();
        settings.set(StereoMute.WHO, "everyone");
        assertEquals(new Sounds.WornSource(notes, "MUSIC_PANTS", 5, true, true), requests.getLast());
        settings.set(StereoMute.WHO, "self");
        assertEquals(new Sounds.WornSource(notes, "MUSIC_PANTS", 5, false, true), requests.getLast());
        settings.set(StereoMute.RANGE, 7L);
        assertEquals(7, requests.getLast().blocks());
        settings.set(StereoMute.GLASS, true);
        assertTrue(requests.getLast().ids().contains("minecraft:block.glass.place"));
        settings.set(StereoMute.GLASS, true);
        settings.set(StereoMute.RANGE, 7L);
        settings.set(StereoMute.WHO, "self");
        assertEquals(5, requests.size());
        enable(false);
        assertEquals(0, open);
    }

    @Test
    void hookHealthRecovers() {
        enable(true);
        assertFalse(values.get(StereoMute.AVAILABLE).orElseThrow());
        ready = true;
        game.ticks(20);
        assertTrue(values.get(StereoMute.AVAILABLE).orElseThrow());
        assertEquals(1, requests.size());
    }

    @Test
    void serviceWithoutPlatform(@TempDir Path folderForMissing) {
        var sounds = ReplayHarness.withServices(folderForMissing, () -> Instant.EPOCH)
                .kernel().services().get(Sounds.class);
        assertFalse(sounds.quietWornAvailable());
        sounds.quietWorn(new Sounds.WornSource(Set.of("a"), "ITEM", 5, true, false)).close();
        assertEquals(0, sounds.quietedWorn("ITEM"));
    }

    @Test
    void warpFlushesPendingCountWithoutRepeatingEarlierNotes() {
        ready = true;
        enable(true);
        stopped += 3;
        game.ticks(19);
        assertEquals(0L, values.get(StereoMute.MUTED).orElseThrow());
        game.ticks(1);
        assertEquals(3L, values.get(StereoMute.MUTED).orElseThrow());
        stopped++;
        game.warp("mini2", "combat_3", "Apple", "abc").ticks(20);
        assertEquals(1, open);
        assertEquals(4L, values.get(StereoMute.MUTED).orElseThrow());
        stopped += 2;
        game.ticks(20);
        game.warp("mini3", "hub", "Apple", "abc").ticks(20);
        assertEquals(1, open);
        assertEquals(6L, values.get(StereoMute.MUTED).orElseThrow());
        assertEquals(6L, values.get(StereoMute.TOTAL).orElseThrow());
    }
}
