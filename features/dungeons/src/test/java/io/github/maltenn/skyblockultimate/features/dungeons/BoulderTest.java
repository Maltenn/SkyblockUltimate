package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.Boulder.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.BoulderScanTest.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.world.GroundReader;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BoulderTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
        assertTrue(game.session().mobs().wideReach().isEmpty());
        tab("✦");
        assertEquals(new io.github.maltenn.skyblockultimate.domain.world.MobState.Wide(BoulderScan.IDS, 28, 4),
                game.session().mobs().wideReach().orElseThrow());
    }

    private void tab(String state) {
        game.accept(DungeonsTest.tab("10", 2, 1, 0, "Boulder: [" + state + "]"));
        game.ticks(5);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private List<Map<String, Object>> listen(String suffix) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("dungeon.boulder_" + suffix), events::add);
        return events;
    }

    private void scan(BoulderBoard b) {
        var rows = blocks(b, true);
        rows.add(block("stone_button", new Vec3(1, 1, 15)));
        game.accept(new Facts.Entities("Me", 10, 1, 22, rows.stream().map(row ->
                new SeenEntity(0, SeenEntity.BLOCK, row.block(), row.position().x(), row.position().y(),
                        row.position().z(), 1, 1)).toList()));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private void cleared() {
        assertTrue(game.session().mobs().wideReach().isEmpty());
        assertTrue(shapes().isEmpty());
        assertSame(Element.EMPTY, content(values));
        for (var key : List.of(LEFT, TOTAL, EXACT, NEXT)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void plannedPushesAndCompletion() {
        var found = listen("found");
        var off = listen("off_plan");
        var open = listen("open");
        var done = listen("done");
        var b = walls();
        scan(b);
        scan(b);
        assertEquals("plan", values.get(STATE).orElseThrow());
        assertEquals(2L, values.get(TOTAL).orElseThrow());
        assertEquals(2L, values.get(LEFT).orElseThrow());
        assertEquals("row 5 col 1 forward", values.get(NEXT).orElseThrow());
        assertEquals(List.of(Map.of("presses", 2L, "exact", true)), found);
        assertTrue(shapes().contains(new Shape.Outline(Box.block(1, 1, 15), 0xFF9ECE6A, false, false)));
        assertEquals(6, shapes().size());
        settings.set(AHEAD, 1L);
        assertEquals(3, shapes().size());
        settings.set(MARKS, false);
        assertTrue(shapes().isEmpty());
        settings.set(MARKS, true);
        assertNotSame(Element.EMPTY, content(values));
        settings.set(HUD, false);
        assertSame(Element.EMPTY, content(values));
        game.kernel().events().post(new BlockUsed(BoulderScan.BUTTON, new Vec3(1, 1, 15), 0));
        scan(b);
        assertEquals(2L, values.get(LEFT).orElseThrow());
        b = b.with(b.boxes() ^ (1L << 28) ^ (1L << 21));
        scan(b);
        assertEquals(1L, values.get(LEFT).orElseThrow());
        scan(b.with(b.boxes() ^ (1L << 13) ^ (1L << 6)));
        assertTrue(off.isEmpty());
        assertEquals("open", values.get(STATE).orElseThrow());
        assertEquals(List.of(Map.of("seconds", 0L)), open);
        assertTrue(shapes().size() >= 7);
        assertTrue(shapes().stream().allMatch(s -> s instanceof Shape.Line l && !l.throughWalls()));
        settings.set(PATH, false);
        assertTrue(shapes().isEmpty());
        settings.set(PATH, true);
        tab("✔");
        assertEquals("done", values.get(STATE).orElseThrow());
        assertEquals(List.of(Map.of("seconds", 0L, "presses", 2L)), done);
        cleared();
    }

    @Test
    void teammatePushReplacesPlan() {
        var off = listen("off_plan");
        scan(walls());
        scan(walls().with(walls().boxes() ^ (1L << 37) ^ (1L << 30)));
        assertEquals(List.of(Map.of("left", 2L)), off);
        assertEquals("row 6 col 2 left", values.get(NEXT).orElseThrow());
        assertEquals(2L, values.get(TOTAL).orElseThrow());
        tab("✖");
        assertTrue(values.get(STATE).isEmpty());
        cleared();
    }

    @Test
    void bossEntryReleasesWatchEvenWhenTabStillShowsBoulder() {
        scan(walls());
        game.accept(DungeonsTest.chat(SplitCues.ENTRY.examples().getLast()));
        tab("✦");
        cleared();
        assertTrue(values.get(STATE).isEmpty());
    }

    @Test
    void disableAndLeave() {
        scan(walls());
        var enabled = Setting.toggle("dungeons.boulder.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertTrue(values.get(STATE).isEmpty());
        cleared();
        settings.set(enabled, true);
        game.kernel().features().refresh();
        scan(walls());
        assertTrue(values.get(STATE).isPresent());
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "hub", null));
        assertTrue(values.get(STATE).isEmpty());
        cleared();
    }

    @Test
    void waitsForTheChunksOfTheRoom() {
        var loaded = new boolean[1];
        var ground = game.services().ground();
        ground.setSource(new GroundReader.Source() {
            @Override public boolean available() { return true; }
            @Override public GroundReader.Section read(int x, int y, int z, byte[] into) {
                return loaded[0] || x != 1 ? GroundReader.Section.EMPTY : GroundReader.Section.UNLOADED;
            }
        });
        scan(walls());
        ground.tick();
        scan(walls());
        assertEquals("reading", values.get(STATE).orElseThrow());
        loaded[0] = true;
        for (int i = 0; i < 20; i++) ground.tick();
        scan(walls());
        assertEquals("plan", values.get(STATE).orElseThrow());
        tab("✔");
        assertFalse(ground.reading());
    }
}
