package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sun.management.ThreadMXBean;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * {@code -PsbuCrowd}: a made-up crowd of SkyBlock-style armor stands, and what one frame and one tick of
 * it cost the client thread. Work counts and allocated bytes hardly depend on the machine; times do.
 */
final class CrowdGameTest {
    private static final int BARE = 250;
    private static final int NAMED = 150;
    private static final int FAR = 100;
    private static final int HEADS = 60;
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.smart_skip.enabled", true);
    private static final int WARMUP = 400;
    private static final int ROUNDS = 400;

    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final Consumer<String> report;

    CrowdGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                  BiConsumer<String, Boolean> check, Consumer<String> report) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
        this.report = report;
    }

    void run() {
        world.getServer().runCommand("time set 4000");
        world.getServer().runCommand("gamemode creative @a");
        world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
        world.getServer().runOnServer(server -> spawn(server.overworld()));
        context.runOnClient(c -> mod.session().accept(
                new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub")));
        context.waitTicks(60);
        check.accept("smart skip hooks applied", context.computeOnClient(c -> UnseenWork.available()));
        smartSkip(false);
        measure("smart skip off");
        smartSkip(true);
        measure("smart skip on");
        check.accept("smart skip counts its entities", context.computeOnClient(c ->
                mod.services().renderLimits().unseenEntities()) > 0);
        samePictures();
        minecarts();
    }

    private void smartSkip(boolean on) {
        context.runOnClient(c -> {
            mod.kernel().settings().set(ENABLED, on);
            mod.kernel().features().refresh();
        });
        context.waitTicks(45);
    }

    /** Everything held still, with and without: not one pixel may differ. */
    private void samePictures() {
        var server = world.getServer();
        server.runOnServer(s -> edgeCases(s.overworld()));
        context.runOnClient(c -> {
            c.options.cloudStatus().set(CloudStatus.OFF);
            if (!c.gui.hud.isHidden()) c.gui.hud.toggle();
        });
        context.waitTicks(40);
        server.runCommand("tick freeze");
        for (String view : List.of("0.5 -60 0.5 0 0", "0.5 -56 0.5 0 12", "8.5 -58 20.5 60 0")) {
            server.runCommand("tp @a " + view);
            smartSkip(true);
            BufferedImage on = shot("sbu-crowd-on");
            int skipped = context.computeOnClient(c -> mod.services().renderLimits().unseenEntities());
            smartSkip(false);
            BufferedImage off = shot("sbu-crowd-off");
            BufferedImage again = shot("sbu-crowd-off-again");
            check.accept("the scene stands still from " + view, differing(off, again) == 0);
            int changed = differing(on, off);
            report.accept("CROWD picture from " + view + ": " + changed + " pixels differ, " + skipped + " skipped");
            check.accept("smart skip changes no pixel from " + view, changed == 0 && skipped > 0);
        }
        server.runCommand("tick unfreeze");
        smartSkip(true);
    }

    /** Stands that look bare but do show something, close to the camera. */
    private static void edgeCases(ServerLevel level) {
        for (int i = 0; i < 6; i++) {
            ArmorStand stand = new ArmorStand(level, -1.5 + i * 0.8, -59.5, 5);
            stand.setInvisible(i != 5);
            stand.setNoGravity(true);
            switch (i) {
                case 0 -> stand.setGlowingTag(true);
                case 1 -> stand.setRemainingFireTicks(100_000);
                case 2 -> stand.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
                case 3 -> stand.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                case 4 -> stand.setCustomNameVisible(true);
                default -> { }
            }
            level.addFreshEntity(stand);
        }
    }

    /** With a minecart in the world, stands search and push again. */
    private void minecarts() {
        ArmorStand stand = context.computeOnClient(c -> {
            for (Entity entity : c.level.entitiesForRendering()) if (entity instanceof ArmorStand s) return s;
            throw new IllegalStateException("no stand");
        });
        context.waitTicks(2);
        check.accept("no minecart, no search", context.computeOnClient(c -> UnseenWork.nothingToPush(stand)));
        world.getServer().runCommand("summon minecart 0.5 -60 4.5");
        context.waitTicks(10);
        check.accept("a minecart brings the search back",
                context.computeOnClient(c -> !UnseenWork.nothingToPush(stand)));
    }

    private BufferedImage shot(String name) {
        try {
            return ImageIO.read(context.takeScreenshot(name).toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static int differing(BufferedImage a, BufferedImage b) {
        int changed = 0;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                if (a.getRGB(x, y) != b.getRGB(x, y)) changed++;
            }
        }
        return changed;
    }

    private static void spawn(ServerLevel level) {
        for (int i = 0; i < BARE; i++) place(level, i, 6, 28, null, false);
        for (int i = 0; i < NAMED; i++) place(level, i + 1000, 8, 40, name(i), false);
        for (int i = 0; i < FAR; i++) place(level, i + 2000, 67, 76, name(i), false);
        for (int i = 0; i < HEADS; i++) place(level, i + 3000, 8, 30, null, true);
    }

    /** Spread over a wedge in front of the player, the same every run. */
    private static void place(ServerLevel level, int seed, double from, double to, Component name, boolean head) {
        double angle = (((seed * 0.6180339887) % 1) - 0.5) * 0.9;
        double distance = from + ((seed * 0.7548776662) % 1) * (to - from);
        ArmorStand stand = new ArmorStand(level, 0.5 - Math.sin(angle) * distance, -60 + (seed % 5) * 0.4,
                0.5 + Math.cos(angle) * distance);
        stand.setInvisible(true);
        stand.setNoGravity(true);
        if (name != null) {
            stand.setCustomName(name);
            stand.setCustomNameVisible(true);
        }
        if (head) stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.PLAYER_HEAD));
        level.addFreshEntity(stand);
    }

    /** Built like a Hypixel mob tag: many short coloured parts. */
    private static Component name(int i) {
        return Component.empty()
                .append(Component.literal("[").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal("Lv" + (i % 90 + 1)).withStyle(ChatFormatting.GRAY))
                .append(Component.literal("] ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal("Crypt Ghoul ").withStyle(ChatFormatting.RED))
                .append(Component.literal((i * 37 % 2000) + "").withStyle(ChatFormatting.GREEN))
                .append(Component.literal("/").withStyle(ChatFormatting.WHITE))
                .append(Component.literal("2,000").withStyle(ChatFormatting.GREEN))
                .append(Component.literal("❤").withStyle(ChatFormatting.RED));
    }

    private void measure(String scene) {
        report.accept(context.computeOnClient(client -> {
            try {
                return Cost.of(client, scene);
            } catch (ReflectiveOperationException e) {
                check.accept("crowd cost measured: " + e, false);
                return "CROWD " + scene + " unavailable";
            }
        }));
    }

    private static final class Cost {
        private static final ThreadMXBean THREADS = (ThreadMXBean) ManagementFactory.getThreadMXBean();

        static String of(Minecraft client, String scene) throws ReflectiveOperationException {
            Method extract = Arrays.stream(LevelExtractor.class.getDeclaredMethods())
                    .filter(m -> m.getName().equals("extractVisibleEntities")).findFirst().orElseThrow();
            extract.setAccessible(true);
            Method submit = LevelRenderer.class.getDeclaredMethod("submitEntities", PoseStack.class,
                    LevelRenderState.class, SubmitNodeCollector.class);
            submit.setAccessible(true);
            Field stateField = LevelExtractor.class.getDeclaredField("levelRenderState");
            stateField.setAccessible(true);
            LevelRenderState state = (LevelRenderState) stateField.get(client.levelExtractor);
            var camera = client.gameRenderer.mainCamera();
            var frustum = camera.getCullFrustum();
            int[] sizes = new int[2];
            String extracted = time(() -> {
                state.entityRenderStates.clear();
                call(extract, client.levelExtractor, camera, frustum, client.getDeltaTracker(), state);
                sizes[0] = state.entityRenderStates.size();
            });
            String submitted = time(() -> {
                SubmitNodeStorage storage = new SubmitNodeStorage();
                call(submit, client.levelRenderer, new PoseStack(), state, storage);
                sizes[1] = 0;
                storage.drainPhases(phase -> sizes[1]++);
            });
            state.entityRenderStates.clear();
            String ticked = time(() -> client.level.tickEntities());
            return "CROWD " + scene + ": " + client.level.getEntityCount() + " loaded, " + sizes[0]
                    + " extracted | extract " + extracted + " | submit " + submitted + " | tick " + ticked;
        }

        private static void call(Method method, Object target, Object... args) {
            try {
                method.invoke(target, args);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        private static String time(Runnable work) {
            for (int i = 0; i < WARMUP; i++) work.run();
            long[] nanos = new long[ROUNDS];
            long bytes = THREADS.getCurrentThreadAllocatedBytes();
            for (int i = 0; i < ROUNDS; i++) {
                long start = System.nanoTime();
                work.run();
                nanos[i] = System.nanoTime() - start;
            }
            bytes = THREADS.getCurrentThreadAllocatedBytes() - bytes;
            Arrays.sort(nanos);
            return String.format(Locale.ROOT, "%.0f us, %,d B", nanos[ROUNDS / 2] / 1000.0, bytes / ROUNDS);
        }
    }
}
