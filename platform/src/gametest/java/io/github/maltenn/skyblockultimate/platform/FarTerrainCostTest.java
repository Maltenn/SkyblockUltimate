package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.render.FarTerrain.Status;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.terrain.TerrainBook;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.performance.FarTerrainView;
import io.github.maltenn.skyblockultimate.platform.gametest.TerrainMeter;
import io.github.maltenn.skyblockultimate.platform.terrain.FarTerrainHook;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import javax.management.JMException;
import javax.management.ObjectName;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.SectionPos;

/**
 * What far terrain costs ({@code -PsbuTerrain=cost}, docs/performance.md): on ordinary Minecraft terrain, with a
 * server that sends five chunks. 17 x 17 real chunks are remembered once and laid out again and again around them,
 * so every distance has all its ground without the server making 4000 chunks. Prints COST lines; checks only that
 * everything ran.
 */
final class FarTerrainCostTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.far_terrain.enabled", false);
    private static final int SENT = 5, TILE = 17, CX = 125, CZ = 125;

    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final Consumer<String> report;
    private int servers;
    private int height;
    private List<TerrainBook.Chunk> tile;

    FarTerrainCostTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check, Consumer<String> report) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
        this.report = report;
    }

    void run() {
        context.runOnClient(c -> {
            c.gui.setScreen(null);
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            // After a minute without a key the game draws 30 frames a second, and in this test nobody presses one.
            c.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
        });
        command("gamemode spectator @a");
        command("time set noon");
        command("weather clear");
        command("gamerule advance_time false");
        location("hub");
        remember();
        for (int distance : new int[] {8, 16, 32}) at(distance);
        walking();
        arriving();
        enable(false);
        context.waitTicks(10);
    }

    /** Walks off a landscape of 17 x 17 chunks and takes what was remembered. */
    private void remember() {
        distance(12);
        move(0, 200, 0);
        sent(TILE / 2);
        height = client(c -> c.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                CX * 16 + 8, CZ * 16 + 8)) + 30;
        set(8);
        enable(true);
        context.waitTicks(20);
        long worker = worker();
        measure();
        distance(SENT);
        move(60 * 16, 200, 0);
        context.waitTicks(100);
        context.waitFor(c -> status().known() >= TILE * TILE, 1200);
        meter("leaving 17 x 17 chunks", 1);
        long spent = worker() - worker;
        tile = client(c -> List.copyOf(chunks().values())).stream()
                .filter(at -> Math.abs(at.x() - CX) <= TILE / 2 && Math.abs(at.z() - CZ) <= TILE / 2).toList();
        say("remembered %d chunks, %.1f KB each packed, writer thread %.2f ms each", tile.size(),
                tile.stream().mapToInt(at -> at.data().length).average().orElse(0) / 1024, spent / 1e6 / client(c -> status().known()));
        check.accept("the landscape is remembered, " + tile.size(), tile.size() == TILE * TILE);
    }

    private void at(int distance) {
        set(distance);
        enable(false);
        move(0, height, 0);
        sent(SENT);
        settle();
        turn();
        var off = histogram();
        long[] offDraw = turn();
        Cost offFrames = frames();
        if (distance == 16) standing("standing, switch off");

        enable(true);
        context.runOnClient(c -> mod.services().farTerrain().forget());
        settle();
        turn();
        standing("standing, nothing remembered, " + distance);
        var empty = histogram();

        measure();
        long began = System.nanoTime();
        fill(distance + 2, 0);
        // Until the count stands still for ten ticks.
        int shown = -1, same = 0, ticks = 0;
        while (same < 10 && ticks < 2400) {
            context.waitTick();
            ticks++;
            int now = client(c -> status().shown());
            same = now == shown ? same + 1 : 0;
            shown = now;
        }
        say("distance %d: %d chunks in view after %d ticks, %d ms", distance, shown, ticks - same, (System.nanoTime() - began) / 1_000_000);
        settle();
        say("distance %d: first view built after %d ms", distance, (System.nanoTime() - began) / 1_000_000);
        long[] draw = turn();
        meter("coming into view, " + distance, 1);
        var early = histogram();
        standing("standing, " + distance, 400);
        var on = histogram();
        long[] again = turn();
        Cost onFrames = frames();
        say("distance %d: heap for the larger view alone %.1f MB; for remembered ground %.1f MB just after, %.1f MB later (%.1f KB a chunk)",
                distance, mb(empty) - mb(off), mb(early) - mb(empty), mb(on) - mb(empty), (mb(on) - mb(empty)) * 1024 / Math.max(1, shown));
        say("distance %d: biggest: %s", distance, top(empty, on));
        say("distance %d: drawn looking at four sides: %s, without %s, again %s", distance, Arrays.toString(draw), Arrays.toString(offDraw),
                Arrays.toString(again));
        // Says something only on a real graphics card: here the picture is drawn by the processor.
        enable(false);
        settle();
        Cost offAgain = frames();
        enable(true);
        context.waitTicks(60);
        settle();
        Cost onAgain = frames();
        say("distance %d: without  %s", distance, offFrames);
        say("distance %d: with     %s", distance, onFrames);
        say("distance %d: without  %s", distance, offAgain);
        say("distance %d: with     %s", distance, onAgain);
        // The change means something only where it is well above what the same scene differs by itself.
        change(distance, "whole frame", Cost::frame, offFrames, onFrames, offAgain, onAgain);
        change(distance, "client thread", Cost::processor, offFrames, onFrames, offAgain, onAgain);
        change(distance, "graphics card", Cost::card, offFrames, onFrames, offAgain, onAgain);
        // The server sends five chunks, so from here on the difference is remembered ground.
        check.accept("remembered ground is drawn at " + distance + ", " + Math.round(onAgain.sections()) + " sections instead of "
                + Math.round(offAgain.sections()), onAgain.sections() > offAgain.sections() && onFrames.sections() > offFrames.sections());
        check.accept("ground is in view at " + distance + ", " + shown, shown > 4 * distance * distance * 3 / 4);
    }

    private void walking() {
        set(16);
        move(0, height, 0);
        context.runOnClient(c -> mod.services().farTerrain().forget());
        fill(18, 22);
        settle();
        turn();
        look(-90);
        long worker = worker();
        measure();
        for (int step = 0; step < 200; step++) {
            move(step * 1.6, height, 0);
            context.waitTick();
        }
        meter("walking 20 chunks in 200 ticks, 16", 200);
        say("writer thread %.1f ms", (worker() - worker) / 1e6);
        settle();
    }

    /** From saying which island it is until all of its ground stands, from the file. */
    private void arriving() {
        move(0, height, 0);
        settle();
        long worker = worker();
        command("execute in minecraft:the_end run tp @a 0 200 0");
        context.waitTicks(100);
        Path file = FabricLoader.getInstance().getGameDir().resolve("skyblockultimate/terrain/hub.bin");
        int known = tile.size();
        try {
            say("hub.bin has %.2f MB; leaving cost the writer thread %.0f ms", Files.size(file) / 1048576.0, (worker() - worker) / 1e6);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        command("execute in minecraft:overworld run tp @a " + (CX * 16 + 8) + " " + height + " " + (CZ * 16 + 8) + " 0 20");
        sent(SENT);
        settle();
        worker = worker();
        measure();
        long began = System.nanoTime();
        location("hub");
        context.waitFor(c -> status().known() >= known, 1200);
        long read = System.nanoTime();
        int shown = -1, same = 0, ticks = 0;
        while (same < 10 && ticks < 1200) {
            context.waitTick();
            ticks++;
            int now = client(c -> status().shown());
            same = now == shown ? same + 1 : 0;
            shown = now;
        }
        long all = System.nanoTime();
        settle();
        say("arriving: read after %d ms, all %d in view %d ticks later, first view built after %d ms (all in view at %d ms); writer thread %.0f ms",
                (read - began) / 1_000_000, shown, ticks - same, (System.nanoTime() - began) / 1_000_000, (all - began) / 1_000_000 - 500,
                (worker() - worker) / 1e6);
        meter("arriving, 16", 1);
    }

    private void standing(String what) { standing(what, 200); }

    private void standing(String what, int ticks) {
        context.waitTicks(20);
        measure();
        context.waitTicks(ticks);
        meter(what, ticks);
    }

    private void measure() {
        context.runOnClient(c -> TerrainMeter.reset());
    }

    private void meter(String what, int ticks) {
        var lines = client(c -> TerrainMeter.stop());
        long nanos = 0, bytes = 0;
        for (var line : lines.entrySet()) {
            if (line.getKey().equals("build")) continue;
            nanos += line.getValue().nanos;
            bytes += line.getValue().bytes;
        }
        say("%s: hooks %.4f ms and %.2f KB a tick, worst tick %.2f ms", what, nanos / 1e6 / ticks, bytes / 1024.0 / ticks,
                TerrainMeter.worstTick() / 1e6);
        for (var entry : lines.entrySet()) {
            var line = entry.getValue();
            say("    %-18s %7d calls, %8.2f us and %9.0f bytes each, worst %.2f ms", entry.getKey(), line.calls,
                    line.nanos / 1e3 / line.calls, (double) line.bytes / line.calls, line.worst / 1e6);
        }
    }

    /** Copies of the landscape side by side, out to this many chunks and further on towards +x. */
    private void fill(int radius, int ahead) {
        context.runOnClient(c -> {
            var book = book();
            long now = System.currentTimeMillis();
            var at = c.player.chunkPosition();
            List<TerrainBook.Chunk> all = new ArrayList<>();
            for (int dx = -5; dx <= 5; dx++) {
                for (int dz = -5; dz <= 5; dz++) {
                    for (var chunk : tile) {
                        int x = chunk.x() + dx * TILE, z = chunk.z() + dz * TILE;
                        if (x - at.x() > radius + ahead || at.x() - x > radius || Math.abs(z - at.z()) > radius) continue;
                        // Each with bytes of its own, as real chunks would have.
                        all.add(new TerrainBook.Chunk(x, z, now, chunk.sample().clone(), chunk.data().clone()));
                    }
                }
            }
            all.sort(Comparator.comparingInt(chunk -> -Math.abs(chunk.x() - at.x()) - Math.abs(chunk.z() - at.z())));
            for (var chunk : all) book.put(chunk);
        });
    }

    private static Object visit() {
        try {
            var field = FarTerrainHook.class.getDeclaredField("visit");
            field.setAccessible(true);
            return field.get(null);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static TerrainBook book() {
        try {
            var visit = visit();
            var field = visit.getClass().getDeclaredField("book");
            field.setAccessible(true);
            return (TerrainBook) field.get(visit);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<Long, TerrainBook.Chunk> chunks() {
        try {
            var field = TerrainBook.class.getDeclaredField("chunks");
            field.setAccessible(true);
            return (Map<Long, TerrainBook.Chunk>) field.get(book());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** CPU time of the writer thread, in nanoseconds. */
    private static long worker() {
        for (var thread : Thread.getAllStackTraces().keySet()) {
            if (thread.getName().equals("Skyblock Ultimate terrain")) return ManagementFactory.getThreadMXBean().getThreadCpuTime(thread.threadId());
        }
        return 0;
    }

    /** Bytes per class of everything alive. */
    private Map<String, Long> histogram() {
        context.waitTicks(5);
        try {
            String text = (String) ManagementFactory.getPlatformMBeanServer().invoke(
                    new ObjectName("com.sun.management:type=DiagnosticCommand"), "gcClassHistogram",
                    new Object[] {new String[0]}, new String[] {String[].class.getName()});
            Map<String, Long> bytes = new HashMap<>();
            for (String line : text.split("\n")) {
                String[] part = line.trim().split("\\s+");
                if (part.length >= 4 && part[0].endsWith(":") && part[1].matches("\\d+")) bytes.merge(part[3], Long.parseLong(part[2]), Long::sum);
            }
            return bytes;
        } catch (JMException e) {
            throw new AssertionError(e);
        }
    }

    private static double mb(Map<String, Long> bytes) {
        return bytes.values().stream().mapToLong(Long::longValue).sum() / 1048576.0;
    }

    private static String top(Map<String, Long> before, Map<String, Long> after) {
        Map<String, Long> more = new HashMap<>();
        after.forEach((name, bytes) -> more.put(name, bytes - before.getOrDefault(name, 0L)));
        return String.join(", ", more.entrySet().stream().sorted(Comparator.comparingLong(e -> -e.getValue())).limit(14)
                .map(e -> String.format(Locale.ROOT, "%s %.2f", e.getKey().substring(e.getKey().lastIndexOf('.') + 1), e.getValue() / 1048576.0)).toList());
    }

    /** Looks at all four sides until everything there is built: sections and vertices drawn, summed. */
    private long[] turn() {
        long sections = 0, vertices = 0, visible = 0;
        for (int yaw = 0; yaw < 360; yaw += 90) {
            look(yaw);
            settle();
            long[] seen = client(FarTerrainCostTest::drawn);
            visible += seen[0];
            sections += seen[1];
            vertices += seen[2];
        }
        return new long[] {visible, sections, vertices};
    }

    /**
     * What one frame takes, in microseconds, and how many sections the game draws in it. The frames are not handed to the
     * window: on a fast PC that holds them near 500 a second with and without remembered ground, which hides its cost.
     */
    private record Cost(double frame, double processor, double card, double sections) {
        @Override
        public String toString() {
            return String.format(Locale.ROOT, "%.0f us a frame (%.0f frames a second), client thread %.0f us, graphics card %.0f us, %.0f sections",
                    frame, 1e6 / frame, processor, card, sections);
        }
    }

    /** The mean of the four sides, two times a second of frames to each. */
    private Cost frames() {
        double frame = 0, processor = 0, card = 0, sections = 0;
        for (int side = 0; side < 8; side++) {
            look(180 + 90 * side);
            context.waitTicks(10);
            sections += client(FarTerrainCostTest::drawn)[0];
            var result = client(c -> {
                try {
                    return CrowdFrames.of(c, new CrowdFrames.Way(false));
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            });
            frame += 1e6 / result.perSecond();
            processor += result.processor();
            card += result.card();
        }
        look(180);
        return new Cost(frame / 8, processor / 8, card / 8, sections / 8);
    }

    private void change(int distance, String what, ToDoubleFunction<Cost> of, Cost off, Cost on, Cost offAgain, Cost onAgain) {
        double without = (of.applyAsDouble(off) + of.applyAsDouble(offAgain)) / 2, with = (of.applyAsDouble(on) + of.applyAsDouble(onAgain)) / 2;
        double itself = Math.max(Math.abs(of.applyAsDouble(off) - of.applyAsDouble(offAgain)), Math.abs(of.applyAsDouble(on) - of.applyAsDouble(onAgain)));
        say("distance %d: CHANGE %s %+.0f us (%+.1f %%), by itself up to %.0f us", distance, what, with - without, (with / without - 1) * 100, itself);
    }

    /** Sections in view, those with something in them, and their vertices. Sodium has its own lists and tells only the first. */
    private static long[] drawn(Minecraft c) {
        if (FabricLoader.getInstance().isModLoaded("sodium")) return new long[] {sodium(), 0, 0};
        long sections = 0, vertices = 0;
        for (var section : c.levelRenderer.visibleSections()) {
            boolean any = false;
            for (var layer : ChunkSectionLayer.values()) {
                var draw = section.getSectionMesh().getSectionDraw(layer);
                if (draw == null) continue;
                any = true;
                vertices += draw.indexCount() / 6 * 4;
            }
            if (any) sections++;
        }
        return new long[] {c.levelRenderer.visibleSections().size(), sections, vertices};
    }

    private static int sodium() {
        try {
            var type = Class.forName("net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer");
            return (int) type.getMethod("getVisibleChunkCount").invoke(type.getMethod("instance").invoke(null));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void look(int yaw) {
        context.runOnClient(c -> {
            c.player.setYRot(yaw);
            c.player.setXRot(20);
        });
        context.waitTicks(3);
    }

    /** @param x in blocks from the middle of the landscape */
    private void move(double x, int y, double z) {
        command(String.format(Locale.ROOT, "tp @a %.1f %d %.1f", CX * 16 + 8 + x, y, CZ * 16 + 8 + z));
    }

    private void settle() {
        context.waitTicks(20);
        context.waitFor(c -> c.levelRenderer.hasRenderedAllSections(), 2400);
        context.waitTicks(3);
    }

    private void sent(int chunks) {
        context.waitTicks(5);
        context.waitFor(c -> {
            var at = c.player.chunkPosition();
            for (int x = -chunks; x <= chunks; x++) {
                for (int z = -chunks; z <= chunks; z++) {
                    // The server leaves out the corners of what it was asked for.
                    if (chunks == SENT && x * x + z * z >= chunks * chunks) continue;
                    if (!c.level.getChunkSource().hasChunk(at.x() + x, at.z() + z)
                            || !c.level.getLightEngine().lightOnInColumn(SectionPos.getZeroNode(at.x() + x, at.z() + z))) return false;
                }
            }
            return true;
        }, 4000);
    }

    private Status status() { return mod.services().farTerrain().status(); }

    private void set(int distance) {
        context.runOnClient(c -> mod.kernel().settings().override(FarTerrainView.DISTANCE, (long) distance));
    }

    private void enable(boolean on) {
        context.runOnClient(c -> {
            mod.kernel().settings().override(ENABLED, on);
            mod.kernel().features().refresh();
        });
        context.waitTicks(3);
    }

    private void location(String mode) {
        String server = "mini" + ++servers;
        context.runOnClient(c -> {
            mod.session().accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
            mod.kernel().features().refresh();
        });
    }

    private void distance(int chunks) {
        context.runOnClient(c -> {
            c.options.renderDistance().set(chunks);
            c.options.broadcastOptions();
        });
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }

    private void say(String text, Object... values) {
        String line = "COST  " + String.format(Locale.ROOT, text, values);
        report.accept(line);
        System.out.println(line);
    }

    private <T> T client(Function<Minecraft, T> read) {
        return context.computeOnClient(read::apply);
    }
}
