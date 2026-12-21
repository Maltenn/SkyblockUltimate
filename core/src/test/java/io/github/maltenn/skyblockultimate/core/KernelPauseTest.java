package io.github.maltenn.skyblockultimate.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.data.KillSwitchApplier;
import io.github.maltenn.skyblockultimate.core.data.KillSwitchEntry;
import io.github.maltenn.skyblockultimate.core.data.RemoteDirectives;
import io.github.maltenn.skyblockultimate.core.data.VersionRange;
import io.github.maltenn.skyblockultimate.core.setting.SettingsFeatureToggles;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class KernelPauseTest {
    private final List<String> log = new ArrayList<>();
    private final List<Throwable> errors = new ArrayList<>();
    private int instances;

    private FeatureDescriptor feature(String id, Scope scope, boolean on) {
        return new FeatureDescriptor(Id.of(id), scope, RulesRating.SAFE, on, () -> {
            String name = id + ++instances;
            return context -> {
                log.add(name);
                context.own(() -> log.add("first " + name));
                context.own(() -> log.add("second " + name));
            };
        });
    }

    private List<ModuleDescriptor> modules(FeatureDescriptor... features) {
        return List.of(new ModuleDescriptor(Id.of("test"), Set.of(), List.of(features)));
    }

    @Test
    void refreshesImmediatelyAndReleasesInReverseOrderEvenWithoutReminder() {
        var global = feature("test.global", Scope.always(), true);
        var scoped = feature("test.scoped", Scope.islands("garden"), true);
        var kernel = new Kernel(modules(global, scoped), (id, where, error) -> errors.add(error));
        var manager = kernel.features();
        manager.setContext(GameContext.skyblock("hub"));
        kernel.settings().set(PauseGate.SWITCH, true);
        assertEquals(FeatureState.DISABLED, manager.state(global.id()));
        manager.setContext(GameContext.skyblock("garden"));
        manager.setContext(GameContext.skyblock("hub"));
        manager.setEverywhere(true);
        manager.refresh();
        manager.setEverywhere(false);
        assertEquals(List.of("test.global1", "second test.global1", "first test.global1"), log);
        kernel.settings().set(PauseGate.SWITCH, false);
        assertEquals("test.global2", log.getLast());
        assertEquals(FeatureState.ENABLED, manager.state(scoped.id()));
        for (int i = 0; i < 5; i++) {
            kernel.settings().set(PauseGate.SWITCH, true);
            kernel.settings().set(PauseGate.SWITCH, false);
        }
        assertEquals(7, instances);
        assertTrue(errors.isEmpty());
    }

    @Test
    void editsApplyOnlyOnResumeIncludingAnEmptySelection() {
        var a = feature("test.a", Scope.always(), true);
        var b = feature("test.b", Scope.always(), false);
        var kernel = new Kernel(modules(a, b), (id, where, error) -> errors.add(error));
        kernel.features().refresh();
        var store = kernel.settings();
        store.set(PauseGate.SWITCH, true);
        store.set(Setting.toggle("test.a.enabled", true), false);
        store.set(PauseGate.SWITCH, false);
        store.set(PauseGate.SWITCH, true);
        assertEquals(0, kernel.pause().held());
        store.set(Setting.toggle("test.b.enabled", false), true);
        kernel.features().refresh();
        assertEquals(1, instances);
        store.set(PauseGate.SWITCH, false);
        assertEquals("test.b2", log.getLast());
        assertEquals(FeatureState.DISABLED, kernel.features().state(a.id()));
        assertTrue(errors.isEmpty());
    }

    @Test
    void directivesChangeWhichFeaturesAreHeldWithoutOverwritingUserChoices() {
        var target = feature("test.main", Scope.always(), true);
        var kernel = new Kernel(modules(target), (id, where, error) -> errors.add(error));
        var toggles = new SettingsFeatureToggles(kernel.settings());
        var kill = new RemoteDirectives(List.of(new KillSwitchEntry(Id.of("k1"),
                KillSwitchEntry.Kind.FEATURE, "test.*", VersionRange.ALL, "Test", LocalDate.of(2026, 12, 21))),
                List.of(), Map.of(), List.of());
        kernel.settings().set(PauseGate.SWITCH, true);
        assertTrue(kernel.pause().holds(target));
        KillSwitchApplier.apply(kill, List.of(target), toggles);
        kernel.features().refresh();
        assertFalse(kernel.pause().holds(target));
        kernel.settings().set(PauseGate.SWITCH, false);
        assertTrue(log.isEmpty());
        KillSwitchApplier.apply(RemoteDirectives.NONE, List.of(target), toggles);
        kernel.features().refresh();
        assertEquals(List.of("test.main1"), log);
        assertTrue(errors.isEmpty());
    }

    @Test
    void fixedTogglesRespectPauseAndFailedFeaturesStayFailed() {
        var good = feature("test.good", Scope.always(), false);
        var bad = new FeatureDescriptor(Id.of("test.bad"), Scope.always(), RulesRating.SAFE, true,
                () -> context -> { throw new IllegalStateException("expected"); });
        var kernel = new Kernel(modules(good, bad), feature -> true, (id, where, error) -> errors.add(error));
        kernel.features().refresh();
        assertEquals(1, errors.size());
        assertEquals("expected", errors.removeFirst().getMessage());
        for (boolean pause : List.of(true, false)) {
            kernel.settings().set(PauseGate.SWITCH, pause);
            assertEquals(FeatureState.FAILED, kernel.features().state(bad.id()));
            assertEquals(pause ? FeatureState.DISABLED : FeatureState.ACTIVE, kernel.features().state(good.id()));
        }
        assertTrue(errors.isEmpty());
    }
}
