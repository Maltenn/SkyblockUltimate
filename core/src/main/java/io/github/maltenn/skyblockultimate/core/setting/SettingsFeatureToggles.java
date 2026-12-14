package io.github.maltenn.skyblockultimate.core.setting;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.FeatureToggles;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Feature on/off switches backed by settings: every feature gets the toggle
 * {@code <feature id>.enabled}, whose default is the feature's declared default. The remote kill
 * switch works by overriding that toggle to off, which leaves the user's own choice untouched.
 */
public final class SettingsFeatureToggles implements FeatureToggles {
    private final SettingsStore store;
    private final Map<Id, Setting<Boolean>> toggles = new HashMap<>();

    public SettingsFeatureToggles(SettingsStore store) {
        this.store = Objects.requireNonNull(store);
    }

    /** The on/off setting of a feature, for the settings screen. */
    public Setting<Boolean> toggleOf(FeatureDescriptor feature) {
        return toggles.computeIfAbsent(
                feature.id(), id -> Setting.toggle(id.value() + ".enabled", feature.enabledByDefault()));
    }

    @Override
    public boolean isEnabled(FeatureDescriptor feature) {
        return store.get(toggleOf(feature));
    }

    /** Switches a feature off for everyone affected by a remote kill switch entry. */
    public void kill(FeatureDescriptor feature) {
        store.override(toggleOf(feature), false);
    }

    public void unkill(FeatureDescriptor feature) {
        store.clearOverride(toggleOf(feature));
    }

    public boolean isKilled(FeatureDescriptor feature) {
        return store.isOverridden(toggleOf(feature));
    }
}
