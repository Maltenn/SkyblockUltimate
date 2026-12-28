package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * What a feature remembers through an island change, which starts every feature again. It is
 * forgotten on a profile switch, when the feature is turned off, and after being away too long.
 */
final class WarpMemory<T> {
    /** An island change takes seconds; after a minute the player was somewhere else. */
    static final long TRANSFER_MILLIS = 60_000;
    static final long SESSION = Long.MAX_VALUE;

    private static final class Slot<T> {
        T state;
        String profile = "";
        long leftAt;
    }

    private final AcrossWarps<Slot<T>> slots = new AcrossWarps<>(Slot::new);
    private final Supplier<T> fresh;
    private final long limit;

    WarpMemory(Supplier<T> fresh, long limit) {
        this.fresh = fresh;
        this.limit = limit;
    }

    /** {@code switched} gets the empty state that replaces this one when the profile changes. */
    T open(FeatureContext context, Consumer<T> switched) {
        Setting<Boolean> enabled = Setting.toggle(context.featureId().value() + ".enabled", true);
        return open(context, switched, settings -> settings.get(enabled));
    }

    /** The same for a reading that several features share: {@code wanted} says whether any of them is still on. */
    T open(FeatureContext context, Consumer<T> switched, Predicate<Settings> wanted) {
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        InstantSource time = context.service(InstantSource.class);
        Slot<T> slot = slots.of(values);
        if (slot.state == null || time.millis() - slot.leftAt > limit) slot.state = fresh.get();
        values.get(SkyblockValues.PROFILE_ID).ifPresent(id -> identify(slot, id));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(next -> {
            if (identify(slot, next)) switched.accept(slot.state);
        })));
        // The first name after joining has no previous one; that is no switch.
        context.on(ProfileChanged.class, event -> event.previous().ifPresent(previous -> {
            slot.state = fresh.get();
            switched.accept(slot.state);
        }));
        context.own(() -> {
            slot.leftAt = time.millis();
            if (!wanted.test(settings)) slot.state = null;
        });
        return slot.state;
    }

    private boolean identify(Slot<T> slot, String id) {
        boolean other = !slot.profile.isEmpty() && !slot.profile.equals(id);
        slot.profile = id;
        if (other) slot.state = fresh.get();
        return other;
    }

    /**
     * The profile line comes seconds after the location, often after the tab list. {@code first}
     * runs then: saved books can load, but what this server already showed must stay.
     */
    static void onProfile(FeatureContext context, Runnable first, Runnable switched) {
        Values values = context.service(Values.class);
        var known = new Object() {
            Optional<String> id = values.get(SkyblockValues.PROFILE_ID);
        };
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            boolean late = known.id.isEmpty();
            known.id = id;
            if (late) first.run();
            else switched.run();
        }));
    }
}
