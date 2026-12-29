package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.world.WalkedGround;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundEventListener;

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
            pickup();
            snowAndClimb();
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
        // The place right behind the wall is nearer in a straight line, the one beside it on foot.
        var places = List.of(new Vec3(14.5, 150, .5), new Vec3(9.5, 150, -12.5));
        var walks = client(() -> paths().walks());
        List<Double> blocks = List.of();
        for (int i = 0; i < 6; i++) {
            blocks = client(() -> walks.from(mod.kernel().services().get(PlayerPosition.class).feet().orElseThrow(), places));
            context.waitTicks(10);
        }
        check.accept("places are compared by the way there " + blocks, blocks.get(1) > 14 && blocks.get(1) < 18
                && blocks.get(0) > 20 && blocks.get(0) < 28);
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

    /** Dots to pick up: walking along the way takes them one by one, with a sound, and none comes back. */
    private void pickup() {
        var settings = mod.kernel().settings();
        long[] heard = {0};
        SoundEventListener ear = (sound, _, _, _) -> {
            if (sound.getIdentifier().getPath().startsWith("ui.dot_light_")) heard[0]++;
        };
        run("fill 12 150 9 12 153 14 air");
        context.runOnClient(c -> {
            paths().forget();
            settings.override(Appearance.GUIDE_LINE, "pickup");
            c.getSoundManager().addListener(ear);
        });
        try {
            run("tp @a 0.5 150 0.5");
            context.waitTicks(15);
            walk(0.5, 11);
            walk(20.5, 11);
            walk(20.5, 0.5);
            run("tp @a 0.5 150 0.5 0 15");
            context.waitTicks(15);
            command("line 24 150 0 vein");
            context.waitTicks(40);
            int hang = WorldShapeRenderer.hanging(), before = WorldShapeRenderer.collected();
            check.accept("dots to pick up hang along the way " + hang, hang >= 12 && hang <= 24);
            check.accept("standing still picks up nothing " + before, before == client(WorldShapeRenderer::collected));
            SbuClientGameTest.frameShot(context, "sbu-pickup-trail");
            walk(0.5, 5.5);
            int some = WorldShapeRenderer.collected() - before;
            check.accept("five blocks pick up two or three " + some, some >= 1 && some <= 4);
            SbuClientGameTest.frameShot(context, "sbu-pickup-trail-walking");
            walk(0.5, 2);
            context.waitTicks(30);
            int back = WorldShapeRenderer.collected() - before;
            check.accept("going back picks up nothing twice " + back, back <= some + 1);
            walk(0.5, 11);
            walk(20.5, 11);
            walk(20.5, 0.5);
            int all = WorldShapeRenderer.collected() - before;
            check.accept("the whole way picks up them all " + all + " of " + hang, all >= hang - 3 && all <= hang + 4);
            check.accept("with a sound " + heard[0], heard[0] > 0 && heard[0] <= all);
            check.accept("nothing is left hanging " + WorldShapeRenderer.hanging(), WorldShapeRenderer.hanging() <= 1);
        } finally {
            context.runOnClient(c -> {
                c.getSoundManager().removeListener(ear);
                settings.clearOverride(Appearance.GUIDE_LINE);
            });
        }
    }

    /** Layers of snow over the way, then steps up a hill and a ladder, seen from the foot of them, in both looks. */
    private void snowAndClimb() {
        var settings = mod.kernel().settings();
        command("line off");
        run("fill 4 150 2 10 150 2 stone");
        run("fill 5 151 2 10 151 2 stone");
        run("fill 6 152 2 10 152 2 stone");
        run("fill 7 153 2 10 153 2 stone");
        run("fill 8 154 2 14 162 2 stone");
        run("fill 7 154 2 7 162 2 ladder[facing=west]");
        try {
            context.runOnClient(c -> paths().forget());
            run("tp @a -2.5 150 2.5 -90 0");
            context.waitTicks(15);
            walk(3.5, 2.5);
            context.getInput().holdKey(options -> options.keyJump);
            walk(6.6, 2.5);
            context.getInput().releaseKey(options -> options.keyJump);
            context.getInput().holdKey(options -> options.keyUp);
            for (int i = 0; i < 400 && client(() -> Minecraft.getInstance().player.getY()) < 163; i++) context.waitTicks(1);
            walk(13.5, 2.5);
            double high = client(() -> Minecraft.getInstance().player.getY());
            check.accept("up the steps and the ladder " + high, high >= 163);
            run("fill -4 150 2 0 150 2 snow[layers=2]");
            run("fill 1 150 2 2 150 2 snow[layers=1]");
            run("setblock 3 150 2 snow[layers=4]");
            run("tp @a -2.5 150.2 2.5 -90 8");
            context.waitTicks(15);
            command("line 14 163 2 top");
            context.waitTicks(40);
            var lines = lines();
            check.accept("the way goes up there " + lines, lines.size() > 6);
            SbuClientGameTest.frameShot(context, "sbu-trail-snow-dots");
            context.runOnClient(c -> settings.override(Appearance.GUIDE_LINE, "pickup"));
            context.waitTicks(40);
            SbuClientGameTest.frameShot(context, "sbu-trail-snow-pickup");
            check.accept("dots hang up to the top " + WorldShapeRenderer.hanging(), WorldShapeRenderer.hanging() >= 7);
            run("tp @a 4.5 151 2.5 -90 -35");
            context.waitTicks(25);
            SbuClientGameTest.frameShot(context, "sbu-trail-climb-pickup");
            context.runOnClient(c -> settings.clearOverride(Appearance.GUIDE_LINE));
            context.waitTicks(5);
            SbuClientGameTest.frameShot(context, "sbu-trail-climb-dots");
        } finally {
            context.runOnClient(c -> settings.clearOverride(Appearance.GUIDE_LINE));
            command("line off");
            run("fill -4 150 2 14 163 2 air");
        }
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
            context.runOnClient(c -> mod.kernel().settings().override(Appearance.GUIDE_LINE, "pickup"));
            context.waitTicks(20);
            SbuClientGameTest.frameShot(context, "sbu-ready-made-pickup");
        } finally {
            context.runOnClient(c -> mod.kernel().settings().clearOverride(Appearance.GUIDE_LINE));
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
