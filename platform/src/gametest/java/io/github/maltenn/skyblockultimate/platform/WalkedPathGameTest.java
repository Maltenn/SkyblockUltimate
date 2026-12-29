package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.world.WalkedGround;
import io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;

/** Walks around a wall with the real keys, then checks and pictures the guide line going the same way. */
final class WalkedPathGameTest {
    private static final double WALL = 12.5, END = 9;
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    WalkedPathGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        boolean anywhere = WorldShapeRenderer.drawAnywhere;
        var back = client(() -> Minecraft.getInstance().player.position());
        var mode = world.getServer().computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().gameMode.getGameModeForPlayer());
        try {
            WorldShapeRenderer.drawAnywhere = true;
            run("fill -4 149 -14 34 149 14 smooth_stone");
            run("fill -4 150 -14 34 156 14 air");
            run("fill 12 150 -14 12 153 8 deepslate_bricks");
            run("time set noon");
            run("gamemode survival @a");
            run("tp @a 0.5 150 0.5 -90 0");
            context.runOnClient(c -> {
                mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
                mod.kernel().features().refresh();
                paths().forget();
            });
            context.waitTicks(20);
            seenGround();
            context.runOnClient(c -> {
                mod.kernel().settings().set(WalkedGround.GROUND, false);
                paths().forget();
            });
            around();
            closedWay();
            readyMade();
        } finally {
            context.runOnClient(c -> mod.kernel().settings().reset(WalkedGround.GROUND));
            command("line off");
            context.runOnClient(c -> paths().forget());
            WorldShapeRenderer.drawAnywhere = anywhere;
            run("gamemode " + mode.getName() + " @a");
            run("fill -4 149 -14 34 156 14 air");
            run("tp @a " + back.x + " " + back.y + " " + back.z);
            context.waitTicks(20);
        }
    }

    /** Nobody walked here, but the game shows the blocks: the line goes round the wall, and round another one that comes. */
    private void seenGround() {
        command("line 24 150 0 vein");
        context.waitTicks(80);
        var lines = lines();
        check.accept("without any walk the line goes round the wall " + lines, lines.size() > 5 && lines.stream().noneMatch(this::throughTheWall));
        SbuClientGameTest.frameShot(context, "sbu-seen-ground");
        // Its far end is closed too now, and there is a door in the middle.
        run("fill 12 150 8 12 153 14 deepslate_bricks");
        run("fill 12 150 -4 12 151 -4 air");
        context.waitTicks(120);
        var through = lines();
        check.accept("a new opening is found " + through, through.stream().anyMatch(l -> (l.from().x() < WALL) != (l.to().x() < WALL)
                && Math.abs(l.from().z() + 3.5) < 2));
        run("fill 12 150 9 12 153 14 air");
        run("fill 12 150 -4 12 151 -4 deepslate_bricks");
        command("line off");
        context.waitTicks(40);
    }

    private void around() {
        command("line 24 150 0 vein");
        context.waitTicks(5);
        check.accept("before any walk the line is straight", lines().size() == 1);
        walk(0.5, 11);
        walk(20.5, 11);
        walk(20.5, 0.5);
        long known = client(() -> paths().known());
        check.accept("a walk around the wall is learned " + known, known > 34 && known < 48);

        run("tp @a 0.5 150 0.5 -65 5");
        context.waitTicks(15);
        command("line 24 150 0 vein");
        context.waitTicks(5);
        var lines = lines();
        check.accept("the line goes round the wall " + lines, lines.size() > 8 && lines.stream().noneMatch(this::throughTheWall));
        check.accept("walked parts are hidden by blocks, the unknown end is faint", lines.stream()
                .allMatch(l -> l.argb() >>> 24 == 0xff ? !l.throughWalls() : l.to().equals(new Vec3(24.5, 150.5, 0.5))));
        context.waitTicks(20);
        SbuClientGameTest.frameShot(context, "sbu-walked-path");

        // From a pillar beside the way: the picture from above, with the unknown stretch to it.
        run("fill 0 150 -4 0 152 -4 stone");
        run("tp @a 0.5 153 -3.5 -50 28");
        context.waitTicks(40);
        SbuClientGameTest.frameShot(context, "sbu-walked-path-above");
        check.accept("from beside the way the line leads to it", lines().size() > 8);
        run("fill 0 150 -4 0 152 -4 air");

        // The same way a step to the side, jumping: nothing new to learn, and no step of it is taken for closed.
        run("tp @a 1.3 150 0.5");
        context.waitTicks(10);
        context.getInput().holdKey(options -> options.keyJump);
        walk(1.3, 10.5);
        walk(20.5, 10.5);
        context.getInput().releaseKey(options -> options.keyJump);
        context.waitTicks(15);
        long again = client(() -> paths().known());
        check.accept("walking it again adds little: " + known + ", " + again, again >= known && again < known + 15);
        check.accept("past the wall the line leads on " + lines(), lines().stream().noneMatch(this::throughTheWall));
    }

    private void closedWay() {
        run("tp @a 0.5 150 0.5");
        context.waitTicks(15);
        check.accept("the way is open", lines().size() > 8);
        run("fill 12 150 9 12 153 14 deepslate_bricks");
        walk(0.5, 11);
        walk(9, 11);
        context.waitTicks(20);
        walk(8, 11);
        context.waitTicks(5);
        check.accept("a new wall in sight ends the way " + lines(), lines().size() == 1);
    }

    /** The Hub's ready-made paths near its spawn, over a plain floor: open dots, as nobody has walked there. */
    private void readyMade() {
        command("line off");
        // At the height the paths have there: a pillar would count as a wall that stands in the way.
        run("setblock 0 68 -72 stone");
        run("tp @a 0.5 69 -71.5 -155 25");
        try {
            context.waitTicks(60);
            run("fill -10 63 -125 45 63 -66 smooth_stone");
            context.waitTicks(20);
            context.runOnClient(c -> paths().forget());
            command("line 85 72 -152 farms");
            context.waitTicks(30);
            var lines = lines();
            long open = lines.stream().filter(line -> line.ground() == WalkedPaths.Ground.MAPPED).count();
            check.accept("ready-made paths lead there, marked as such " + open + " of " + lines.size(), open > 20);
            check.accept("they are not the player's own", client(() -> paths().known()) == 0);
            SbuClientGameTest.frameShot(context, "sbu-ready-made-path");
        } finally {
            run("setblock 0 68 -72 air");
            run("fill -10 63 -125 45 63 -66 air");
        }
    }

    private boolean throughTheWall(Shape.Line line) {
        double ax = line.from().x(), bx = line.to().x();
        if ((ax < WALL) == (bx < WALL)) return false;
        double t = (WALL - ax) / (bx - ax);
        return line.from().z() + (line.to().z() - line.from().z()) * t < END;
    }

    /** With the forward key, turning towards the place as a player does. */
    private void walk(double x, double z) {
        context.getInput().holdKey(options -> options.keyUp);
        for (int i = 0; i < 400; i++) {
            double left = client(() -> {
                var player = Minecraft.getInstance().player;
                double dx = x - player.getX(), dz = z - player.getZ();
                player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
                player.setXRot(10);
                return Math.hypot(dx, dz);
            });
            if (left < 0.4) break;
            context.waitTicks(1);
        }
        context.getInput().releaseKey(options -> options.keyUp);
        context.waitTicks(5);
    }

    private List<Shape.Line> lines() {
        return client(() -> {
            var at = Minecraft.getInstance().player.position();
            var feet = new Vec3(at.x, at.y, at.z);
            return mod.services().worldShapes().shapes().stream().<Shape.Line>mapMulti((shape, out) -> {
                if (shape instanceof Shape.Line line) out.accept(line);
                if (shape instanceof Shape.Guide g) out.accept(new Shape.Line(g.start(feet), g.to(), g.argb(), g.throughWalls(), g.ground()));
            }).toList();
        });
    }

    private WalkedPaths paths() {
        return mod.kernel().services().get(WalkedPaths.class);
    }

    private <T> T client(Supplier<T> read) {
        return context.computeOnClient(c -> read.get());
    }

    private void command(String text) {
        context.runOnClient(c -> c.getConnection().sendCommand("sbu " + text));
    }

    private void run(String command) {
        world.getServer().runCommand(command);
    }
}
