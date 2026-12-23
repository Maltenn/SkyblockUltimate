package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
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
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import java.time.InstantSource;
import java.util.Set;

/** Only suppress the matching positional play, leaving other portal pitches alone. */
@RegisterFeature(id = "garden.quiet", islands = {"garden"}, enabledByDefault = false)
public final class GardenQuiet implements Feature {
    public static final Setting<String> VACUUM = Setting.choice("garden.quiet.vacuum", "mute", "keep", "thin", "mute");
    public static final Setting<String> HOE = Setting.choice("garden.quiet.hoe", "mute", "keep", "mute");
    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("garden.quiet_active", Boolean.class);
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of("garden.quiet_available", Boolean.class);
    public static final ValueKey<Long> MUTED = ValueKey.of("garden.quiet_muted", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("garden.quiet_muted_total", Long.class);
    private static final String SHOT = "minecraft:entity.wither.shoot";
    private static final String PORTAL = "minecraft:block.portal.travel";

    private Settings settings;
    private InstantSource clock;
    private Sounds sounds;
    private Tracker tracker;
    private ValuePublisher<Boolean> active, available;
    private ValuePublisher<Long> muted, total;
    private boolean held;
    private long graceUntil, allowAfter;

    @Override
    public void activate(FeatureContext ctx) {
        Values values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        clock = ctx.service(InstantSource.class);
        tracker = ctx.service(Trackers.class).tracker(Id.of("garden.quiet"));
        active = ctx.own(values.publish(ACTIVE));
        available = ctx.own(values.publish(AVAILABLE));
        muted = ctx.own(values.publish(MUTED));
        total = ctx.own(values.publish(TOTAL));
        try {
            sounds = ctx.service(Sounds.class);
        } catch (IllegalStateException missing) {
            sounds = null;
        }
        reset(values);
        if (sounds == null) return;
        ctx.own(sounds.watch(Set.of(SHOT, PORTAL)));
        ctx.on(SoundHeard.class, this::heard);
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset(values)));
        ctx.own(values.observe(SkyblockValues.HELD_ITEM, item -> {
            boolean vacuum = item.filter(VacuumRead::vacuum).isPresent();
            if (held && !vacuum) graceUntil = clock.millis() + 1000;
            held = vacuum;
            refresh();
        }));
        ctx.own(settings.onChange(VACUUM, ignored -> {
            allowAfter = 0;
            refresh();
        }));
        ctx.own(settings.onChange(HOE, ignored -> refresh()));
        ctx.scheduler().every(20, this::refresh);
    }

    private void reset(Values values) {
        held = values.get(SkyblockValues.HELD_ITEM).filter(VacuumRead::vacuum).isPresent();
        graceUntil = Long.MIN_VALUE;
        allowAfter = 0;
        refresh();
    }

    private boolean ready() {
        return sounds != null && sounds.available() && sounds.quietAvailable();
    }

    private void refresh() {
        boolean ready = ready();
        available.set(ready);
        active.set(ready && (settings.get(HOE).equals("mute")
                || (!settings.get(VACUUM).equals("keep") && (held || clock.millis() <= graceUntil))));
        muted.set(Math.round(tracker.session("muted")));
        total.set(Math.round(tracker.total("muted")));
    }

    private void heard(SoundHeard play) {
        if (play.relative() || !ready()) return;
        if (SHOT.equals(play.id())) {
            long now = clock.millis();
            if (!held && now > graceUntil) return;
            String mode = settings.get(VACUUM);
            if (mode.equals("keep")) return;
            if (mode.equals("thin") && now >= allowAfter) {
                allowAfter = now + 3000;
                return;
            }
        } else if (!PORTAL.equals(play.id()) || !(Math.abs(play.pitch() - 94.0 / 63) <= 0.0005)
                || !settings.get(HOE).equals("mute")) return;
        sounds.quietCurrent(play);
        tracker.add("muted", 1);
        refresh();
    }
}
