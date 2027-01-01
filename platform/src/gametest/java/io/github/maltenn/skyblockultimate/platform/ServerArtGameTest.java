package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.ui.ContainerStyle;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle.Area;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.IntPredicate;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A game of Hypixel's that draws its own HUD with a server pack, as Ravengard did on 2026-12-31: a text shader that reads
 * no one-channel letters, a scoreboard and boss bars written in the pack's font, a space 99,999 wide in the first line.
 * The game draws those itself, our own text stays readable, and an ordinary scoreboard is ours again. Its menus, the
 * inventory and the tooltips there are the game's too, whatever their title is written in (Marc, 2027-01-01).
 */
record ServerArtGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                         BiConsumer<String, Boolean> check) {
    private static final UUID PACK = UUID.fromString("5b0f3d52-0d5c-4b8e-9d55-1f6d9c1e7a10");
    /** The color of the whole menu picture in the pack. */
    private static final int WINDOW = 0x2E8B57;
    /** The game's text shader without its branch for letters of one channel. */
    private static final String SHADER = """
            #version 330
            #extension GL_ARB_separate_shader_objects : require
            #include <minecraft:dynamictransforms.glsl>
            uniform sampler2D Sampler0;
            layout(location = 2) in vec4 vertexColor;
            layout(location = 3) in vec2 texCoord0;
            layout(location = 0) out vec4 fragColor;
            void main() {
                vec4 color = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;
                if (color.a < 0.1) {
                    discard;
                }
                fragColor = color;
            }
            """;
    private static final String FONT = """
            {"providers": [
              {"type": "space", "advances": {"W": 99999, "<": -99999}},
              {"type": "bitmap", "file": "minecraft:item/apple.png", "height": 16, "ascent": 12, "chars": ["A"]}
            ]}
            """;

    void run() {
        var location = context.computeOnClient(c -> mod.session().location().orElse(null));
        var server = world.getServer();
        try {
            context.runOnClient(c -> mod.session().accept(new Facts.Location("mini1", "PROTOTYPE", null, "RAVENGARD_HUB", "Ravenport")));
            SbuClientGameTest.sidebar(world, List.of("Games in this lobby", "Hype: 200/200"));
            server.runCommand("bossbar add sbu:art \"Dragon\"");
            server.runCommand("bossbar set sbu:art players @a");
            server.runCommand("bossbar set sbu:art value 50");
            context.waitTicks(20);
            check.accept("an ordinary scoreboard outside SkyBlock is ours", drawn(Area.SCOREBOARD));
            check.accept("an ordinary boss bar outside SkyBlock is ours", drawn(Area.BOSS_BAR));

            Path pack = pack();
            context.runOnClient(c -> {
                c.getDownloadedPackSource().allowServerPacks();
                c.getDownloadedPackSource().pushLocalPack(PACK, pack);
            });
            context.waitFor(c -> c.gui.overlay() == null && c.getResourceManager().listPacks()
                    .anyMatch(p -> p.packId().startsWith("server/")), 1200);
            context.waitTicks(60);
            check.accept("our font is there with the server's pack", context.computeOnClient(c -> UiFonts.smooth()));
            check.accept("the ordinary scoreboard is still ours", drawn(Area.SCOREBOARD));
            check.accept("a hotbar picture of the server's is the server's", !drawn(Area.HOTBAR));
            check.accept("our letters keep their colors beside the server's text shader", red("sbu-server-art-1-text") < 40);

            server.runCommand("scoreboard players display name line0 sbu [{\"text\":\"W<\",\"font\":\"sbu_art:art\"}]");
            server.runCommand("scoreboard players display name line1 sbu [{\"text\":\"AAA\",\"font\":\"sbu_art:art\"}]");
            server.runCommand("bossbar set sbu:art name {\"text\":\"AAA\",\"font\":\"sbu_art:art\"}");
            server.runCommand("title @a actionbar {\"text\":\"AAAA\",\"font\":\"sbu_art:art\"}");
            context.waitTicks(10);
            check.accept("a scoreboard in the server's font is the game's to draw", !drawn(Area.SCOREBOARD));
            check.accept("a boss bar in the server's font is the game's to draw", !drawn(Area.BOSS_BAR));
            check.accept("an action bar in the server's font is the game's to draw", !drawn(Area.ACTION_BAR));
            red("sbu-server-art-2-their-hud");

            server.runCommand("bossbar set sbu:art name \"\"");
            context.waitTicks(5);
            check.accept("a boss bar without a name is the game's to draw", !drawn(Area.BOSS_BAR));

            var drawnTitle = Component.literal("AA").withStyle(style -> style.withFont(new FontDescription.Resource(
                    Identifier.fromNamespaceAndPath("sbu_art", "art")))).append(Component.literal("Salvaging"));
            menu(drawnTitle);
            long panels = context.computeOnClient(c -> ContainerStyle.panelsDrawn());
            check.accept("a menu outside SkyBlock keeps the server's picture in its own colors",
                    count("sbu-server-art-3-their-menu", WINDOW) > 10_000);
            check.accept("its tooltips are the game's", !drawn(Area.TOOLTIPS));
            close();
            menu(Component.literal("Salvaging"));
            check.accept("also with a title in plain letters", count("sbu-server-art-4-plain-title", WINDOW) > 10_000);
            close();
            server.runCommand("gamemode survival @a"); // creative opens another screen
            context.waitTicks(10);
            context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
            context.waitTicks(10);
            check.accept("the inventory outside SkyBlock is the game's", count("sbu-server-art-5-inventory", 0xC6C6C6) > 10_000);
            check.accept("no panel of ours was drawn there", context.computeOnClient(c -> ContainerStyle.panelsDrawn()) == panels);
            close();
            server.runCommand("gamemode creative @a");

            // On SkyBlock our look stays, whatever font a line is in.
            context.runOnClient(c -> mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub")));
            SbuClientGameTest.sidebar(world, List.of("Purse: 1,200", "Bits: 300"));
            context.waitTicks(10);
            check.accept("on SkyBlock the scoreboard is ours", drawn(Area.SCOREBOARD));
            check.accept("on SkyBlock the hotbar is ours", drawn(Area.HOTBAR));
            menu(Component.literal("Salvaging"));
            check.accept("on SkyBlock the menu is ours", count("sbu-server-art-6-skyblock-menu", WINDOW) == 0
                    && context.computeOnClient(c -> ContainerStyle.panelsDrawn()) > panels);
            check.accept("on SkyBlock its tooltips are ours", drawn(Area.TOOLTIPS));
        } finally {
            close();
            context.runOnClient(c -> {
                c.getDownloadedPackSource().popAll();
                if (location != null) {
                    mod.session().accept(location);
                }
            });
            server.runCommand("bossbar remove sbu:art");
            server.runCommand("scoreboard objectives remove sbu");
            server.runCommand("title @a clear");
            context.waitFor(c -> c.gui.overlay() == null && c.getResourceManager().listPacks()
                    .noneMatch(p -> p.packId().startsWith("server/")), 1200);
            context.waitTicks(10);
        }
    }

    /** Whether the area was drawn in our style during the last few ticks. */
    private boolean drawn(Area area) {
        long before = context.computeOnClient(c -> VanillaStyle.frames(area));
        context.waitTicks(5);
        return context.computeOnClient(c -> VanillaStyle.frames(area)) > before;
    }

    /** Opens a menu of six rows with one item, and points at it. */
    private void menu(Component title) {
        world.getServer().runOnServer(server -> {
            var chest = new SimpleContainer(54);
            chest.setItem(0, new ItemStack(Items.ANVIL));
            server.getPlayerList().getPlayers().getFirst().openMenu(new SimpleMenuProvider(
                    (id, inventory, player) -> ChestMenu.sixRows(id, inventory, chest), title));
        });
        context.waitFor(c -> c.gui.screen() instanceof ContainerScreen, 200);
        context.waitTicks(5);
        double[] at = SbuClientGameTest.slotCentre(context, 0, false);
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(10);
    }

    private void close() {
        context.runOnClient(c -> {
            if (c.gui.screen() instanceof AbstractContainerScreen<?> && c.player != null) {
                c.player.closeContainer();
            }
        });
        context.waitTicks(5);
    }

    /** Takes a picture and counts its pixels in the pure red of a letter whose one channel was read as a color. */
    private int red(String name) {
        return pixels(name, rgb -> (rgb >> 16 & 0xFF) > 200 && (rgb & 0xFFFF) == 0);
    }

    private int count(String name, int color) {
        return pixels(name, rgb -> (rgb & 0xFFFFFF) == color);
    }

    private int pixels(String name, IntPredicate wanted) {
        Path file = context.takeScreenshot(name);
        try {
            var image = ImageIO.read(file.toFile());
            int found = 0;
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    if (wanted.test(image.getRGB(x, y))) {
                        found++;
                    }
                }
            }
            return found;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Path pack() {
        try {
            Path file = Files.createTempFile("sbu-server-art", ".zip");
            try (var zip = new ZipOutputStream(Files.newOutputStream(file));
                    var hotbar = ServerArtGameTest.class.getResourceAsStream("/assets/minecraft/textures/gui/sprites/hud/hotbar.png")) {
                add(zip, "pack.mcmeta", "{\"pack\":{\"description\":\"A server's own HUD\",\"min_format\":104,\"max_format\":104}}"
                        .getBytes(StandardCharsets.UTF_8));
                add(zip, "assets/minecraft/shaders/core/text.fsh", SHADER.getBytes(StandardCharsets.UTF_8));
                add(zip, "assets/sbu_art/font/art.json", FONT.getBytes(StandardCharsets.UTF_8));
                add(zip, "assets/minecraft/textures/gui/sprites/hud/hotbar.png", hotbar.readAllBytes());
                var window = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
                for (int i = 0; i < 256 * 256; i++) {
                    window.setRGB(i % 256, i / 256, 0xFF000000 | WINDOW);
                }
                var png = new ByteArrayOutputStream();
                ImageIO.write(window, "png", png);
                add(zip, "assets/minecraft/textures/gui/container/generic_54.png", png.toByteArray());
            }
            return file;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void add(ZipOutputStream zip, String name, byte[] content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content);
        zip.closeEntry();
    }
}
