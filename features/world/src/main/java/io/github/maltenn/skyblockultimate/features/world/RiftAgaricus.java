package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "world.rift_agaricus", islands = {RiftTime.ISLAND, "the_rift"})
public final class RiftAgaricus implements Feature {
    public static final Setting<Boolean> PING = Setting.toggle("world.rift_agaricus.ping", false);
    public static final ValueKey<Long> READY = ValueKey.of("rift.agaricus_ready", Long.class);
    public static final ValueKey<Long> NEXT = ValueKey.of("rift.agaricus_next_seconds", Long.class);

    // SkyHanni RiftAgaricusCap.kt and RiftApi.kt
    private static final String BROWN = "minecraft:brown_mushroom";
    private static final String RED = "minecraft:red_mushroom";
    private static final int LIMIT = 12;
    private record Cap(long start, boolean full, boolean red) {}

    private final LinkedHashMap<Vec3, Cap> caps = new LinkedHashMap<>();
    // Only evidence of a start. Never display or learn from an untargeted block.
    private final LinkedHashMap<Vec3, Long> starts = new LinkedHashMap<>();
    private final List<Long> samples = new ArrayList<>();
    private Tracker tracker;
    private Values values;
    private ValuePublisher<Long> ready, next;
    private WorldShapes.Handle growing, harvest;
    private PlayerPosition player;
    private BlockChanges changes;
    private InstantSource clock;
    private Settings settings;
    private Alerts alerts;
    private Subscription watch;
    private boolean holding, identified;
    private long until, median, refreshAt;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        player = context.service(PlayerPosition.class);
        changes = context.service(BlockChanges.class);
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        ready = context.own(values.publish(READY));
        next = context.own(values.publish(NEXT));
        growing = context.own(context.service(WorldShapes.class).add(List.of()));
        harvest = context.own(context.service(WorldShapes.class).add(List.of()));
        harvest.meaning(0x55FF55, Tone.SUCCESS);
        growing.visibleTarget(Tone.ACCENT);
        harvest.visibleTarget(Tone.SUCCESS);
        context.own((Subscription) this::stop);
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.SERVER, SkyblockValues.PROFILE_ID))
            context.own(values.observe(key, ignored -> reset()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> equip()));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> equip()));
        context.on(BlockChanged.class, this::changed);
        context.scheduler().every(1, this::tick);
        reset();
    }

    private void reset() {
        stop();
        samples.clear();
        identified = values.get(SkyblockValues.PROFILE_ID).isPresent();
        if (identified) tracker.label("growth_ms").ifPresent(text -> {
            String[] parts = text.split(",", 10);
            if (parts.length > 9) return;
            for (String part : parts) {
                var ms = SavedNumbers.whole(part);
                if (ms.isEmpty() || ms.get() <= 0 || ms.get() > Integer.MAX_VALUE) {
                    samples.clear();
                    return;
                }
                samples.add(ms.get());
            }
        });
        median = median();
        equip();
    }

    private long median() {
        if (samples.size() < 3) return 0;
        var sorted = new ArrayList<>(samples);
        sorted.sort(null);
        int n = sorted.size();
        return (sorted.get((n - 1) / 2) + sorted.get(n / 2)) / 2;
    }

    private void learn(long ms) {
        if (!identified || ms <= 0 || ms > Integer.MAX_VALUE) return;
        if (samples.size() == 9) samples.removeFirst();
        samples.add(ms);
        median = median();
        tracker.setLabel("growth_ms", String.join(",", samples.stream().map(Object::toString).toList()));
    }

    private void stop() {
        holding = false;
        if (watch == null) return;
        watch.close();
        watch = null;
        starts.clear();
        caps.clear();
        draw(clock.millis());
    }

    private void equip() {
        expire(clock.millis());
        String area = values.get(SkyblockValues.AREA).orElse("");
        if (!"the_rift".equals(values.get(SkyblockValues.ISLAND).map(Islands::id).orElse(""))
                || !(BerberisSignals.FARM.equals(area) || BerberisSignals.VILLAGE.equals(area))) {
            stop();
            return;
        }
        boolean wand = BerberisSignals.WAND.equals(values.get(SkyblockValues.HELD_ITEM)
                .map(SkyblockItem::id).orElse(""));
        if (holding && !wand) until = clock.millis() + 3000;
        holding = wand;
        if (wand && watch == null) watch = changes.watch(Set.of(BROWN, RED));
    }

    private void expire(long now) {
        if (!holding && watch != null && now >= until) stop();
    }

    private void tick() {
        if (watch == null) return;
        long now = clock.millis();
        expire(now);
        if (holding) player.target().ifPresent(target -> look(target, now));
        if (!caps.isEmpty() && now >= refreshAt) draw(now);
    }

    private void look(TargetBlock target, long now) {
        Vec3 p = target.position();
        Cap cap = caps.get(p);
        if (BROWN.equals(target.block())) {
            if (cap != null && !cap.red()) return;
            Long start = starts.remove(p);
            caps.put(p, new Cap(start == null ? now : start, start != null, false));
            if (caps.size() > LIMIT) caps.pollFirstEntry();
            draw(now);
        } else if (cap != null) {
            // Crosshair fallback if the packet hook missed a change. No exact end to learn.
            if (RED.equals(target.block())) {
                if (!cap.red()) ripen(p, cap);
            } else {
                caps.remove(p);
                draw(now);
            }
        }
    }

    private void changed(BlockChanged change) {
        if (!holding && watch != null) expire(clock.millis());
        if (watch == null) return;
        Vec3 p = change.position();
        starts.remove(p);
        if (BROWN.equals(change.to())) {
            starts.put(p, change.atMillis());
            if (starts.size() > LIMIT) starts.pollFirstEntry();
        }
        Cap cap = caps.get(p);
        if (cap == null) return;
        if (BROWN.equals(change.from()) && RED.equals(change.to())) {
            if (cap.red()) return;
            if (cap.full()) learn(change.atMillis() - cap.start());
            ripen(p, cap);
        } else {
            caps.remove(p);
            draw(clock.millis());
        }
    }

    private void ripen(Vec3 p, Cap cap) {
        caps.put(p, new Cap(cap.start(), false, true));
        draw(clock.millis());
        if (settings.get(PING)) alerts.sound(Alerts.Sound.PING);
    }

    private void draw(long now) {
        List<Shape> timers = new ArrayList<>(), ripe = new ArrayList<>();
        refreshAt = Long.MAX_VALUE;
        long soonest = Long.MAX_VALUE;
        for (var entry : caps.entrySet()) {
            Vec3 at = entry.getKey().add(.5, .75, .5);
            Cap cap = entry.getValue();
            if (cap.red()) {
                ripe.add(new Shape.Label(at, "Harvest", 0xFF55FF55, false, false));
                continue;
            }
            long elapsed = Math.max(0, now - cap.start());
            long left = median - elapsed;
            String text;
            if (left > 0) {
                long seconds = Math.ceilDiv(left, 1000);
                soonest = Math.min(soonest, seconds);
                text = time(seconds) + " left";
                refreshAt = Math.min(refreshAt, now + (left - 1) % 1000 + 1);
            } else {
                text = time(elapsed / 1000) + " elapsed";
                refreshAt = Math.min(refreshAt, now + 1000 - elapsed % 1000);
            }
            timers.add(new Shape.Label(at, text, 0xFF5A7BFF, false, false));
        }
        growing.set(timers);
        harvest.set(ripe);
        if (caps.isEmpty()) ready.clear();
        else ready.set((long) ripe.size());
        if (soonest == Long.MAX_VALUE) next.clear();
        else next.set(soonest);
    }

    private static String time(long seconds) {
        return seconds / 60 + (seconds % 60 < 10 ? ":0" : ":") + seconds % 60;
    }
}
