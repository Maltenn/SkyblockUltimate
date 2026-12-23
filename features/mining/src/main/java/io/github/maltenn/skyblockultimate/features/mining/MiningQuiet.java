package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.ServerChanged;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import java.time.InstantSource;
import java.util.List;
import java.util.Set;

@RegisterFeature(id = "mining.quiet", enabledByDefault = false,
        islands = {MiningTab.CRYSTAL_HOLLOWS, MiningTab.MINESHAFT, "glacite_mineshafts"})
public final class MiningQuiet implements Feature {
    public static final Setting<String> HEAT = Setting.choice("mining.quiet.heat", "thin", "keep", "thin", "mute");
    public static final Setting<String> DETECTOR = Setting.choice("mining.quiet.detector", "mute", "keep", "mute");
    public static final Setting<String> DONOR = Setting.choice("mining.quiet.donor", "mute", "keep", "mute");
    public static final ValueKey<Long> LEVEL = ValueKey.of("mining.heat", Long.class);
    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("mining.quiet_active", Boolean.class);
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of("mining.quiet_available", Boolean.class);
    public static final ValueKey<Long> MUTED = ValueKey.of("mining.muted", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("mining.muted_total", Long.class);

    private static final String PANT = "minecraft:entity.wolf.pant";
    private static final String HARP = "minecraft:block.note_block.harp";
    private Sounds sounds;
    private SkyblockState skyblock;
    private PlayerPosition player;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private InstantSource clock;
    private ValuePublisher<Long> heat, session, total;
    private ValuePublisher<Boolean> active, available;
    private Subscription pant, harp;
    private boolean hollows, shaft, divan, held, hot;
    private boolean awaitingArea;
    private final TextMemo<Long> levels = new TextMemo<>(this::parse);
    private long swappedUntil, nextWarning;

    @Override
    public void activate(FeatureContext ctx) {
        sounds = ctx.service(Sounds.class);
        skyblock = ctx.service(SkyblockState.class);
        player = ctx.service(PlayerPosition.class);
        settings = ctx.service(Settings.class);
        values = ctx.service(Values.class);
        tracker = ctx.service(Trackers.class).tracker(ctx.featureId());
        clock = ctx.service(InstantSource.class);
        heat = ctx.own(values.publish(LEVEL));
        session = ctx.own(values.publish(MUTED));
        total = ctx.own(values.publish(TOTAL));
        active = ctx.own(values.publish(ACTIVE));
        available = ctx.own(values.publish(AVAILABLE));
        ctx.own(() -> {
            if (pant != null) pant.close();
            if (harp != null) harp.close();
        });
        for (var choice : List.of(HEAT, DETECTOR, DONOR)) {
            ctx.own(settings.onChange(choice, ignored -> refresh()));
        }
        for (var key : List.of(MineshaftMarks.TOTAL, MineshaftMarks.LEFT)) {
            ctx.own(values.observe(key, ignored -> refresh()));
        }
        ctx.own(values.observe(SkyblockValues.AREA, ignored -> area()));
        ctx.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> hand()));
        ctx.own(values.observe(SkyblockValues.ISLAND, ignored -> island()));
        ctx.on(SidebarChanged.class, event -> read(event.sidebar().lines()));
        ctx.on(ServerChanged.class, ignored -> {
            hot = divan = held = false;
            awaitingArea = true;
            heat.clear();
            reset();
        });
        ctx.on(ProfileChanged.class, ignored -> reset());
        ctx.on(SoundHeard.class, this::heard);
        island();
        read(skyblock.sidebar().lines());
        ctx.scheduler().every(1, () -> {
            if (hot && !settings.get(HEAT).equals("keep")
                    || swappedUntil != 0 && clock.millis() >= swappedUntil) refresh();
        });
        ctx.scheduler().every(20, () -> {
            refresh();
            counts();
        });
    }

    private void island() {
        String id = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        hollows = MiningTab.CRYSTAL_HOLLOWS.equals(id);
        shaft = id.equals("glacite_mineshafts");
        hot = false;
        heat.clear();
        reset();
        area();
    }

    private void reset() {
        swappedUntil = nextWarning = 0;
        counts();
        refresh();
    }

    private void area() {
        awaitingArea = false;
        divan = hollows && values.get(SkyblockValues.AREA)
                .filter(a -> MiningPatterns.DIVAN.compiled().matcher(a.strip()).matches()).isPresent();
        if (!divan) swappedUntil = 0;
        hand();
    }

    private void hand() {
        boolean detector = divan && values.get(SkyblockValues.HELD_ITEM)
                .filter(item -> "DWARVEN_METAL_DETECTOR".equals(item.id())).isPresent();
        if (held && !detector && divan) swappedUntil = clock.millis() + 1000;
        if (detector) swappedUntil = 0;
        held = detector;
        refresh();
    }

    private Long parse(String line) {
        // A corrected expression may be worded differently, so it always runs.
        if (!line.contains("Heat") && HollowsPatterns.HEAT.regex().equals(skyblock.compiled(HollowsPatterns.HEAT).pattern())) return null;
        var match = skyblock.compiled(HollowsPatterns.HEAT).matcher(line);
        if (!match.matches()) return null;
        String value = match.group("heat");
        try {
            return value.equals("IMMUNE") ? 0L : Long.valueOf(value);
        } catch (NumberFormatException malformed) {
            return null;
        }
    }

    private void read(List<String> lines) {
        if (!hollows) return;
        if (awaitingArea) area();
        levels.begin(skyblock.compiled(HollowsPatterns.HEAT));
        for (String line : lines) {
            Long level = levels.get(line);
            if (level != null) {
                heat.set(level);
                hot = level >= 90;
                refresh();
                return;
            }
        }
        heat.clear();
        hot = false;
        refresh();
    }

    private boolean lowEnough() {
        var feet = player.feet().orElse(null);
        return feet != null && feet.y() <= 65;
    }

    private void refresh() {
        boolean ready = sounds.available() && sounds.quietAvailable();
        if (swappedUntil != 0 && clock.millis() >= swappedUntil) swappedUntil = 0;
        boolean warning = ready && hot && !settings.get(HEAT).equals("keep") && lowEnough();
        boolean notes = ready && (hollows
                ? divan && settings.get(DETECTOR).equals("mute") && (held || swappedUntil != 0)
                : shaft && settings.get(DONOR).equals("mute") && values.get(MineshaftMarks.TOTAL).orElse(0L) > 0
                        && values.get(MineshaftMarks.LEFT).orElse(-1L) == 0);
        if (!warning) nextWarning = 0;
        pant = watch(pant, warning, PANT);
        harp = watch(harp, notes, HARP);
        available.set(ready);
        active.set(warning || notes);
    }

    private Subscription watch(Subscription current, boolean needed, String id) {
        if (needed == (current != null)) return current;
        if (needed) return sounds.watch(Set.of(id));
        current.close();
        return null;
    }

    private void heard(SoundHeard play) {
        if (play.relative() || !sounds.available() || !sounds.quietAvailable()) return;
        if (PANT.equals(play.id())) {
            if (pant == null || play.pitch() != 0f || play.volume() != 1f || !lowEnough()) return;
            if (settings.get(HEAT).equals("thin") && play.atMillis() >= nextWarning) {
                nextWarning = play.atMillis() + 10_000;
                return;
            }
        } else if (HARP.equals(play.id())) {
            if (harp == null || (hollows && !held && play.atMillis() >= swappedUntil)) return;
        } else return;
        sounds.quietCurrent(play);
        tracker.add("muted", 1);
        counts();
    }

    private void counts() {
        session.set(Math.round(tracker.session("muted")));
        total.set(Math.round(tracker.total("muted")));
    }
}
