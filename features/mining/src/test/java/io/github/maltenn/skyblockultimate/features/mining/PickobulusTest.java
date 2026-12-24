package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.Pickobulus.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class PickobulusTest {
    private static final String USED = "You used your Pickobulus Pickaxe Ability!";
    private static final String NONE = "Your Pickobulus didn't destroy any blocks!";
    private static final String RESULT = "Your Pickobulus destroyed 38 blocks!";
    private static final String TOOL = "Ability: Pickobulus  RIGHT CLICK";
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private ValuePublisher<SkyblockItem> held;
    private long now;
    private boolean available = true;
    private int rays, reads;
    private List<TargetBlock> snapshot;
    private TargetBlock aim = new TargetBlock("minecraft:stone", new Vec3(1, 2, 3));

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                        .filter(f -> f.id().value().equals("mining.pickobulus")).toList()));
        values = game.session().values();
        settings = game.kernel().settings();
        game.services().setVisibleBlocks(new VisibleBlocks() {
            public boolean available() { return available; }
            public Optional<TargetBlock> aimed(double raise, int reach) {
                assertEquals(.53625, raise);
                assertEquals(20, reach);
                rays++;
                return Optional.ofNullable(aim);
            }
            public Optional<BlockCube> cube(Vec3 corner, int low, int high) {
                assertEquals(aim.position(), corner);
                assertEquals(3, low);
                assertEquals(2, high);
                reads++;
                if (snapshot != null) return Optional.of(new BlockCube(corner, snapshot));
                var visible = IntStream.range(0, 24 + reads).mapToObj(i -> new TargetBlock(
                        i == 0 ? "minecraft:bedrock" : "minecraft:stone", corner.add(i % 5, i / 5, 0))).toList();
                return Optional.of(new BlockCube(corner, visible));
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        enter("mini12B", "mining_3");
        held = values.publish(SkyblockValues.HELD_ITEM);
    }

    private void enter(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 " + server.replace("mini", "m")), GameText.of("⏣ Royal Mines"))));
    }

    private void hold(String line) {
        held.set(new SkyblockItem("DRILL", Optional.empty(), "Drill", List.of(line), 1, Optional.empty(),
                "DRILL", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()));
        game.ticks(2);
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private List<Shape.Outline> shapes() {
        return game.services().worldShapes().shapes().stream().map(s -> {
            var outline = assertInstanceOf(Shape.Outline.class, s);
            assertFalse(outline.throughWalls());
            assertFalse(outline.filled());
            return outline;
        }).toList();
    }

    private void empty() {
        assertTrue(shapes().isEmpty());
        for (var key : List.of(CARD, BLOCKS, READY, TOP)) assertTrue(values.get(key).isEmpty());
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    @Test
    void gatesReadsAndCachesAim() {
        game.ticks(5);
        hold("Pickobulus");
        hold("Ability: Mining Speed Boost  RIGHT CLICK");
        assertEquals(0, rays);
        var target = aim;
        aim = null;
        hold(TOOL);
        empty();
        assertEquals(0, reads);
        aim = target;
        game.ticks(30);
        assertEquals(1, reads);
        assertEquals(24L, values.get(BLOCKS).orElseThrow());
        var card = values.get(CARD).orElseThrow();
        assertEquals(24, card.blocks());
        assertEquals(List.of(new PickobulusModel.Material("Hard Stone", 24)), card.materials());
        assertEquals("Hard Stone", values.get(TOP).orElseThrow());
        assertTrue(values.get(READY).orElseThrow());
        assertEquals(24, shapes().size());
        settings.set(MAX_BOXES, 20L);
        assertEquals(20, shapes().size());
        for (int i = 1; i <= 20; i++) {
            Vec3 p = target.position().add(i % 5, i / 5, 0);
            assertEquals(new Box(p, p.add(1, 1, 1)).grow(-.01), shapes().get(i - 1).box());
        }
        aim = new TargetBlock("minecraft:stone", new Vec3(2, 2, 3));
        game.ticks(1);
        assertEquals(2, reads);
        available = false;
        game.ticks(1);
        empty();
        available = true;
        game.ticks(2);
        assertFalse(shapes().isEmpty());
        settings.set(Setting.toggle("mining.pickobulus.enabled", true), false);
        game.kernel().features().refresh();
        empty();
    }

    @Test
    void identicalVisibleFacesGiveIdenticalValuesAndCardAcrossScans() {
        // VisibleCubeTest verifies this same snapshot contract for buried and occluded ore.
        snapshot = List.of(aim, new TargetBlock("minecraft:stone", aim.position().add(1, 0, 0)));
        hold(TOOL);
        chat(USED);
        chat(RESULT);
        var expected = new PickobulusCard(2, List.of(new PickobulusModel.Material("Hard Stone", 2)),
                null, 0, 0, new PickobulusCard.Pair(2, 38));
        for (var target : snapshot) {
            aim = target;
            game.ticks(2);
            assertEquals(expected, values.get(CARD).orElseThrow());
            assertEquals(2L, values.get(BLOCKS).orElseThrow());
            assertEquals("Hard Stone", values.get(TOP).orElseThrow());
            assertTrue(values.get(READY).orElseThrow());
            assertEquals(2L, values.get(LAST_PREDICTED).orElseThrow());
            assertEquals(38L, values.get(LAST_ACTUAL).orElseThrow());
        }
        assertEquals(2, reads);
    }

    @Test
    void headersAndScopes() {
        for (String prefix : List.of("", "⦾ ", "\uE002 ", "⦾")) {
            for (String click : List.of("", " RIGHT CLICK", "  LEFT CLICK", " SNEAK LEFT CLICK", "  SNEAK RIGHT CLICK")) {
                hold(prefix + "Ability: Pickobulus" + click);
                assertTrue(values.get(CARD).isPresent());
            }
        }
        for (String mode : List.of("mining_1", "mining_2", "mineshaft", "crystal_hollows")) {
            enter("mini13A", mode);
            hold(TOOL);
            assertTrue(values.get(CARD).isPresent());
        }
        enter("mini14B", "hub");
        empty();
    }

    @Test
    void fastTargetChangesNeverPublishThePreviousTarget() {
        hold(TOOL);
        aim = new TargetBlock("minecraft:stone", new Vec3(3, 2, 3));
        game.ticks(1);
        assertEquals(2, reads);
        aim = new TargetBlock("minecraft:stone", new Vec3(4, 2, 3));
        game.ticks(1);
        empty();
        assertEquals(2, reads);
        game.ticks(1);
        assertEquals(3, reads);
        assertEquals(26L, values.get(BLOCKS).orElseThrow());
    }

    @Test
    void cooldownAndSettings() {
        hold(TOOL);
        var ability = values.publish(PickaxeAbility.ABILITY);
        var left = values.publish(PickaxeAbility.LEFT);
        ability.set("Other");
        left.set(9L);
        game.ticks(1);
        assertTrue(values.get(READY).orElseThrow());
        ability.set("Pickobulus");
        game.ticks(1);
        assertFalse(values.get(READY).orElseThrow());
        assertEquals(102, shapes().getFirst().argb() >>> 24);
        assertEquals(9, values.get(CARD).orElseThrow().seconds());
        settings.set(ON_COOLDOWN, "hide");
        empty();
        settings.set(ON_COOLDOWN, "show");
        assertEquals(204, shapes().getFirst().argb() >>> 24);
        settings.set(MATERIALS, false);
        assertTrue(values.get(CARD).orElseThrow().materials().isEmpty());
        settings.set(OUTLINE, false);
        assertTrue(shapes().isEmpty());
        settings.set(HUD, false);
        empty();
        assertEquals(1, reads);
    }

    @Test
    void pairsOnlyRecentPreviewedThrowsOnSameServer() {
        chat(USED);
        hold(TOOL);
        chat(RESULT);
        assertTrue(values.get(LAST_ACTUAL).isEmpty());
        chat(USED);
        aim = new TargetBlock("minecraft:stone", new Vec3(4, 2, 3));
        game.ticks(2);
        chat(RESULT);
        assertEquals(24L, values.get(LAST_PREDICTED).orElseThrow());
        assertEquals(38L, values.get(LAST_ACTUAL).orElseThrow());
        chat(USED);
        chat("Player: " + NONE);
        assertEquals(38L, values.get(LAST_ACTUAL).orElseThrow());
        chat(NONE);
        assertEquals(new PickobulusCard.Pair(25, 0), values.get(CARD).orElseThrow().last());
        chat(USED);
        now += 6000;
        chat(RESULT);
        assertEquals(0L, values.get(LAST_ACTUAL).orElseThrow());
        held.clear();
        empty();
        assertEquals(25L, values.get(LAST_PREDICTED).orElseThrow());
        enter("mini13A", "mining_3");
        assertTrue(values.get(LAST_ACTUAL).isEmpty());
        assertTrue(values.get(LAST_PREDICTED).isEmpty());
    }
}
