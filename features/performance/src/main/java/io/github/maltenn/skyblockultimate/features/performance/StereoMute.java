package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.api.world.Sounds.WornSource;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Local playback only. Keep observing notes even when their audio is muted. */
@RegisterFeature(id = "performance.stereo", enabledByDefault = false)
public final class StereoMute implements Feature {
    private static final String PREFIX = "performance.stereo.";
    public static final Setting<String> WHO = Setting.choice(PREFIX + "who", "others", "others", "everyone", "self");
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 5, 2, 8);
    public static final Setting<Boolean> GLASS = Setting.toggle(PREFIX + "glass", false);
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of("performance.stereo_available", Boolean.class);
    public static final ValueKey<Long> MUTED = ValueKey.of("performance.stereo_muted", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("performance.stereo_muted_total", Long.class);

    // OBSERVED: SkyHanni MuteStereoPants.kt and SkyOcean MuteTheFuckingStereoPants.kt (glass only there).
    private static final String PANTS = "MUSIC_PANTS";
    private static final String NOTE = "minecraft:block.note_block.";
    private static final Set<String> NOTES = Set.of(NOTE + "harp", NOTE + "bass", NOTE + "snare",
            NOTE + "hat", NOTE + "basedrum");
    private static final String GLASS_PLACE = "minecraft:block.glass.place";

    private Settings settings;
    private Sounds sounds;
    private Tracker tracker;
    private WornSource applied;
    private Subscription handle;
    private long last;

    @Override
    public void activate(FeatureContext ctx) {
        settings = ctx.service(Settings.class);
        sounds = ctx.service(Sounds.class);
        tracker = ctx.service(Trackers.class).tracker(Id.of("performance.stereo"));
        var values = ctx.service(Values.class);
        ValuePublisher<Boolean> available = ctx.own(values.publish(AVAILABLE));
        var session = ctx.own(values.publish(MUTED));
        var total = ctx.own(values.publish(TOTAL));
        ctx.own((Subscription) this::close);
        for (Setting<?> setting : List.of(WHO, RANGE, GLASS)) {
            ctx.own(settings.onChange(setting, ignored -> apply()));
        }
        apply();
        Runnable refresh = () -> {
            count();
            available.set(sounds.quietWornAvailable());
            session.set(Math.round(tracker.session("muted")));
            total.set(Math.round(tracker.total("muted")));
        };
        refresh.run();
        ctx.scheduler().every(20, refresh);
    }

    private void apply() {
        var ids = new HashSet<>(NOTES);
        if (settings.get(GLASS)) ids.add(GLASS_PLACE);
        String who = settings.get(WHO);
        var next = new WornSource(ids, PANTS, settings.get(RANGE), !who.equals("self"), !who.equals("others"));
        if (next.equals(applied)) return;
        close();
        last = sounds.quietedWorn(PANTS);
        handle = sounds.quietWorn(next);
        applied = next;
    }

    private void count() {
        long now = sounds.quietedWorn(PANTS);
        if (now > last) tracker.add("muted", now - last);
        last = now;
    }

    private void close() {
        if (handle == null) return;
        handle.close();
        count();
        handle = null;
        applied = null;
    }
}
