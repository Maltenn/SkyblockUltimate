package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.ToDoubleFunction;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.CloudStatus;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
    private static final String HUB = "busy hub";
    private static final int ROUNDS = 15;
    /** So many pairs with the same sign happen by chance less than once in a hundred times. */
    private static final int CLEAR = 13;
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.smart_skip.enabled", true);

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
        context.runOnClient(c -> mod.session().accept(
                new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub")));
        check.accept("smart skip hooks applied", context.computeOnClient(c -> UnseenWork.available()));
        String part = System.getProperty("sbu.gametest.crowd.part", "");
        if (part.isEmpty() || part.equals("stands")) stands();
        if (part.isEmpty() || part.equals("kinds")) kinds();
        if (part.isEmpty() || part.startsWith("fps")) fps(part.startsWith("fps-") ? part.substring(4) : "");
        if (part.startsWith("window")) windows(part.startsWith("window-") ? part.substring(7) : "");
        if (part.equals("edges")) edges();
        if (part.equals("names")) hub("", this::names);
        if (part.equals("profile")) hub("", scene -> profile());
        if (part.isEmpty() || part.equals("kinds") || part.equals("pictures")) kindPictures();
    }

    private void stands() {
        world.getServer().runOnServer(server -> spawn(server.overworld()));
        context.waitTicks(60);
        smartSkip(false);
        measure("smart skip off");
        smartSkip(true);
        measure("smart skip on");
        check.accept("smart skip counts its entities", context.computeOnClient(c ->
                mod.services().renderLimits().unseenEntities()) > 0);
        world.getServer().runOnServer(server -> edgeCases(server.overworld()));
        samePictures(List.of("0.5 -60 0.5 0 0", "0.5 -56 0.5 0 12", "8.5 -58 20.5 60 0"));
        // Letters kept from before the fonts changed would show, or draw from a texture that is gone.
        context.runOnClient(c -> c.options.forceUnicodeFont().set(true));
        samePictures(List.of("0.5 -60 0.5 0 0"));
        context.runOnClient(c -> c.options.forceUnicodeFont().set(false));
        context.waitTicks(5);
        minecarts();
    }

    /** One kind at a time in an otherwise empty world: players, mobs, item frames, and head and sign blocks. */
    private void kinds() {
        kinds("", name -> {
            context.waitTicks(40);
            smartSkip(false);
            measure(name + ", warm-up");
            measure(name + ", off");
            smartSkip(true);
            measure(name + ", on");
            context.takeScreenshot("sbu-crowd-" + name.replaceAll("[^a-z0-9]+", "-"));
        });
    }

    /** Whole frames of the armor stands and every kind; {@code only} picks scenes by a part of their name. */
    private void fps(String only) {
        context.runOnClient(c -> {
            if (!c.gui.hud.isHidden()) c.gui.hud.toggle();
        });
        stands(only, this::frames);
        kinds(only, this::frames);
        hub(only, this::frames);
        context.runOnClient(c -> c.gui.hud.toggle());
    }

    private void stands(String only, Consumer<String> look) {
        clear();
        kind("560 armor stands", only, look, () -> world.getServer().runOnServer(server -> spawn(server.overworld())));
    }

    /** The window's own share, with the stands and the players alone and with everything a busy Hub has at once. */
    private void windows(String only) {
        context.runOnClient(c -> {
            if (!c.gui.hud.isHidden()) c.gui.hud.toggle();
        });
        stands(only, this::window);
        clear();
        kind("80 players", only, this::window, () -> context.runOnClient(c -> CrowdKinds.players(c.level, 80)));
        context.runOnClient(c -> CrowdKinds.removePlayers(c.level));
        hub(only, this::window);
        context.runOnClient(c -> c.gui.hud.toggle());
    }

    /** Nothing but frames of the busy hub with Smart skip on, for a recording with {@code -PsbuJfr}. */
    private void profile() {
        smartSkip(true);
        for (int i = 0; i < 60; i++) {
            var frames = context.computeOnClient(client -> {
                try {
                    return CrowdFrames.of(client, new CrowdFrames.Way(false));
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            });
            if (i == 59) report.accept("CROWD PROFILE last second: " + frames);
        }
    }

    /** All crowds at once. Its blocks stay. */
    private void hub(String only, Consumer<String> look) {
        kind(HUB, only, look, () -> {
            context.runOnClient(c -> CrowdKinds.players(c.level, 80));
            world.getServer().runOnServer(s -> {
                spawn(s.overworld());
                CrowdKinds.mobs(s.overworld(), 120);
                CrowdKinds.frames(s.overworld(), 100);
                CrowdKinds.heads(s.overworld(), 300);
                CrowdKinds.signs(s.overworld(), 100);
            });
        });
        context.runOnClient(c -> CrowdKinds.removePlayers(c.level));
        world.getServer().runCommand("kill @e[type=!player]");
    }

    private void clear() {
        world.getServer().runCommand("kill @e[type=!player]");
        world.getServer().runCommand("tp @a 0.5 -60 0.5 0 0");
        context.waitTicks(30);
    }

    private void kinds(String only, Consumer<String> look) {
        var server = world.getServer();
        clear();
        kind("empty", only, look, () -> { });
        kind("80 players", only, look, () -> context.runOnClient(c -> CrowdKinds.players(c.level, 80)));
        context.runOnClient(c -> CrowdKinds.removePlayers(c.level));
        kind("120 mobs", only, look, () -> server.runOnServer(s -> CrowdKinds.mobs(s.overworld(), 120)));
        server.runCommand("kill @e[type=!player]");
        kind("100 item frames", only, look, () -> server.runOnServer(s -> CrowdKinds.frames(s.overworld(), 100)));
        server.runCommand("kill @e[type=!player]");
        kind("300 head blocks", only, look, () -> server.runOnServer(s -> CrowdKinds.heads(s.overworld(), 300)));
        kind("300 head blocks, 100 signs", only, look, () -> server.runOnServer(s -> {
            CrowdKinds.heads(s.overworld(), 300);
            CrowdKinds.signs(s.overworld(), 100);
        }));
    }

    private void kind(String name, String only, Consumer<String> look, Runnable place) {
        if (!name.contains(only)) return;
        place.run();
        look.accept(name);
    }

    /** The edges of models built from fewer parts, over many views, level and tilted: single dots may differ, no line. */
    private void edges() {
        var server = world.getServer();
        server.runOnServer(s -> {
            CrowdKinds.mannequins(s.overworld(), 40);
            CrowdKinds.mobs(s.overworld(), 60);
        });
        context.runOnClient(c -> {
            c.options.cloudStatus().set(CloudStatus.OFF);
            c.options.glintSpeed().set(0.0);
            if (!c.gui.hud.isHidden()) c.gui.hud.toggle();
        });
        smartSkip(true);
        context.waitTicks(40);
        server.runCommand("tick freeze");
        for (int pitch : new int[] {0, 9}) {
            int dots = 0;
            int lines = 0;
            StringBuilder longest = new StringBuilder();
            for (int view = 0; view < 40; view++) {
                server.runCommand(String.format(Locale.ROOT, "tp @a %.2f -59.4 %.2f %.2f %d", 0.5 + view * 0.13,
                        0.5 + view * 0.21, view * 1.37 - 27, pitch));
                context.waitTicks(45);
                BufferedImage on = shot("sbu-crowd-edge");
                UnseenWork.buildAllParts(true);
                context.waitTicks(1);
                BufferedImage whole = shot("sbu-crowd-edge");
                UnseenWork.buildAllParts(false);
                for (int size : clusters(on, whole)) {
                    dots++;
                    if (size > 1 && lines < 60) {
                        lines++;
                        longest.append(' ').append(view).append(':').append(size);
                    }
                }
            }
            check.accept("no line of pixels changes in 40 views, looking " + pitch + " degrees down (" + dots
                    + " places, " + lines + " lines, view:pixels" + longest + ")", lines == 0);
        }
        server.runCommand("tick unfreeze");
    }

    /** Sizes of the connected areas that differ. */
    private static List<Integer> clusters(BufferedImage a, BufferedImage b) {
        int width = a.getWidth();
        Set<Integer> open = new HashSet<>();
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < width; x++) if (otherColour(a, b, x, y)) open.add(y * width + x);
        }
        List<Integer> sizes = new ArrayList<>();
        while (!open.isEmpty()) {
            ArrayDeque<Integer> todo = new ArrayDeque<>();
            int first = open.iterator().next();
            open.remove(first);
            todo.add(first);
            int size = 0;
            while (!todo.isEmpty()) {
                int at = todo.poll();
                size++;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) if (open.remove(at + dy * width + dx)) todo.add(at + dy * width + dx);
                }
            }
            sizes.add(size);
        }
        return sizes;
    }

    private void kindPictures() {
        // Client-side players keep moving while the game is frozen, so these are mannequins.
        world.getServer().runOnServer(s -> {
            CrowdKinds.heads(s.overworld(), 300);
            CrowdKinds.signs(s.overworld(), 100);
            CrowdKinds.mannequins(s.overworld(), 40);
            CrowdKinds.mobs(s.overworld(), 60);
            CrowdKinds.frames(s.overworld(), 60);
            CrowdKinds.items(s.overworld());
        });
        samePictures(List.of("0.5 -60 0.5 0 0", "0.5 -57 0.5 100 20", "3.5 -60 6.5 -30 5", "-4.5 -58 8.5 200 10"));
    }

    /**
     * Frames drawn without showing them, then the usual way. Off and on take turns, each pair in the other order, and
     * every "on" is compared with the "off" next to it, so that a slow drift hits both alike.
     */
    private void frames(String scene) {
        frames(scene, this::switchTo);
    }

    /** What keeping the letters of names is worth by itself: Smart skip is on throughout. */
    private void names(String scene) {
        smartSkip(true);
        for (boolean kept : new boolean[] {false, true}) {
            context.runOnClient(c -> UnseenWork.buildAllNames(!kept));
            measure(scene + (kept ? ", names kept" : ", names built again"));
        }
        frames(scene + ", names kept", kept -> UnseenWork.buildAllNames(!kept));
        UnseenWork.buildAllNames(false);
    }

    private void frames(String scene, Consumer<Boolean> change) {
        context.waitTicks(40);
        var drawn = pairs(new CrowdFrames.Way(false), change);
        String what = "CROWD FPS " + scene + ", only drawn: ";
        report.accept(what + "frames per second " + compared(drawn, CrowdFrames.Result::perSecond));
        report.accept(what + "processor us per frame " + compared(drawn, CrowdFrames.Result::processor));
        report.accept(what + "graphics card us per frame " + compared(drawn, CrowdFrames.Result::card));
        report.accept("CROWD FPS " + scene + ", shown in the window: frames per second "
                + compared(pairs(new CrowdFrames.Way(true), change), CrowdFrames.Result::perSecond));
    }

    /**
     * What the window does to the frame rate when a frame takes longer or the player limits it. Where the same scene
     * with Smart skip on shows more frames for the work added, the window sets the pace and not the drawing.
     */
    private void window(String scene) {
        report.accept("CROWD WINDOW " + context.computeOnClient(c -> (c.windowSurface().isDXGI() ? "DXGI, " : "no DXGI, ")
                + c.getWindow().findBestMonitor().currentMode().getRefreshRate() + " Hz, "
                + (c.options.fullscreen().get() ? "full screen" : "windowed")));
        context.waitTicks(40);
        boolean hub = scene.equals(HUB);
        for (int added : hub ? new int[] {0, 2000, 4000} : new int[] {0, 100, 200, 400, 1000, 2000, 4000, 8000}) {
            window(scene + ", " + added + " us added", new CrowdFrames.Way(true, added, CrowdFrames.NO_LIMIT));
        }
        for (int limit : new int[] {240, 120}) {
            window(scene + ", limited to " + limit, new CrowdFrames.Way(true, 0, limit));
        }
    }

    private void window(String what, CrowdFrames.Way way) {
        var results = pairs(way, this::switchTo);
        report.accept("CROWD WINDOW " + what + ": frames per second " + compared(results, CrowdFrames.Result::perSecond));
        report.accept("CROWD WINDOW " + what + ": us in the window's calls "
                + compared(results, CrowdFrames.Result::window));
        report.accept("CROWD WINDOW " + what + ": slowest hundredth, us " + compared(results, CrowdFrames.Result::slow));
    }

    private CrowdFrames.Result[][] pairs(CrowdFrames.Way way, Consumer<Boolean> change) {
        var results = new CrowdFrames.Result[2][ROUNDS];
        for (int turn = 0; turn < 2 * ROUNDS; turn++) {
            int on = (turn + 1) / 2 % 2;
            context.runOnClient(c -> change.accept(on == 1));
            context.waitTicks(4);
            results[on][turn / 2] = context.computeOnClient(client -> {
                try {
                    return CrowdFrames.of(client, way);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            });
        }
        return results;
    }

    private static String compared(CrowdFrames.Result[][] offOn, ToDoubleFunction<CrowdFrames.Result> number) {
        double[] off = Arrays.stream(offOn[0]).mapToDouble(number).toArray();
        double[] on = Arrays.stream(offOn[1]).mapToDouble(number).toArray();
        double[] change = new double[ROUNDS];
        int up = 0;
        int down = 0;
        for (int i = 0; i < ROUNDS; i++) {
            change[i] = (on[i] / off[i] - 1) * 100;
            if (change[i] > 0) up++;
            if (change[i] < 0) down++;
        }
        for (double[] rounds : List.of(off, on, change)) Arrays.sort(rounds);
        // A card that does not tell its times gives no numbers, and those agree with nothing.
        int same = Math.max(up, down);
        return String.format(Locale.ROOT, "off %.0f (%.0f to %.0f), on %.0f (%.0f to %.0f), %+.1f %%, %s: %d of %d pairs %s",
                off[ROUNDS / 2], off[0], off[ROUNDS - 1], on[ROUNDS / 2], on[0], on[ROUNDS - 1], change[ROUNDS / 2],
                same >= CLEAR ? "clear" : "unclear", same, ROUNDS, up > down ? "higher" : "lower");
    }

    private void switchTo(boolean on) {
        mod.kernel().settings().set(ENABLED, on);
        mod.kernel().features().refresh();
    }

    private void smartSkip(boolean on) {
        context.runOnClient(c -> switchTo(on));
        context.waitTicks(45);
    }

    /**
     * Everything held still, with and without: not one pixel may differ. Only models may, by a few single pixels:
     * along an edge the game now and then draws a dot of the skin's neighbouring area or of the side behind.
     */
    private void samePictures(List<String> views) {
        var server = world.getServer();
        context.runOnClient(c -> {
            c.options.cloudStatus().set(CloudStatus.OFF);
            c.options.glintSpeed().set(0.0);
            if (!c.gui.hud.isHidden()) c.gui.hud.toggle();
        });
        context.waitTicks(40);
        server.runCommand("tick freeze");
        for (String view : views) {
            server.runCommand("tp @a " + view);
            smartSkip(true);
            BufferedImage on = shot("sbu-crowd-on");
            String skipped = context.computeOnClient(c -> UnseenWork.status());
            int left = context.computeOnClient(c -> mod.services().renderLimits().unseenEntities()
                    + UnseenWork.blocksPerFrame() + UnseenWork.facesPerFrame() + UnseenWork.partsPerFrame());
            UnseenWork.buildAllParts(true);
            context.waitTicks(2);
            BufferedImage parts = shot("sbu-crowd-on-all-parts");
            UnseenWork.buildAllParts(false);
            smartSkip(false);
            BufferedImage off = shot("sbu-crowd-off");
            BufferedImage again = shot("sbu-crowd-off-again");
            check.accept("the scene stands still from " + view, differing(off, again) == 0);
            int changed = differing(on, off);
            report.accept("CROWD picture from " + view + ": " + changed + " pixels differ, " + skipped);
            check.accept("smart skip changes no pixel from " + view, differing(parts, off) == 0 && left > 0);
            check.accept("smaller models change stray dots at most from " + view, strayDots(on, off));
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
        // The server may let a name be seen from farther than the usual 64 blocks.
        ArmorStand far = new ArmorStand(level, 0.5, -58, 75);
        far.setInvisible(true);
        far.setNoGravity(true);
        far.setCustomName(Component.literal("Seen from afar").withStyle(ChatFormatting.GOLD));
        far.setCustomNameVisible(true);
        far.getAttribute(Attributes.NAME_TAG_DISTANCE).setBaseValue(128);
        level.addFreshEntity(far);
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

    /** At most twenty pixels differ, and no two of them touch. */
    private static boolean strayDots(BufferedImage a, BufferedImage b) {
        int dots = 0;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                if (!otherColour(a, b, x, y)) continue;
                dots++;
                if (otherColour(a, b, x + 1, y) || otherColour(a, b, x - 1, y + 1) || otherColour(a, b, x, y + 1)
                        || otherColour(a, b, x + 1, y + 1)) {
                    return false;
                }
            }
        }
        return dots <= 20;
    }

    /** More than one step of 255: particles still change by one between two shots, whatever is skipped. */
    private static boolean otherColour(BufferedImage a, BufferedImage b, int x, int y) {
        if (x < 0 || x >= a.getWidth() || y >= a.getHeight()) return false;
        int one = a.getRGB(x, y);
        int two = b.getRGB(x, y);
        for (int shift = 0; shift < 24; shift += 8) {
            if (Math.abs((one >> shift & 255) - (two >> shift & 255)) > 1) return true;
        }
        return false;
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
                return CrowdCost.of(client, scene);
            } catch (ReflectiveOperationException e) {
                check.accept("crowd cost measured: " + e, false);
                return "CROWD " + scene + " unavailable";
            }
        }));
    }
}
