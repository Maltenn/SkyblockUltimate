package io.github.maltenn.skyblockultimate.testkit;

import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.FeatureState;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Turns every setting of the running features to its ends, while they run: the lowest and the highest
 * number, no text and text no field expects, and each choice in turn. A player can do all of this on the
 * settings screen, so nothing may fail.
 */
final class SettingEnds {
    private static final List<String> TEXTS = List.of("", "([*%\\ zz,;=:|{x}", "-1", "FF0000");
    private static final int TICKS = 20;

    private SettingEnds() {
    }

    /** How many rounds reach every end of every setting of the features that run now. */
    static int rounds(ReplayHarness game) {
        int most = TEXTS.size();
        for (FeatureDescriptor feature : running(game)) {
            for (Setting<?> setting : feature.settings().get()) {
                most = Math.max(most, setting.choices().size());
            }
        }
        return most;
    }

    /** One round: {@code round} says which end each setting goes to. */
    static void turn(ReplayHarness game, int round) {
        for (FeatureDescriptor feature : running(game)) {
            for (Setting<?> setting : feature.settings().get()) {
                // Off is a different check: it would hide the rest of the feature.
                if (!setting.id().value().equals(feature.id().value() + ".enabled")) {
                    set(game.kernel().settings(), setting, round);
                }
            }
        }
        draw(game);
        game.ticks(TICKS);
        // Everything on the screen comes in again, now read with these settings, and each feature starts with them.
        game.scene().again().forEach(game::accept);
        game.ticks(TICKS);
        draw(game);
    }

    private static void draw(ReplayHarness game) {
        game.hud().frame(new DrawList(), HudSpace.of(960, 540, 2, game.hud().layout()), Map.of(), null);
    }

    private static List<FeatureDescriptor> running(ReplayHarness game) {
        List<FeatureDescriptor> out = new ArrayList<>();
        for (var module : game.kernel().modules()) {
            for (FeatureDescriptor feature : module.features()) {
                if (game.kernel().features().state(feature.id()) == FeatureState.ACTIVE) {
                    out.add(feature);
                }
            }
        }
        return out;
    }

    private static <T> void set(SettingsStore store, Setting<T> setting, int round) {
        Object value = switch (setting.kind()) {
            // On in two rounds together with either end of the numbers, off in the others.
            case TOGGLE -> round % 4 < 2;
            case WHOLE_NUMBER -> (long) (round % 2 == 0 ? setting.min() : setting.max());
            case NUMBER -> round % 2 == 0 ? setting.min() : setting.max();
            case TEXT -> TEXTS.get(round % TEXTS.size());
            case COLOR -> List.of("000000", "FFFFFF", setting.defaultValue()).get(round % 3);
            case CHOICE -> setting.choices().get(round % setting.choices().size());
        };
        store.set(setting, setting.valueType().cast(value));
    }
}
