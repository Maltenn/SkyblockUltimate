package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.everyday.Zoom;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.level.GameType;

/** Real keyboard and wheel events, checked against the camera and hotbar independently. */
final class ZoomGameTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("everyday.zoom.enabled", true);
    private static final int Z = InputConstants.KEY_Z;
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final Consumer<String> report;

    ZoomGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                 BiConsumer<String, Boolean> check, Consumer<String> report) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
        this.report = report;
    }

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var screen = context.computeOnClient(c -> c.gui.screen());
        var mode = context.computeOnClient(c -> c.gameMode.getPlayerMode());
        int slot = slot();
        var key = context.computeOnClient(c -> Arrays.stream(c.options.keyMappings)
                .filter(k -> k.getName().equals("key.skyblockultimate.zoom")).findFirst().orElseThrow());
        var binding = context.computeOnClient(c -> KeyMappingHelper.getBoundKeyOf(key));
        var settings = mod.kernel().settings();
        var restore = context.computeOnClient(c -> List.of(
                restoreOverride(settings, Zoom.TRANSITION), restoreOverride(settings, Zoom.MODE),
                restoreOverride(settings, Zoom.REMEMBER), restoreOverride(settings, Zoom.LEVEL),
                restoreOverride(settings, Zoom.STEP), restoreOverride(settings, Zoom.SCROLL),
                restoreOverride(settings, ENABLED)));
        var tracker = context.computeOnClient(c -> mod.services().trackers().tracker(Id.of("everyday.zoom")));
        var saved = context.computeOnClient(c -> tracker.label("levels"));
        try {
            if (mode == GameType.SPECTATOR) world.getServer().runCommand("gamemode survival @a");
            visit("hub", "Hub");
            context.runOnClient(c -> {
                // Reactivate against an empty tracker so repeated runs start at exactly 4x.
                settings.override(ENABLED, false);
                mod.kernel().features().refresh();
                tracker.removeLabel("levels");
                settings.override(Zoom.TRANSITION, 0L);
                settings.override(Zoom.MODE, "hold");
                settings.override(Zoom.REMEMBER, "off");
                settings.override(Zoom.LEVEL, 4.0);
                settings.override(Zoom.STEP, 1.25);
                settings.override(Zoom.SCROLL, true);
                settings.override(ENABLED, true);
                mod.kernel().features().refresh();
                key.setKey(InputConstants.Type.KEYBOARD.getOrCreate(Z));
                KeyMapping.resetMapping();
                c.gui.setScreen(null);
                c.player.getInventory().setSelectedSlot(4);
            });
            context.waitTicks(2);
            float base = fov();
            report.accept("Zoom baseline FOV " + base);
            scroll(-1);
            check.accept("not zoomed: the wheel changes the hotbar slot", slot() != 4);
            context.runOnClient(c -> c.player.getInventory().setSelectedSlot(4));
            context.getInput().holdKey(Z);
            try {
                context.waitTicks(3);
                check.accept("held Z engages zoom", zoomed());
                check.accept("both camera hooks available", context.computeOnClient(c ->
                        mod.session().values().get(Zoom.AVAILABLE).orElse(false)));
                check.accept("4x camera FOV", near(base / 4));
                check.accept("4x target", level() == 4);
                context.takeScreenshot("sbu-input-zoom");
                scroll(1);
                check.accept("zoom wheel leaves slot 4 selected", slot() == 4);
                check.accept("wheel narrows camera by the step factor", near(base / 5));
                check.accept("wheel changes target to 5x", level() == 5);
            } finally {
                context.getInput().releaseKey(Z);
            }
            context.waitTicks(3);
            check.accept("release restores FOV and ends zoom", !zoomed() && near(base));
            scroll(-1);
            check.accept("wheel changes slot again after zoom", slot() != 4);

            context.runOnClient(c -> settings.override(Zoom.MODE, "smart"));
            context.getInput().pressKey(Z);
            context.waitTicks(3);
            check.accept("smart tap latches", zoomed());
            context.setScreen(() -> new ChatScreen("", false));
            context.waitTicks(2);
            check.accept("chat preserves latch", zoomed());
            context.setScreen(() -> null);
            context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
            context.waitTicks(2);
            check.accept("inventory cancels latch", !zoomed());
            context.setScreen(() -> null);
            context.runOnClient(c -> settings.override(Zoom.REMEMBER, "island"));
            toggle();
            scroll(1);
            check.accept("Hub adjusted to 5x", near(base / 5));
            toggle();
            visit("crystal_hollows", "Crystal Hollows");
            toggle();
            check.accept("Hollows start at 4x", near(base / 4));
            toggle();
            visit("hub", "Hub");
            toggle();
            check.accept("Hub remembers 5x", near(base / 5));
            toggle();
        } finally {
            context.runOnClient(c -> {
                mod.services().cameraZoom().cancel();
                settings.override(ENABLED, false);
                mod.kernel().features().refresh();
                saved.ifPresentOrElse(text -> tracker.setLabel("levels", text), () -> tracker.removeLabel("levels"));
                restore.forEach(Runnable::run);
                key.setKey(binding);
                KeyMapping.resetMapping();
                c.player.getInventory().setSelectedSlot(slot);
                c.gui.setScreen(screen);
                mod.session().accept(previous);
                mod.kernel().features().refresh();
            });
            if (mode == GameType.SPECTATOR) world.getServer().runCommand("gamemode spectator @a");
            context.waitTicks(3);
        }
    }

    private static <T> Runnable restoreOverride(SettingsStore settings, Setting<T> setting) {
        T value = settings.get(setting);
        return settings.isOverridden(setting)
                ? () -> settings.override(setting, value) : () -> settings.clearOverride(setting);
    }

    private void visit(String mode, String name) {
        context.runOnClient(c -> mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, mode, name)));
        context.waitTicks(3);
    }

    private void toggle() {
        context.runOnClient(c -> mod.services().cameraZoom().command());
        context.waitTicks(3);
    }

    private void scroll(int direction) {
        context.getInput().scroll(direction);
        context.waitTicks(2);
    }

    private int slot() {
        return context.computeOnClient(c -> c.player.getInventory().getSelectedSlot());
    }

    private boolean zoomed() {
        return context.computeOnClient(c -> mod.session().values().get(Zoom.ZOOMED).orElseThrow());
    }

    private double level() {
        return context.computeOnClient(c -> mod.session().values().get(Zoom.ZOOM_LEVEL).orElseThrow());
    }

    private float fov() {
        return context.computeOnClient(c -> c.gameRenderer.mainCamera().getFov());
    }

    private boolean near(float expected) {
        return Math.abs(fov() - expected) <= 0.5;
    }
}
