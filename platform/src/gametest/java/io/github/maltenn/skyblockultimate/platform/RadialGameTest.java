package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.keys.KeyBook;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.everyday.Radial;
import io.github.maltenn.skyblockultimate.platform.radial.RadialScreen;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

final class RadialGameTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("everyday.radial.enabled", true);
    private static final int R = InputConstants.KEY_R;
    private static final String FOUR = """
            [{"id":"up","label":"Pets","icon":"minecraft:bone","command":"pets"},
             {"id":"right","label":"Storage","icon":"minecraft:ender_chest","command":"storage"},
             {"id":"down","label":"Sacks","icon":"minecraft:bundle","command":"sacks"},
             {"id":"left","label":"Garden","icon":"minecraft:wheat","command":"warp garden"}]
            """;
    private final ClientGameTestContext context;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private final Consumer<String> report;
    private final List<String> sent = new CopyOnWriteArrayList<>();

    RadialGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                   BiConsumer<String, Boolean> check, Consumer<String> report) {
        this.context = context;
        this.mod = mod;
        this.check = check;
        this.report = report;
    }

    void run() {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var screen = context.computeOnClient(c -> c.gui.screen());
        var key = context.computeOnClient(c -> KeyMapping.get("key.skyblockultimate.radial"));
        var binding = context.computeOnClient(c -> KeyMappingHelper.getBoundKeyOf(key));
        var sender = mod.commandKeys().sender;
        var original = context.computeOnClient(c -> sender.sink);
        var settings = mod.kernel().settings();
        var restore = context.computeOnClient(c -> List.of(restore(settings, ENABLED), restore(settings, Radial.CLICK),
                restore(settings, Radial.SLICES), restore(settings, KeyBook.MIN_GAP)));
        try {
            context.runOnClient(c -> mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub")));
            context.waitTicks(3);
            context.runOnClient(c -> {
                sender.sink = sent::add;
                settings.override(ENABLED, true);
                settings.override(Radial.SLICES, FOUR);
                settings.override(Radial.CLICK, true);
                settings.override(KeyBook.MIN_GAP, 300L);
                mod.kernel().features().refresh();
                key.setKey(InputConstants.Type.KEYBOARD.getOrCreate(R));
                KeyMapping.resetMapping();
                c.gui.setScreen(null);
            });
            context.waitTicks(10);
            hold(() -> {
                check.accept("holding R opens a non-pausing wheel", context.computeOnClient(c ->
                        c.gui.screen() instanceof RadialScreen wheel && !wheel.isPauseScreen()));
                report.accept(context.computeOnClient(c -> {
                    var wheel = (RadialScreen) c.gui.screen();
                    return "Wheel " + wheel.anchor() + " radius " + wheel.radius();
                }));
                move(0, 0);
            });
            expect("centre release cancels");
            context.waitTicks(10);
            hold(() -> {
                move(1, 0);
                context.takeScreenshot("sbu-input-radial");
                check.accept("right chip highlighted", hovered() == 1);
            });
            expect("right release sends once", "storage");
            context.waitTicks(10);
            hold(() -> {
                move(-3, 0);
                check.accept("far left still selects", hovered() == 3);
                move(0, 0);
                check.accept("return to anchor clears selection", hovered() == -1);
            });
            expect("return cancels", "storage");
            hold(() -> move(0, -3));
            expect("far up sends Pets", "storage", "pets");
            context.waitTicks(10);
            hold(() -> {
                move(0, 1);
                context.getInput().pressKey(InputConstants.KEY_ESCAPE);
                context.waitTicks(2);
                check.accept("Escape closes before release", closed());
            });
            expect("Escape cancels", "storage", "pets");
            context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
            context.waitTicks(3);
            // In creative mode the game puts its own creative screen there; either one is the inventory.
            var inventory = context.computeOnClient(c -> c.gui.screen());
            context.getInput().pressKey(R);
            context.waitTicks(3);
            check.accept("inventory keeps R", inventory instanceof AbstractContainerScreen<?>
                    && context.computeOnClient(c -> c.gui.screen()) == inventory
                    && sent.equals(List.of("storage", "pets")));
            context.setScreen(() -> null);
            context.runOnClient(c -> settings.override(Radial.SLICES, FOUR.replace("warp garden", "warp hub")));
            hold(() -> move(-1, 0));
            expect("current warp inert", "storage", "pets");
            context.runOnClient(c -> settings.override(Radial.SLICES, FOUR
                    .replace("warp garden", "warp {test.absent}")));
            hold(() -> move(-1, 0));
            expect("missing argument inert", "storage", "pets");
            context.runOnClient(c -> {
                settings.override(Radial.SLICES, FOUR);
                settings.override(KeyBook.MIN_GAP, 0L);
            });
            hold(() -> {
                move(0, 1);
                context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                check.accept("click closes before release", closed());
            });
            expect("click sends just once", "storage", "pets", "sacks");
            hold(() -> {
                context.getInput().pressKey(InputConstants.KEY_D);
                context.getInput().pressKey(InputConstants.KEY_LEFT);
                check.accept("keyboard wraps to left", hovered() == 3);
                context.getInput().pressKey(InputConstants.KEY_RETURN);
            });
            expect("Enter selects", "storage", "pets", "sacks", "warp garden");
            context.runOnClient(c -> {
                settings.override(Radial.CLICK, false);
                settings.override(Radial.SLICES, FOUR.replace("warp garden", "sbu settings {skyblock.island}"));
            });
            hold(() -> {
                move(-1, 0);
                context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                context.waitTicks(2);
                check.accept("click disabled keeps wheel open", hovered() == 3);
            });
            expect("release fills the island", "storage", "pets", "sacks", "warp garden", "sbu settings hub");
            context.runOnClient(c -> settings.override(Radial.SLICES, "[]"));
            hold(() -> check.accept("empty wheel stays closed", closed()));
            context.runOnClient(c -> {
                settings.override(Radial.SLICES, FOUR);
                settings.override(KeyBook.MIN_GAP, 2000L);
            });
            context.waitTicks(45);
            hold(() -> move(1, 0));
            expect("first gated release", "storage", "pets", "sacks", "warp garden", "sbu settings hub", "storage");
            hold(() -> move(0, -1));
            expect("shared gate drops second release", "storage", "pets", "sacks", "warp garden", "sbu settings hub", "storage");
        } finally {
            context.runOnClient(c -> {
                c.gui.setScreen(screen);
                sender.sink = original;
                key.setKey(binding);
                KeyMapping.resetMapping();
                restore.forEach(Runnable::run);
                mod.session().accept(previous);
                mod.kernel().features().refresh();
            });
            context.waitTicks(3);
        }
    }

    /** The wheel with its default shortcuts and one picked, for the critique sheets. */
    void sheet(Runnable shot) {
        var key = context.computeOnClient(c -> KeyMapping.get("key.skyblockultimate.radial"));
        var binding = context.computeOnClient(c -> KeyMappingHelper.getBoundKeyOf(key));
        var settings = mod.kernel().settings();
        var restore = context.computeOnClient(c -> restore(settings, ENABLED));
        context.runOnClient(c -> {
            settings.override(ENABLED, true);
            mod.kernel().features().refresh();
            key.setKey(InputConstants.Type.KEYBOARD.getOrCreate(R));
            KeyMapping.resetMapping();
            c.gui.setScreen(null);
        });
        context.waitTicks(5);
        hold(() -> {
            if (closed()) {
                return;
            }
            move(0, 0);
            shot.run();
            move(1, 0);
            shot.run();
            move(0, 0);
        });
        context.runOnClient(c -> {
            c.gui.setScreen(null);
            key.setKey(binding);
            KeyMapping.resetMapping();
            restore.run();
            mod.kernel().features().refresh();
        });
        context.waitTicks(3);
    }

    private static <T> Runnable restore(SettingsStore settings, Setting<T> setting) {
        T value = settings.get(setting);
        return settings.isOverridden(setting)
                ? () -> settings.override(setting, value) : () -> settings.clearOverride(setting);
    }

    private void hold(Runnable gesture) {
        context.getInput().holdKey(R);
        try {
            context.waitTicks(3);
            gesture.run();
        } finally {
            context.getInput().releaseKey(R);
        }
        context.waitTicks(3);
    }

    private void move(int dx, int dy) {
        double[] point = context.computeOnClient(c -> {
            var wheel = (RadialScreen) c.gui.screen();
            var window = c.getWindow();
            return new double[] {
                (wheel.anchor().x() + dx * wheel.radius()) * window.getScreenWidth() / window.getGuiScaledWidth(),
                (wheel.anchor().y() + dy * wheel.radius()) * window.getScreenHeight() / window.getGuiScaledHeight()
            };
        });
        context.getInput().setCursorPos(point[0], point[1]);
        context.waitTicks(2);
    }

    private int hovered() {
        return context.computeOnClient(c -> ((RadialScreen) c.gui.screen()).hovered());
    }

    private boolean closed() { return context.computeOnClient(c -> c.gui.screen() == null); }

    private void expect(String action, String... commands) {
        check.accept("wheel " + action + " " + sent, closed() && sent.equals(List.of(commands)));
    }
}
