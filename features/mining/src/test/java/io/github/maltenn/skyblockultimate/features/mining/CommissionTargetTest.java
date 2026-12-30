package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.CommissionTargetsTest.mob;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlock;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

class CommissionTargetTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness harness;
    private Values values;
    private Settings settings;
    private final List<Map<String, Object>> changed = new ArrayList<>();
    private final List<Map<String, Object>> near = new ArrayList<>();
    private final Mob goblin = mob(1, "Goblin", false, false, true);

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        harness.kernel().settings().set(CommissionTarget.MARK, "name");
        values = harness.session().values();
        settings = harness.kernel().services().get(Settings.class);
        harness.services().triggers().listen(Id.of("mining.commission_target_changed"), changed::add);
        harness.services().triggers().listen(Id.of("mining.commission_target_near"), near::add);
        location("mini12B", MiningTab.DWARVEN_MINES);
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), harness.errors());
    }

    private void location(String server, String island) {
        harness.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
    }

    private void tab(String... lines) {
        var entries = new ArrayList<>(List.of("               Info", "Area: Dwarven Mines", "Commissions:"));
        for (String line : lines) {
            entries.add(" " + line);
        }
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries.stream().map(GameText::of).toList()));
    }

    private void read(Mob... mobs) {
        harness.kernel().events().post(new MobsUpdated(List.of(mobs), "self"));
    }

    private List<Shape> shapes() {
        return harness.services().worldShapes().shapes();
    }

    private void assertCleared() {
        assertTrue(shapes().isEmpty());
        assertFalse(harness.session().mobs().wanted());
        assertTrue(values.get(CommissionTarget.TARGET).isEmpty());
        assertTrue(values.get(CommissionTarget.KIND).isEmpty());
        assertTrue(values.get(CommissionTarget.TARGETS).isEmpty());
        assertTrue(values.get(CommissionTarget.UNKNOWN).isEmpty());
        assertTrue(values.get(CommissionTarget.NEAR).isEmpty());
    }

    @Test
    void cardAndTriggersFollowWidgetIncludingPartialCompletion() {
        tab("Mystery: 10%", "Goblin Slayer: 40%", "Yog Slayer: 0%", "Royal Mines Titanium: 10%");
        assertEquals("Goblin", values.get(CommissionTarget.TARGET).orElseThrow());
        assertEquals("mob", values.get(CommissionTarget.KIND).orElseThrow());
        assertEquals(1L, values.get(CommissionTarget.UNKNOWN).orElseThrow());
        assertEquals("Mystery: unknown\nGoblin Slayer: Goblin\nYog Slayer: Yog\nRoyal Mines Titanium: Titanium (Royal Mines)",
                values.get(CommissionTarget.TARGETS).orElseThrow());
        assertTrue(harness.session().mobs().wanted());
        read(goblin, mob(2, "Yog", false, false, true));
        assertTrue(MiningTest.plain(MiningHud.content(values)).contains("Target Goblin · 2 near"));
        tab("Goblin Slayer: 64%", "Yog Slayer: 1%");
        assertEquals(List.of(Map.of("target", "Goblin", "kind", "mob", "commission", "Goblin Slayer")), changed);
        assertEquals("Goblin Slayer 64%", ((Shape.Label) shapes().get(1)).text());
        tab("Goblin Slayer: DONE", "Yog Slayer: 1%");
        assertEquals(2, shapes().size());
        assertEquals("Yog Slayer 1%", ((Shape.Label) shapes().get(1)).text());
        assertEquals(1L, values.get(CommissionTarget.NEAR).orElseThrow());
        assertEquals("Yog", changed.getLast().get("target"));
        tab("Yog Slayer: DONE", "Royal Mines Titanium: 10%");
        assertFalse(harness.session().mobs().wanted());
        assertTrue(shapes().isEmpty());
        assertEquals("block", values.get(CommissionTarget.KIND).orElseThrow());
        assertTrue(MiningTest.plain(MiningHud.content(values)).contains("Target Titanium (Royal Mines)"));
        tab("Royal Mines Titanium: 100%");
        assertCleared();
    }

    @Test
    void capsNearestVisibleMatchesAndHonoursSettings() {
        tab("Goblin Slayer: 40%");
        settings.set(CommissionTarget.COLOR, "invalid");
        List<Mob> mobs = new ArrayList<>(List.of(mob(0, "Golden Goblin", true, false, true),
                mob(0, "Goblin", true, true, true), mob(0, "Goblin", false, false, false),
                mob(0, "Zombie", false, false, true)));
        for (int i = 1; i <= 35; i++) {
            mobs.add(mob(i, "Goblin", false, false, true));
        }
        read(mobs.toArray(Mob[]::new));
        assertEquals(30L, values.get(CommissionTarget.NEAR).orElseThrow());
        var boxes = shapes().stream().filter(Shape.Outline.class::isInstance).map(Shape.Outline.class::cast).toList();
        var labels = shapes().stream().filter(Shape.Label.class::isInstance).map(Shape.Label.class::cast).toList();
        assertEquals(30, boxes.size());
        assertEquals(10, labels.size());
        assertEquals(30, boxes.getLast().box().center().x());
        assertEquals(10, labels.getLast().position().x());
        assertTrue(boxes.stream().allMatch(b -> !b.throughWalls() && b.argb() == 0xFFFFD54F));
        assertTrue(labels.stream().allMatch(l -> !l.throughWalls() && l.text().equals("Goblin Slayer 40%")));
        settings.set(CommissionTarget.MARK, "outline");
        settings.set(CommissionTarget.COLOR, "FF123456");
        assertEquals(30, shapes().size());
        assertEquals(0xFF123456, ((Shape.Outline) shapes().getFirst()).argb());
        settings.set(CommissionTarget.HIGHLIGHT, false);
        read(goblin);
        assertTrue(shapes().isEmpty());
        assertFalse(harness.session().mobs().wanted());
        assertEquals(0L, values.get(CommissionTarget.NEAR).orElseThrow());
        settings.set(CommissionTarget.HIGHLIGHT, true);
        read(goblin);
        assertEquals(1, shapes().size());
        tab("Goblin Slayer: DONE");
        assertCleared();
    }

    @Test
    void nearEdgesShareCooldownWithOptionalPing() {
        tab("Golden Goblin Slayer: 1%");
        Mob golden = mob(2, "Golden Goblin", true, false, true);
        read(goblin, golden);
        assertEquals(List.of(Map.of("target", "Golden Goblin", "count", 1L)), near);
        assertTrue(harness.alerts().isEmpty());
        settings.set(CommissionTarget.NEAR_SOUND, true);
        now = now.plusSeconds(29);
        read();
        read(golden);
        now = now.plusSeconds(1);
        read(golden);
        assertEquals(1, near.size());
        read();
        read(golden);
        assertEquals(2, near.size());
        assertEquals(List.of("sound PING"), harness.alerts());
    }

    @Test
    void transfersAndProfileChangesForgetEvenIdenticalWidgetLines() {
        harness.accept(new Facts.Chat(GameText.of("You are playing on profile: Banana"), false));
        tab("Goblin Slayer: 40%");
        read(goblin);
        location("mini13B", MiningTab.DWARVEN_MINES);
        assertCleared();
        tab("Goblin Slayer: 40%");
        read(goblin);
        assertEquals(2, shapes().size());
        harness.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        assertCleared();
        tab("Goblin Slayer: 40%");
        read(goblin);
        assertEquals(2, shapes().size());
        location("mini13B", MiningTab.MINESHAFT);
        assertCleared();
        tab("Goblin Slayer: 40%");
        read(goblin);
        assertEquals(2, shapes().size());
        location("mini14B", "hub");
        assertCleared();
    }

    @Test
    void titaniumInSightIsMarkedWhereItCounts() {
        var seen = new ArrayList<VisibleBlock>();
        for (int i = 0; i < 20; i++) seen.add(new VisibleBlock("minecraft:polished_diorite", new Vec3(i, 60, 0), 0, 0));
        var asked = new ArrayList<Set<String>>();
        harness.services().setVisibleBlocks(new VisibleBlocks() {
            @Override public boolean available() { return true; }
            @Override public List<VisibleBlock> near(Set<String> ids, int radius) {
                asked.add(ids);
                return seen.stream().filter(b -> ids.contains(b.block())).toList();
            }
        });
        var area = values.publish(SkyblockValues.AREA);
        area.set("Lava Springs");
        values.publish(SkyblockValues.HELD_ITEM).set(SpeedReadingTest.drill(9, 0));
        tab("Royal Mines Titanium: 10%", "Glacite Collector: 5%");
        harness.ticks(20);
        assertTrue(shapes().isEmpty());
        assertTrue(asked.isEmpty(), "nothing to look for in another area");
        area.set("Royal Mines");
        harness.ticks(20);
        assertEquals(Set.of("minecraft:polished_diorite"), asked.getLast());
        assertEquals(CommissionTarget.MAX_BLOCKS, shapes().size());
        assertTrue(shapes().stream().noneMatch(s -> ((Shape.Outline) s).throughWalls()));
        settings.set(CommissionTarget.BLOCKS, "all");
        assertEquals(Set.of("minecraft:polished_diorite", "minecraft:packed_ice"), asked.getLast());
        settings.set(CommissionTarget.BLOCKS, "none");
        assertTrue(shapes().isEmpty());
        settings.set(CommissionTarget.BLOCKS, "titanium");
        assertFalse(shapes().isEmpty());
        tab("Royal Mines Titanium: DONE");
        assertTrue(shapes().isEmpty());
    }

    @Test
    void noWaypointLookShowsAMobThroughWalls() {
        tab("Goblin Slayer: 25%");
        read(goblin);
        var marks = harness.services().worldShapes().tagged().stream()
                .filter(group -> group.shapes().stream().anyMatch(Shape.Outline.class::isInstance)).toList();
        assertEquals(1, marks.size());
        assertTrue(marks.getFirst().living());
    }
}
