package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.WarpWipe;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.world.level.Level;

/** A change of world with the block wipe and without: it takes the same time, and the game answers at once. */
record WarpWipeGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                        BiConsumer<String, Boolean> check, Consumer<String> report) {
    private static final int ROUNDS = 4;

    /** Counted at the end of each client tick: from the first with a loading screen to the first without. */
    private static final class Load {
        boolean loading;
        boolean done;
        boolean drawn;
        boolean over;
        int ticks;
        long began;
        double millis;

        void reset() {
            loading = done = drawn = over = false;
            ticks = 0;
        }

        void tick(Minecraft client) {
            if (done) {
                return;
            }
            if (client.gui.screen() instanceof LevelLoadingScreen) {
                if (!loading) {
                    loading = true;
                    began = System.nanoTime();
                }
                ticks++;
                drawn |= WarpWipe.active();
            } else if (loading) {
                done = true;
                millis = (System.nanoTime() - began) / 1e6;
                over = WarpWipe.active();
            }
        }
    }

    void run() {
        var settings = mod.kernel().settings();
        var load = new Load();
        ClientTickEvents.END_CLIENT_TICK.register(load::tick);
        String before = context.computeOnClient(c -> settings.get(Appearance.WARP_SCREEN));
        var pos = context.computeOnClient(c -> c.player.position());
        String look = context.computeOnClient(c -> c.player.getYRot() + " " + c.player.getXRot());
        try {
            context.runOnClient(c -> WarpWipe.anywhere = true);
            context.waitTicks(3);
            travel(load, true); // the first load of the other world is slower for everybody
            travel(load, false);
            List<Double> with = new ArrayList<>();
            List<Double> without = new ArrayList<>();
            List<Integer> ticksWith = new ArrayList<>();
            List<Integer> ticksWithout = new ArrayList<>();
            boolean drawn = true;
            boolean clears = true;
            boolean quiet = true;
            for (int i = 0; i < ROUNDS * 2; i++) {
                boolean on = i % 4 == 0 || i % 4 == 3;
                context.runOnClient(c -> settings.set(Appearance.WARP_SCREEN, on ? "blocks" : "game"));
                for (boolean away : new boolean[] {true, false}) {
                    travel(load, away);
                    (on ? with : without).add(load.millis);
                    (on ? ticksWith : ticksWithout).add(load.ticks);
                    if (on) {
                        drawn &= load.drawn;
                        clears &= load.over;
                    } else {
                        quiet &= !load.drawn && !load.over;
                    }
                }
            }
            report.accept(String.format(java.util.Locale.ROOT, "loading screen with the wipe %.0f ms, %d ticks; without %.0f ms, %d ticks (medians of %d)",
                    middle(with), ticksWith.stream().sorted().toList().get(ticksWith.size() / 2), middle(without),
                    ticksWithout.stream().sorted().toList().get(ticksWithout.size() / 2), with.size()));
            check.accept("the wipe covers every loading screen", drawn);
            check.accept("the wipe is still clearing away when the world is there", clears);
            check.accept("nothing of it with the game's own screen", quiet);
            check.accept("a change of world takes no longer with the wipe: " + with + " against " + without,
                    middle(with) <= middle(without) * 1.35 + 120);

            context.runOnClient(c -> settings.set(Appearance.WARP_SCREEN, "blocks"));
            travel(load, true);
            check.accept("no screen and a grabbed mouse while it clears", context.computeOnClient(c ->
                    c.gui.screen() == null && WarpWipe.active()));
            context.getInput().pressKey(options -> options.keyInventory);
            context.waitTicks(2);
            check.accept("a key works while it clears", context.computeOnClient(c -> c.gui.screen() != null));
            context.setScreen(() -> null);
            context.waitFor(c -> !WarpWipe.active(), 2000);
            check.accept("the wipe ends", context.computeOnClient(c -> !WarpWipe.active()));

            context.runOnClient(c -> settings.set(Appearance.REDUCE_MOTION, true));
            travel(load, false);
            check.accept("reduced motion has no wipe", !load.drawn && !load.over);
        } finally {
            context.runOnClient(c -> {
                settings.set(Appearance.REDUCE_MOTION, false);
                settings.set(Appearance.WARP_SCREEN, before);
                WarpWipe.anywhere = false;
            });
            world.getServer().runCommand("execute in minecraft:overworld run tp @a " + pos.x + " " + pos.y + " " + pos.z + " " + look);
            context.waitTicks(20);
        }
    }

    private void travel(Load load, boolean away) {
        context.runOnClient(c -> load.reset());
        world.getServer().runCommand(away ? "execute in minecraft:the_nether run tp @a 0.5 200 0.5"
                : "execute in minecraft:overworld run tp @a 20.5 -60 20.5 0 0");
        context.waitFor(c -> load.done && (c.level.dimension() == Level.NETHER) == away, 1200);
    }

    private static double middle(List<Double> values) {
        return values.stream().sorted().toList().get(values.size() / 2);
    }
}
