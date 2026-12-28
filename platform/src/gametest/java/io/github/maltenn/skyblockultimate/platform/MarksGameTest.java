package io.github.maltenn.skyblockultimate.platform;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.systems.RenderSystem;
import com.sun.management.ThreadMXBean;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.platform.capture.CaptureHooks;
import io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.SimpleGizmoCollector;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Blocks;

/**
 * {@code -PsbuMarks}: what our marks in the world cost per frame, and what the mod costs per frame and tick in an
 * ordinary world with its features off, at their defaults and all on. Vertices and bytes hardly depend on the machine.
 */
final class MarksGameTest {
    private static final int WARMUP = 300;
    private static final int ROUNDS = 200;
    /** Two pictures with the same marks: how far a line's rim may move, how much a colour, and pixels without a match. */
    private static final int NEAR = 4, TONE = 24, STRAY = 20;
    private static final ThreadMXBean THREADS = (ThreadMXBean) ManagementFactory.getThreadMXBean();
    /** One event each frame gives the context; the game keeps using the same object. */
    private static LevelSubmitContext submit;

    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final Consumer<String> report;

    MarksGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check, Consumer<String> report) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
        this.report = report;
    }

    void run() {
        String part = System.getProperty("sbu.gametest.marks.part", "");
        run("time set noon");
        run("gamemode creative @a");
        run("tp @a 0.5 -58 0.5 0 4");
        context.runOnClient(c -> c.options.cloudStatus().set(CloudStatus.OFF));
        int failures = WorldShapeRenderer.failures();
        if (part.isEmpty() || part.equals("shapes")) shapes();
        if (part.isEmpty() || part.equals("pictures")) pictures();
        if (part.isEmpty() || part.equals("reads")) reads();
        if (part.isEmpty() || part.equals("world")) ordinary();
        check.accept("every mark drew", WorldShapeRenderer.failures() == failures);
    }

    /** Every kind of mark by itself, then a mix, all around the player from 4 to 120 blocks away. */
    private void shapes() {
        boolean anywhere = WorldShapeRenderer.drawAnywhere;
        LevelRenderEvents.BEFORE_GIZMOS.register(c -> submit = c);
        WorldShapeRenderer.drawAnywhere = true;
        context.waitTicks(20);
        cost("no marks", 0, i -> null);
        cost("edges", 200, MarksGameTest::edges);
        cost("boxes", 200, MarksGameTest::box);
        cost("beams", 200, i -> new Shape.Beam(at(i), colour(i)));
        cost("labels", 200, i -> new Shape.Label(at(i), "Burrow " + i, colour(i), i % 2 == 0, true));
        cost("rings", 20, i -> new Shape.Round(at(i), 3, colour(i), false));
        cost("balls", 20, i -> new Shape.Round(at(i), 3, colour(i), true));
        cost("bars", 40, i -> new Shape.Bar(at(i), i % 10 / 10.0, colour(i), "12.3M", i % 7 == 0));
        cost("guide line", 200, MarksGameTest::way);
        cost("guide dots", 200, i -> dots(i, WalkedPaths.Ground.WALKED));
        cost("open guide dots", 200, i -> dots(i, WalkedPaths.Ground.MAPPED));
        cost("mix", 20, MarksGameTest::mix);
        cost("mix", 200, MarksGameTest::mix);
        WorldShapeRenderer.drawAnywhere = anywhere;
    }

    static Vec3 at(int i) {
        double angle = i * 2.39996323;
        double distance = 4 + (i * 0.7548776662) % 1 * 116;
        return new Vec3(0.5 + Math.sin(angle) * distance, -60 + i % 9, 0.5 + Math.cos(angle) * distance);
    }

    private static int colour(int i) {
        return 0xFF000000 | i * 0x3A5F17 & 0xFFFFFF;
    }

    private static Box around(Vec3 at) {
        return new Box(at, at.add(1, 1 + at.y() % 1, 1));
    }

    private static Shape edges(int i) {
        return new Shape.Outline(around(at(i)), colour(i), false, i % 2 == 0);
    }

    private static Shape box(int i) {
        return new Shape.Outline(around(at(i)), colour(i), true, i % 2 == 0);
    }

    /** A long way over the ground, one block a step: ahead, past the player and on behind. */
    private static Shape way(int i) {
        return new Shape.Line(new Vec3(2 + Math.sin(i / 9.0) * 6, -59.8, 100 - i),
                new Vec3(2 + Math.sin((i + 1) / 9.0) * 6, -59.8, 99 - i), 0xFF7AA2F7, false);
    }

    private static Shape dots(int i, WalkedPaths.Ground ground) {
        var line = (Shape.Line) way(i);
        return new Shape.Line(line.from(), line.to(), line.argb(), false, ground);
    }

    /** A place as most features mark it, some with a beam, and a few areas between them. */
    static Shape mix(int i) {
        return switch (i % 10) {
            case 0, 3, 6 -> box(i);
            case 1, 4, 7, 9 -> new Shape.Label(at(i - 1).add(.5, 1.6, .5), "Fairy Soul", colour(i), true, true);
            case 2 -> new Shape.Beam(at(i), colour(i));
            case 5 -> way(i);
            default -> edges(i);
        };
    }

    private void cost(String name, int count, IntFunction<Shape> kind) {
        List<Shape> all = new ArrayList<>();
        for (int i = 0; i < count; i++) all.add(kind.apply(i));
        Subscription marks = context.computeOnClient(c -> mod.kernel().services().get(WorldShapes.class).add(all));
        context.waitTicks(5);
        report.accept(context.computeOnClient(c -> {
            try {
                return marks(c, count + " " + name);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }));
        if (name.equals("mix") && count == 200) DrawnFrame.save(context, FabricLoader.getInstance().getGameDir().resolve("screenshots/sbu-marks-mix.png"));
        context.runOnClient(c -> marks.close());
    }

    /**
     * Marks that cannot be on screen are not drawn. With and without them the picture must show the same marks. Not to the
     * pixel: which of two see-through lines comes first may change, and with it the side of a line its dark rim is on.
     */
    private void pictures() {
        boolean anywhere = WorldShapeRenderer.drawAnywhere;
        WorldShapeRenderer.drawAnywhere = true;
        run("gamerule advance_time false");
        // Something to stand on, or the player falls through the pictures.
        run("setblock 0 -57 0 minecraft:barrier");
        context.runOnClient(c -> {
            if (!c.gui.hud.isHidden()) c.gui.hud.toggle();
        });
        List<Shape> all = new ArrayList<>();
        for (int i = 0; i < 260; i++) all.add(every(i));
        Subscription marks = context.computeOnClient(c -> mod.kernel().services().get(WorldShapes.class).add(all));
        int same = 0, views = 0, unsteady = 0, shown = 0;
        for (int yaw = 0; yaw < 360; yaw += 45) {
            for (int pitch : new int[] {-70, 5, 60}) {
                float turn = yaw + pitch * .3f;
                run(String.format(Locale.ROOT, "tp @a 0.5 -56 0.5 %.1f %d", turn, pitch));
                context.waitTicks(4);
                BufferedImage a1 = picture(false), b1 = picture(true), b2 = picture(true), a2 = picture(false);
                WorldShapeRenderer.drawAnywhere = false;
                BufferedImage none = picture(false);
                WorldShapeRenderer.drawAnywhere = true;
                if (lost(a1, none) > STRAY) shown++;
                views++;
                int moved = different(a1, a2) + different(b1, b2);
                if (moved > 0) unsteady++;
                if (lost(a1, b1) <= STRAY || lost(a2, b2) <= STRAY) same++;
                else {
                    String line = "PICTURES yaw " + turn + " pitch " + pitch + ": " + lost(a1, b1)
                            + " px have no match, " + different(a1, b1) + " px differ, " + moved + " px by themselves";
                    report.accept(line);
                    System.out.println(line);
                    keep(a1, "sbu-marks-differ-" + yaw + "-" + pitch + "-left-out.png");
                    keep(b1, "sbu-marks-differ-" + yaw + "-" + pitch + "-all.png");
                }
            }
        }
        report.accept("PICTURES " + same + " of " + views + " views the same, " + unsteady + " not steady by themselves");
        report.accept("PICTURES marks in " + shown + " of " + views + " views");
        check.accept("the pictures show the marks", shown == views);
        check.accept("no mark in view is left out", same == views);
        run("setblock 0 -57 0 minecraft:air");
        context.runOnClient(c -> {
            marks.close();
            if (c.gui.hud.isHidden()) c.gui.hud.toggle();
        });
        WorldShapeRenderer.drawAnywhere = anywhere;
    }

    /** All kinds of marks, from right beside the player to 120 blocks away. */
    private static Shape every(int i) {
        Vec3 at = i % 3 == 0 ? near(i) : at(i);
        return switch (i % 13) {
            case 0 -> new Shape.Round(at, 1 + i % 7, colour(i), false);
            case 1 -> new Shape.Round(at, 1 + i % 5, colour(i), true);
            case 2 -> new Shape.Bar(at, .6, colour(i), "12.3M", i % 2 == 0);
            case 3 -> new Shape.Quad(at, at.add(2, 0, 1), at.add(2, 3, 1), at.add(0, 3, 0), 0x80000000 | colour(i) & 0xFFFFFF);
            case 4 -> new Shape.Line(at, near(i * 7), colour(i), i % 2 == 0);
            case 5 -> new Shape.Outline(new Box(at.add(-9, 0, -9), at.add(9, 4, 9)), colour(i), i % 2 == 0, true);
            case 6 -> new Shape.Label(at, "A very long label to reach into the picture " + i, colour(i), true, true);
            case 7 -> new Shape.Ghost("minecraft:stone", List.of(at), .5, List.of(new Box(new Vec3(0, 0, 0), new Vec3(1, 1, 1))),
                    colour(i));
            case 8 -> dots(i, i % 2 == 0 ? WalkedPaths.Ground.WALKED : WalkedPaths.Ground.MAPPED);
            default -> mix(i);
        };
    }

    private static Vec3 near(int i) {
        return new Vec3(.5 + Math.sin(i * 2.4) * (1.5 + i % 4), -57 + i % 4, .5 + Math.cos(i * 2.4) * (1.5 + i % 4));
    }

    private BufferedImage picture(boolean all) {
        WorldShapeRenderer.drawUnseen = all;
        try {
            Path file = FabricLoader.getInstance().getGameDir().resolve("screenshots/sbu-marks-view.png");
            context.waitTicks(3);
            DrawnFrame.save(context, file);
            BufferedImage picture = ImageIO.read(file.toFile());
            Files.delete(file);
            return picture;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            WorldShapeRenderer.drawUnseen = false;
        }
    }

    private static void keep(BufferedImage picture, String name) {
        try {
            ImageIO.write(picture, "png", FabricLoader.getInstance().getGameDir().resolve("screenshots").resolve(name).toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Pixels of either picture whose colour the other one does not have within four pixels. A mark that is gone leaves hundreds. */
    private static int lost(BufferedImage a, BufferedImage b) {
        int count = 0;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                if (a.getRGB(x, y) != b.getRGB(x, y) && (!near(b, x, y, a.getRGB(x, y)) || !near(a, x, y, b.getRGB(x, y)))) count++;
            }
        }
        return count;
    }

    private static boolean near(BufferedImage picture, int x, int y, int rgb) {
        for (int v = Math.max(0, y - NEAR); v <= Math.min(picture.getHeight() - 1, y + NEAR); v++) {
            for (int u = Math.max(0, x - NEAR); u <= Math.min(picture.getWidth() - 1, x + NEAR); u++) {
                int other = picture.getRGB(u, v);
                if (Math.abs((other >> 16 & 255) - (rgb >> 16 & 255)) <= TONE && Math.abs((other >> 8 & 255) - (rgb >> 8 & 255)) <= TONE
                        && Math.abs((other & 255) - (rgb & 255)) <= TONE) return true;
            }
        }
        return false;
    }

    private static int different(BufferedImage a, BufferedImage b) {
        int count = 0;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) if (a.getRGB(x, y) != b.getRGB(x, y)) count++;
        }
        return count;
    }

    /** What reading the game costs: blocks, the sidebar, the tab list and a full menu, and the chat while it shows. */
    private void reads() {
        island("hub", "Village");
        blocks();
        for (int i = 0; i < 14; i++) {
            run("tellraw @a [{text:\"[MVP+] \",color:aqua},{text:\"Somebody" + i + "\",color:aqua},{text:\": \",color:white},"
                    + "{text:\"an ordinary line of chat, about as long as people write\",color:white}]");
        }
        context.waitTicks(5);
        report.accept(context.computeOnClient(c -> sample("chat", "14 new lines", 400, () -> hud(c))));
        context.waitTicks(260);
        report.accept(context.computeOnClient(c -> sample("chat", "faded away", 400, () -> hud(c))));
        SbuClientGameTest.sidebar(world, SbuClientGameTest.SIDEBAR);
        context.waitTicks(10);
        report.accept(context.computeOnClient(c -> sample("sidebar", "a frame a tick later", 20, () -> {
            var wait = System.nanoTime() + 51_000_000;
            while (System.nanoTime() < wait) Thread.onSpinWait();
            hud(c);
        })));
        report.accept(context.computeOnClient(c -> sample("sidebar", "changed, one tick", 400, () -> {
            CaptureHooks.scoreboardChanged();
            tick(c);
        })));
        context.runOnClient(MarksGameTest::people);
        report.accept(context.computeOnClient(c -> sample("tab list", "80 lines, one tick", 400, () -> {
            CaptureHooks.tabListChanged();
            tick(c);
        })));
        world.getServer().runOnServer(MarksGameTest::menu);
        context.waitTicks(20);
        report.accept(context.computeOnClient(c -> sample("menu", "54 items, one tick", 400, () -> {
            CaptureHooks.menuChanged();
            tick(c);
        })));
        report.accept(context.computeOnClient(c -> sample("menu", "54 items, HUD and menu", 400, () -> hud(c))));
        context.runOnClient(c -> c.player.closeContainer());
        run("scoreboard objectives remove sbu");
        context.waitTicks(5);
    }

    private static void hud(Minecraft client) {
        client.gui.extractRenderState(client.getDeltaTracker(), client.gui.screen() == null, true);
    }

    private static void tick(Minecraft client) {
        ClientTickEvents.END_CLIENT_TICK.invoker().onEndTick(client);
    }

    /** Nests on both sides of chunk and section borders, some out of reach. The reader must find just those in reach. */
    private void blocks() {
        run("tp @a 14.5 -50 14.5 0 0");
        for (String at : List.of("15 -50 15", "16 -49 16", "2 -62 26", "26 -38 2", "27 -50 14", "14 -37 14", "46 -50 14",
                "-18 -48 -18", "47 -50 14", "15 -60 40")) {
            run("setblock " + at + " minecraft:bee_nest");
        }
        context.waitTicks(20);
        var near = context.computeOnClient(c -> mod.kernel().services().get(Mobs.class).watchBlocks(Set.of("minecraft:bee_nest")));
        context.waitTicks(10);
        reach("near", 12, 12);
        var wide = context.computeOnClient(c -> mod.kernel().services().get(Mobs.class)
                .watchBlocks(Set.of("minecraft:bee_nest"), 32, 12));
        context.waitTicks(10);
        reach("32 around", 32, 12);
        context.runOnClient(c -> {
            wide.close();
            near.close();
        });
        run("tp @a 0.5 -60 0.5 0 0");
    }

    private void reach(String name, int around, int high) {
        context.runOnClient(c -> {
            Set<String> expected = new TreeSet<>();
            var center = c.player.blockPosition();
            for (var pos : BlockPos.betweenClosed(center.offset(-around, -high, -around), center.offset(around, high, around))) {
                if (c.level.getBlockState(pos).is(Blocks.BEE_NEST)) expected.add(pos.toShortString());
            }
            Set<String> found = new TreeSet<>();
            for (var seen : mod.kernel().services().get(Mobs.class).blocks()) {
                found.add(BlockPos.containing(seen.position().x(), seen.position().y(), seen.position().z()).toShortString());
            }
            check.accept("blocks " + name + ": " + expected, expected.size() > 2 && expected.equals(found));
            report.accept(sample("watched blocks", name + ", 4 ticks", 200, () -> {
                for (int i = 0; i < 4; i++) tick(c);
            }));
        });
    }

    /** A full lobby in the tab list. */
    private static void people(Minecraft client) {
        try {
            Field field = ClientPacketListener.class.getDeclaredField("listedPlayers");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            var listed = (Set<PlayerInfo>) field.get(client.getConnection());
            for (int i = 0; i < 80; i++) {
                var info = new PlayerInfo(new GameProfile(new UUID(7, i), "!line" + i), false);
                info.setTabListDisplayName(Component.literal("[" + i + "] ").withStyle(ChatFormatting.DARK_GRAY)
                        .append(Component.literal("Somebody" + i).withStyle(ChatFormatting.GREEN))
                        .append(Component.literal(" (Mage XLII)").withStyle(ChatFormatting.WHITE)));
                listed.add(info);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A chest of items as the server sends them, with lore and data. */
    private static void menu(MinecraftServer server) {
        var chest = new SimpleContainer(54);
        for (int i = 0; i < 54; i++) {
            var stack = new ItemStack(Items.DIAMOND_SWORD);
            List<Component> lore = new ArrayList<>();
            for (int k = 0; k < 14; k++) {
                lore.add(Component.literal("Damage: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("+" + i + k).withStyle(ChatFormatting.RED)));
            }
            stack.set(DataComponents.CUSTOM_NAME, Component.literal("Sword " + i).withStyle(ChatFormatting.GOLD));
            stack.set(DataComponents.LORE, new ItemLore(lore));
            var data = new CompoundTag();
            data.putString("id", "ASPECT_OF_THE_END");
            data.putString("uuid", new UUID(3, i).toString());
            var enchantments = new CompoundTag();
            for (String each : List.of("sharpness", "looting", "critical", "smite", "vampirism", "luck")) enchantments.putInt(each, 5);
            data.put("enchantments", enchantments);
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
            chest.setItem(i, stack);
        }
        server.getPlayerList().getPlayers().getFirst().openMenu(new SimpleMenuProvider(
                (id, inventory, player) -> ChestMenu.sixRows(id, inventory, chest), Component.literal("Auctions Browser")));
    }

    /** From our listeners to finished vertices, as the game does it in a frame, without the graphics card. */
    private static String marks(Minecraft client, String scene) throws ReflectiveOperationException {
        FeatureRenderDispatcher features = client.gameRenderer.featureRenderDispatcher();
        Field bufferField = FeatureRenderDispatcher.class.getDeclaredField("stagedVertexBuffer");
        bufferField.setAccessible(true);
        StagedVertexBuffer vertices = (StagedVertexBuffer) bufferField.get(features);
        var camera = submit.levelState().cameraRenderState;
        int[] sizes = new int[3];
        var own = new Sample();
        var whole = new Sample();
        for (int i = -WARMUP; i < ROUNDS; i++) {
            whole.start();
            own.start();
            var collector = new SimpleGizmoCollector();
            var collecting = Gizmos.withCollector(collector);
            LevelRenderEvents.BEFORE_GIZMOS.invoker().beforeGizmos(submit);
            collecting.close();
            own.stop(i);
            var plain = new DrawableGizmoPrimitives();
            var top = new DrawableGizmoPrimitives();
            var gizmos = collector.drainGizmos();
            for (var gizmo : gizmos) gizmo.gizmo().emit(gizmo.isAlwaysOnTop() ? top : plain, 1);
            var storage = new SubmitNodeStorage();
            plain.submit(storage, camera, false);
            top.submit(storage, camera, true);
            var stack = RenderSystem.getModelViewStack();
            stack.pushMatrix();
            stack.mul(camera.viewRotationMatrix);
            FeatureRenderDispatcher.PreparedFrame frame = features.prepareFrame(storage);
            stack.popMatrix();
            whole.stop(i);
            sizes[0] = gizmos.size();
            sizes[1] = 0;
            Field draws = StagedVertexBuffer.class.getDeclaredField("draws");
            draws.setAccessible(true);
            Field count = StagedVertexBuffer.Draw.class.getDeclaredField("vertexCount");
            count.setAccessible(true);
            var batches = (List<?>) draws.get(vertices);
            for (Object draw : batches) sizes[1] += count.getInt(draw);
            sizes[2] = batches.size();
            frame.close();
            vertices.endFrame();
        }
        return String.format(Locale.ROOT, "MARKS %-16s %4d gizmos %6d vertices %3d batches | ours %s | with the game's part %s",
                scene, sizes[0], sizes[1], sizes[2], own, whole);
    }

    /** Median time and bytes of the client thread. */
    private static final class Sample {
        private final long[] nanos = new long[ROUNDS];
        private final long[] bytes = new long[ROUNDS];
        private long time;
        private long before;

        void start() {
            before = THREADS.getCurrentThreadAllocatedBytes();
            time = System.nanoTime();
        }

        void stop(int round) {
            long after = System.nanoTime();
            long now = THREADS.getCurrentThreadAllocatedBytes();
            if (round < 0) return;
            nanos[round] = after - time;
            bytes[round] = now - before;
        }

        @Override
        public String toString() {
            long[] sorted = nanos.clone();
            Arrays.sort(sorted);
            long[] sizes = bytes.clone();
            Arrays.sort(sizes);
            return String.format(Locale.ROOT, "%7.1f us %,9d B (mean %,d B)", sorted[ROUNDS / 2] / 1000.0,
                    sizes[ROUNDS / 2], Arrays.stream(bytes).sum() / ROUNDS);
        }
    }

    /** People, mobs with tags and bare stands; the same world with the mod asleep, at its defaults and all on. */
    private void ordinary() {
        run("tp @a 0.5 -60 0.5 0 0");
        context.runOnClient(c -> CrowdKinds.players(c.level, 40));
        world.getServer().runOnServer(s -> CrowdKinds.mobs(s.overworld(), 60));
        for (int i = 0; i < 60; i++) {
            Vec3 at = at(i);
            run(String.format(Locale.ROOT, "summon armor_stand %.2f %.2f %.2f {Invisible:1b,NoGravity:1b,Marker:1b,"
                    + "CustomNameVisible:1b,CustomName:[{text:\"[Lv%d] \",color:gray},{text:\"Crypt Ghoul \",color:red},"
                    + "{text:\"%d\",color:green}]}", at.x() / 3, -58.5, at.z() / 3, i, i * 37));
        }
        context.waitTicks(60);
        scene("not on SkyBlock");
        island("hub", "Village");
        scene("Hub, defaults");
        CardSheet.collect(context, mod);
        island("hub", "Village");
        scene("Hub, everything on");
        island("dungeon", "The Catacombs (F7)");
        scene("Dungeon, everything on");
        island("garden", "The Garden");
        scene("Garden, everything on");
        context.runOnClient(c -> CrowdKinds.removePlayers(c.level));
        run("kill @e[type=!player]");
    }

    private void scene(String name) {
        context.waitTicks(40);
        for (String line : context.computeOnClient(c -> {
            var lines = new ArrayList<String>();
            lines.add(sample(name, "frame", 30, () -> c.renderFrame(true)));
            lines.add(sample(name, "extract the HUD", 1000,
                    () -> hud(c)));
            // Mobs and blocks are read every fourth tick.
            lines.add(sample(name, "our four ticks", 300, () -> {
                for (int i = 0; i < 4; i++) tick(c);
            }));
            lines.add(sample(name, "100 particles", 100, () -> {
                for (int i = 0; i < 100; i++) c.particleEngine.createParticle(ParticleTypes.CRIT, 0, 300, 0, 0, 0, 0);
            }));
            var spot = new BlockPos(5, 200, 5);
            lines.add(sample(name, "100 block updates", 100, () -> {
                for (int i = 0; i < 100; i++) {
                    c.level.setServerVerifiedBlockState(spot, (i % 2 == 0 ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 0);
                }
            }));
            return lines;
        })) report.accept(line);
    }

    private static String sample(String scene, String what, int warmup, Runnable work) {
        var sample = new Sample();
        for (int i = -warmup; i < ROUNDS; i++) {
            sample.start();
            work.run();
            sample.stop(i);
        }
        return String.format(Locale.ROOT, "WORLD %-24s %-18s %s", scene, what, sample);
    }

    private void island(String mode, String area) {
        context.runOnClient(c -> {
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, mode, null));
            mod.session().accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                    List.of(GameText.of("12/22/26 m12B"), GameText.of(" \u23E3 " + area))));
            mod.kernel().features().refresh();
        });
        context.waitTicks(20);
    }

    private void run(String command) {
        world.getServer().runCommand(command);
    }
}
