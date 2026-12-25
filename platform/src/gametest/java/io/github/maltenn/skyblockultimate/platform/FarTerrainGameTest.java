package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.render.FarTerrain.State;
import io.github.maltenn.skyblockultimate.api.render.FarTerrain.Status;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.performance.FarTerrainView;
import io.github.maltenn.skyblockultimate.platform.terrain.FarTerrainHook;
import io.github.maltenn.skyblockultimate.platform.terrain.OldTerrainFile;
import io.github.maltenn.skyblockultimate.platform.world.RealChunks;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.LightLayer;

/**
 * Far terrain with a real server that sends four chunks: builds a landscape, walks away and compares
 * the picture with the one of a server that sends all of it (docs/performance.md). With Bobby beside
 * it ({@code -PsbuMods}) it checks that ours steps aside and that no feature judges by Bobby's ground.
 */
final class FarTerrainGameTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.far_terrain.enabled", false);
    private static final int X = 2000, Z = 2000, NEAR = 4, FAR = 12;
    /** From here the landscape is outside everything a server with four chunks sends. */
    private static final String LOOKOUT = "tp @a " + X + ".5 -20 " + (Z + 150) + ".5 180 12";

    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final Consumer<String> report;
    private int servers;
    private final List<BlockPos> probes = new ArrayList<>();
    private BufferedImage whole;
    private List<String> light;

    FarTerrainGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check, Consumer<String> report) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
        this.report = report;
    }

    void run() {
        var settings = mod.kernel().settings();
        int distance = client(c -> c.options.renderDistance().get());
        boolean gui = client(c -> c.gui.hud.isHidden());
        var pos = client(c -> c.player.position());
        var mode = world.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().gameMode.getGameModeForPlayer());
        try {
            context.runOnClient(c -> {
                c.gui.setScreen(null);
                if (!c.gui.hud.isHidden()) c.gui.hud.toggle();
                settings.override(FarTerrainView.DISTANCE, (long) FAR);
                settings.override(FarTerrainView.KEEP, true);
                mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            });
            command("gamemode spectator @a");
            command("time set noon");
            command("weather clear");
            location("hub");
            distance(FAR);
            command("tp @a " + X + ".5 -20 " + Z + ".5 180 12");
            sent(FAR);
            settle(20);
            build();
            if (FabricLoader.getInstance().isModLoaded("bobby")) besideBobby();
            else alone();
        } finally {
            enable(false);
            distance(distance);
            command("execute in minecraft:overworld run tp @a " + pos.x + " " + pos.y + " " + pos.z);
            command("gamemode " + mode.getName() + " @a");
            context.waitTicks(40);
            context.runOnClient(c -> {
                if (c.gui.hud.isHidden() != gui) c.gui.hud.toggle();
                mod.services().farTerrain().forget();
                settings.clearOverride(FarTerrainView.DISTANCE);
                settings.clearOverride(FarTerrainView.KEEP);
                settings.clearOverride(ENABLED);
                mod.kernel().features().refresh();
            });
            context.waitTicks(10);
        }
    }

    private void build() {
        fill(-40, -60, 0, 40, -36, 1, "magenta_concrete");
        fill(-40, -60, 20, -20, -52, 30, "oak_leaves[persistent=true]");
        fill(-10, -61, 16, 10, -61, 40, "water");
        fill(14, -60, 18, 30, -50, 34, "lime_stained_glass");
        fill(-2, -60, 6, 2, -56, 10, "glowstone");
        fill(-36, -60, 40, -16, -59, 60, "stone_brick_stairs[facing=south]");
        fill(10, -60, 44, 40, -48, 52, "deepslate_bricks");
        fill(16, -60, 46, 34, -50, 52, "air");
        fill(-60, -60, 62, 60, -60, 62, "short_grass");
        command("fillbiome " + (X - 60) + " -64 " + (Z + 66) + " " + (X - 1) + " -60 " + (Z + 126) + " minecraft:swamp");
    }

    private void fill(int x, int y, int z, int x2, int y2, int z2, String block) {
        command("fill " + (X + x) + " " + y + " " + (Z + z) + " " + (X + x2) + " " + y2 + " " + (Z + z2) + " " + block);
    }

    private void alone() {
        for (int x = -44; x <= 44; x += 7) {
            for (int y = -61; y < -34; y += 5) for (int z = -3; z < 64; z += 9) probes.add(new BlockPos(X + x, y, Z + z));
        }
        command(LOOKOUT);
        sent(FAR);
        settle(20);
        var whole = shot("sbu-far-real");
        light = client(c -> probes.stream().map(p -> light(c, p)).toList());

        distance(NEAR);
        settle(60);
        var plain = shot("sbu-far-off");
        check.accept("four chunks do not reach the wall", magenta(plain) < 50 && magenta(whole) > 2000);

        enable(true);
        distance(FAR);
        sent(FAR);
        settle(20);
        check.accept("the feature runs " + status(), status().state() == State.ON);
        if (status().state() != State.ON) return;
        distance(NEAR);
        settle(80);
        check.accept("dropped chunks are in view " + status(), status().shown() > 200);
        var remembered = shot("sbu-far-remembered");
        double off = different(whole, remembered);
        this.whole = whole;
        report.accept("INFO  far terrain: " + String.format(java.util.Locale.ROOT, "%.3f", off * 100)
                + "% of the picture differs from real chunks, " + magenta(remembered) + " of " + magenta(whole) + " wall pixels");
        check.accept("remembered ground looks as the real one, " + off, off < 0.004);
        check.accept("remembered light is the real light", client(c -> probes.stream().map(p -> light(c, p)).toList()).equals(light));
        check.accept("nothing else sees it as loaded", client(c -> probes.stream().noneMatch(p ->
                c.level.getChunkSource().hasChunk(p.getX() >> 4, p.getZ() >> 4) || !c.level.getBlockState(p).isAir())));

        // Unpacked ground is let go when nobody reads it for five seconds. Built anew, it comes from what was packed.
        context.waitTicks(140);
        context.runOnClient(c -> c.levelExtractor.allChanged());
        settle(40);
        double packed = different(whole, shot("sbu-far-remembered-packed"));
        report.accept("INFO  far terrain: " + String.format(java.util.Locale.ROOT, "%.3f", packed * 100)
                + "% of the picture differs from real chunks when built again from packed ground");
        check.accept("built again from packed ground it looks the same, " + packed, packed < 0.004);
        check.accept("and has the same light", client(c -> probes.stream().map(p -> light(c, p)).toList()).equals(light));

        changedMeanwhile();
        wander();
        anotherIsland();

        enable(false);
        settle(20);
        check.accept("switched off it all goes " + status(), status().equals(Status.OFF) && magenta(shot("sbu-far-off-again")) < 50);
    }

    /** The wall changes while nobody looks; on coming back the real one shows at once. */
    private void changedMeanwhile() {
        command("forceload add " + (X - 40) + " " + Z + " " + (X + 40) + " " + (Z + 1));
        context.waitTicks(40);
        fill(-40, -60, 0, 40, -36, 1, "yellow_concrete");
        context.waitTicks(10);
        command("forceload remove all");
        check.accept("from afar the wall is as it was last seen", magenta(shot("sbu-far-outdated")) > 2000);
        command("tp @a " + X + ".5 -20 " + (Z + 40) + ".5 180 12");
        settle(60);
        check.accept("close by it is the real wall", magenta(shot("sbu-far-fresh")) < 50);
        check.accept("no loaded chunk keeps its stand-in " + doubled(), doubled() == 0);
        command(LOOKOUT);
        settle(60);
        check.accept("afterwards the new wall is remembered", magenta(shot("sbu-far-fresh-remembered")) < 50);
        fillFar("magenta_concrete");
    }

    private void fillFar(String block) {
        command("tp @a " + X + ".5 -20 " + (Z + 20) + ".5 180 12");
        settle(40);
        fill(-40, -60, 0, 40, -36, 1, block);
        settle(20);
        command(LOOKOUT);
        settle(60);
    }

    /** Quick jumps in every direction, some shorter and some longer than the window. */
    private void wander() {
        int[][] steps = {{0, 60}, {30, 90}, {200, 90}, {200, 300}, {0, 300}, {-90, 200}, {-70, 180}, {16, 150}, {0, 134}};
        for (int[] step : steps) {
            command("tp @a " + (X + step[0]) + " -20 " + (Z + step[1]));
            context.waitTicks(7);
        }
        command(LOOKOUT);
        settle(80);
        check.accept("after wandering no loaded chunk keeps its stand-in " + doubled(), doubled() == 0);
        double holes = different(whole, shot("sbu-far-wandered"));
        check.accept("and the picture has no holes, " + holes, holes < 0.004);
        check.accept("nothing far away stays drawn " + status(), status().shown() <= (2 * FAR + 5) * (2 * FAR + 5));
    }

    private void anotherIsland() {
        command("execute in minecraft:the_end run tp @a " + X + ".5 90 " + (Z + 150) + ".5 180 12");
        settle(30);
        check.accept("a new world starts without the old ground " + status() + leaked(), leaked() == 0 && status().state() == State.NOT_HERE);
        location("combat_3");
        settle(30);
        check.accept("another island shows its own ground only " + status() + leaked(), leaked() == 0 && status().state() == State.ON);
        Path file = FabricLoader.getInstance().getGameDir().resolve("skyblockultimate/terrain/hub.bin");
        check.accept("the first island is on disk " + size(file), size(file) > 10_000);
        report.accept("INFO  far terrain: hub.bin has " + size(file) + " bytes");

        command("execute in minecraft:overworld run " + LOOKOUT);
        settle(20);
        location("hub");
        settle(80);
        double other = different(whole, shot("sbu-far-next-visit"));
        check.accept("coming back, all of it is in view again " + status() + " " + other, other < 0.004);

        olderFile(file);
        command("execute in minecraft:the_nether run tp @a 0 100 0");
        settle(20);
        command("execute in minecraft:overworld run " + LOOKOUT);
        settle(20);
        location("dungeon");
        settle(40);
        check.accept("a dungeon run remembers nothing " + status(), status().state() == State.NOT_HERE && magenta(shot("sbu-far-dungeon")) < 50);
        location("hub");
        settle(60);
        check.accept("before forgetting the wall is there " + status(), status().shown() > 100);
        context.runOnClient(c -> mod.services().farTerrain().forget());
        settle(40);
        check.accept("forgotten means gone " + status(), !Files.exists(file) && magenta(shot("sbu-far-forgotten")) < 50);
        context.runOnClient(c -> mod.session().accept(new Facts.HypixelHello("ALPHA")));
        settle(40);
        check.accept("Alpha noticed late does not write the real island's ground " + size(file) + " " + status(),
                !Files.exists(file) && status().state() == State.ON);
        context.runOnClient(c -> mod.session().accept(new Facts.HypixelHello("PRODUCTION")));
        settle(10);
    }

    /** A file from before 2026-12-25 is read, shown and saved as it is packed now. */
    private void olderFile(Path file) {
        command("execute in minecraft:the_nether run tp @a 0 100 0");
        settle(40);
        int old = client(c -> {
            try {
                return OldTerrainFile.rewrite(file, c.level);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        check.accept("the island's file is of the old packing, " + old + " chunks", old > 200 && !current(file));
        command("execute in minecraft:overworld run " + LOOKOUT);
        settle(20);
        location("hub");
        settle(80);
        double off = different(whole, shot("sbu-far-old-file"));
        check.accept("ground of an older file is in view " + status() + " " + off, off < 0.004);
        check.accept("and has its light", client(c -> probes.stream().map(p -> light(c, p)).toList()).equals(light));
        command("execute in minecraft:the_nether run tp @a 0 100 0");
        settle(40);
        check.accept("and is saved as it is packed now " + size(file), current(file) && size(file) > 10_000);
    }

    private static boolean current(Path file) {
        try {
            return OldTerrainFile.current(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Bobby sleeps in a single player world unless its settings name a view distance for the server. */
    static void wakeBobby(ClientGameTestContext context) {
        if (!FabricLoader.getInstance().isModLoaded("bobby")) return;
        try {
            Files.writeString(FabricLoader.getInstance().getConfigDir().resolve("bobby.conf"),
                    "enabled=true\nview-distance-overwrite=" + FAR + "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        context.waitTicks(100); // it watches the file
    }

    private void besideBobby() {
        command(LOOKOUT);
        sent(FAR);
        settle(20);
        enable(true);
        // Bobby keeps what the client's own distance covers, so only the server sends less.
        distance(NEAR);
        context.runOnClient(c -> c.options.renderDistance().set(FAR));
        settle(80);
        var wall = new BlockPos(X, -50, Z);
        check.accept("ours steps aside for Bobby " + status(), status().state() == State.OTHER_MOD);
        check.accept("Bobby keeps the wall", magenta(shot("sbu-far-bobby")) > 2000);
        check.accept("Bobby calls the wall loaded", client(c -> c.level.getChunkSource().hasChunk(wall.getX() >> 4, wall.getZ() >> 4)
                && !c.level.getBlockState(wall).isAir()));
        check.accept("our features do not", client(c -> !RealChunks.has(c.level.getChunkSource(), wall.getX() >> 4, wall.getZ() >> 4)));
        check.accept("and know the ground at our feet", client(c -> RealChunks.has(c.level.getChunkSource(),
                c.player.chunkPosition().x(), c.player.chunkPosition().z())));
    }

    /** Chunks both loaded with light and remembered: the renderer would have to choose. */
    private int doubled() {
        return client(c -> {
            int found = 0;
            var at = c.player.chunkPosition();
            for (int x = at.x() - 20; x <= at.x() + 20; x++) {
                for (int z = at.z() - 20; z <= at.z() + 20; z++) {
                    if (c.level.getChunkSource().hasChunk(x, z)
                            && c.level.getLightEngine().lightOnInColumn(SectionPos.getZeroNode(x, z))
                            && FarTerrainHook.known(c.level, x, z)) found++;
                }
            }
            return found;
        });
    }

    /** Remembered chunks with the wall's blocks in a world that has none. */
    private int leaked() {
        return client(c -> {
            int found = 0;
            for (int x = (X - 40) >> 4; x <= (X + 40) >> 4; x++) if (FarTerrainHook.known(c.level, x, Z >> 4)) found++;
            return found;
        });
    }

    private static String light(Minecraft c, BlockPos pos) {
        return c.level.getBrightness(LightLayer.BLOCK, pos) + "/" + c.level.getBrightness(LightLayer.SKY, pos);
    }

    private Status status() {
        return client(c -> mod.services().farTerrain().status());
    }

    private void enable(boolean on) {
        context.runOnClient(c -> {
            mod.kernel().settings().override(ENABLED, on);
            mod.kernel().features().refresh();
        });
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

    /** Until the server has sent everything within this many chunks of where the player now is. */
    private void sent(int chunks) {
        context.waitTicks(5);
        int missing = 1;
        for (int waited = 0; missing > 0 && waited < 900; waited += 10) {
            context.waitTicks(10);
            missing = client(c -> {
                int none = 0;
                var at = c.player.chunkPosition();
                for (int x = -chunks; x <= chunks; x++) {
                    for (int z = -chunks; z <= chunks; z++) {
                        if (x * x + z * z < chunks * chunks && !c.level.getChunkSource().hasChunk(at.x() + x, at.z() + z)) none++;
                    }
                }
                return none;
            });
        }
        check.accept("the server sent all chunks, missing " + missing, missing == 0);
    }

    /** Ticks, then until every section in view is built. */
    private void settle(int ticks) {
        context.waitTicks(ticks);
        context.waitFor(c -> c.levelRenderer.hasRenderedAllSections(), 400);
        context.waitTicks(3);
    }

    private static long size(Path file) {
        try {
            return Files.exists(file) ? Files.size(file) : -1;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static int magenta(BufferedImage picture) {
        int found = 0;
        for (int y = 0; y < picture.getHeight(); y++) {
            for (int x = 0; x < picture.getWidth(); x++) {
                int rgb = picture.getRGB(x, y), r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
                if (r - g > 35 && b - g > 35 && r > b - 40) found++;
            }
        }
        return found;
    }

    /** The share of pixels that differ clearly. */
    private static double different(BufferedImage a, BufferedImage b) {
        int found = 0;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                int p = a.getRGB(x, y), q = b.getRGB(x, y);
                if (Math.abs((p >> 16 & 255) - (q >> 16 & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255))
                        + Math.abs((p & 255) - (q & 255)) > 24) found++;
            }
        }
        return (double) found / (a.getWidth() * a.getHeight());
    }

    private BufferedImage shot(String name) {
        Path file = FabricLoader.getInstance().getGameDir().resolve("screenshots").resolve(name + ".png");
        var written = new CompletableFuture<Void>();
        context.runOnClient(c -> Screenshot.takeScreenshot(c.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
                written.complete(null);
            } catch (IOException | RuntimeException e) {
                written.completeExceptionally(e);
            }
        }));
        context.waitFor(c -> written.isDone());
        written.join();
        try {
            return ImageIO.read(file.toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private <T> T client(Function<Minecraft, T> read) {
        return context.computeOnClient(read::apply);
    }
}
