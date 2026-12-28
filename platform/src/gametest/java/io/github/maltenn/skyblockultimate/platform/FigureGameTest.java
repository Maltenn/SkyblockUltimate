package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.FigureModel;
import io.github.maltenn.skyblockultimate.api.world.FigureModel.Cube;
import io.github.maltenn.skyblockultimate.api.world.FigureModel.Part;
import io.github.maltenn.skyblockultimate.api.world.FigurePose;
import io.github.maltenn.skyblockultimate.api.world.FigurePose.Turn;
import io.github.maltenn.skyblockultimate.api.world.Figures;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.walk.WalkFile;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.platform.world.FigureRenderer;
import io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;

/** Figures of our own in a real world, and {@code /sbu walk}, which records the way one of them could show. */
final class FigureGameTest {
    private static final int SKIN = 0xFFC9D4FF, CLOTH = 0xFF6E63E8;
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    FigureGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        boolean anywhere = WorldShapeRenderer.drawAnywhere;
        var back = client(() -> Minecraft.getInstance().player.position());
        String mode = client(() -> Minecraft.getInstance().gameMode.getPlayerMode().getName());
        run("time set noon");
        try {
            WorldShapeRenderer.drawAnywhere = true;
            figures();
            WorldShapeRenderer.drawAnywhere = anywhere;
            walk();
        } finally {
            WorldShapeRenderer.drawAnywhere = anywhere;
            context.runOnClient(c -> command("stop"));
            run("fill -3 149 -6 14 156 6 air");
            run("fill -72 69 -76 2 69 -66 air");
            run("gamemode " + mode + " @a");
            run("tp @a " + back.x + " " + back.y + " " + back.z);
            context.waitTicks(10);
        }
    }

    private static Cube cube(double x, double y, double z, double w, double h, double d, int argb) {
        return Cube.plain(new Vec3(x, y, z), new Vec3(w, h, d), argb);
    }

    /** A small figure with a front: a head with two eyes, a body and an arm that points. */
    private static FigureModel model() {
        return FigureModel.plain(.6, List.of(
                new Part("body", "", new Vec3(0, 6, 0), List.of(cube(-3, -4, -2, 6, 7, 4, CLOTH))),
                new Part("head", "body", new Vec3(0, 3, 0), List.of(cube(-4, 0, -4, 8, 8, 8, SKIN),
                        new Cube(new Vec3(-3, 3, 4), new Vec3(2, 3, .2), 0, 0, 0xFF1B1740, true),
                        new Cube(new Vec3(1, 3, 4), new Vec3(2, 3, .2), 0, 0, 0xFF1B1740, true))),
                new Part("arm", "body", new Vec3(-4, 2, 0), List.of(cube(-1, -5, -1, 2, 6, 2, CLOTH)))));
    }

    private void figures() {
        run("fill -3 149 -6 14 149 6 smooth_stone");
        run("tp @a 0.5 150 0.5 -90 12");
        context.waitTicks(20);
        long before = FigureRenderer.drawn();
        var figures = client(() -> mod.kernel().services().get(Figures.class));
        var front = client(() -> figures.add(model()));
        var back = client(() -> figures.add(model()));
        var side = client(() -> figures.add(model()));
        context.runOnClient(c -> {
            front.pose(new FigurePose(new Vec3(4.5, 150, -1), 90, 1, 1, Map.of()));
            back.pose(new FigurePose(new Vec3(4.5, 150, .5), -90, .5, 1, Map.of("head", Turn.of(0, 30, 0))));
            side.pose(new FigurePose(new Vec3(4.5, 150, 2), 0, .5, 1.4, Map.of("arm", Turn.of(-90, 0, 0))));
        });
        context.waitTicks(5);
        SbuClientGameTest.frameShot(context, "sbu-figures");
        check.accept("figures are drawn", FigureRenderer.drawn() > before && !FigureRenderer.failed());
        run("fill 3 150 -4 3 153 4 stone");
        context.waitTicks(20);
        SbuClientGameTest.frameShot(context, "sbu-figures-wall");
        run("fill 3 150 -4 3 153 4 air");
        context.runOnClient(c -> {
            front.close();
            back.close();
            side.hide();
        });
        context.waitTicks(3);
        long gone = FigureRenderer.drawn();
        context.waitTicks(5);
        check.accept("hidden and closed figures are not", FigureRenderer.drawn() == gone);
        context.runOnClient(c -> side.close());
    }

    /** From the Hub's spawn to the first soul, in steps a running player could make. */
    private void walk() {
        Path file = client(() -> Minecraft.getInstance().gameDirectory.toPath()).resolve("skyblockultimate/walks/hub.json");
        run("gamemode adventure @a");
        run("fill -72 69 -76 2 69 -66 smooth_stone");
        run("tp @a -30.5 70 -69.5 90 0");
        hub();
        check.accept("recording starts " + client(() -> command("start 1")), client(this::card).startsWith("1\n81\n0"));
        context.waitTicks(15);
        SbuClientGameTest.frameShot(context, "sbu-walk-go");
        run("tp @a -2.5 70 -69.5 90 0");
        until(() -> card().startsWith("1\n81\n1"));
        check.accept("and rolls where the way begins", client(this::card).startsWith("1\n81\n1"));
        for (int x = -6; x >= -62; x -= 4) {
            run("tp @a " + x + ".5 70 -71.5 90 0");
            context.waitTicks(3);
        }
        context.waitTicks(20);
        SbuClientGameTest.frameShot(context, "sbu-walk-soul");
        context.runOnClient(c -> mod.session().accept(new Facts.Chat(GameText.of("You have already found that Fairy Soul!"), false)));
        until(() -> card().startsWith("2\n81\n1"));
        check.accept("a click on the soul ends it and begins the next " + client(this::card).replace('\n', ' '),
                client(this::card).startsWith("2\n81\n1"));
        until(() -> Files.isRegularFile(file));
        try {
            var ways = WalkFile.read(Files.readAllBytes(file));
            check.accept("the way is in the file", ways.size() == 1 && ways.getFirst().number() == 1
                    && ways.getFirst().steps().size() >= 10);
        } catch (IOException | RuntimeException e) {
            check.accept("the recording can be read: " + e, false);
        }
        run("tp @a -20.5 70 -69.5 90 0");
        until(() -> card().startsWith("2\n81\n0"));
        check.accept("a teleport throws a way away", client(this::card).startsWith("2\n81\n0"));
        String end = client(() -> command("stop"));
        check.accept("stop says how far it is " + end, end.startsWith("1 of 81") && client(this::card).isEmpty());
    }

    private String card() {
        return mod.session().values().get(io.github.maltenn.skyblockultimate.api.value.ValueKey.of("sbu.walk.state", String.class))
                .orElse("");
    }

    private String command(String text) {
        return mod.walk().run(text);
    }

    private void hub() {
        context.runOnClient(c -> {
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", null));
            mod.session().accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                    List.of(GameText.of("12/22/26 m12B"), GameText.of(" \u23E3 Village"))));
            mod.kernel().features().refresh();
        });
        context.waitTicks(20);
    }

    private void until(BooleanSupplier done) {
        long end = System.nanoTime() + 30_000_000_000L;
        while (!client(done::getAsBoolean) && System.nanoTime() < end) context.waitTicks(2);
    }

    private <T> T client(Supplier<T> read) { return context.computeOnClient(c -> read.get()); }

    private void run(String command) { world.getServer().runCommand(command); }
}
