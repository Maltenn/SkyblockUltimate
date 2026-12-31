package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle.Area;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * A game of Hypixel's that draws its own HUD with a server pack, as Ravengard did on 2026-12-31: a text shader that reads
 * no one-channel letters, a scoreboard and boss bars written in the pack's font, a space 99,999 wide in the first line.
 * The game draws those itself, our own text stays readable, and an ordinary scoreboard is ours again.
 */
record ServerArtGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                         BiConsumer<String, Boolean> check) {
    private static final UUID PACK = UUID.fromString("5b0f3d52-0d5c-4b8e-9d55-1f6d9c1e7a10");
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

            // On SkyBlock our look stays, whatever font a line is in.
            context.runOnClient(c -> mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub")));
            SbuClientGameTest.sidebar(world, List.of("Purse: 1,200", "Bits: 300"));
            context.waitTicks(10);
            check.accept("on SkyBlock the scoreboard is ours", drawn(Area.SCOREBOARD));
            check.accept("on SkyBlock the hotbar is ours", drawn(Area.HOTBAR));
        } finally {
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

    /** Takes a picture and counts its pixels in the pure red of a letter whose one channel was read as a color. */
    private int red(String name) {
        Path file = context.takeScreenshot(name);
        try {
            var image = ImageIO.read(file.toFile());
            int found = 0;
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int rgb = image.getRGB(x, y);
                    if ((rgb >> 16 & 0xFF) > 200 && (rgb & 0xFFFF) == 0) {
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
