package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.SprintKey;
import io.github.maltenn.skyblockultimate.features.everyday.Sprint;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.level.Level;

/** Real presses of the real key: one press, then W alone sprints, and only a press ever turns it on. */
record SprintGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
        BiConsumer<String, Boolean> check) {
    private static final Setting<Boolean> ENABLED = Setting.toggle("everyday.sprint.enabled", true);

    void run() {
        var settings = mod.kernel().settings();
        var home = context.computeOnClient(c -> c.player.position());
        try {
            world.getServer().runCommand("gamemode survival @a");
            context.runOnClient(c -> {
                settings.override(ENABLED, true);
                settings.override(Sprint.KEY, "toggle");
                mod.kernel().features().refresh();
            });
            check.accept("sprint: Minecraft's own option is on Toggle", until(() -> client(c -> c.options.toggleSprint().get())));
            check.accept("sprint: off until the player presses", !shown() && !walks());
            context.takeScreenshot("sprint-off");

            press();
            check.accept("sprint: one press, then W alone sprints", until(this::shown) && walks());
            context.takeScreenshot("sprint-on");
            check.accept("sprint: still on for the next W", walks());

            context.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
            context.waitTicks(5);
            check.accept("sprint: the icon does not blink while a screen is open", shown());
            context.setScreen(() -> null);
            check.accept("sprint: on after a screen", until(this::down) && walks());

            world.getServer().runCommand("execute in minecraft:the_nether run tp @a 0 100 0");
            check.accept("sprint: reached another world", until(() -> client(c -> c.gui.screen() == null
                    && c.level.dimension().equals(Level.NETHER))));
            context.waitTicks(5);
            check.accept("sprint: on after a change of world", down() && shown());
            back(home);

            world.getServer().runCommand("kill @a");
            check.accept("sprint: died", until(() -> client(c -> c.gui.screen() instanceof DeathScreen)));
            context.runOnClient(c -> c.player.respawn());
            check.accept("sprint: alive", until(() -> client(c -> c.gui.screen() == null && c.player.isAlive())));
            context.waitTicks(5);
            boolean kept = down();
            check.accept("sprint: the icon tells the truth after a death (" + (kept ? "kept" : "forgotten") + ")",
                    shown() == kept && walks() == kept);
            back(home);

            if (!down()) press();
            press();
            check.accept("sprint: another press stops it", until(() -> !shown()) && !walks());

            press();
            context.runOnClient(c -> settings.override(Sprint.KEY, "hold"));
            check.accept("sprint: Holding lets go", until(() -> client(c -> !c.options.toggleSprint().get())) && !down() && !walks());
            press();
            check.accept("sprint: a short press does not stay on Holding", !down() && !walks());

            context.runOnClient(c -> {
                settings.override(Sprint.KEY, "toggle");
                settings.override(ENABLED, false);
                mod.kernel().features().refresh();
            });
            check.accept("sprint: switched off, the key is held again",
                    until(() -> client(c -> !c.options.toggleSprint().get())));
        } finally {
            context.runOnClient(c -> {
                settings.clearOverride(Sprint.KEY);
                settings.clearOverride(ENABLED);
                mod.kernel().features().refresh();
                c.options.keySprint.setDown(false);
            });
            world.getServer().runCommand("gamemode creative @a");
            back(home);
        }
    }

    private void back(net.minecraft.world.phys.Vec3 at) {
        world.getServer().runCommand("execute in minecraft:overworld run tp @a " + at.x + " " + at.y + " " + at.z);
        until(() -> client(c -> c.gui.screen() == null && c.level.dimension().equals(Level.OVERWORLD)
                && c.player.position().distanceTo(at) < 2));
        context.waitTicks(5);
    }

    private void press() {
        context.getInput().pressKey(options -> options.keySprint);
        context.waitTicks(2);
    }

    /** Whether holding W, and nothing else, sprints. */
    private boolean walks() {
        context.getInput().holdKey(options -> options.keyUp);
        try {
            for (int i = 0; i < 10; i++) {
                context.waitTick();
                if (client(c -> c.player.isSprinting())) return true;
            }
            return false;
        } finally {
            context.getInput().releaseKey(options -> options.keyUp);
            context.waitTicks(3);
        }
    }

    private boolean down() {
        return client(c -> c.options.keySprint.isDown());
    }

    private boolean shown() {
        return client(c -> mod.session().values().get(SprintKey.ON).orElse(false));
    }

    private boolean until(BooleanSupplier state) {
        for (int i = 0; i < 400 && !state.getAsBoolean(); i++) context.waitTick();
        return state.getAsBoolean();
    }

    private boolean client(java.util.function.Predicate<net.minecraft.client.Minecraft> read) {
        return context.computeOnClient(read::test);
    }
}
