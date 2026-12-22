package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.garden.FeverEffects;
import io.github.maltenn.skyblockultimate.platform.render.ScreenEffectHook;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

final class FeverEffectsGameTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("garden.fever_fx.enabled", false);
    private static final Setting<Boolean> TRACK = Setting.toggle("garden.crop_fever.enabled", true);
    private static final Facts.Chat START = new Facts.Chat(GameText.of(
            "WOAH! You caught a case of the CROP FEVER for 60 seconds!"), false);
    private static final Facts.Chat END = new Facts.Chat(GameText.of("GONE! Your CROP FEVER has been cured!"), false);

    static void run(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
        var previous = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var settings = mod.kernel().settings();
        var restore = context.computeOnClient(c -> List.of(restore(settings, TRACK), restore(settings, ENABLED),
                restore(settings, FeverEffects.GLOW), restore(settings, FeverEffects.CROPS),
                restore(settings, FeverEffects.STRENGTH)));
        try {
            context.runOnClient(c -> {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "garden", "Garden"));
                settings.override(TRACK, true);
                settings.override(ENABLED, true);
                settings.override(FeverEffects.GLOW, true);
                settings.override(FeverEffects.CROPS, true);
                settings.override(FeverEffects.STRENGTH, 25L);
                mod.kernel().features().refresh();
                mod.session().accept(START);
            });
            context.waitTicks(10);
            context.runOnClient(c -> {
                check.accept("Screen effects available", ScreenEffectHook.available());
                check.accept("Fever glow and falling crops", ScreenEffectHook.strength() > 0 && ScreenEffectHook.drifting());
            });
            context.takeScreenshot("sbu-fever-fx-on");
            context.runOnClient(c -> mod.session().accept(END));
            context.waitTicks(15);
            context.runOnClient(c -> {
                check.accept("Cure clears fever effects", clear());
                settings.override(ENABLED, false);
                mod.kernel().features().refresh();
                mod.session().accept(START);
            });
            context.waitTicks(10);
            context.runOnClient(c -> check.accept("Fever effects disabled", clear()));
            context.takeScreenshot("sbu-fever-fx-off");
        } finally {
            context.runOnClient(c -> {
                mod.session().accept(END);
                mod.session().accept(previous);
                restore.forEach(Runnable::run);
                mod.kernel().features().refresh();
            });
        }
    }

    private static boolean clear() {
        return ScreenEffectHook.available() && ScreenEffectHook.strength() == 0 && !ScreenEffectHook.drifting();
    }

    private static <T> Runnable restore(SettingsStore settings, Setting<T> key) {
        T value = settings.get(key);
        return settings.isOverridden(key) ? () -> settings.override(key, value) : () -> settings.clearOverride(key);
    }
}
