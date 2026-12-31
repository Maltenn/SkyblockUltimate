package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.fishing.WormholeRead.Spot;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RegisterFeature(id = "fishing.wormholes", islands = {"lotus_atoll", "crimson_isle"})
public final class Wormholes implements Feature {
    private static final String PREFIX = "fishing.wormholes.";
    private static final String BOBBER = "minecraft:fishing_bobber";
    public static final Setting<Boolean> RING = Setting.toggle(PREFIX + "ring", true);
    public static final Setting<Boolean> LABEL = Setting.toggle(PREFIX + "label", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "card", true);
    public static final Setting<Boolean> CLOSED_LINE = Setting.toggle(PREFIX + "closed_line", false);
    public static final Setting<Boolean> LEARN = Setting.toggle(PREFIX + "learn", true);
    public static final Setting<Boolean> SEEN_SPOTS = Setting.toggle(PREFIX + "seen_spots", false);
    public static final Setting<Boolean> HIDE_PARTICLES = Setting.toggle(PREFIX + "hide_particles", false);
    public static final Setting<Boolean> FILL = Setting.toggle(PREFIX + "fill", false);
    public static final Setting<Boolean> FROGGLES = Setting.toggle(PREFIX + "froggles", true);
    static final ValueKey<Long> FROGGLES_DISTANCE = ValueKey.of("fishing.wormhole_froggles_distance", Long.class);
    static final ValueKey<Long> COUNT = ValueKey.of("fishing.wormhole_count", Long.class);
    static final ValueKey<Long> DISTANCE = ValueKey.of("fishing.wormhole_distance", Long.class);
    static final ValueKey<Boolean> IN = ValueKey.of("fishing.wormhole_in", Boolean.class);
    static final ValueKey<WormholeCard> CARD = ValueKey.of("fishing.wormhole_card", WormholeCard.class);
    static final Id SEEN = Id.of("fishing.wormhole_seen");
    static final Id ENTERED = Id.of("fishing.wormhole_entered");
    static final Id CLOSED = Id.of("fishing.wormhole_closed");

    private Values values;
    private Settings settings;
    private Mobs mobs;
    private Particles particles;
    private Triggers triggers;
    private Alerts alerts;
    private Tracker tracker;
    private Scheduler scheduler;
    private InstantSource clock;
    private ValuePublisher<Long> count, distance;
    private ValuePublisher<Boolean> in;
    private ValuePublisher<WormholeCard> card;
    private Subscription watch, demand, timer, flat;
    private WormholeMarkers markers;
    private WormholeArrows arrows;
    private HotspotWay way;
    private ValuePublisher<Long> pointed;
    private Vec3 lead;
    private WormholeRead read;
    private HotspotSpots learned;
    private List<Vec3> history, listed;
    private String island, key;
    private boolean rod;
    private Vec3 hook, player;
    private long fishingUntil, baselineUntil, inside, last, lastInside;

    @Override
    public void activate(FeatureContext ctx) {
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        mobs = ctx.service(Mobs.class);
        particles = ctx.service(Particles.class);
        triggers = ctx.service(Triggers.class);
        alerts = ctx.service(Alerts.class);
        tracker = ctx.service(Trackers.class).tracker(ctx.featureId());
        scheduler = ctx.scheduler();
        clock = ctx.service(InstantSource.class);
        count = ctx.own(values.publish(COUNT));
        distance = ctx.own(values.publish(DISTANCE));
        in = ctx.own(values.publish(IN));
        card = ctx.own(values.publish(CARD));
        pointed = ctx.own(values.publish(FROGGLES_DISTANCE));
        way = new HotspotWay(ctx, WormholeMarkers.PURPLE);
        markers = new WormholeMarkers(ctx.own(ctx.service(WorldShapes.class).add(List.of())), new MarkParticles(ctx));
        ctx.own(ctx.service(Hud.class).add(WormholeCard.widget()));
        ctx.own(mobs.watchBodies(Set.of(BOBBER)));
        ctx.own((Subscription) this::stop);
        for (var setting : List.of(RING, FILL, HIDE_PARTICLES, LABEL, HUD, CLOSED_LINE, LEARN, SEEN_SPOTS, FROGGLES)) {
            settings.get(setting);
            ctx.own(settings.onChange(setting, ignored -> {
                places();
                publish();
            }));
        }
        reset();
        ctx.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> held()));
        ctx.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        ctx.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        ctx.own(values.observe(SkyblockValues.ALPHA, ignored -> load()));
        ctx.own(ctx.service(ChatPatterns.class).on(ctx.featureId(), WormholePatterns.CLOSED, ignored -> closed()));
        ctx.on(MobsUpdated.class, ignored -> snapshot());
        ctx.on(ParticleSent.class, p -> {
            if (WormholeSignals.accepts(p) && watch != null) read.accept(p.position(), p.atMillis());
        });
    }

    private void load() {
        learned = HotspotSpots.decode(tracker.label(key).orElse(""));
        places();
        publish();
    }

    /** The places that come with the mod only show with the player's own, and are never learned. */
    private void places() {
        history = learned.centres();
        listed = settings.get(SEEN_SPOTS) ? FishingPlaces.unseen(FishingPlaces.WORMHOLE, island, history) : List.of();
    }

    private void reset() {
        stop();
        baselineUntil = clock.millis() + 5_000;
        island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        key = "spots." + island;
        load();
        held();
    }

    private void held() {
        rod = BaitReadings.rod(values.get(SkyblockValues.HELD_ITEM).orElse(null));
        gate(clock.millis());
    }

    private void gate(long now) {
        if ((!rod && now >= fishingUntil) || !particles.sentAvailable()) {
            if (watch != null) stop();
        } else if (watch == null) {
            read = new WormholeRead();
            watch = particles.watchSent(WormholeSignals.TYPES);
            demand = mobs.need();
            flat = mobs.watchArrows();
            arrows = new WormholeArrows();
            timer = scheduler.every(2, this::tick);
        }
    }

    private void stop() {
        if (timer != null) timer.close();
        if (watch != null) watch.close();
        if (demand != null) demand.close();
        if (flat != null) flat.close();
        timer = watch = demand = flat = null;
        lead = null;
        way.lead(null, null, null);
        pointed.clear();
        read = null;
        player = hook = null;
        fishingUntil = inside = last = lastInside = 0;
        count.clear();
        in.clear();
        distance.clear();
        card.clear();
        markers.publish();
    }

    private void snapshot() {
        Vec3 own = null;
        if (mobs.bodiesAvailable()) {
            for (var body : mobs.bodies()) {
                if (BOBBER.equals(body.type()) && "own".equals(body.variant())) {
                    own = body.position();
                    break;
                }
            }
        }
        long now = clock.millis();
        if (own != null) fishingUntil = now + 60_000;
        gate(now);
        if (watch == null) return;
        hook = own;
        player = mobs.player().orElse(null);
        read.update(now);
        froggles(now);
        publish();
    }

    private void froggles(long now) {
        lead = player == null || !settings.get(FROGGLES) ? null
                : arrows.update(mobs.arrows(), player, mobs.arrows().isEmpty() ? List.of() : known(), now);
        way.lead(player, null, lead);
        if (lead == null) pointed.clear();
        else pointed.set(Math.round(player.distanceTo(lead)));
    }

    /** Live rings first: the bundled place of an open wormhole is left out. */
    private List<Vec3> known() {
        var places = new ArrayList<Vec3>();
        for (var s : read.spots) if (s.confirmed) places.add(s.centre);
        for (var p : history) if (FishingPlaces.nearest(places, p, 15) == null) places.add(p);
        for (var p : FishingPlaces.unseen(FishingPlaces.WORMHOLE, island, history))
            if (FishingPlaces.nearest(places, p, 15) == null) places.add(p);
        return places;
    }

    private void tick() {
        long now = clock.millis();
        gate(now);
        if (watch != null && read.update(now)) publish();
        if (lead != null) way.lead(player, null, lead);
    }

    private void closed() {
        if (watch == null) return;
        if (last != 0 && clock.millis() - lastInside <= 30_000) read.remove(last);
        last = 0;
        publish();
        triggers.fire(CLOSED, Map.of());
        if (settings.get(CLOSED_LINE)) {
            alerts.asked("Your wormhole closed", 4);
            alerts.sound(Alerts.Sound.PING);
        }
    }

    private void confirmed(Spot s) {
        s.fresh = false;
        Vec3 p = s.centre;
        if (settings.get(LEARN)) {
            learned.learn(p);
            tracker.setLabel(key, learned.encode());
            places();
        }
        if (s.confirmedAt >= baselineUntil)
            triggers.fire(SEEN, Map.of("x", p.x(), "y", p.y(), "z", p.z(), "distance", metres(s)));
    }

    private long metres(Spot s) {
        return Math.round(player.distanceTo(s.centre));
    }

    private void publish() {
        if (watch == null) return;
        if (player == null) {
            markers.publish();
            return;
        }
        long now = clock.millis();
        int total = 0;
        Spot nearest = null, target = null;
        double outside = Double.POSITIVE_INFINITY;
        for (var s : read.spots) {
            if (!s.confirmed) continue;
            total++;
            if (s.fresh) confirmed(s);
            if (nearest == null || player.distanceTo(s.centre) < player.distanceTo(nearest.centre)) nearest = s;
            double edge = s.edge(hook);
            if (edge < outside) {
                outside = edge;
                if (edge <= WormholeRead.INSIDE) target = s;
            }
        }
        if (target != null) {
            if (inside != target.id) triggers.fire(ENTERED, Map.of("distance", metres(target)));
            last = target.id;
            lastInside = now;
        }
        inside = target == null ? 0 : target.id;
        markers.draw(read, inside, settings.get(RING), settings.get(LABEL), player,
                settings.get(FILL), settings.get(HIDE_PARTICLES),
                settings.get(SEEN_SPOTS) ? history : List.of(), listed, lead);
        if (nearest == null) {
            count.clear();
            distance.clear();
            in.clear();
            card.clear();
            return;
        }
        count.set((long) total);
        distance.set(metres(nearest));
        if (mobs.bodiesAvailable()) in.set(target != null);
        else in.clear();
        if (!settings.get(HUD) || player.distanceTo(nearest.centre) > 24) {
            card.clear();
            return;
        }
        Spot main = target == null ? nearest : target;
        var others = new ArrayList<Long>();
        for (var s : read.spots) if (s.confirmed && s != main) others.add(metres(s));
        card.set(new WormholeCard(target != null, metres(nearest),
                outside <= 3 ? Math.round(outside * 10) / 10.0 : 0, List.copyOf(others), history.size()));
    }
}
