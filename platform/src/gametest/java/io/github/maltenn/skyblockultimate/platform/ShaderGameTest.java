package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.fishing.LavaView;
import io.github.maltenn.skyblockultimate.features.performance.NightVision;
import io.github.maltenn.skyblockultimate.features.world.BlockOutline;
import io.github.maltenn.skyblockultimate.platform.IrisProbe.Fault;
import io.github.maltenn.skyblockultimate.platform.PictureDiff.Result;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import io.github.maltenn.skyblockultimate.platform.world.ThroughWalls;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * {@code -PsbuShaders} with {@code -PsbuMods} and {@code -PsbuShaderPack} (docs/testing.md): what a shader pack does to
 * Smart skip and to our marks. Everything is done with the pack on and then with it off, as a control. Pictures go to
 * {@code screenshots/shaders}, numbers to {@code sbu-gametest.txt} as SHADERS lines.
 */
final class ShaderGameTest {
    private static final Setting<Boolean> SMART_SKIP = Setting.toggle("performance.smart_skip.enabled", true);
    private static final UUID CONTROL = new UUID(0x5b0L, 1);
    /** Too little of the picture changes for the pack to have been drawing it. */
    private static final double PACK_SHARE = 0.2;
    private static final int MARK_STRENGTH = 30;

    private record View(String name, String place) {}

    /** The sun stands low in the east (+x), so shadows run west. The crowd is south (+z) of the start. */
    private static final View FRONT = new View("front", "0.5 -60 0.5 0 0");
    /** Shows the crowd's west sides and their long shadows, seen from above. */
    private static final View ABOVE = new View("above", "0.5 -55 0.5 0 25");
    /** Towards the sun: it lights exactly the sides that the camera does not see. */
    private static final View AGAINST_SUN = new View("against-sun", "-15.5 -57 16.5 -90 12");
    /** The crowd is just left of the picture and its shadows fall into it. */
    private static final View BESIDE = new View("beside", "0.5 -58 0.5 85 10");

    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final Consumer<String> report;
    private final Path pictures = FabricLoader.getInstance().getGameDir().resolve("screenshots/shaders");
    private IrisProbe iris;
    private String pack = "pack-on";
    /** Pictures of the last frame the game drew, instead of one that the screenshot draws itself. */
    private boolean drawnFrames;
    private BufferedImage withPack;
    private BufferedImage lastPicture;

    ShaderGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                   BiConsumer<String, Boolean> check, Consumer<String> report) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
        this.report = line -> {
            report.accept("SHADERS " + line);
            org.slf4j.LoggerFactory.getLogger("sbu-gametest").info("SHADERS {}", line);
        };
    }

    void run() {
        iris = context.computeOnClient(c -> IrisProbe.install().orElse(null));
        check.accept("Iris is loaded and its API answers", iris != null);
        if (iris == null) return;
        report.accept(context.computeOnClient(c -> iris.summary()));
        long before = iris.passes();
        context.waitTicks(20);
        boolean ready = context.computeOnClient(c -> iris.packInUse()) && iris.passes() > before;
        check.accept("the shader pack is in use and draws shadows", ready);
        // Without the pack every picture below would pass and prove nothing.
        if (!ready) return;
        check.accept("smart skip hooks applied next to Iris", context.computeOnClient(c -> UnseenWork.available()));
        String part = System.getProperty("sbu.gametest.shaders.part", "");
        still();
        if (part.isEmpty() || part.equals("shadows")) both(this::crowd, this::shadows);
        if (part.isEmpty() || part.equals("marks")) both(this::stage, this::marks);
        command("tick unfreeze");
    }

    /** What moves by itself stands still, and the player neither falls nor casts a swaying shadow. */
    private void still() {
        for (String each : List.of("gamemode creative @a", "weather clear", "gamerule advance_time false",
                "attribute @p minecraft:gravity base set 0", "effect give @a minecraft:invisibility infinite 0 true")) {
            command(each);
        }
        island("hub");
        context.runOnClient(c -> {
            c.options.cloudStatus().set(CloudStatus.OFF);
            c.options.glintSpeed().set(0.0);
            if (!c.gui.hud.isHidden()) c.gui.hud.toggle();
        });
    }

    /** One scene, first with the pack and then without. */
    private void both(Runnable place, Runnable compare) {
        command("tick unfreeze");
        command("kill @e[type=!player]");
        place.run();
        context.waitTicks(100);
        command("tick freeze");
        withPack = null;
        try {
            compare.run();
            switchPack(false);
            compare.run();
        } finally {
            context.runOnClient(c -> iris.healthy());
            switchPack(true);
        }
    }

    private void switchPack(boolean on) {
        context.runOnClient(c -> iris.shaders(on));
        context.waitTicks(100);
        long passes = iris.passes();
        context.waitTicks(20);
        pack = on ? "pack-on" : "pack-off";
        check.accept("the shader pack is " + (on ? "back in use" : "off"),
                context.computeOnClient(c -> iris.packInUse()) == on && iris.passes() > passes == on);
    }

    // Test 1: smart skip's shadows

    private void crowd() {
        command("time set 500");
        command("tp @a " + FRONT.place());
        world.getServer().runOnServer(s -> {
            ServerLevel level = s.overworld();
            CrowdKinds.heads(level, 300);
            CrowdKinds.signs(level, 100);
            CrowdKinds.mannequins(level, 40);
            CrowdKinds.mobs(level, 60);
            CrowdKinds.frames(level, 40);
            CrowdKinds.items(level);
            CrowdKinds.dropped(level);
        });
    }

    private void shadows() {
        boolean on = pack.equals("pack-on");
        for (View view : List.of(FRONT, ABOVE, AGAINST_SUN, BESIDE)) {
            look(view);
            Result result = compare("smart-skip-" + view.name(), () -> smartSkip(true), () -> smartSkip(false));
            // The last picture was taken with smart skip on.
            int left = context.computeOnClient(c -> UnseenWork.blocksPerFrame() + UnseenWork.facesPerFrame()
                    + UnseenWork.partsPerFrame());
            int[] seen = context.computeOnClient(c -> iris.inShadows());
            report.accept(pack + ", " + view.name() + ": smart skip " + context.computeOnClient(c -> UnseenWork.status())
                    + (on ? "; in the shadows " + seen[0] + " entities, " + seen[1] + " heads and signs" : ""));
            check.accept("smart skip leaves work out, " + pack + ", " + view.name(), left > 0);
            if (on) check.accept("mobs cast shadows, " + view.name(), seen[0] > 0);
            same("smart skip changes nothing", view.name(), result);
            if (view == FRONT) packShows(lastPicture);
        }
        smartSkip(true);
        look(FRONT);
        differs("one mannequin taken away is noticed", "front", compare("control-removed",
                () -> control(3.5, 5.5, true), this::noControl));
        noControl();
        look(BESIDE);
        Result outside = compare("control-outside", () -> control(-1.05, 5.25, true), this::noControl);
        noControl();
        Result small = compare("control-small", () -> control(-1.05, 5.25, true), () -> control(-1.05, 5.25, false));
        noControl();
        if (on) {
            differs("the shadow of a mannequin outside the picture is seen", "beside", outside);
            differs("the shadow of the block in its hand alone is seen", "beside", small);
            fault(Fault.BLOCKS, BESIDE);
            fault(Fault.FACES, AGAINST_SUN);
            fault(Fault.FACES, ABOVE);
        } else {
            same("that mannequin itself is outside the picture", "beside", outside);
            same("and so is the block in its hand", "beside", small);
        }
    }

    /**
     * The very mistake this test looks for, made on purpose: smart skip works while the shadows are drawn. Heads and
     * signs then lose whole shadows. A box without its far sides may still cast nearly its whole shadow, so for faces
     * the result is only written down: it says how bad that mistake would look.
     */
    private void fault(Fault fault, View view) {
        look(view);
        Result result = compare("control-fault-" + fault.name().toLowerCase(java.util.Locale.ROOT) + "-" + view.name(),
                () -> {
                    smartSkip(true);
                    IrisProbe.fault = fault;
                    context.waitTicks(5);
                }, () -> {
                    context.runOnClient(c -> iris.healthy());
                    smartSkip(false);
                });
        context.runOnClient(c -> iris.healthy());
        check.accept("the fault could be made " + iris.faultFailed(), iris.faultFailed().isEmpty());
        if (fault == Fault.BLOCKS) {
            differs("heads and signs skipped in the shadow pass are noticed", view.name(), result);
        } else {
            report.accept(pack + ", " + view.name() + ", faces skipped in the shadow pass on purpose: "
                    + (!result.possible() ? "NOT POSSIBLE" : result.same() ? "NOT SEEN" : "seen") + ": " + result);
        }
    }

    /** The first view with the pack against the same view without it. */
    private void packShows(BufferedImage now) {
        if (withPack == null) {
            withPack = now;
            return;
        }
        double share = PictureDiff.share(withPack, now);
        report.accept("pack on against off, front: " + Math.round(share * 100) + " % of the picture differs");
        check.accept("the pack changes the picture", share > PACK_SHARE);
    }

    /** A mannequin that is the same each time, with or without a block in its hand. */
    private void control(double x, double z, boolean block) {
        world.getServer().runOnServer(s -> {
            discard(s.overworld());
            var player = EntityTypes.MANNEQUIN.create(s.overworld(), EntitySpawnReason.COMMAND);
            player.setUUID(CONTROL);
            player.snapTo(x, -60, z, 40, 0);
            player.setNoGravity(true);
            if (block) player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLD_BLOCK));
            s.overworld().addFreshEntity(player);
        });
        context.waitTicks(45);
    }

    private void noControl() {
        world.getServer().runOnServer(s -> discard(s.overworld()));
        context.waitTicks(45);
    }

    private static void discard(ServerLevel level) {
        Entity control = level.getEntity(CONTROL);
        if (control != null) control.discard();
    }

    // Test 2: marks and render settings

    /** A stone floor high up, with a wall on the left and a pool of lava behind the player. */
    private void stage() {
        command("time set 4000");
        command("tp @a 0.5 150 0.5 0 0");
        context.waitTicks(40);
        command("fill -16 149 -16 16 149 16 smooth_stone");
        command("fill 1 150 8 9 156 8 stone");
        command("fill -5 147 -12 5 148 -5 stone");
        command("fill -4 148 -11 4 149 -6 lava");
    }

    private void marks() {
        look(new View("marks", "0.5 150 0.5 0 0"));
        int blue = 0xFF7AA2F7;
        Box open = Box.block(-4, 150, 6);
        Box hidden = Box.block(4, 151, 10);
        var beside = new Vec3(-2.5, 151.5, 6);
        var behind = new Vec3(4.5, 152, 10);
        mark("box", true, new Shape.Outline(open, blue, false, false));
        mark("filled-box", true, new Shape.Outline(open, 0x807AA2F7, true, false));
        mark("box-through-wall", true, new Shape.Outline(hidden, blue, false, true));
        mark("filled-box-through-wall", true, new Shape.Outline(hidden, 0x807AA2F7, true, true));
        mark("box-behind-wall", false, new Shape.Outline(hidden, blue, false, false));
        mark("line", true, new Shape.Line(new Vec3(-5, 150.5, 6), new Vec3(-1, 153, 6), blue, false));
        mark("line-through-wall", true, new Shape.Line(new Vec3(2, 151, 10), new Vec3(6, 153, 10), blue, true));
        mark("line-behind-wall", false, new Shape.Line(new Vec3(2, 151, 10), new Vec3(6, 153, 10), blue, false));
        mark("label", true, new Shape.Label(beside, "Pest plot", 0xFFFFC857, false, true));
        mark("label-through-wall", true, new Shape.Label(behind, "Pest plot", 0xFFFFC857, true, true));
        mark("label-behind-wall", false, new Shape.Label(behind, "Pest plot", 0xFFFFC857, false, true));
        mark("beam", true, new Shape.Beam(new Vec3(-4, 150, 12), blue));
        // Its foot is behind the wall; what stands above the wall is left out of the picture by looking down a little.
        look(new View("beam-wall", "0.5 150 0.5 0 20"));
        mark("beam-through-wall", true, new Shape.Beam(new Vec3(4.5, 150, 10.5), blue));
        look(new View("marks", "0.5 150 0.5 0 0"));
        mark("ghost-block", true, new Shape.Ghost("minecraft:oak_planks", List.of(new Vec3(-3, 150, 5)), 0.6,
                List.of(Box.block(0, 0, 0)), blue));
        // Without its skin, as on a computer that is offline, the same place is a filled box.
        mark("ghost-head", true, new Shape.GhostHead("5890f50780fdecedaa85aa40bf3399e9439ee68594c6d022688165608171681d",
                List.of(new Vec3(-2, 150, 4)), 0.8, blue));
        mark("disc", true, new Shape.Round(new Vec3(-3, 150.05, 7), 2, 0x807AA2F7, false));
        mark("ball", true, new Shape.Round(new Vec3(-3, 151.5, 8), 1.5, blue, true));
        mark("bar", true, new Shape.Bar(beside, 0.6, 0xFF9ECE6A, "1.2M", true));
        mark("quad", true, new Shape.Quad(new Vec3(-4, 150, 6), new Vec3(-2, 150, 6), new Vec3(-2, 152, 6),
                new Vec3(-4, 152, 6), 0x807AA2F7));
        mark("guide", true, new Shape.Guide(new Vec3(-4, 151, 9), false, blue, false));

        boolean on = pack.equals("pack-on");
        String status = context.computeOnClient(c -> ThroughWalls.status());
        report.accept(pack + ", marks through walls: " + status);
        check.accept("marks through walls have their own depth only with the pack, " + pack,
                status.equals(on ? "kept visible with the shader pack" : "drawn by the game"));
        // When Iris cannot be asked everything is as it was before: only a pack then lets walls hide marks.
        context.runOnClient(c -> ThroughWalls.ask(() -> {
            throw new IllegalStateException("made to fail by the game test");
        }));
        try {
            mark("without-iris-box", true, new Shape.Outline(open, blue, false, false));
            mark("without-iris-box-through-wall", !on, new Shape.Outline(hidden, blue, false, true));
            check.accept("the failure is remembered, " + pack,
                    context.computeOnClient(c -> ThroughWalls.status()).startsWith("Iris did not answer"));
        } finally {
            context.runOnClient(c -> ThroughWalls.ask(null));
        }
        mark("box-through-wall-again", true, new Shape.Outline(hidden, blue, false, true));

        differs("a name tag is seen", "name-tag", compare("name-tag", this::named, this::noControl));
        noControl();

        look(new View("drop", "0.5 150 0.5 0 25"));
        world.getServer().runOnServer(s -> {
            var item = new ItemEntity(s.overworld(), -0.5, 150, 3.5, SbuClientGameTest.skyblockItem(Items.DIAMOND_SWORD,
                    "ASPECT_OF_THE_DRAGONS", "Aspect of the Dragons", "LEGENDARY SWORD"), 0, 0, 0);
            item.setNoGravity(true);
            item.setNeverPickUp();
            item.setUUID(CONTROL);
            s.overworld().addFreshEntity(item);
        });
        context.waitTicks(20);
        feature("drop-outline", "performance.drop_outline.enabled");
        noControl();

        // The game draws no block outline while its HUD is hidden.
        look(new View("block", "0.5 150 0.5 0 60"));
        context.runOnClient(c -> {
            c.gui.hud.toggle();
            mod.kernel().settings().override(BlockOutline.WHEN, "always");
            mod.kernel().settings().override(BlockOutline.STRENGTH, 100L);
            mod.kernel().settings().override(BlockOutline.FILL, 20L);
        });
        context.waitTicks(20);
        feature("block-outline", "world.block_outline.enabled");
        context.runOnClient(c -> {
            c.gui.hud.toggle();
            for (Setting<?> setting : List.of(BlockOutline.WHEN, BlockOutline.STRENGTH, BlockOutline.FILL)) {
                mod.kernel().settings().clearOverride(setting);
            }
        });

        island("mining_3");
        context.runOnClient(c -> c.options.cloudStatus().set(CloudStatus.FANCY));
        look(new View("sky", "0.5 150 0.5 0 -40"));
        feature("hidden-clouds", "performance.sky.enabled");
        context.runOnClient(c -> c.options.cloudStatus().set(CloudStatus.OFF));

        island("crimson_isle");
        context.runOnClient(c -> mod.kernel().settings().override(LavaView.WHEN, "island"));
        look(new View("lava", "0.5 150 -2.5 180 35"));
        feature("lava-surface", "fishing.lava_view.enabled");
        look(new View("in-lava", "0.5 148 -8.5 180 0"));
        feature("lava-fog", "fishing.lava_view.enabled");
        context.runOnClient(c -> mod.kernel().settings().clearOverride(LavaView.WHEN));

        island("hub");
        time(18000);
        command("effect give @a minecraft:night_vision infinite 0 true");
        context.runOnClient(c -> mod.kernel().settings().override(NightVision.STRENGTH, 20L));
        look(new View("night", "0.5 150 0.5 0 0"));
        feature("night-vision", "performance.night_vision.enabled");
        context.runOnClient(c -> mod.kernel().settings().clearOverride(NightVision.STRENGTH));
        command("effect clear @a minecraft:night_vision");
        time(4000);
    }

    /** A frozen world may not tell the client about a new time. */
    private void time(int time) {
        command("tick unfreeze");
        command("time set " + time);
        context.waitTicks(40);
        command("tick freeze");
    }

    private void mark(String name, boolean visible, Shape shape) {
        var handle = context.computeOnClient(c -> mod.kernel().services().get(WorldShapes.class).add(List.of()));
        Result result;
        try {
            drawnFrames = true;
            result = compare(name, () -> shapes(handle, List.of(shape)), () -> shapes(handle, List.of()));
        } finally {
            drawnFrames = false;
            context.runOnClient(c -> handle.close());
        }
        // A pack's exposure drifts by a few steps over large areas, which is not a mark.
        if (visible) judged("the mark is seen", name, result, !result.same() && result.changes().strongest() >= MARK_STRENGTH);
        else same("the wall hides the mark", name, result);
    }

    private void shapes(WorldShapes.Handle handle, List<Shape> shapes) {
        context.runOnClient(c -> handle.set(shapes));
        context.waitTicks(10);
    }

    private void named() {
        world.getServer().runOnServer(s -> {
            ArmorStand stand = new ArmorStand(s.overworld(), -2.5, 150, 6);
            stand.setUUID(CONTROL);
            stand.setInvisible(true);
            stand.setNoGravity(true);
            stand.setCustomName(Component.literal("[Lv42] Crypt Ghoul 2,000"));
            stand.setCustomNameVisible(true);
            s.overworld().addFreshEntity(stand);
        });
        context.waitTicks(45);
    }

    /**
     * A render setting on against off. A pack may replace what the setting changes, so with the pack on the result is
     * only written down; without the pack the setting must work, or the scene is wrong. Lava and sky move by
     * themselves, so there a comparison may not be possible at all: look at those pictures.
     */
    private void feature(String name, String enabled) {
        var setting = Setting.toggle(enabled, false);
        Result result = compare(name, () -> override(setting, true), () -> override(setting, false));
        context.runOnClient(c -> {
            mod.kernel().settings().clearOverride(setting);
            mod.kernel().features().refresh();
        });
        if (pack.equals("pack-off") && result.possible()) {
            differs("the setting changes the picture", name, result);
            return;
        }
        report.accept(pack + ", " + name + ": " + (!result.possible() ? "NOT POSSIBLE, moves by itself"
                : result.same() ? "NO EFFECT" : "works") + ": " + result);
    }

    private void override(Setting<Boolean> setting, boolean on) {
        context.runOnClient(c -> {
            mod.kernel().settings().override(setting, on);
            mod.kernel().features().refresh();
        });
        context.waitTicks(30);
    }

    // Pictures

    private void same(String what, String name, Result result) {
        judged(what, name, result, result.same());
    }

    private void differs(String what, String name, Result result) {
        judged(what, name, result, !result.same());
    }

    /** A comparison that chance alone could decide fails as such; it never passes. */
    private void judged(String what, String name, Result result, boolean good) {
        report.accept(pack + ", " + name + ", " + what + ": "
                + (!result.possible() ? "NOT POSSIBLE" : good ? "yes" : "NO") + ": " + result);
        String full = what + ", " + pack + ", " + name;
        if (result.possible()) check.accept(full, good);
        else check.accept("comparison possible: " + full, false);
    }

    /** Setting a, b, b and a again, so that a slow drift touches both alike. */
    private Result compare(String name, Runnable a, Runnable b) {
        a.run();
        BufferedImage a1 = shot(name, "a1");
        b.run();
        BufferedImage b1 = shot(name, "b1");
        context.waitTicks(20);
        BufferedImage b2 = shot(name, "b2");
        a.run();
        BufferedImage a2 = shot(name, "a2");
        Result result = PictureDiff.between(a1, b1, b2, a2);
        try {
            ImageIO.write(PictureDiff.picture(a1, result.changes()), "png", file(name, "difference").toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return result;
    }

    private Path file(String name, String picture) {
        return pictures.resolve(pack).resolve(name + "-" + picture + ".png");
    }

    private BufferedImage shot(String name, String picture) {
        Path file = file(name, picture);
        try {
            Files.createDirectories(file.getParent());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (drawnFrames) return drawn(file);
        String stem = file.getFileName().toString().replace(".png", "");
        Path taken = context.takeScreenshot(
                TestScreenshotOptions.of(stem).disableCounterPrefix().withDestinationDir(file.getParent()));
        try {
            return lastPicture = ImageIO.read(taken.toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * {@code takeScreenshot} draws its frame inside the game tick, where world shapes go to the tick's collector and
     * never reach the picture.
     */
    private BufferedImage drawn(Path file) {
        var written = new CompletableFuture<Void>();
        context.runOnClient(c -> Screenshot.takeScreenshot(c.gameRenderer.mainRenderTarget(), image -> {
            try (image) {
                image.writeToFile(file);
                written.complete(null);
            } catch (IOException | RuntimeException e) {
                written.completeExceptionally(e);
            }
        }));
        context.waitFor(c -> written.isDone());
        written.join();
        try {
            return lastPicture = ImageIO.read(file.toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void look(View view) {
        command("tp @a " + view.place());
        context.waitTicks(60);
    }

    private void smartSkip(boolean on) {
        context.runOnClient(c -> {
            mod.kernel().settings().set(SMART_SKIP, on);
            mod.kernel().features().refresh();
        });
        context.waitTicks(45);
    }

    private void island(String mode) {
        context.runOnClient(c -> {
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, mode, null));
            mod.kernel().features().refresh();
        });
        context.waitTicks(10);
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }
}
