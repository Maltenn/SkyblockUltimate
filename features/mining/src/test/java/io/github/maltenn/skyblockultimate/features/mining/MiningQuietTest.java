package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.MiningQuiet.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class MiningQuietTest {
    private static final String PANT = "minecraft:entity.wolf.pant";
    private static final String HARP = "minecraft:block.note_block.harp";
    private static final String MODE = "crystal_hollows";
    private static final String APPLE = "00000000-0000-0000-0000-000000000001";
    private static final Setting<Boolean> ENABLED = Setting.toggle("mining.quiet.enabled", false);
    private final Set<String> watches = new HashSet<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now;
    private double y = 65;
    private boolean ready = true;
    private SoundHeard stopped;

    @BeforeEach void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(),
                m.dependsOn(), m.features().stream().filter(f -> Set.of("mining.quiet", "mining.metal",
                        "mining.mineshaft_marks").contains(f.id().toString())).toList()));
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules.toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        settings = game.kernel().settings();
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(new Vec3(500, y, 450)); }
        });
        game.services().setSounds(new Sounds() {
            @Override public boolean available() { return true; }
            @Override public boolean quietAvailable() { return ready; }
            @Override public Subscription watch(Set<String> ids) {
                assertTrue(watches.addAll(ids));
                return () -> assertTrue(watches.removeAll(ids));
            }
            @Override public void quietCurrent(SoundHeard play) {
                assertTrue(watches.contains(play.id()));
                stopped = play;
            }
        });
        assertFalse(settings.get(ENABLED));
        settings.set(ENABLED, true);
        game.warp("mini1A", MODE, "Apple", APPLE);
    }

    @AfterEach void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void board(String... lines) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Arrays.stream(lines).map(GameText::of).toList()));
    }

    private boolean muted(String id, float pitch, float volume) {
        var play = new SoundHeard(id, pitch, volume, new Vec3(500, y, 450), false, now);
        game.kernel().events().post(play);
        return stopped == play;
    }

    private boolean harp() { return muted(HARP, 1, 1); }
    private boolean pant() { return muted(PANT, 0, 1); }

    @Test void heatThresholdHeightAndWarningInterval() {
        board("Heat: §c14♨");
        assertEquals(14L, values.get(LEVEL).orElseThrow());
        board("Heat: 89♨");
        assertTrue(watches.isEmpty());
        board("Heat: 90\uE006");
        assertEquals(Set.of(PANT), watches);
        assertFalse(pant());
        assertFalse(muted(PANT, 1, 1));
        assertFalse(muted(PANT, 0, 0.5f));
        now = 9999;
        assertTrue(pant());
        now++;
        assertFalse(pant());
        assertTrue(pant());
        assertEquals(2L, values.get(MUTED).orElseThrow());
        y = 66;
        assertFalse(pant());
        game.ticks(1);
        assertTrue(watches.isEmpty());
        y = 65;
        game.ticks(1);
        assertFalse(pant());
        assertTrue(pant());
        board("Heat: §6IMMUNE");
        assertEquals(0L, values.get(LEVEL).orElseThrow());
        assertTrue(watches.isEmpty());
        board("Heat: 90");
        settings.set(HEAT, "mute");
        assertTrue(pant());
        settings.set(HEAT, "keep");
        assertFalse(pant());
        assertTrue(watches.isEmpty());
        settings.set(HEAT, "mute");
        board("Heat: 0♨");
        assertFalse(pant());
        board("Heat: 100♨");
        game.accept(new Facts.Location("mini9B", "SKYBLOCK", null, MODE, null));
        assertTrue(values.get(LEVEL).isEmpty());
        assertTrue(watches.isEmpty());
        board("Heat: 91");
        assertTrue(pant());
        board("⏣ Jungle");
        assertTrue(values.get(LEVEL).isEmpty());
        assertTrue(watches.isEmpty());
    }

    @Test void detectorGraceIsBoundedAndSolverStillReadsActionBar() {
        try (var held = values.publish(SkyblockValues.HELD_ITEM)) {
            held.set(new SkyblockItem("DWARVEN_METAL_DETECTOR", Optional.empty(), "", List.of(), 1,
                    Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(),
                    List.of(), Optional.empty(), Map.of()));
            board("⏣ Jungle");
            assertFalse(harp());
            board("⏣ Mines of Divan");
            assertTrue(harp());
            assertFalse(muted("minecraft:block.note_block.harp2", 1, 1));
            game.ticks(10);
            game.accept(new Facts.Chat(GameText.of("395/3,143\uE010     TREASURE: 42.3m"), true));
            assertEquals(1L, values.get(MetalDetector.READINGS).orElseThrow());
            settings.set(DETECTOR, "keep");
            assertTrue(watches.isEmpty());
            settings.set(DETECTOR, "mute");
            held.clear();
            now = 500;
            assertTrue(harp());
            now = 1500;
            assertFalse(harp());
            game.ticks(1);
            assertTrue(watches.isEmpty());
            assertEquals(2L, values.get(MUTED).orElseThrow());
        }
    }

    @Test void donorRequiresKnownCompletionEvenWithMarkersHidden() {
        for (var setting : List.of(MineshaftMarks.CORPSES, MineshaftMarks.LINE, MineshaftMarks.EXIT,
                MineshaftMarks.LADDER, MineshaftMarks.WALLS)) settings.set(setting, false);
        game.warp("mini2B", "mineshaft", "Apple", APPLE);
        board("12/22/26 m2B");
        assertFalse(harp());
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of("               Info",
                "Area: Glacite Mineshaft", "Frozen Corpses:", " Lapis: NOT LOOTED").stream().map(GameText::of).toList()));
        assertEquals(1L, values.get(MineshaftMarks.LEFT).orElseThrow());
        assertFalse(harp());
        var entity = new Facts.SeenEntity(1, Facts.SeenEntity.WORN_ITEM, "LAPIS_ARMOR_HELMET",
                501, y, 450, 1, 2, "sight", 1L);
        for (int i = 0; i < 2; i++) game.accept(new Facts.Entities("Me", 500, y, 450, List.of(entity)));
        assertEquals(0L, values.get(MineshaftMarks.LEFT).orElseThrow());
        assertTrue(harp());
        settings.set(DONOR, "keep");
        assertFalse(harp());
        settings.set(DONOR, "mute");
        assertTrue(harp());
        game.accept(new Facts.Location("mini3C", "SKYBLOCK", null, "mineshaft", null));
        assertTrue(watches.isEmpty());
        assertFalse(harp());
    }

    @Test void missingMarksAndPartialCountsFailOpen() {
        settings.set(Setting.toggle("mining.mineshaft_marks.enabled", true), false);
        game.warp("mini2B", "mineshaft", "Apple", APPLE);
        assertFalse(harp());
        try (var total = values.publish(MineshaftMarks.TOTAL); var left = values.publish(MineshaftMarks.LEFT)) {
            total.set(1L);
            assertFalse(harp());
            total.set(0L);
            left.set(0L);
            assertFalse(harp());
            total.set(1L);
            assertTrue(harp());
        }
        assertTrue(watches.isEmpty());
    }

    @Test void missingHookAndRecovery() {
        ready = false;
        board("Heat: 90");
        assertFalse(values.get(AVAILABLE).orElseThrow());
        assertFalse(values.get(ACTIVE).orElseThrow());
        assertTrue(watches.isEmpty());
        assertFalse(pant());
        ready = true;
        game.ticks(20);
        assertTrue(values.get(ACTIVE).orElseThrow());
        assertFalse(pant());
        assertTrue(pant());
        assertEquals(1L, values.get(TOTAL).orElseThrow());
    }

    @Test void warpAndProfileChangeKeepOnlyProfileTotals() {
        board("Heat: 90");
        assertFalse(pant());
        assertTrue(pant());
        game.warp("mini2B", "hub", "Apple", APPLE);
        assertTrue(watches.isEmpty());
        assertTrue(values.get(LEVEL).isEmpty());
        game.warp("mini3C", MODE, "Apple", APPLE);
        board("Heat: 90");
        assertFalse(pant());
        game.ticks(20);
        assertEquals(1L, values.get(TOTAL).orElseThrow());
        game.warp("mini4D", MODE, "Pear", "00000000-0000-0000-0000-000000000002");
        game.ticks(20);
        assertEquals(0L, values.get(TOTAL).orElseThrow());
        assertEquals(0L, values.get(MUTED).orElseThrow());
    }
}
