package io.github.maltenn.skyblockultimate.core;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import java.util.List;
import java.util.Set;

/**
 * Gates activation without changing any feature's settings. Precedence, highest first:
 * kill switch, pause, session overrides (playtest), player's switches.
 */
public final class PauseGate implements FeatureToggles {
    public static final Id FEATURE = Id.of("sbu.pause");
    public static final Setting<Boolean> SWITCH = Setting.toggle("sbu.pause.enabled", false);
    public static final Setting<Long> MINUTES = Setting.wholeNumber("sbu.pause.minutes", 0, 0, 240);
    public static final Set<String> KEPT_MODULES = Set.of("appearance");

    private final SettingsStore store;
    private final FeatureToggles inner;
    private final List<FeatureDescriptor> all;
    private final Set<Id> kept;

    PauseGate(SettingsStore store, FeatureToggles inner, List<FeatureDescriptor> all, Set<Id> kept) {
        this.store = store;
        this.inner = inner;
        this.all = List.copyOf(all);
        this.kept = Set.copyOf(kept);
    }

    public boolean paused() {
        return store.get(SWITCH);
    }

    @Override
    public boolean isEnabled(FeatureDescriptor feature) {
        return inner.isEnabled(feature) && (!paused() || kept.contains(feature.id()));
    }

    /** Counts only the effect of the gate on switches, independent of scope. */
    public boolean holds(FeatureDescriptor feature) {
        return paused() && !kept.contains(feature.id()) && inner.isEnabled(feature);
    }

    public int held() {
        return (int) all.stream().filter(this::holds).count();
    }
}
