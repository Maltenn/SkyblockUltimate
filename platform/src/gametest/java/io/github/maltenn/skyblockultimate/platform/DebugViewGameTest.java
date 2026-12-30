package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.core.ui.board.BoardLook;
import io.github.maltenn.skyblockultimate.platform.ui.Looks;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.DebugView;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.components.debug.DebugScreenProfile;

/** The F3 screen by its real keys: small, everything on Shift, locked with Shift + Ctrl, the charts and the game's own. */
record DebugViewGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
        BiConsumer<String, Boolean> check) {
    void run() {
        var settings = mod.kernel().settings();
        int f3 = InputConstants.KEY_F3, shift = InputConstants.KEY_LSHIFT, ctrl = InputConstants.KEY_LCONTROL;
        int scale = client(c -> c.options.guiScale().get());
        var back = client(c -> c.player.position());
        float yaw = client(c -> c.player.getYRot());
        float pitch = client(c -> c.player.getXRot());
        var more = List.of(DebugScreenEntries.BIOME, DebugScreenEntries.LIGHT_LEVELS, DebugScreenEntries.LOOKING_AT_BLOCK_STATE,
                DebugScreenEntries.CHUNK_RENDER_STATS, DebugScreenEntries.HEIGHTMAP, DebugScreenEntries.GPU_UTILIZATION);
        try {
            world.getServer().runCommand("tp @a -589.6 -60 206.4 -43.6 50");
            press(f3);
            context.waitTicks(20);
            List<String> clean = said();
            check.accept("f3: one board, with the position " + clean, clean.size() == 1 && clean.getFirst().contains("XYZ: ")
                    && clean.getFirst().contains("FPS: ") && clean.getFirst().contains("Hold Shift for more"));
            check.accept("f3: the scoreboard stays beside it", !client(this::overScoreboard));
            context.takeScreenshot("f3-clean");

            context.getInput().holdKey(shift);
            context.waitTicks(20);
            check.accept("f3: Shift shows everything " + said(), said().size() > 5 && said().stream().anyMatch(s -> s.startsWith("Position")));
            check.accept("f3: the player still sneaks", client(c -> c.options.keyShift.isDown()));
            check.accept("f3: no board over another", apart());
            context.takeScreenshot("f3-all");
            boolean sprint = client(c -> c.options.keySprint.isDown());
            press(ctrl);
            context.waitTicks(3);
            check.accept("f3: Ctrl did not touch sprinting", sprint == client(c -> c.options.keySprint.isDown()));
            context.getInput().releaseKey(shift);
            context.waitTicks(10);
            check.accept("f3: locked, it stays without Shift", said().size() > 5 && settings.get(VanillaStyle.F3_ALL));
            check.accept("f3: the scoreboard is under it or beside it, never through it", apart());

            for (BoardLook look : BoardLook.values()) {
                context.runOnClient(c -> settings.set(VanillaStyle.SCOREBOARD_STYLE, look.id()));
                context.waitTicks(6);
                check.accept("f3: drawn as " + look.id(), said().size() > 5 && apart());
                context.takeScreenshot("f3-all-" + look.id());
            }
            context.runOnClient(c -> settings.set(VanillaStyle.F3_ALL, false));
            for (BoardLook look : BoardLook.values()) {
                context.runOnClient(c -> settings.set(VanillaStyle.SCOREBOARD_STYLE, look.id()));
                context.waitTicks(6);
                context.takeScreenshot("f3-clean-" + look.id());
            }
            context.runOnClient(c -> {
                settings.set(VanillaStyle.SCOREBOARD_STYLE, BoardLook.RECEIPT.id());
                Looks.choose(settings, "classic");
            });
            context.waitTicks(6);
            context.takeScreenshot("f3-clean-vanilla");
            context.getInput().holdKey(shift);
            context.waitTicks(12);
            context.takeScreenshot("f3-all-vanilla");
            context.getInput().releaseKey(shift);
            context.runOnClient(c -> Looks.choose(settings, "overhaul"));

            // As full as with Sodium and Iris beside us, on a window of 640 x 360 as at 2560 x 1440 with the largest scale.
            context.runOnClient(c -> {
                more.forEach(entry -> c.debugEntries.setStatus(entry, DebugScreenEntryStatus.IN_OVERLAY));
                c.options.guiScale().set(3);
                c.resizeGui();
            });
            context.waitTicks(12);
            context.takeScreenshot("f3-large-clean");
            context.getInput().holdKey(shift);
            context.waitTicks(12);
            check.accept("f3: many groups still have room, below the chat's and beside the bars " + client(c -> DebugView.places()), apart());
            context.takeScreenshot("f3-large-all");
            context.getInput().releaseKey(shift);

            // Combinations with F3 stay the game's, and do not close the screen.
            combination(f3, InputConstants.KEY_2);
            check.accept("f3: F3 + 2 opens the chart", client(c -> c.gui.hud.getDebugOverlay().showFpsCharts()));
            combination(f3, InputConstants.KEY_4);
            check.accept("f3: a picture asked for by key stands on the small view " + said(), said().size() == 2);
            context.takeScreenshot("f3-charts");
            combination(f3, InputConstants.KEY_4);
            combination(f3, InputConstants.KEY_2);

            context.runOnClient(c -> settings.set(VanillaStyle.F3, "game"));
            context.waitTicks(6);
            long frames = client(c -> VanillaStyle.frames(VanillaStyle.Area.F3));
            context.waitTicks(4);
            check.accept("f3: the game's own when asked for", frames == client(c -> VanillaStyle.frames(VanillaStyle.Area.F3)));
            context.takeScreenshot("f3-game");
            check.accept("f3: nothing broke", !client(c -> VanillaStyle.broken(VanillaStyle.Area.F3)));
            press(f3);
            context.waitTicks(10);
            check.accept("f3: closed", client(c -> !c.debugEntries.isOverlayVisible()) && DebugView.places().isEmpty());
        } finally {
            world.getServer().runCommand("tp @a " + back.x + " " + back.y + " " + back.z + " " + yaw + " " + pitch);
            context.waitTicks(10);
            context.getInput().releaseKey(shift);
            context.runOnClient(c -> {
                c.debugEntries.setOverlayVisible(false);
                c.debugEntries.loadProfile(DebugScreenProfile.DEFAULT);
                c.debugEntries.save();
                c.options.guiScale().set(scale);
                c.resizeGui();
                settings.set(VanillaStyle.F3, "clean");
                settings.set(VanillaStyle.F3_ALL, false);
                settings.set(VanillaStyle.SCOREBOARD_STYLE, BoardLook.RECEIPT.id());
                Looks.choose(settings, "overhaul");
            });
            context.waitTicks(3);
        }
    }

    private boolean overScoreboard(Minecraft c) {
        return DebugView.coversScoreboard(c.getWindow().getGuiScaledWidth(), c.getWindow().getGuiScaledHeight());
    }

    private boolean apart() {
        return client(c -> {
            var places = DebugView.places();
            for (int i = 0; i < places.size(); i++) {
                for (int j = 0; j < i; j++) {
                    if (places.get(i).intersects(places.get(j))) return false;
                }
            }
            return !places.isEmpty();
        });
    }

    private void press(int key) {
        context.getInput().holdKey(key);
        context.waitTicks(2);
        context.getInput().releaseKey(key);
        context.waitTicks(2);
    }

    private void combination(int held, int key) {
        context.getInput().holdKey(held);
        context.waitTicks(1);
        press(key);
        context.getInput().releaseKey(held);
        context.waitTicks(4);
    }

    private List<String> said() {
        return client(c -> DebugView.report());
    }

    private <T> T client(Function<Minecraft, T> read) {
        return context.computeOnClient(read::apply);
    }
}
