package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Ways over ordinary hills, woods and water (`tools/cloud/gametest.sh -Dsbu.gametest.ground=true`): the ground is read from
 * the loaded chunks, and a player with nothing but the movement keys follows the lines to their ends.
 */
final class GroundWayGameTest {
    private static final int[][] GOALS = {{70, 10}, {-60, 45}, {15, -80}, {-75, -50}, {55, 70}, {0, 95}};
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final Consumer<String> report;

    GroundWayGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check, Consumer<String> report) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
        this.report = report;
    }

    void run() {
        run("gamemode survival @a");
        run("effect give @a resistance infinite 4 true");
        run("effect give @a water_breathing infinite 0 true");
        run("difficulty peaceful");
        run("time set noon");
        context.runOnClient(c -> {
            c.options.autoJump().set(true);
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
            mod.kernel().features().refresh();
            mod.kernel().settings().set(io.github.maltenn.skyblockultimate.features.world.WalkedGround.MAPPED, false);
        });
        int ticks = 0, before = -1;
        while (ticks < 1200 && client(() -> paths().survey().chunks()) != before || before < 50) {
            before = client(() -> paths().survey().chunks());
            context.waitTicks(40);
            ticks += 40;
        }
        report.accept("GROUND " + before + " chunks after " + ticks + " ticks");
        copying();
        Vec3 spawn = feet();
        int arrived = 0;
        for (int[] goal : GOALS) {
            run(String.format(Locale.ROOT, "tp @a %.1f %.1f %.1f", spawn.x(), spawn.y(), spawn.z()));
            context.waitTicks(20);
            if (walk(spawn, goal)) arrived++;
        }
        check.accept("following the lines leads there " + arrived + " of " + GOALS.length, arrived >= GOALS.length - 1);
        SbuClientGameTest.frameShot(context, "sbu-ground-way");
    }

    private void copying() {
        var source = client(() -> new ClientTerrain(mod.services().walkedPaths()));
        long[] best = {Long.MAX_VALUE, Long.MAX_VALUE};
        int[] count = {0};
        for (int round = 0; round < 5; round++) {
            context.runOnClient(c -> {
                long copy = 0, codes = 0;
                count[0] = 0;
                for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
                    long a = System.nanoTime();
                    var one = source.copy(source.chunkX() + x, source.chunkZ() + z);
                    long b = System.nanoTime();
                    if (one == null) continue;
                    one.get();
                    copy += b - a;
                    codes += System.nanoTime() - b;
                    count[0]++;
                }
                best[0] = Math.min(best[0], copy / Math.max(1, count[0]));
                best[1] = Math.min(best[1], codes / Math.max(1, count[0]));
            });
        }
        report.accept("GROUND copy " + best[0] / 1000.0 + " µs a chunk on the client thread, codes " + best[1] / 1000.0 + " µs on the worker, " + count[0] + " chunks");
    }

    private boolean walk(Vec3 from, int[] goal) {
        int x = (int) from.x() + goal[0], z = (int) from.z() + goal[1];
        int y = client(() -> Minecraft.getInstance().level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z));
        var target = new Vec3(x + .5, y, z + .5);
        var trail = client(() -> paths().trail());
        int waited = 0;
        while (waited < 100 && client(() -> trail.to(here(), target)).isEmpty()) {
            context.waitTicks(1);
            waited++;
        }
        var first = client(() -> trail.to(here(), target));
        String name = goal[0] + " " + goal[1];
        if (first.isEmpty()) {
            report.accept("GROUND " + name + ": no way");
            return false;
        }
        double length = length(first.points());
        double straight = from.distanceTo(target), nearest = straight;
        int ticks = 0;
        context.getInput().holdKey(options -> options.keyUp);
        for (; ticks < 1500; ticks++) {
            double left = client(() -> {
                var player = Minecraft.getInstance().player;
                var feet = here();
                var route = trail.to(feet, target);
                Vec3 to = route.isEmpty() ? target : route.points().getFirst();
                // The first point is often under the feet.
                for (var point : route.points()) {
                    to = point;
                    if (Math.hypot(point.x() - feet.x(), point.z() - feet.z()) > .8) break;
                }
                player.setYRot((float) Math.toDegrees(Math.atan2(feet.x() - to.x(), to.z() - feet.z())));
                player.setXRot(10);
                return feet.distanceTo(target);
            });
            nearest = Math.min(nearest, left);
            boolean wet = client(() -> Minecraft.getInstance().player.isInWater() || Minecraft.getInstance().player.horizontalCollision);
            if (wet) context.getInput().holdKey(options -> options.keyJump);
            else context.getInput().releaseKey(options -> options.keyJump);
            if (left < 3) break;
            context.waitTicks(1);
        }
        context.getInput().releaseKey(options -> options.keyJump);
        context.getInput().releaseKey(options -> options.keyUp);
        report.accept(String.format(Locale.ROOT, "GROUND %s: line after %d ticks, %.0f blocks for %.0f straight, %s after %d ticks, nearest %.1f, feet %s",
                name, waited, length, straight, nearest < 3 ? "there" : "NOT there", ticks, nearest, feet()));
        if (nearest >= 3) SbuClientGameTest.frameShot(context, "sbu-ground-way-stuck-" + goal[0]);
        return nearest < 3;
    }

    private static double length(List<Vec3> points) {
        double sum = 0;
        for (int i = 1; i < points.size(); i++) sum += points.get(i).distanceTo(points.get(i - 1));
        return sum;
    }

    private Vec3 feet() {
        return client(GroundWayGameTest::here);
    }

    /** On the client thread. */
    private static Vec3 here() {
        var at = Minecraft.getInstance().player.position();
        return new Vec3(at.x, at.y, at.z);
    }

    private WalkedPaths paths() { return mod.kernel().services().get(WalkedPaths.class); }
    private <T> T client(Supplier<T> read) {
        return context.computeOnClient(c -> read.get());
    }
    private void run(String command) { world.getServer().runCommand(command); }
}
