package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.garden.GreenhouseLayout;
import io.github.maltenn.skyblockultimate.platform.ui.ListScreen;
import io.github.maltenn.skyblockultimate.platform.world.WorldShapeRenderer;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** A Greenhouse layout pasted from the clipboard, shown in the beds of plot 3, and {@code /sbu greenhouse edit}. */
final class GreenhouseGameTest {
    /** Some skin the crop list does not hold: every head on Hypixel has one. */
    private static final String SKIN = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNW"
            + "I1YjViNWI1YjViNWI1YjViNWI1YjViNWI1YjViNWI1YjViNWI1YjViNWI1YjViNWI1YjViNWI1YjViNWI1YiJ9fX0=";
    /** Two Wheat Seeds, an Ashwreath, a Snoozling, and a place where a Dustgrain should grow. */
    private static final String LAYOUT = "https://greenhouse.skyshards.com/?layout=M9DJ0DE0rsmqSUzUS9IjEiTrkQUcAQ";
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    GreenhouseGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location());
        var back = context.computeOnClient(c -> c.player.position());
        String clipboard = context.computeOnClient(c -> c.keyboardHandler.getClipboard());
        boolean anywhere = WorldShapeRenderer.drawAnywhere;
        WorldShapeRenderer.drawAnywhere = true;
        world.getServer().runCommand("time set 4000");
        world.getServer().runCommand("forceload add 80 -16 112 16");
        world.getServer().runCommand("fill 88 73 -8 104 73 8 farmland");
        world.getServer().runCommand("fill 88 74 -8 104 80 8 air");
        world.getServer().runCommand("tp @a 95 76 -8 0 40");
        context.waitTicks(30);
        try {
            context.runOnClient(c -> {
                mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
                mod.session().accept(new Facts.Location("mini1", "SKYBLOCK", null, "garden", null));
                mod.kernel().features().refresh();
                c.keyboardHandler.setClipboard(LAYOUT);
                c.getConnection().sendCommand("sbu greenhouse paste Test");
            });
            until(() -> heads() == 2 && blocks() == 2);
            check.accept("a pasted Greenhouse layout shows its crops", heads() == 2 && blocks() == 2);
            SbuClientGameTest.frameShot(context, "sbu-greenhouse-layout");
            world.getServer().runCommand("setblock 91 74 -5 wheat");
            world.getServer().runCommand("summon armor_stand 94.5 72.6 -4.5 {Invisible:1b,NoGravity:1b,equipment:{head:"
                    + "{id:\"minecraft:player_head\",count:1,components:{\"minecraft:custom_name\":\"Ashwreath\","
                    + "\"minecraft:profile\":{properties:[{name:\"textures\",value:\"" + SKIN + "\"}]}}}}}");
            until(() -> heads() == 1 && blocks() == 1);
            check.accept("a planted crop is no longer shown, by block and by the name of its head " + heads() + " " + blocks(), heads() == 1 && blocks() == 1);
            context.runOnClient(c -> c.getConnection().sendCommand("sbu greenhouse edit"));
            context.waitTicks(15);
            check.accept("/sbu greenhouse edit opens the saved layouts", context.computeOnClient(c ->
                    c.gui.screen() instanceof ListScreen screen && screen.page().entry() != null
                            && screen.page().entry().name().equals("Test")));
            context.takeScreenshot("sbu-greenhouse-editor");
            context.setScreen(() -> null);
            context.runOnClient(c -> c.getConnection().sendCommand("sbu greenhouse hide"));
            until(() -> heads() == 0 && blocks() == 0);
            check.accept("/sbu greenhouse hide takes the layout away", heads() == 0 && blocks() == 0);
        } finally {
            WorldShapeRenderer.drawAnywhere = anywhere;
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                c.keyboardHandler.setClipboard(clipboard);
                mod.kernel().settings().reset(GreenhouseLayout.SAVED);
                mod.session().accept(previous.orElse(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub")));
                mod.kernel().features().refresh();
            });
            world.getServer().runCommand("kill @e[type=armor_stand,x=95,y=74,z=0,distance=..12]");
            world.getServer().runCommand("fill 88 73 -8 104 74 8 air");
            world.getServer().runCommand("tp @a " + back.x + " " + back.y + " " + back.z);
            world.getServer().runCommand("forceload remove 80 -16 112 16");
            context.waitTicks(30);
        }
    }

    /** Up to 30 seconds: on a slow machine the server is many ticks behind after a picture. */
    private void until(BooleanSupplier done) {
        long end = System.nanoTime() + 30_000_000_000L;
        while (!done.getAsBoolean() && System.nanoTime() < end) context.waitTicks(2);
    }

    private long heads() {
        return context.computeOnClient(c -> mod.services().worldShapes().shapes().stream()
                .filter(Shape.GhostHead.class::isInstance).mapToLong(s -> ((Shape.GhostHead) s).corners().size()).sum());
    }

    private long blocks() {
        return context.computeOnClient(c -> mod.services().worldShapes().shapes().stream()
                .filter(Shape.Ghost.class::isInstance).mapToLong(s -> ((Shape.Ghost) s).corners().size()).sum());
    }
}
