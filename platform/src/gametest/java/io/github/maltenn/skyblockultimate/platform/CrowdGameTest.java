package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.render.UnseenWork;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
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
    private static final int ROUNDS = 7;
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
        if (part.isEmpty() || part.equals("kinds") || part.equals("pictures")) kindPictures();
    }

    private void stands() {
        world.getServer().runOnServer(server -> spawn(server.overworld()));
        context.waitTicks(60);
        smartSkip(false);
        measure("smart skip off");
        smartSkip(true);
        measure("smart skip on");
        frames("560 armor stands");
        check.accept("smart skip counts its entities", context.computeOnClient(c ->
                mod.services().renderLimits().unseenEntities()) > 0);
        world.getServer().runOnServer(server -> edgeCases(server.overworld()));
        samePictures(List.of("0.5 -60 0.5 0 0", "0.5 -56 0.5 0 12", "8.5 -58 20.5 60 0"));
        minecarts();
    }

    /** One kind at a time in an otherwise empty world: players, mobs, item frames, and head and sign blocks. */
    private void kinds() {
        var server = world.getServer();
        server.runCommand("kill @e[type=!player]");
        server.runCommand("tp @a 0.5 -60 0.5 0 0");
        context.waitTicks(30);
        kind("empty");
        context.runOnClient(c -> CrowdKinds.players(c.level, 80));
        kind("80 players");
        context.runOnClient(c -> CrowdKinds.removePlayers(c.level));
        server.runOnServer(s -> CrowdKinds.mobs(s.overworld(), 120));
        kind("120 mobs");
        server.runCommand("kill @e[type=!player]");
        server.runOnServer(s -> CrowdKinds.frames(s.overworld(), 100));
        kind("100 item frames");
        server.runCommand("kill @e[type=!player]");
        server.runOnServer(s -> CrowdKinds.heads(s.overworld(), 300));
        kind("300 head blocks");
        server.runOnServer(s -> CrowdKinds.signs(s.overworld(), 100));
        kind("300 head blocks, 100 signs");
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

    private void kind(String name) {
        context.waitTicks(40);
        smartSkip(false);
        measure(name + ", warm-up");
        measure(name + ", off");
        smartSkip(true);
        measure(name + ", on");
        frames(name);
        context.takeScreenshot("sbu-crowd-" + name.replaceAll("[^a-z0-9]+", "-"));
    }

    /** Whole frames; which of off and on goes first changes every round, so a slow drift hits both alike. */
    private void frames(String scene) {
        double[][][] measured = new double[2][2][ROUNDS];
        for (int turn = 0; turn < 2 * ROUNDS; turn++) {
            int on = (turn + 1) / 2 % 2;
            smartSkip(on == 1);
            double[] result = context.computeOnClient(client -> {
                try {
                    return CrowdCost.frames(client);
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
            });
            for (int what = 0; what < 2; what++) measured[what][on][turn / 2] = result[what];
        }
        report.accept("CROWD FPS " + scene + ": " + compared(measured[0]));
        report.accept("CROWD WORK " + scene + ", us per frame: " + compared(measured[1]));
    }

    private static String compared(double[][] offOn) {
        for (double[] rounds : offOn) Arrays.sort(rounds);
        double off = offOn[0][ROUNDS / 2];
        double on = offOn[1][ROUNDS / 2];
        return String.format(Locale.ROOT, "off %.0f (%.0f to %.0f), on %.0f (%.0f to %.0f), %+.1f %%", off,
                offOn[0][0], offOn[0][ROUNDS - 1], on, offOn[1][0], offOn[1][ROUNDS - 1], (on / off - 1) * 100);
    }

    private void smartSkip(boolean on) {
        context.runOnClient(c -> {
            mod.kernel().settings().set(ENABLED, on);
            mod.kernel().features().refresh();
        });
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
