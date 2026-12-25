package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Avoided;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Temporal Pillar, a big enderman that takes all your Rift Time. While one is in sight every guide line leads around
 * it, and one line of text says when the player comes near. Nothing is known of pillars out of sight.
 */
@RegisterFeature(id = "world.rift_pillar", islands = {RiftTime.ISLAND})
public final class RiftPillar implements Feature {
    public static final Setting<Boolean> AVOID = Setting.toggle("world.rift_pillar.avoid", true);
    public static final Setting<Boolean> WARN = Setting.toggle("world.rift_pillar.warn", true);

    /** SkyHanni RiftApi.kt compares this name. */
    static final String NAME = "Temporal Pillar";
    /** SkyHanni keeps its ways out of 7 blocks; one more for what the pillar moves before we say so again. */
    static final double RADIUS = 8;
    private static final double MOVED = 1, NEAR = 10, AWAY = 20;
    /** Behind a corner it is still there. */
    static final long REMEMBERED = 10_000;

    private record Seen(Vec3 at, long when) {}

    private final Map<Integer, Seen> pillars = new HashMap<>();
    private Settings settings;
    private InstantSource clock;
    private PlayerPosition player;
    private Alerts alerts;
    private WalkedPaths.Dangers dangers;
    private boolean warned;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        player = context.service(PlayerPosition.class);
        alerts = context.service(Alerts.class);
        dangers = context.own(context.service(WalkedPaths.class).dangers(context.featureId()));
        context.own(settings.onChange(AVOID, ignored -> tell()));
        context.own(context.service(Mobs.class).need());
        context.on(MobsUpdated.class, event -> read(event.mobs()));
        // Also when no read comes any more.
        context.scheduler().every(20, this::forget);
    }

    private void read(List<Mob> mobs) {
        long now = clock.millis();
        double nearest = Double.POSITIVE_INFINITY;
        boolean moved = false;
        Vec3 feet = null;
        for (Mob mob : mobs) {
            if (!mob.name().equals(NAME)) continue;
            if (feet == null) feet = player.feet().orElse(null);
            if (feet != null) nearest = Math.min(nearest, mob.position().distanceTo(feet));
            Seen last = pillars.get(mob.id());
            boolean same = last != null && last.at().distanceTo(mob.position()) <= MOVED;
            moved |= !same;
            pillars.put(mob.id(), new Seen(same ? last.at() : mob.position(), now));
        }
        if (moved) tell();
        if (nearest <= NEAR && !warned) {
            warned = true;
            if (settings.get(WARN)) alerts.line(NAME + " close · it takes your Rift Time", 4);
        }
    }

    private void forget() {
        if (pillars.isEmpty()) return;
        long now = clock.millis();
        if (pillars.values().removeIf(seen -> now - seen.when() >= REMEMBERED)) tell();
        player.feet().ifPresent(feet -> {
            if (pillars.values().stream().noneMatch(seen -> seen.at().distanceTo(feet) < AWAY)) warned = false;
        });
    }

    private void tell() {
        dangers.set(settings.get(AVOID) ? pillars.values().stream().map(seen -> new Avoided(seen.at(), RADIUS)).toList() : List.of());
    }
}
