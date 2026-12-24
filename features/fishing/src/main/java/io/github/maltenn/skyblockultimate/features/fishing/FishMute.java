package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Playback only. Scope follows the island, sidebar zone, your casts and the optional PetPanel value. */
@RegisterFeature(id = "fishing.mute", enabledByDefault = false)
public final class FishMute implements Feature {
    private static final String PREFIX = "fishing.mute.";
    private static final String GHAST = "minecraft:entity.ghast.ambient";
    public static final Setting<String> BANSHEE = Setting.choice(PREFIX + "banshee", "mute", "keep", "mute");
    public static final Setting<String> JADE = Setting.choice(PREFIX + "jade", "mute", "keep", "thin", "mute");
    public static final Setting<String> GIFTS = Setting.choice(PREFIX + "gifts", "mute", "keep", "thin", "mute");
    public static final Setting<String> DOLPHIN = Setting.choice(PREFIX + "dolphin", "thin", "keep", "thin", "mute");
    public static final Setting<Long> GAP = Setting.wholeNumber(PREFIX + "gap_seconds", 3, 1, 60);
    public static final Setting<String> ZONES = Setting.text(PREFIX + "zones", MuteRules.DEFAULT_ZONES);

    private static final ValueKey<String> PET = ValueKey.of("pet.name", String.class);
    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("fishing.mute_active", Boolean.class);
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of("fishing.mute_available", Boolean.class);
    public static final ValueKey<Long> MUTED = ValueKey.of("fishing.muted", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("fishing.muted_total", Long.class);

    private Set<Sounds.Exact> chosen = Set.of();
    private Set<String> ids = Set.of();
    private ValuePublisher<Boolean> active, available;
    private ValuePublisher<Long> session, total;
    private Settings settings;
    private Values values;
    private Sounds sounds;
    private Tracker tracker;
    private Subscription rules;
    private Subscription watch;
    private RecentFishing fishing;
    private boolean stuns;
    private long last;

    @Override
    public void activate(FeatureContext ctx) {
        settings = ctx.service(Settings.class);
        values = ctx.service(Values.class);
        tracker = ctx.service(Trackers.class).tracker(Id.of("fishing.mute"));
        try {
            sounds = ctx.service(Sounds.class);
        } catch (IllegalStateException missing) {
            sounds = null;
        }
        active = ctx.own(values.publish(ACTIVE));
        available = ctx.own(values.publish(AVAILABLE));
        session = ctx.own(values.publish(MUTED));
        total = ctx.own(values.publish(TOTAL));
        ctx.own((Subscription) this::close);
        fishing = new RecentFishing(ctx, this::fishingChanged, this::fishingChanged);
        ctx.own((Subscription) this::stopWatching);
        ctx.own(settings.onChange(BANSHEE, ignored -> watchBanshee()));
        ctx.on(SoundHeard.class, this::heard);
        watchBanshee();
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.AREA, PET)) {
            ctx.own(values.observe(key, ignored -> apply()));
        }
        for (Setting<?> setting : List.of(JADE, GIFTS, DOLPHIN, GAP, ZONES)) {
            ctx.own(settings.onChange(setting, ignored -> apply()));
        }
        apply();
        if (rules == null) refresh();
        ctx.scheduler().every(20, () -> {
            if (stuns && !fishing.active()) apply();
            if (watch != null && !fishing.active()) stopWatching();
            if (rules != null) count();
            refresh();
        });
    }

    private void fishingChanged() {
        watchBanshee();
        apply();
    }

    private void watchBanshee() {
        boolean listen = sounds != null && fishing.active() && settings.get(BANSHEE).equals("mute")
                && Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("backwater_bayou");
        if (listen == (watch != null)) return;
        if (listen) watch = sounds.watch(Set.of(GHAST));
        else stopWatching();
        refresh();
    }

    private void stopWatching() {
        if (watch != null) watch.close();
        watch = null;
    }

    private void heard(SoundHeard play) {
        // SkyHanni MuteBanshee pitches. ItemAbilityCooldown identifies Atomsplit at volume 0.15.
        if (watch == null || play.relative() || !GHAST.equals(play.id()) || play.volume() == 0.15f
                || !fishing.active() || !sounds.quietAvailable()) return;
        int step = Math.round(play.pitch() * 63);
        if (step < 12 || step > 31 || Math.abs(play.pitch() - step / 63.0) > 0.0005) return;
        sounds.quietCurrent(play);
        tracker.add("muted", 1);
        refresh();
    }

    private void apply() {
        if (sounds == null) return;
        stuns = fishing.active();
        var next = MuteRules.rules(values.get(SkyblockValues.ISLAND).orElse(""),
                values.get(SkyblockValues.AREA).orElse(""),
                stuns || MuteRules.dolphin(values.get(PET).orElse("")),
                settings.get(ZONES), settings.get(JADE), settings.get(GIFTS), settings.get(DOLPHIN),
                settings.get(GAP).intValue());
        if (next.equals(chosen)) return;
        close();
        chosen = next;
        if (!chosen.isEmpty()) {
            ids = chosen.stream().flatMap(rule -> rule.ids().stream()).collect(Collectors.toUnmodifiableSet());
            last = sounds.quieted(ids);
            var handles = chosen.stream().map(sounds::quiet).toList();
            rules = () -> handles.forEach(Subscription::close);
        }
        refresh();
    }

    private void count() {
        long now = sounds.quieted(ids);
        if (now > last) tracker.add("muted", now - last);
        last = now;
    }

    private void close() {
        if (rules != null) {
            rules.close();
            count();
            rules = null;
            chosen = Set.of();
        }
    }

    private void refresh() {
        boolean ready = sounds != null && sounds.quietAvailable();
        available.set(ready);
        active.set(ready && (rules != null || watch != null));
        session.set(Math.round(tracker.session("muted")));
        total.set(Math.round(tracker.total("muted")));
    }
}
