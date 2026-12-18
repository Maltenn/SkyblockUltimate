package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.features.foraging.PhantomQuiet.Group;
import java.util.List;
import java.util.Map;

/** Mutes or thins phantom sounds on Galatea and in the Critter Safari via Sounds.quiet. Playback only. */
@RegisterFeature(id = "foraging.phantoms", islands = {"galatea", "foraging_2", "safari"})
public final class Phantoms implements Feature {
    public static final Setting<String> FLAPS = Setting.choice("foraging.phantoms.flaps", "mute", "keep", "thin", "mute");
    public static final Setting<String> CRIES = Setting.choice("foraging.phantoms.cries", "thin", "keep", "thin", "mute");
    public static final Setting<String> HITS = Setting.choice("foraging.phantoms.hits", "keep", "keep", "thin", "mute");
    public static final Setting<Long> GAP = Setting.wholeNumber("foraging.phantoms.gap_seconds", 4, 1, 60);
    public static final Setting<Boolean> GALATEA = Setting.toggle("foraging.phantoms.galatea", true);
    public static final Setting<Boolean> SAFARI = Setting.toggle("foraging.phantoms.safari", true);

    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("phantoms.active", Boolean.class);
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of("phantoms.available", Boolean.class);
    public static final ValueKey<Long> QUIETED = ValueKey.of("phantoms.quieted", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("phantoms.quieted_total", Long.class);

    private ValuePublisher<Boolean> active, available;
    private ValuePublisher<Long> session, total;
    private Settings settings;
    private Values values;
    private Sounds sounds;
    private Tracker tracker;
    private Subscription rules;
    private long last;

    @Override
    public void activate(FeatureContext ctx) {
        settings = ctx.service(Settings.class);
        values = ctx.service(Values.class);
        tracker = ctx.service(Trackers.class).tracker(Id.of("phantoms"));
        try {
            sounds = ctx.service(Sounds.class);
        } catch (IllegalStateException missing) {
            sounds = null;
        }
        last = stopped();
        active = ctx.own(values.publish(ACTIVE));
        available = ctx.own(values.publish(AVAILABLE));
        session = ctx.own(values.publish(QUIETED));
        total = ctx.own(values.publish(TOTAL));
        ctx.own((Subscription) this::close);
        ctx.own(values.observe(SkyblockValues.ISLAND, ignored -> apply()));
        for (Setting<?> setting : List.of(FLAPS, CRIES, HITS, GAP, GALATEA, SAFARI)) {
            ctx.own(settings.onChange(setting, ignored -> apply()));
        }
        apply();
        ctx.scheduler().every(20, this::refresh);
    }

    private void apply() {
        close();
        if (sounds != null && PhantomQuiet.placeOn(values.get(SkyblockValues.ISLAND).orElse(""),
                settings.get(GALATEA), settings.get(SAFARI))) {
            var gaps = PhantomQuiet.rules(Map.of(Group.FLAPS, Group.FLAPS.parse(settings.get(FLAPS)),
                    Group.CRIES, Group.CRIES.parse(settings.get(CRIES)),
                    Group.HITS, Group.HITS.parse(settings.get(HITS))), settings.get(GAP).intValue());
            if (!gaps.isEmpty()) rules = sounds.quiet(gaps);
        }
        refresh();
    }

    private long stopped() {
        return sounds == null ? 0 : sounds.quieted(PhantomQuiet.ALL_IDS);
    }

    private void count() {
        long now = stopped();
        if (rules != null && now > last) tracker.add("quieted", now - last);
        last = now;
    }

    private void close() {
        if (rules != null) {
            rules.close();
            count();
            rules = null;
        }
    }

    private void refresh() {
        count();
        boolean ready = sounds != null && sounds.quietAvailable();
        available.set(ready);
        active.set(ready && rules != null);
        session.set(Math.round(tracker.session("quieted")));
        total.set(Math.round(tracker.total("quieted")));
    }
}
