package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.fishing.HotspotRead.Spot;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "fishing.hotspots", islands = {"hub", "combat_1", "spiders_den", "fishing_1", "backwater_bayou",
        "crimson_isle", "foraging_1", "the_park", "winter", "jerrys_workshop", "lotus_atoll", "foraging_3", "torrhus_canyon"})
public final class Hotspots implements Feature {
    private static final String PREFIX = "fishing.hotspots.";
    public static final Setting<Boolean> MARKERS = Setting.toggle(PREFIX + "markers", true);
    public static final Setting<Boolean> RING = Setting.toggle(PREFIX + "ring", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "card", true);
    public static final Setting<Boolean> RADAR = Setting.toggle(PREFIX + "radar", true);
    public static final Setting<Boolean> LEARN = Setting.toggle(PREFIX + "learn", true).more();
    public static final Setting<Boolean> GONE_LINE = Setting.toggle(PREFIX + "gone_line", true);
    public static final Setting<Boolean> SPAWN_LINE = Setting.toggle(PREFIX + "spawn_line", false).more();
    public static final Setting<String> WANTED = Setting.text(PREFIX + "wanted", "");
    public static final Setting<Boolean> HIDE_PARTICLES = Setting.toggle(PREFIX + "hide_particles", false);

    static final ValueKey<Long> COUNT = ValueKey.of("fishing.hotspot_count", Long.class);
    static final ValueKey<Boolean> IN = ValueKey.of("fishing.hotspot_in", Boolean.class);
    static final ValueKey<String> BONUS = ValueKey.of("fishing.hotspot_bonus", String.class);
    static final ValueKey<String> STAT = ValueKey.of("fishing.hotspot_stat", String.class);
    static final ValueKey<String> NEAREST = ValueKey.of("fishing.hotspot_nearest_bonus", String.class);
    static final ValueKey<Long> DISTANCE = ValueKey.of("fishing.hotspot_nearest_distance", Long.class);
    static final ValueKey<Long> GUESS_DISTANCE = ValueKey.of("fishing.hotspot_guess_distance", Long.class);
    static final ValueKey<String> SOURCE = ValueKey.of("fishing.hotspot_guess_source", String.class);
    static final ValueKey<HotspotCards.Card> CARD = ValueKey.of("fishing.hotspot_card", HotspotCards.Card.class);
    /** A hotspot near enough to be the one the player means, while fishing or with a rod in hand. */
    record Place(String bonus, Vec3 position) {
        String name() {
            return bonus.equals("Hotspot") ? bonus : bonus + " Hotspot";
        }
    }
    static final ValueKey<Place> PLACE = ValueKey.of("fishing.hotspot_place", Place.class);
    private static final double SHARE_BLOCKS = 32;
    static final Id GONE = Id.of("fishing.hotspot_gone");
    static final Id SEEN = Id.of("fishing.hotspot_seen");
    static final Id ENTERED = Id.of("fishing.hotspot_entered");

    private static final String BOBBER = "minecraft:fishing_bobber";
    private static final String FLAME = "minecraft:flame";
    private static final Set<String> RINGS = Set.of("minecraft:dust", "minecraft:smoke");
    private static final Set<String> FLAMES = Set.of(FLAME);
    private static final int ACCENT = 0xFF6FD8FF;

    private Settings settings;
    private Values values;
    private Mobs mobs;
    private Alerts alerts;
    private Triggers triggers;
    private Tracker tracker;
    private InstantSource clock;
    private Particles particles;
    private WorldShapes.Handle shapes;
    private MarkParticles cleanup;
    private HotspotWay way;
    private boolean hiding;
    private ValuePublisher<Long> count, distance, guessDistance;
    private ValuePublisher<String> bonus, stat, nearest, source;
    private ValuePublisher<Boolean> in;
    private ValuePublisher<HotspotCards.Card> card;
    private ValuePublisher<Place> place;

    private HotspotRead read;
    private HotspotSpots learned;
    private HotspotTrail trail;
    private HotspotTrail.Guess guess;
    /** Where one can stand near a raw guess, or null. Only the line leads there; the beam stays at the guess. */
    private Vec3 shore;
    private long expires;
    private String island;
    private int cap;
    private Vec3 player;
    private Spot inside, last;
    private double outside;
    private long lastInside, fishingUntil;
    private boolean emptyPublished;
    private boolean rod, sinker, sent;
    private List<String> wanted;
    private Subscription ringWatch, flameWatch, demand;

    @Override
    public void activate(FeatureContext ctx) {
        settings = ctx.service(Settings.class);
        values = ctx.service(Values.class);
        mobs = ctx.service(Mobs.class);
        ctx.own((Subscription) () -> {
            if (demand != null) demand.close();
        });
        ctx.own(mobs.watchBodies(Set.of(BOBBER)));
        alerts = ctx.service(Alerts.class);
        triggers = ctx.service(Triggers.class);
        tracker = ctx.service(Trackers.class).tracker(ctx.featureId());
        particles = ctx.service(Particles.class);
        clock = ctx.service(InstantSource.class);
        shapes = ctx.own(ctx.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        cleanup = new MarkParticles(ctx);
        way = new HotspotWay(ctx, ACCENT);
        ctx.own(ctx.service(Hud.class).add(HotspotCards.widget()));
        count = ctx.own(values.publish(COUNT));
        in = ctx.own(values.publish(IN));
        bonus = ctx.own(values.publish(BONUS));
        stat = ctx.own(values.publish(STAT));
        nearest = ctx.own(values.publish(NEAREST));
        distance = ctx.own(values.publish(DISTANCE));
        guessDistance = ctx.own(values.publish(GUESS_DISTANCE));
        source = ctx.own(values.publish(SOURCE));
        card = ctx.own(values.publish(CARD));
        place = ctx.own(values.publish(PLACE));
        ctx.own((Subscription) this::closeWatches);
        reset();
        configure();
        for (var key : List.of(MARKERS, RING, HIDE_PARTICLES, HUD, RADAR, LEARN, GONE_LINE, SPAWN_LINE, WANTED)) {
            settings.get(key);
            ctx.own(settings.onChange(key, ignored -> configure()));
        }
        held(values.get(SkyblockValues.HELD_ITEM).orElse(null));
        ctx.own(values.observe(SkyblockValues.HELD_ITEM, item -> held(item.orElse(null))));
        ctx.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        ctx.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        // The tracker holds the real profile's spots only from here on.
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> loadLearned()));
        ctx.own(values.observe(SkyblockValues.ALPHA, ignored -> loadLearned()));
        ctx.on(MobsUpdated.class, ignored -> update());
        ctx.on(ItemUsed.class, this::use);
        ctx.on(ParticleSent.class, e -> {
            if (sent) particle(e.type(), e.position(), e.count(), e.spread().x(), e.color(), e.atMillis());
        });
        ctx.on(ParticleSeen.class, e -> {
            if (!sent) particle(e.type(), e.position(), -1, 0, -1, e.atMillis());
        });
        ctx.scheduler().every(2, () -> {
            if (trail != null || guess != null) radar(clock.millis());
            if (beam != null) way.lead(player, shore, beam.position());
            if (demand != null && !rod) demand(clock.millis());
            if (demand == null && player != null && mobs.player().isEmpty()) reset();
        });
    }

    // Shared snapshots can still supply values while walking through the Hub.
    private void demand(long now) {
        if (rod || now < fishingUntil || trail != null || guess != null) {
            if (demand == null) demand = mobs.need();
        } else if (demand != null) {
            demand.close();
            demand = null;
            if (mobs.player().isEmpty()) reset();
            else publish(now);
        }
    }

    private void reset() {
        closeWatches();
        player = null;
        emptyPublished = false;
        inside = last = null;
        fishingUntil = 0;
        trail = null;
        guess = null;
        read = new HotspotRead();
        island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        cap = HotspotRing.cap(island);
        loadLearned();
        count.clear();
        in.clear();
        bonus.clear();
        stat.clear();
        nearest.clear();
        distance.clear();
        guessDistance.clear();
        source.clear();
        card.clear();
        place.clear();
        draw(false);
        demand(clock.millis());
    }

    private void loadLearned() {
        learned = HotspotSpots.decode(tracker.label("spots." + island).orElse(""));
    }

    private void held(SkyblockItem item) {
        rod = BaitReadings.rod(item);
        demand(clock.millis());
        sinker = rod && RodParts.read(item).flatMap(r -> r.parts().get(RodParts.Slot.SINKER))
                .map(p -> p.name().equalsIgnoreCase("Hotspot Sinker") || p.id().equals("HOTSPOT")).orElse(false);
        if (player != null) publish(clock.millis());
    }

    private void configure() {
        wanted = Arrays.stream(settings.get(WANTED).toLowerCase(Locale.ROOT).split(","))
                .map(String::strip).filter(s -> !s.isEmpty()).toList();
        if (!settings.get(RADAR)) {
            trail = null;
            guess = null;
        }
        if (!settings.get(LEARN) && guess != null && guess.source().equals("seen")) guess = null;
        watches();
        if (player != null) publish(clock.millis());
    }

    private boolean wanted(Spot spot) {
        if (wanted.isEmpty()) return true;
        String name = spot.bonus.name().toLowerCase(Locale.ROOT);
        for (String part : wanted) if (name.contains(part)) return true;
        return false;
    }

    private void closeWatches() {
        if (ringWatch != null) ringWatch.close();
        if (flameWatch != null) flameWatch.close();
        ringWatch = flameWatch = null;
    }

    private Subscription watch(Subscription current, boolean need, Set<String> types) {
        if (!need) {
            if (current != null) current.close();
            return null;
        }
        if (current != null) return current;
        return sent ? particles.watchSent(types) : particles.watch(types);
    }

    private void watches() {
        if (sent != particles.sentAvailable()) {
            closeWatches();
            sent = particles.sentAvailable();
        }
        boolean available = sent || particles.available();
        ringWatch = watch(ringWatch, available && !read.live.isEmpty(), RINGS);
        flameWatch = watch(flameWatch, available && trail != null, FLAMES);
    }

    private void particle(String type, Vec3 point, int n, double spread, int color, long time) {
        if (type.equals(FLAME)) {
            if (flameWatch != null) trail.flame(point, n, time);
        } else if (ringWatch != null && HotspotRing.accepts(island, type, n, spread)) {
            read.particle(point, cap, color);
        }
    }

    private void use(ItemUsed event) {
        if (!"HOTSPOT_RADAR".equals(event.item().id()) || !settings.get(RADAR)) return;
        if (trail == null) trail = new HotspotTrail();
        if (!trail.start(event.eye(), event.atMillis())) return;
        demand(event.atMillis());
        guess = null;
        watches();
        if (player != null) publish(event.atMillis());
    }

    private void radar(long now) {
        var previous = guess;
        if (trail != null) {
            if (trail.ready(now)) {
                Vec3 point = trail.finish();
                if (point != null) {
                    guess = HotspotTrail.snap(point, read.live, settings.get(LEARN) ? learned : null);
                    shore = guess.source().equals("guess")
                            ? FishingPlaces.nearest(FishingPlaces.of(FishingPlaces.HOTSPOT, island), point, 15) : null;
                    expires = now + 90_000;
                }
            }
            if (!trail.watching(now)) {
                trail = null;
                watches();
            }
        }
        if (guess != null && (now >= expires || player != null && player.distanceTo(guess.position()) <= 10
                || HotspotTrail.live(guess.position(), read.live) != guess.live())) guess = null;
        if (previous != guess && player != null) publish(now);
    }

    private Vec3 bobber() {
        if (mobs.bodiesAvailable()) {
            for (var body : mobs.bodies())
                if (BOBBER.equals(body.type()) && "own".equals(body.variant())) return body.position();
        }
        return null;
    }

    private void update() {
        if (mobs.player().isEmpty()) {
            if (player != null || trail != null) reset();
            return;
        }
        player = mobs.player().orElseThrow();
        long now = clock.millis();
        boolean initial = read.update(mobs.nameTags(), player, now);
        Vec3 hook = bobber();
        if (hook != null) {
            fishingUntil = now + 60_000;
            demand(now);
        }
        if (emptyPublished && read.live.isEmpty() && trail == null && guess == null && mobs.bodiesAvailable()) return;
        boolean fishing = rod || now < fishingUntil;
        boolean entered = !initial && inside == null;
        inside = null;
        outside = Double.POSITIVE_INFINITY;
        boolean save = false;
        for (var spot : read.live) {
            if (spot.fresh && settings.get(LEARN)) {
                learned.learn(spot.position);
                save = true;
            }
            if (spot.pendingSpawn) {
                if (!fishing || !settings.get(SPAWN_LINE) || player.distanceTo(spot.position) > 32)
                    spot.pendingSpawn = false;
                else if (spot.bonus != HotspotRead.Bonus.UNKNOWN) {
                    spot.pendingSpawn = false;
                    if (wanted(spot)) announce(spot, true);
                }
            }
            if (hook != null) {
                double edge = spot.edge(hook, cap);
                if (edge < outside) {
                    outside = edge;
                    if (edge <= .25) inside = spot;
                }
            }
        }
        if (save) tracker.setLabel("spots." + island, learned.encode());
        if (last != null && now - lastInside <= 30_000 && fishing && settings.get(GONE_LINE) && read.goneOnce(last))
            announce(last, false);
        if (inside != null) {
            last = inside;
            lastInside = now;
        }
        watches();
        if (trail != null || guess != null) radar(now);
        publish(now);
        if (entered && inside != null)
            triggers.fire(ENTERED, Map.of("stat", inside.bonus.stat(), "bonus", inside.bonus.label()));
    }

    private void announce(Spot spot, boolean spawn) {
        Vec3 p = spot.position;
        long metres = metres(p);
        String name = spot.bonus == HotspotRead.Bonus.UNKNOWN ? "Hotspot" : spot.bonus.name() + " hotspot";
        if (spawn) alerts.asked(name + " · " + metres + " m", 3);
        else alerts.line(name + " is gone", 3);
        Map<String, Object> fields = new HashMap<>();
        fields.put("stat", spot.bonus.stat());
        fields.put("bonus", spot.bonus.label());
        fields.put("x", Math.round(p.x()));
        fields.put("y", Math.round(p.y()));
        fields.put("z", Math.round(p.z()));
        if (spawn) fields.put("distance", metres);
        triggers.fire(spawn ? SEEN : GONE, fields);
    }

    private long metres(Vec3 p) {
        return Math.max(1, Math.round(player.distanceTo(p)));
    }

    private void publish(long now) {
        emptyPublished = read.live.isEmpty() && guess == null && mobs.bodiesAvailable();
        count.set((long) read.live.size());
        if (mobs.bodiesAvailable()) in.set(inside != null);
        else in.clear();
        if (inside == null) {
            bonus.clear();
            stat.clear();
        } else {
            bonus.set(inside.bonus.label());
            stat.set(inside.bonus.stat());
        }
        Spot closest = null;
        for (var spot : read.live)
            if (closest == null || player.distanceTo(spot.position) < player.distanceTo(closest.position)) closest = spot;
        if (closest == null) {
            nearest.clear();
            distance.clear();
        } else {
            nearest.set(closest.bonus.label());
            distance.set(metres(closest.position));
        }
        Spot meant = inside == null ? closest : inside;
        if (meant == null || !rod && now >= fishingUntil || player.distanceTo(meant.position) > SHARE_BLOCKS) place.clear();
        else place.set(new Place(meant.bonus.label(), meant.position));
        if (guess == null) {
            source.clear();
            guessDistance.clear();
        } else {
            source.set(guess.source());
            guessDistance.set(metres(guess.position()));
        }
        boolean visible = (rod || now < fishingUntil) && (closest != null || guess != null);
        draw(visible);
        if (!visible || !settings.get(HUD)) {
            card.clear();
            return;
        }
        Spot main = inside == null ? closest : inside;
        var others = new ArrayList<HotspotCards.Row>();
        for (var spot : read.live)
            if (spot != main) others.add(new HotspotCards.Row(spot.bonus.label(), metres(spot.position)));
        var row = main == null ? null : new HotspotCards.Row(main.bonus.card(inside != null && sinker), metres(main.position));
        card.set(new HotspotCards.Card(inside != null, row, outside <= 3 ? Math.round(outside * 10) / 10.0 : 0,
                guess == null ? null : guess.source(), guess == null ? 0 : metres(guess.position()),
                List.copyOf(others), settings.get(LEARN) ? learned.size() : 0));
    }

    private record Marker(Vec3 position, String label, boolean wanted, double radius, double surface, boolean inside) {}
    private List<Marker> markers = List.of();
    private HotspotTrail.Guess beam;

    private void draw(boolean visible) {
        List<Marker> next = List.of();
        if (visible && settings.get(MARKERS)) {
            next = new ArrayList<>();
            for (var spot : read.live) {
                double radius = settings.get(RING) ? spot.ring.radius() : 0;
                next.add(new Marker(spot.position, spot.bonus.label(), wanted(spot), radius,
                        radius == 0 ? 0 : spot.ring.surface(spot.position.y() - 1), spot == inside));
            }
        }
        var target = visible ? guess : null;
        way.lead(player, shore, target == null ? null : target.position());
        boolean hide = !next.isEmpty() && settings.get(HIDE_PARTICLES);
        if (markers.equals(next) && Objects.equals(beam, target) && hiding == hide) return;
        hiding = hide;
        markers = next;
        beam = target;
        List<Shape> all = new ArrayList<>();
        for (var m : markers) {
            all.add(new Shape.Label(m.position.add(0, .5, 0), m.label, m.wanted ? ACCENT : 0xFF999999, true, true));
            if (m.radius > 0) {
                int color = m.inside ? 0xFF7BE87B : m.wanted ? 0xFFFF69B4 : 0x809B5679;
                Vec3 centre = new Vec3(m.position.x(), m.surface, m.position.z());
                all.addAll(LootshareRing.ring(centre.add(0, -.05, 0), m.radius, 32, color));
                if (hide) {
                    // Dust of another colour comes from a pet or armor and stays.
                    boolean smoke = island.equals("crimson_isle");
                    cleanup.rim(centre, m.radius, Set.of(smoke ? "minecraft:smoke" : "minecraft:dust"),
                            smoke || !sent ? -1 : read.dust());
                }
            }
        }
        if (beam != null) {
            all.add(new Shape.Beam(beam.position(), ACCENT));
            if (beam.live() == null || markers.isEmpty()) {
                String label = switch (beam.source()) {
                    case "live" -> beam.live().bonus.label();
                    case "seen" -> "Hotspot (seen here)";
                    default -> "Hotspot (guess)";
                };
                all.add(new Shape.Label(beam.position().add(0, .5, 0), label, ACCENT, true, true));
            }
        }
        shapes.set(all);
        cleanup.publish();
    }
}
