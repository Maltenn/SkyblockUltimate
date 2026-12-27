package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.ThrowingAxe.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ThrowingAxeTest {
    private final AxeSightTest world = new AxeSightTest();
    private final SkyblockItem axe = AxeTreesTest.item("TREECAPITATOR_AXE");
    private final Vec3 log = new Vec3(0, 1, 10);
    private final Vec3 feet = new Vec3(.5, 0, .5);
    private final String profile = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b1";
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> held;
    private Settings settings;
    private long now;
    private int watches;
    private Look look = new Look(0, 0);
    private Vec3 position = feet;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                        .filter(f -> Set.of("foraging.throwing_axe", "foraging.sweep", "foraging.clean_trees").contains(f.id().value())).toList()));
        values = game.session().values();
        settings = game.kernel().settings();
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.ofNullable(position); }
            public Optional<Look> look() { return Optional.ofNullable(look); }
        });
        game.services().setVisibleBlocks(world);
        game.services().setParticles(new Particles() {
            public boolean available() { return true; }
            public boolean sentAvailable() { return true; }
            public Subscription watch(Set<String> ids) { return () -> {}; }
            public Subscription watchSent(Set<String> ids) {
                assertEquals(Set.of("minecraft:wax_on"), ids);
                watches++;
                return () -> watches--;
            }
        });
        game.services().setBlockChanges(new BlockChanges() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) {
                assertTrue(ids.contains(AxeSightTest.FIG));
                watches++;
                return () -> watches--;
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        enter("mini1", "foraging_2");
        held = values.publish(SkyblockValues.HELD_ITEM);
        world.visible.put(new Vec3(0, 1, 4), "minecraft:oak_leaves");
        for (int i = 0; i < 9; i++) world.visible.put(log.add(i % 3 - 1, i / 3, 0), AxeSightTest.FIG);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void enter(String server, String island) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 " + server.replace("mini", "m")), GameText.of("⏣ Galatea"))));
    }

    private void lines(String... lines) {
        for (String line : lines) game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void aim() {
        held.set(axe);
        game.accept(new Facts.TabList(GameText.of(""), GameText.of(""),
                List.of(GameText.of("Info"), GameText.of("Stats:"), GameText.of(" Sweep: ∮100"))));
        game.ticks(2);
    }

    private List<Shape.Outline> boxes() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Outline.class::isInstance)
                .map(Shape.Outline.class::cast).toList();
    }

    private void empty() {
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertTrue(values.get(TREE).isEmpty());
        assertTrue(values.get(MARKED).isEmpty());
        assertTrue(values.get(READY).isEmpty());
    }

    /** The Sweep card is another feature: the size of the cut is known without it. */
    @Test void theCutIsKnownWithTheSweepCardOff() {
        settings.set(Setting.toggle("foraging.sweep.enabled", true), false);
        game.kernel().features().refresh();
        aim();
        assertEquals(6L, values.get(MARKED).orElseThrow());
        var label = assertInstanceOf(Shape.Label.class, game.services().worldShapes().shapes().getLast());
        assertEquals("About 6 logs", label.text());
        assertTrue(values.get(SweepStats.SWEEP).isEmpty());
    }

    @Test void predictionAndBudget() {
        held.set(AxeTreesTest.item("OTHER"));
        game.ticks(30);
        assertEquals(0, world.reads);
        assertEquals(0, watches);
        aim();
        assertEquals(2, watches);
        assertEquals("fig", values.get(TREE).orElseThrow());
        assertEquals(10., values.get(DISTANCE).orElseThrow());
        assertEquals(6L, values.get(MARKED).orElseThrow());
        assertEquals(6, boxes().stream().filter(b -> b.argb() == 0xCC5AC8FA).count());
        assertTrue(boxes().stream().noneMatch(b -> b.filled() || b.throughWalls()));
        var label = assertInstanceOf(Shape.Label.class, game.services().worldShapes().shapes().getLast());
        assertFalse(label.throughWalls());
        assertEquals("About 6 logs", label.text());
        int reads = world.reads;
        assertTrue(reads > 0 && reads <= 8);
        look = new Look(.2f, 0);
        game.ticks(18);
        assertEquals(reads, world.reads);
        game.ticks(1);
        assertEquals(2 * reads, world.reads);
        position = feet.add(.2, 0, 0);
        game.ticks(1);
        assertEquals(2 * reads, world.reads);
        game.ticks(1);
        assertEquals(3 * reads, world.reads);
        look = new Look(1, 0);
        game.ticks(2);
        assertEquals(4 * reads, world.reads);
        look = null;
        game.ticks(1);
        empty();
    }

    @Test void scopeAndNear() {
        world.visible.put(new Vec3(0, 1, 3), AxeSightTest.FIG);
        aim();
        empty();
        settings.set(MIN_DISTANCE, 0L);
        assertFalse(boxes().isEmpty());
        enter("mini2", "foraging_1");
        game.ticks(3);
        empty();
        enter("mini3", "hub");
        int reads = world.reads;
        game.ticks(30);
        assertEquals(reads, world.reads);
        assertEquals(0, watches);
        empty();
    }

    @Test void aSwingCutsTheWholeAmount() {
        world.visible.put(new Vec3(0, 1, 3), AxeSightTest.FIG);
        for (int i = 0; i < 20; i++) world.visible.put(new Vec3(i % 3 - 1, i / 3, 4), AxeSightTest.FIG);
        aim();
        empty();
        settings.set(SWING, true);
        game.ticks(2);
        assertEquals(12L, values.get(MARKED).orElseThrow());
        var label = assertInstanceOf(Shape.Label.class, game.services().worldShapes().shapes().getLast());
        assertEquals("About 12 logs", label.text());
        // A throw this close is no throw to learn from.
        use();
        particle();
        assertEquals(0L, values.get(THROWS_SESSION).orElseThrow());
        // An axe that cannot be thrown has only its swings.
        held.set(AxeTreesTest.item("SWEET_AXE"));
        game.ticks(2);
        assertEquals(12L, values.get(MARKED).orElseThrow());
        world.visible.keySet().removeIf(p -> p.z() < 5);
        game.ticks(20);
        empty();
    }

    @Test void swingsInTheHubForest() {
        settings.set(SWING, true);
        world.visible.put(new Vec3(0, 1, 3), "minecraft:oak_log");
        enter("mini3", "hub");
        aim();
        assertEquals("park", values.get(TREE).orElseThrow());
    }

    @Test void cooldown() {
        aim();
        var timers = values.publish(AbilityCooldowns.COOLDOWNS);
        timers.set(new AbilityCooldowns(List.of(new AbilityCooldowns.Entry("Throwing Axe", axe.id(), 0, 900))));
        assertEquals(false, values.get(READY).orElseThrow());
        assertEquals(0x555AC8FA, boxes().getFirst().argb());
        settings.set(ON_COOLDOWN, "show");
        assertEquals(0xCC5AC8FA, boxes().getFirst().argb());
        settings.set(ON_COOLDOWN, "hide");
        empty();
        now = 901;
        game.ticks(1);
        assertEquals(true, values.get(READY).orElseThrow());
    }

    private void use() {
        game.kernel().events().post(new ItemUsed(axe, feet.add(0, 1.62, 0), new Vec3(0, 0, 1), now));
    }

    private void particle() {
        game.kernel().events().post(new ParticleSent("minecraft:wax_on", new Vec3(.5, 1.62, 1.7),
                new Vec3(0, 0, 0), 2, 1f, false, now));
    }

    private void result() {
        lines("Sweep Details: 100∮ Sweep", "  Fig Tree Toughness: 7 12.8 Logs",
                "  Axe throw: -50% Sweep 7.2 Logs", "done");
        game.ticks(2);
    }

    @Test void trackingAndLearning() {
        var events = new ArrayList<Map<String, Object>>();
        for (String name : List.of("thrown", "result")) {
            game.services().triggers().listen(Id.of("foraging.throwing_axe_" + name), events::add);
        }
        lines(profile + "6");
        aim();
        use();
        look = new Look(90, 0);
        game.ticks(2);
        assertTrue(values.get(CleanTrees.ACTIVE).orElseThrow());
        assertTrue(settings.get(CleanTrees.AXE_TRAIL));
        particle();
        assertEquals(6, boxes().size());
        assertTrue(boxes().stream().allMatch(b -> b.argb() == 0xCC9B7BFF && !b.filled()));
        assertEquals(1L, values.get(THROWS_SESSION).orElseThrow());
        assertEquals(Set.of("tree", "predicted", "distance", "overlap"), events.getFirst().keySet());
        look = new Look(0, 0);
        game.ticks(2);
        assertEquals(6L, values.get(OVERLAP_COUNT).orElseThrow());
        assertTrue(boxes().stream().allMatch(b -> b.argb() == 0xCCF25155 && b.filled()));
        settings.set(OVERLAP, false);
        assertEquals(6, boxes().size());
        assertEquals(0xCC9B7BFF, boxes().getFirst().argb());
        var broken = log.add(1, 0, 0);
        world.visible.remove(broken);
        game.kernel().events().post(new BlockChanged(AxeSightTest.FIG, "minecraft:air", broken, now));
        assertEquals(5, boxes().stream().filter(b -> b.argb() == 0xCC9B7BFF).count());
        result();
        assertEquals(7.2, values.get(LAST_ACTUAL).orElseThrow());
        assertEquals(.5625, values.get(FACTOR).orElseThrow());
        assertEquals(Set.of("tree", "predicted", "actual", "factor"), events.getLast().keySet());
        assertEquals(2, events.size());
        for (int i = 0; i < 2; i++) {
            now += 1500;
            use();
            result();
        }
        // The first throw was called 6 and gave 7.2, more than one log off.
        assertEquals(67L, values.get(ACCURACY).orElseThrow());
        lines(profile + "7");
        assertEquals(0L, values.get(THROWS_SESSION).orElseThrow());
        assertEquals(.5, values.get(FACTOR).orElseThrow());
        lines(profile + "6");
        assertEquals(.5625, values.get(FACTOR).orElseThrow());
    }

    @Test void clearing() {
        aim();
        use();
        held.clear();
        particle();
        empty();
        assertEquals(0, watches);
        assertEquals(0L, values.get(THROWS_SESSION).orElseThrow());
        aim();
        settings.set(THROWN, false);
        use();
        particle();
        assertEquals(0L, values.get(THROWS_SESSION).orElseThrow());
        settings.set(THROWN, true);
        use();
        particle();
        enter("mini2", "foraging_2");
        empty();
        game.ticks(2);
        assertEquals(0L, values.get(OVERLAP_COUNT).orElseThrow());
        settings.set(PREDICT, false);
        empty();
        assertEquals(0, watches);
        settings.set(PREDICT, true);
        game.ticks(2);
        settings.set(Setting.toggle("foraging.throwing_axe.enabled", true), false);
        game.kernel().features().refresh();
        empty();
        assertEquals(0, watches);
        assertTrue(values.get(FACTOR).isEmpty());
    }

    @Test void theResetCommandStartsTheCountAgain() {
        lines(profile + "6");
        for (int i = 0; i < 2; i++) {
            aim();
            use();
            particle();
            assertEquals(1L, values.get(THROWS_SESSION).orElseThrow());
            game.services().trackers().tracker(Id.of("foraging_throwing_axe")).resetSession();
            now += 10_000;
            game.ticks(2);
        }
    }
}
