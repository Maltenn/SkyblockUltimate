package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.BerberisSignals.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Local;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Spot;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RegisterFeature(id = "world.rift_berberis", islands = {RiftTime.ISLAND, "the_rift"})
public final class RiftBerberis implements Feature {
    private static final String PREFIX = "world.rift_berberis.";
    public static final Setting<Boolean> MARKER = Setting.toggle(PREFIX + "marker", true);
    public static final Setting<String> MARK = MarkStyle.seen(PREFIX + "mark", MarkStyle.OUTLINE).onlyIf(MARKER);
    public static final Setting<Boolean> ORDER = Setting.toggle(PREFIX + "order", true);
    public static final Setting<Boolean> ORDER_ALERT = Setting.toggle(PREFIX + "order_alert", false).onlyIf(ORDER);
    public static final Setting<Boolean> MUTE = Setting.toggle(PREFIX + "mute_sounds", true);
    public static final Setting<Boolean> HIDE_PARTICLES = Setting.toggle(PREFIX + "hide_particles", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> TRACKER = Setting.toggle(PREFIX + "tracker", true);
    static final Setting<String> LEARNED = Setting.text(PREFIX + "learned", "");

    public static final ValueKey<Long> GATHERED = ValueKey.of("world.berberis_gathered", Long.class);
    public static final ValueKey<Double> PER_HOUR = ValueKey.of("world.berberis_per_hour", Double.class);
    public static final ValueKey<Long> TARGET = ValueKey.of("world.berberis_target", Long.class);
    public static final ValueKey<Long> SPOTS = ValueKey.of("world.berberis_spots", Long.class);
    /** Bushes the field here is listed with, until the player learned it. */
    public static final ValueKey<Long> FIELD = ValueKey.of("world.berberis_field", Long.class);
    public static final ValueKey<Double> DISTANCE = ValueKey.of("world.berberis_distance", Double.class);
    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("world.berberis_active", Boolean.class);

    private final BerberisMarker markers = new BerberisMarker();
    private final LinkedHashSet<Vec3> known = new LinkedHashSet<>();
    private Settings settings;
    private Values values;
    private PlayerPosition player;
    private VisibleBlocks visible;
    private Particles particles;
    private BlockChanges changes;
    private Sounds sounds;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private Tracker tracker;
    private BerberisDisplay display;
    private BerberisFields fields;
    private Subscription packets, blocks, quiet;
    private boolean saving, holding, active, marker, tracking, hud;
    private long until = -1, lastBreak = -1;
    // The platform creates a position snapshot per read. Share it across moving sparks.
    private Vec3 feet;
    private Vec3 growth;
    private long growthTime;
    private RenderLimits.Handle particleLimits;
    private Set<Spot> covered = Set.of();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        player = context.service(PlayerPosition.class);
        visible = context.service(VisibleBlocks.class);
        particles = context.service(Particles.class);
        changes = context.service(BlockChanges.class);
        sounds = context.service(Sounds.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        display = new BerberisDisplay(context, values);
        particleLimits = context.own(context.service(RenderLimits.class).apply(Limits.NONE));
        context.own((Subscription) this::closeWatches);
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.SERVER, SkyblockValues.PROFILE_ID,
                SkyblockValues.AREA)) context.own(values.observe(key, ignored -> {
                    closeWatches();
                    if (active) leave();
                    refresh();
                }));
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> refresh()));
        for (var key : List.of(MARKER, ORDER, ORDER_ALERT, MUTE, HIDE_PARTICLES, HUD, TRACKER))
            context.own(settings.onChange(key, ignored -> refresh()));
        context.own(settings.onChange(LEARNED, ignored -> {
            if (!saving) {
                fields = null;
                refresh();
            }
        }));
        context.on(ParticleSent.class, this::particle);
        context.on(BlockChanged.class, this::block);
        context.on(ItemGained.class, this::gain);
        context.scheduler().every(5, this::tick);
        refresh();
    }

    private void closeWatches() {
        if (quiet != null) quiet.close();
        if (packets != null) packets.close();
        if (blocks != null) blocks.close();
        quiet = packets = blocks = null;
    }

    private void leave() {
        active = holding = false;
        lastBreak = until = -1;
        markers.clear();
        known.clear();
        feet = null;
        growth = null;
        fields = null;
        display.active(false);
        cover();
    }

    /** Sparks only go once a box stands where they are, and only near you. */
    private void cover() {
        Set<Spot> next = Set.of();
        if (active && packets != null && feet != null && settings.get(HIDE_PARTICLES) && markers.any()) {
            next = new HashSet<>();
            // Whole blocks of four, so walking does not make a new rule at every step.
            next.add(new Spot(new Vec3(Math.rint(feet.x() / 4) * 4, Math.rint(feet.y() / 4) * 4,
                    Math.rint(feet.z() / 4) * 4), 28, Set.of(SPARK)));
            for (int i = 0; i < BerberisMarker.LIMIT; i++) {
                var trail = markers.get(i);
                if (trail != null) next.add(new Spot(trail.corner().add(.5, .5, .5), 2.8, Set.of()));
            }
        }
        if (next.equals(covered)) return;
        covered = Set.copyOf(next);
        particleLimits.set(covered.isEmpty() ? Limits.NONE : Limits.of(Local.particles(covered)));
    }

    private void refresh() {
        boolean rift = "the_rift".equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")));
        String area = rift ? values.get(SkyblockValues.AREA).orElse("") : "";
        var item = values.get(SkyblockValues.HELD_ITEM).orElse(null);
        boolean wand = FARM.equals(area) && item != null && WAND.equals(item.id());
        long now = clock.millis();
        if (holding && !wand) until = now + 20_000;
        holding = wand;
        if (!wand && !(FARM.equals(area) && now <= until)) {
            if (active) {
                closeWatches();
                leave();
            }
            boolean mute = settings.get(MUTE) && (FARM.equals(area) || VILLAGE.equals(area) || HOUSE.equals(area))
                    && sounds.quietAvailable();
            if (mute && quiet == null) quiet = sounds.quiet(QUIET);
            if (!mute && quiet != null) closeWatches();
            return;
        }
        if (!active) {
            closeWatches();
            active = true;
            display.active(true);
            blocks = changes.watch(BLOCKS);
        }
        if (marker && !settings.get(MARKER)) markers.clear();
        marker = settings.get(MARKER);
        tracking = settings.get(TRACKER);
        hud = settings.get(HUD);
        if (!tracking) lastBreak = -1;
        if (!settings.get(ORDER)) {
            fields = null;
            growth = null;
        } else if (fields == null) fields = new BerberisFields(settings.get(LEARNED), this::learned);
        watchParticles();
        update();
    }

    private void watchParticles() {
        boolean needed = (marker || fields != null) && particles.sentAvailable();
        if (needed && packets == null) packets = particles.watchSent(TYPES);
        if (!needed && packets != null) {
            packets.close();
            packets = null;
            markers.clear();
        }
    }

    private void tick() {
        if (!active) return;
        long now = clock.millis();
        if (!holding && now > until) {
            refresh();
            return;
        }
        watchParticles();
        if (fields != null) fields.tick(now);
        update();
    }

    private void update() {
        feet = player.feet().orElse(null);
        if (feet == null) markers.clear();
        else markers.expire(feet, clock.millis());
        long n = tracking ? (long) tracker.session("berberis") : 0;
        display.totals(n, n > 0 ? tracker.perHour("berberis") : 0);
        display.update(feet, feet == null || fields == null ? null : fields.guide(feet), markers, listed(), hud);
        cover();
    }

    private long listed() {
        var field = feet == null || fields == null ? null : BerberisSizes.at(feet);
        return field == null || fields.learned(field.middle()) ? 0 : field.bushes();
    }

    private void particle(ParticleSent event) {
        if (packets == null || !particles.sentAvailable()) return;
        if (GROW.equals(event.type()) && fields != null) {
            growth = event.position();
            growthTime = event.atMillis();
        } else if (marker && SPARK.equals(event.type())) {
            if (feet == null) return;
            var settled = markers.spark(event.position(), event.atMillis(), feet, visible, known);
            if (settled != null) {
                if (fields != null) fields.sync(settled, false);
                update();
            }
        }
    }

    private void block(BlockChanged event) {
        if (blocks == null || BUSH.equals(event.from()) == BUSH.equals(event.to())) return;
        var p = event.position();
        if (BUSH.equals(event.to())) {
            known.add(p);
            if (known.size() > BerberisBook.FIELDS * BerberisBook.SPOTS) known.removeFirst();
            if (fields != null) fields.respawn(p, respawnTime(p, event.atMillis()));
        } else {
            known.remove(p);
            markers.remove(p);
            if (fields != null) fields.sync(p, true);
            var feet = player.feet().orElse(null);
            if (tracking && feet != null && BerberisDisplay.distance(feet, p) <= 6) lastBreak = event.atMillis();
            update();
        }
    }

    // One respawn per block change. A confirmed particle can date it slightly earlier.
    private long respawnTime(Vec3 p, long now) {
        if (growth == null || now < growthTime || now - growthTime > 1000) return now;
        double y = Math.floor(growth.y());
        if (Math.floor(growth.x()) != p.x() || Math.floor(growth.z()) != p.z()
                || (y != p.y() && y != p.y() + 1)) return now;
        growth = null;
        return growthTime;
    }

    private void gain(ItemGained item) {
        if (!active || !tracking || lastBreak < 0 || !ITEM.equals(item.id()) || item.count() <= 0) return;
        long age = clock.millis() - lastBreak;
        if (age < 0 || age > 2000) return;
        tracker.add("berberis", item.count());
        update();
        triggers.fire(Id.of("world.berberis_gathered"), Map.of("count", (long) item.count(),
                "session", (long) tracker.session("berberis")));
    }

    private void learned(BerberisBook.Order order, boolean first) {
        saving = true;
        try {
            settings.set(LEARNED, fields.encode());
        } finally {
            saving = false;
        }
        long size = order.spots().size();
        triggers.fire(Id.of("world.berberis_order_learned"), Map.of("spots", size, "confirmed", order.confirmed()));
        if (first && settings.get(ORDER_ALERT)) alerts.asked("Berberis order learned · " + size + " spots", 2);
    }
}
