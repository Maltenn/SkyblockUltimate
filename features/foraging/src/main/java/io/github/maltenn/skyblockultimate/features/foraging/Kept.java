package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.function.Supplier;

/**
 * What a feature remembers of one profile while the game runs. A warp restarts every feature and
 * hides the profile for a moment, so the state stays until another profile id arrives. Turning
 * the feature off forgets it.
 */
final class Kept<T> {
    private static final class Slot<T> {
        private String profile = "";
        private T state;
    }

    private final AcrossWarps<Slot<T>> slots = new AcrossWarps<>(Slot::new);
    private final Supplier<T> fresh;

    Kept(Supplier<T> fresh) {
        this.fresh = fresh;
    }

    /** The state on activation. */
    T open(FeatureContext context) {
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        var enabled = Setting.toggle(context.featureId() + ".enabled", true);
        context.own(() -> {
            if (!settings.get(enabled)) forget(values);
        });
        return of(values);
    }

    /** The state of the current profile: ask again when the profile id changes. */
    T of(Values values) {
        Slot<T> slot = slots.of(values);
        String id = values.get(SkyblockValues.PROFILE_ID).orElse("");
        if (!id.isEmpty()) {
            if (!slot.profile.isEmpty() && !slot.profile.equals(id)) slot.state = null;
            slot.profile = id;
        }
        if (slot.state == null) slot.state = fresh.get();
        return slot.state;
    }

    void forget(Values values) {
        Slot<T> slot = slots.of(values);
        slot.profile = "";
        slot.state = null;
    }
}
