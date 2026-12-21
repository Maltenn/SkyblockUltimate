package io.github.maltenn.skyblockultimate.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.core.setting.SettingsFeatureToggles;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PauseGateTest {
    @Test
    void onlyOtherwiseEnabledFeaturesOutsideKeptModulesAreHeld() {
        var ordinary = feature("appearance.outside");
        var look = feature("theme.look");
        var pause = PauseReminder.feature();
        var kernel = new Kernel(List.of(
                new ModuleDescriptor(Id.of("appearance"), Set.of(), List.of(look)),
                new ModuleDescriptor(Id.of("other"), Set.of(), List.of(ordinary))),
                (id, where, error) -> { throw new AssertionError(error); });
        var gate = kernel.pause();
        var toggles = new SettingsFeatureToggles(kernel.settings());
        for (boolean on : List.of(false, true)) {
            kernel.settings().set(toggles.toggleOf(ordinary), on);
            kernel.settings().set(toggles.toggleOf(look), on);
            for (boolean paused : List.of(false, true)) {
                kernel.settings().set(PauseGate.SWITCH, paused);
                assertEquals(paused, gate.paused());
                assertEquals(on && !paused, gate.isEnabled(ordinary));
                assertEquals(on && paused, gate.holds(ordinary));
                assertEquals(on && paused ? 1 : 0, gate.held());
                assertEquals(on, gate.isEnabled(look));
                assertFalse(gate.holds(look));
                assertEquals(paused, gate.isEnabled(pause));
                assertFalse(gate.holds(pause));
            }
        }
        kernel.settings().override(PauseGate.SWITCH, false);
        assertFalse(gate.paused());
        kernel.settings().clearOverride(PauseGate.SWITCH);
        assertTrue(gate.paused());
    }

    private static FeatureDescriptor feature(String id) {
        return new FeatureDescriptor(Id.of(id), Scope.always(), RulesRating.SAFE, true, () -> ctx -> {});
    }
}
