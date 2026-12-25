package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.WandPreview.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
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

class WandPreviewTest {
    private static final String STONE = "minecraft:stone";
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> hand;
    private Vec3 target = new Vec3(1, 2, 3);
    private boolean available = true, usable = true, partial;
    private int reads, targets, lines;
    private BlockLine line;
    private String aimed = STONE;
    private int wall = 12;
    private final List<Integer> zaps = new ArrayList<>();
    private final List<Map<String, Object>> uses = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                        .filter(f -> f.id().value().equals("items.wand_preview")).toList()));
        values = game.session().values();
        settings = game.kernel().settings();
        game.kernel().services().get(Triggers.class).listen(USED, uses::add);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public boolean targetAvailable() { return true; }
            public Optional<Vec3> feet() { return Optional.empty(); }
            public Optional<TargetBlock> target() {
                targets++;
                return target == null ? Optional.empty() : Optional.of(new TargetBlock(aimed, target));
            }
        });
        game.services().setVisibleBlocks(new VisibleBlocks() {
            public boolean available() { return available; }
            public Optional<BlockLine> line(int max) {
                assertEquals(PLOT, max);
                lines++;
                return Optional.ofNullable(line);
            }
            public Optional<FacePlane> cluster(int max) {
                zaps.add(max);
                return Optional.of(new FacePlane(aimed, target, "up", IntStream.range(0, Math.min(max, wall))
                        .mapToObj(i -> target.add(i, 0, 0)).toList(), wall >= max));
            }
            public Optional<FacePlane> facePlane(int max) {
                assertEquals(241, max);
                reads++;
                if (!usable) return Optional.empty();
                return Optional.of(new FacePlane(STONE, target, "up", IntStream.range(0, 9)
                        .mapToObj(i -> target.add(i % 3, 1, i / 3)).toList(), partial));
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        enter("mini12B", "dynamic");
        hand = values.publish(SkyblockValues.HELD_ITEM);
    }

    private void enter(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
        // The server value comes from the scoreboard even when the island stays the same.
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 " + server.replace("mini", "m")))));
    }

    private void hold(String id) {
        hand.set(new SkyblockItem(id, Optional.empty(), "", List.of(), 1, Optional.empty(),
                "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()));
    }

    private void preview() {
        hold("BUILDERS_WAND");
        game.ticks(1);
        var marks = game.services().worldShapes().shapes();
        assertEquals(9, marks.stream().filter(Shape.Outline.class::isInstance).count());
        assertEquals(10, marks.size());
        assertEquals("9 blocks", assertInstanceOf(Shape.Label.class, marks.getLast()).text());
        assertEquals(9L, values.get(BLOCKS).orElseThrow());
        assertEquals(STONE, values.get(BLOCK).orElseThrow());
        assertTrue(values.get(PARTIAL).isEmpty());
    }

    private void empty() {
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        for (var key : List.of(BLOCKS, BLOCK, PARTIAL)) assertTrue(values.get(key).isEmpty());
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    @Test
    void idleWithoutWandOrOutsideScope() {
        hold("ASPECT_OF_THE_END");
        game.ticks(5);
        empty();
        enter("mini13B", "hub");
        hold("BUILDERS_WAND");
        game.ticks(5);
        empty();
        assertEquals(0, targets);
        assertEquals(0, reads);
    }

    private String zap(String block, int size) {
        aimed = block;
        wall = size;
        target = target.add(1, 0, 0);
        game.ticks(1);
        var marks = game.services().worldShapes().shapes();
        return marks.isEmpty() ? "" : marks.size() - 1 + ": " + ((Shape.Label) marks.getLast()).text();
    }

    @Test
    void zapperMarksWhatItTakes() {
        hold("BLOCK_ZAPPER");
        assertEquals("12: 12 blocks in view", zap(STONE, 12));
        assertEquals(12L, values.get(BLOCKS).orElseThrow());
        var box = (Shape.Outline) game.services().worldShapes().shapes().getFirst();
        assertEquals(target.add(-.01, -.01, -.01), box.box().min(), "around the block");
        assertEquals("1: 1 block in view", zap(STONE, 1));
        assertEquals("0: 164 blocks, the most", zap(STONE, 500));
        assertEquals(Set.of(MAX_ZAP), Set.copyOf(zaps));
        for (String refused : List.of("minecraft:chest", "minecraft:trapped_chest", "minecraft:wheat", "minecraft:dark_prismarine"))
            assertEquals("", zap(refused, 5));
        assertEquals("1: 1 block in view", zap("minecraft:red_terracotta", 5));
        settings.set(ZAPPER, false);
        assertEquals("", zap(STONE, 5));
        settings.set(ZAPPER, true);
        assertEquals("5: 5 blocks in view", zap(STONE, 5));
        hold("BUILDERS_WAND");
        aimed = STONE;
        preview();
    }

    @Test
    void refreshesEvenAnEmptyResultOnlyOnScheduleOrNewAim() {
        preview();
        game.ticks(REREAD_TICKS - 1);
        assertEquals(1, reads);
        usable = false;
        game.ticks(1);
        assertEquals(2, reads);
        empty();
        game.ticks(1);
        assertEquals(2, reads);
        usable = true;
        target = target.add(1, 0, 0);
        preview();
        assertEquals(3, reads);
        target = null;
        game.ticks(1);
        empty();
        assertEquals(3, reads);
    }

    @Test
    void gardenUseReportsOnlyPreviewFieldsAndSchedulesOneRefresh() {
        enter("mini13B", "garden");
        preview();
        game.kernel().events().post(new BlockUsed(STONE, target.add(1, 0, 0), 0));
        game.kernel().events().post(new BlockUsed(STONE, target, 1));
        assertEquals(List.of(Map.of("blocks", 9L, "block", STONE)), uses);
        assertEquals(1, reads);
        partial = true;
        game.ticks(1);
        assertEquals(2, reads);
        assertTrue(values.get(PARTIAL).orElseThrow());
        assertTrue(values.get(BLOCKS).isEmpty());
        assertEquals(STONE, values.get(BLOCK).orElseThrow());
        game.kernel().events().post(new BlockUsed(STONE, target, 2));
        assertEquals(Map.of("blocks", -1L, "block", STONE), uses.getLast());
        settings.set(COUNT, false);
        empty();
        game.kernel().events().post(new BlockUsed(STONE, target, 3));
        assertEquals(2, uses.size());
    }

    @Test
    void settingsApplyImmediatelyWithoutReads() {
        preview();
        settings.set(OPACITY, 80L);
        assertEquals(0xCC739DFF, assertInstanceOf(Shape.Outline.class,
                game.services().worldShapes().shapes().getFirst()).argb());
        settings.set(BOXES, false);
        assertEquals(1, game.services().worldShapes().shapes().size());
        settings.set(COUNT, false);
        empty();
        settings.set(BOXES, true);
        assertEquals(9L, values.get(BLOCKS).orElseThrow());
        assertEquals(1, reads);
    }

    @Test
    void clearsOnItemServiceServerIslandAndDisable() {
        preview();
        hold("BUILDERS_RULER");
        empty();
        preview();
        available = false;
        game.ticks(1);
        empty();
        available = true;
        preview();
        enter("mini14B", "dynamic");
        empty();
        preview();
        enter("mini14B", "garden");
        empty();
        preview();
        settings.set(Setting.toggle("items.wand_preview.enabled", true), false);
        game.kernel().features().refresh();
        empty();
        game.ticks(2);
        empty();
    }

    private BlockLine line(boolean collect, boolean covered, int from, int count) {
        return new BlockLine(STONE, target, "up", collect, IntStream.range(from, from + count)
                .mapToObj(i -> new Vec3(i, 3, 0)).toList(), covered, List.of());
    }

    @Test
    void rulerInTheGardenStopsAtThePlotBorder() {
        hold("BUILDERS_RULER");
        line = line(false, true, 40, 20);
        game.ticks(1);
        empty();
        enter("mini13B", "garden");
        hold("BUILDERS_RULER");
        game.ticks(1);
        assertEquals(0, reads);
        assertEquals(1, lines);
        assertEquals(8L, values.get(BLOCKS).orElseThrow()); // x 40 to 47
        assertTrue(values.get(COVERED).isEmpty()); // the border ends it, not the cover behind
        line = line(true, true, 0, 5);
        game.ticks(REREAD_TICKS);
        assertTrue(values.get(COVERED).orElseThrow());
        var marks = game.services().worldShapes().shapes();
        assertEquals("5+ blocks", assertInstanceOf(Shape.Label.class, marks.getLast()).text());
        assertEquals(0x59FF5555, assertInstanceOf(Shape.Outline.class, marks.getFirst()).argb());
        SafeMarks.check(game, 0xFF5555, Tone.DANGER, "Takes away");
        line = line(false, true, 0, 5); // stood up: the same cells, another colour
        game.ticks(REREAD_TICKS);
        assertEquals(0x59739DFF, ((Shape.Outline) game.services().worldShapes().shapes().getFirst()).argb());
        settings.set(RULER, false);
        empty();
        preview();
        hold("BUILDERS_RULER");
        empty();
    }
}
