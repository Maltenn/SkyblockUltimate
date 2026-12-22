package io.github.maltenn.skyblockultimate.platform;

import static net.minecraft.client.CameraType.*;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.everyday.CameraViewSkip;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;

/** Exercise the actual perspective binding with the screen closed. */
record CameraViewGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    private static final Setting<Boolean> ENABLED = Setting.toggle("everyday.camera_views.enabled", false);

    void run() {
        var settings = mod.kernel().settings();
        var restoreEnabled = context.computeOnClient(c -> restoreOverride(settings, ENABLED));
        var restoreSkip = context.computeOnClient(c -> restoreOverride(settings, CameraViewSkip.SKIP));
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var screen = context.computeOnClient(c -> c.gui.screen());
        var original = camera();
        try {
            context.runOnClient(c -> {
                c.gui.setScreen(null);
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
                settings.override(CameraViewSkip.SKIP, "front");
                c.options.setCameraType(FIRST_PERSON);
            });
            enable(false);
            presses("off", THIRD_PERSON_BACK, THIRD_PERSON_FRONT, FIRST_PERSON);

            enable(true);
            check.accept("camera views hook available", context.computeOnClient(c ->
                    mod.session().values().get(CameraViewSkip.AVAILABLE).orElse(false)));
            presses("skip front", THIRD_PERSON_BACK, FIRST_PERSON, THIRD_PERSON_BACK);

            context.runOnClient(c -> {
                c.options.setCameraType(FIRST_PERSON);
                settings.override(CameraViewSkip.SKIP, "back");
            });
            presses("skip back", THIRD_PERSON_FRONT, FIRST_PERSON);

            enable(false);
            context.runOnClient(c -> {
                settings.override(CameraViewSkip.SKIP, "front");
                c.options.setCameraType(THIRD_PERSON_FRONT);
            });
            enable(true);
            context.waitTicks(10);
            check.accept("enabling leaves front view alone", camera() == THIRD_PERSON_FRONT);
            presses("already in front", FIRST_PERSON);

            context.runOnClient(c -> mod.session().accept(new Facts.Location("lobby", "LOBBY", null, null, null)));
            context.waitTicks(3);
            presses("outside SkyBlock", THIRD_PERSON_BACK, THIRD_PERSON_FRONT, FIRST_PERSON);
        } finally {
            context.runOnClient(c -> {
                restoreSkip.run();
                restoreEnabled.run();
                mod.session().accept(previous);
                mod.kernel().features().refresh();
                c.options.setCameraType(original);
                c.gui.setScreen(screen);
            });
            context.waitTicks(3);
        }
    }

    private void enable(boolean enabled) {
        context.runOnClient(c -> {
            mod.kernel().settings().override(ENABLED, enabled);
            mod.kernel().features().refresh();
        });
        context.waitTicks(3);
    }

    private CameraType camera() {
        return context.computeOnClient(c -> c.options.getCameraType());
    }

    private void presses(String scenario, CameraType... expected) {
        for (int i = 0; i < expected.length; i++) {
            context.getInput().pressKey(options -> options.keyTogglePerspective);
            context.waitTicks(2);
            CameraType actual = camera();
            check.accept(scenario + " press " + (i + 1) + " expected " + expected[i] + ", got " + actual,
                    actual == expected[i]);
        }
    }

    private static <T> Runnable restoreOverride(SettingsStore settings, Setting<T> setting) {
        T value = settings.get(setting);
        return settings.isOverridden(setting)
                ? () -> settings.override(setting, value) : () -> settings.clearOverride(setting);
    }
}
