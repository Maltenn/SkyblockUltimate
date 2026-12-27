package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraDanger.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class KuudraDangerTest {
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
    private static final ValueKey<Long> REPEATS = ValueKey.of("sbu.alert.line_count", Long.class);
    private static final String GREEN = "minecraft:green_terracotta", RED = "minecraft:red_terracotta";
    private final Set<String> watched = new HashSet<>();
    private final List<Map<String, Object>> fired = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now;

    @BeforeEach
    void setup(@TempDir Path dir) {
        var module = new GeneratedModule().modules().getFirst();
        var ids = Set.of("combat.kuudra_danger", "combat.kuudra_supplies", "combat.kuudra_health");
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> ids.contains(f.id().value())).toList());
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochMilli(now), only);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(Id.of("combat.kuudra_danger"), fired::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("kuudra");
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void scan(SeenEntity... rows) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(rows)));
    }

    private void source() {
        game.services().setBlockChanges(new BlockChanges() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) {
                watched.addAll(ids);
                return watched::clear;
            }
        });
        scan();
        assertEquals(DangerFloor.IDS, watched);
        assertEquals(SupplyRun.PILE_BLOCKS, game.session().mobs().watchedBlocks());
    }

    private void change(String from, String to) {
        game.kernel().events().post(new BlockChanged(from, to, new Vec3(-1, 63, 0), now));
    }

    private List<Shape> shapes() {
        return List.copyOf(game.services().worldShapes().shapes());
    }

    @Test
    void immediateChangesWarnOncePerRiseAndClear() {
        source();
        change("stone", GREEN);
        assertEquals(List.of("title Floor cracks 1/6", "sound WARNING"), game.alerts());
        assertEquals(1L, values.get(LEVEL).orElseThrow());
        assertEquals(1L, values.get(TILE_COUNT).orElseThrow());
        assertEquals(List.of(new Shape.Outline(new Box(new Vec3(-1, 64, 0), new Vec3(0, 64.05, 1)),
                0xFFFFCD65, false, false)), shapes());
        now = 100;
        change(GREEN, RED);
        now = 1099;
        scan();
        assertEquals(List.of("title Floor cracks 1/6", "sound WARNING", "title Move! Floor 6/6", "sound WARNING"),
                game.alerts());
        assertEquals(2, fired.size());
        assertEquals(Map.of("kind", "floor", "level", 6L, "distance", -1.0, "phase", "arrival"), fired.getLast());
        assertTrue(content(values).toString().contains("Cracks 6/6"));
        assertEquals(0xFFFF687A, ((Shape.Outline) shapes().getFirst()).argb());
        settings.set(COLOR_HIGH, "123456");
        assertEquals(0xFF123456, ((Shape.Outline) shapes().getFirst()).argb());
        settings.set(TILES, false);
        assertTrue(shapes().isEmpty());
        change(RED, "stone");
        assertEquals(0L, values.get(LEVEL).orElseThrow());
        assertTrue(content(values).toString().contains("Safe"));
        settings.set(MIN_LEVEL, 2L);
        change("stone", GREEN);
        assertEquals(2, fired.size());
        settings.set(SOUND, false);
        settings.set(MIN_LEVEL, 1L);
        assertEquals(3, fired.size());
        assertEquals(2, Collections.frequency(game.alerts(), "sound WARNING"));
    }

    @Test
    void sustainedFloorRepeatsTitleOnlyAndArrivalClearsRun() {
        source();
        change("stone", RED);
        game.ticks(20);
        now = 999;
        scan();
        assertEquals(1, Collections.frequency(game.alerts(), "title Move! Floor 6/6"));
        now = 1000;
        scan();
        assertEquals(2, Collections.frequency(game.alerts(), "title Move! Floor 6/6"));
        assertEquals(1, Collections.frequency(game.alerts(), "sound WARNING"));
        assertEquals(1, fired.size());
        chat("KUUDRA DOWN!");
        chat("[NPC] Elle: " + KuudraPrePatterns.START.examples().getFirst());
        assertEquals("arrival", values.get(KuudraSupplies.PHASE).orElseThrow());
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(LEVEL).isEmpty());
        scan();
        assertEquals(0L, values.get(LEVEL).orElseThrow());
        change("stone", RED);
        assertEquals(2, fired.size());
    }

    @Test
    void fallbackRequiresOptInAndReplacesScan() {
        scan();
        assertTrue(content(values).toString().contains("Cannot read the floor right now"));
        assertEquals(false, values.get(FLOOR_AVAILABLE).orElseThrow());
        assertTrue(values.get(LEVEL).isEmpty());
        settings.set(FLOOR_SCAN, true);
        assertTrue(game.session().mobs().watchedBlocks().containsAll(DangerFloor.IDS));
        scan(new SeenEntity(1, SeenEntity.BLOCK, RED, 0, 63, 0, 0, 0));
        assertEquals(6L, values.get(LEVEL).orElseThrow());
        assertFalse(content(values).toString().contains("Cannot read the floor right now"));
        scan();
        assertEquals(0L, values.get(LEVEL).orElseThrow());
        settings.set(FLOOR_SCAN, false);
        assertEquals(SupplyRun.PILE_BLOCKS, game.session().mobs().watchedBlocks());
        assertTrue(values.get(LEVEL).isEmpty());
        settings.set(HUD, false);
        assertEquals(Element.EMPTY, content(values));
    }

    @Test
    void dropshipNeedsThreeContinuousSecondsAwayAndOnlyVisibleBodiesAreDrawn() {
        var tag = new SeenEntity(1, SeenEntity.NAME_TAG, "[Lv100] Dropship 10k\u2764", 3, 76, 4, 0, 0);
        var body = new SeenEntity(2, SeenEntity.MOB, null, 3, 72, 4, 2, 3);
        scan(tag, body);
        scan(tag, body);
        assertEquals("Dropship overhead", values.get(LINE).orElseThrow());
        assertEquals(1L, values.get(REPEATS).orElseThrow());
        assertEquals(5.0, values.get(DROPSHIP_DISTANCE).orElseThrow());
        assertEquals(List.of(new Shape.Outline(Box.around(new Vec3(3, 72, 4), 2, 3).grow(.1),
                0xFFFF9E64, false, false), new Shape.Label(new Vec3(3, 75.5, 4), "Dropship · 5 m",
                0xFFFF9E64, false, false)), shapes());
        scan();
        now = 2999;
        scan(tag);
        assertTrue(shapes().isEmpty());
        assertEquals(1, fired.size());
        scan();
        now += 3000;
        scan(tag, body);
        assertEquals(2L, values.get(REPEATS).orElseThrow());
        assertEquals(2, Collections.frequency(game.alerts(), "sound WARNING"));
        assertEquals(Map.of("kind", "dropship", "level", 0L, "distance", 5.0, "phase", "arrival"), fired.getLast());
        settings.set(DROPSHIP_RANGE, 4L);
        assertTrue(values.get(DROPSHIP_DISTANCE).isEmpty());
        assertTrue(shapes().isEmpty());
    }

    private void boss(double x) {
        scan(new SeenEntity(3, SeenEntity.BODY, KuudraBody.TYPE, x, 64, 0, 10, 10, null, 1L, 100d, 100d));
    }

    @Test
    void bossUsesHealthWatchAndPhaseAndRearmsTwoBlocksBeyondRange() {
        settings.set(KuudraHealth.BOX, false);
        settings.set(KuudraHealth.LABEL, false);
        boss(11);
        assertTrue(fired.isEmpty());
        assertTrue(values.get(BOSS_GAP).isEmpty());
        chat("[NPC] Elle: The supplies are in the lava!");
        boss(11);
        assertTrue(fired.isEmpty());
        chat("Alex recovered one of Elle's supplies! (6/6)");
        boss(11);
        assertEquals("Kuudra close", values.get(LINE).orElseThrow());
        assertEquals(6.0, values.get(BOSS_GAP).orElseThrow());
        assertTrue(shapes().isEmpty());
        boss(12.9);
        boss(10);
        assertEquals(1, fired.size());
        boss(13);
        chat("[NPC] Elle: The ballista is ready!");
        boss(10);
        boss(15);
        chat("[NPC] Elle: Follow me to the lair!");
        boss(9);
        assertEquals(List.of("build", "fuel", "boss"), fired.stream().map(e -> e.get("phase")).toList());
        assertEquals(Map.of("kind", "kuudra", "phase", "boss", "level", 0L, "distance", 4.0), fired.getLast());
        settings.set(Setting.toggle("combat.kuudra_health.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(BOSS_GAP).isEmpty());
        assertTrue(content(values).toString().contains("Turn on Kuudra health"));
        assertTrue(game.session().mobs().watchedBodies().isEmpty());
    }

    @Test
    void doneClearsAndIgnoresFurtherChanges() {
        source();
        change("stone", RED);
        chat("[NPC] Elle: You defeated Kuudra!");
        assertEquals("done", values.get(KuudraSupplies.PHASE).orElseThrow());
        change(RED, GREEN);
        scan();
        cleared();
    }

    @Test
    void islandAndFeatureExitReleaseEverything() {
        source();
        change("stone", RED);
        location("hub");
        cleared();
        assertTrue(watched.isEmpty());
        location("kuudra");
        scan();
        assertEquals(0L, values.get(LEVEL).orElseThrow());
        change("stone", RED);
        assertEquals(2, fired.size());
        settings.set(FLOOR_SCAN, true);
        settings.set(Setting.toggle("combat.kuudra_danger.enabled", true), false);
        game.kernel().features().refresh();
        cleared();
        assertTrue(watched.isEmpty());
        // Somebody else reads the run from the next tick on.
        game.ticks(1);
        assertEquals(SupplyRun.PILE_BLOCKS, game.session().mobs().watchedBlocks());
    }

    private void cleared() {
        assertTrue(shapes().isEmpty());
        assertEquals(Element.EMPTY, content(values));
        for (var key : List.of(LEVEL, TILE_COUNT, DROPSHIP_DISTANCE, BOSS_GAP, FLOOR_AVAILABLE)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
    }
}
