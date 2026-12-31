package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.features.world.collect.LeadLine;
import java.time.InstantSource;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** The mark and the way to where the Egglocator points. The particles are the server's answer to the player's own click. */
final class EggGuide {
    private static final int COLOR = 0xFF74B9FF;
    private static final String BOBBER = "minecraft:fishing_bobber";
    /** At a place, and away from it again. */
    private static final double AT = 4, LEFT = 12;
    /** A look around where the egg could be, and one long enough to try the other place. */
    private static final long LOOKED = 1000, SEARCHED = 5000;
    private static final long KEPT = 600_000;

    private final FeatureContext context;
    private final Settings settings;
    private final Values values;
    private final InstantSource time;
    private final Particles particles;
    private final PlayerPosition position;
    private final Mobs mobs;
    private final BooleanSupplier hunt;
    private final Supplier<List<EggSpots.Spot>> known;
    private final Predicate<EggSpots.Spot> found;
    private final EggLooks looks;
    private final Runnable changed;
    private final WorldShapes.Handle marks;
    private final LeadLine line;
    private final WalkedPaths.Trail trail;
    private final GuideLines.Line ground;

    private EggTrail cast;
    private final List<Subscription> listening = new ArrayList<>();
    private Subscription ticks, waypoint;
    /** What this cast said last. Places that were visited in vain are only gone from {@link #places}. */
    private EggTrail.Guess guess, said;
    /** Set while the trail ends where the player saw no egg. */
    private boolean refused;
    private List<EggSpots.Spot> places = List.of();
    private final Map<EggSpots.Spot, Long> arrived = new HashMap<>();
    private long since;

    /**
     * @param known the places on this island, empty where there are no eggs
     * @param looks which of them hold no egg: nothing marks or leads to those
     * @param changed called when there is a guess, another one or none any more
     */
    EggGuide(FeatureContext context, BooleanSupplier hunt, Supplier<List<EggSpots.Spot>> known,
            Predicate<EggSpots.Spot> found, EggLooks looks, Runnable changed) {
        this.context = context;
        this.hunt = hunt;
        this.known = known;
        this.found = found;
        this.looks = looks;
        this.changed = changed;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        time = context.service(InstantSource.class);
        particles = context.service(Particles.class);
        position = context.service(PlayerPosition.class);
        mobs = context.service(Mobs.class);
        marks = context.own(context.service(WorldShapes.class).add(List.of()));
        marks.category(MarkerLook.HELPERS);
        marks.style(HoppityEggs.GUESS_MARK);
        line = new LeadLine(context);
        trail = context.service(WalkedPaths.class).trail();
        ground = context.own(context.service(GuideLines.class).join(context.featureId(),
                GuideLines.Rank.SEARCH, this::lead));
        context.on(ItemUsed.class, this::used);
        context.on(ParticleSent.class, this::sent);
        context.own(settings.onChange(HoppityEggs.LOCATOR, on -> {
            if (!on) clear();
        }));
        context.own(this::clear);
    }

    boolean active() { return !places.isEmpty(); }

    List<EggSpots.Spot> places() { return places; }

    /** Gives up places that turned out to hold no egg. */
    void looked() {
        var left = places.stream().filter(place -> !looks.empty(place)).toList();
        if (left.size() == places.size()) return;
        // The trail still flies, and may yet end at another place.
        if (!left.isEmpty() || cast != null) show(left);
        else clear();
    }

    /** Whether this place is marked already. */
    boolean marks(Vec3 place) { return places.stream().anyMatch(p -> middle(p).distanceTo(place) <= 5); }

    private static Vec3 middle(EggSpots.Spot p) { return p.point().add(.5, .5, .5); }

    private void used(ItemUsed use) {
        if (use.item() == null || !"EGGLOCATOR".equals(use.item().id()) || !settings.get(HoppityEggs.LOCATOR)
                || !hunt.getAsBoolean() || known.get().isEmpty()) return;
        if (cast != null && cast.flying(use.atMillis())) return;
        cast = new EggTrail(use.eye(), use.atMillis());
        said = null;
        refused = false;
        if (listening.isEmpty()) {
            listening.add(particles.watchSent(Set.of(EggTrail.PARTICLE)));
            listening.add(mobs.watchBodies(Set.of(BOBBER)));
            listening.add(mobs.need());
        }
        if (ticks == null) ticks = context.scheduler().every(10, this::tick);
    }

    private void sent(ParticleSent packet) {
        if (cast == null || !cast.accept(packet, bobbers())) return;
        var next = cast.guess(values.get(SkyblockValues.ISLAND).orElse(""),
                known.get().stream().filter(place -> !looks.empty(place)).toList());
        if (next == null) return;
        refused = !next.listed() && looks.emptyNear(next.places().getFirst(), EggTrail.CLOSE);
        if (refused) {
            said = null;
            arrived.clear();
            if (active()) show(List.of());
            return;
        }
        if (next.equals(said)) return;
        guess = said = next;
        since = packet.atMillis();
        arrived.clear();
        show(next.places());
    }

    private List<Vec3> bobbers() {
        return mobs.bodies().stream().filter(b -> BOBBER.equals(b.type())).map(BodySeen::position).toList();
    }

    private void tick() {
        long now = time.millis();
        if (cast != null && cast.finished(now)) {
            if (refused) context.service(Alerts.class).urgent("Egglocator points where you saw no egg", 4);
            else if (said == null && cast.flew())
                context.service(Alerts.class).urgent("Egglocator trail unclear: use it again", 4);
            listenNoMore();
        }
        if (active()) {
            if (now - since >= KEPT) clear();
            else {
                position.feet().ifPresent(feet -> visit(feet, now));
                lead();
            }
        }
        if (cast == null && !active()) stop();
    }

    /** A place where the player looked and found nothing goes, sooner when there is another to try. */
    private void visit(Vec3 feet, long now) {
        var left = places.stream().filter(place -> {
            double away = middle(place).distanceTo(feet);
            long stayed = now - arrived.getOrDefault(place, now);
            if (away <= AT) {
                arrived.putIfAbsent(place, now);
                // A visit of one moment is a fall or a flight past it.
                return places.size() < 2 || stayed < SEARCHED;
            }
            if (arrived.containsKey(place) && stayed < LOOKED) arrived.remove(place);
            return away <= LEFT || !arrived.containsKey(place);
        }).toList();
        if (left.isEmpty()) clear();
        else if (left.size() < places.size()) show(left);
    }

    private void show(List<EggSpots.Spot> next) {
        boolean first = next.isEmpty() || places.isEmpty() || !next.getFirst().equals(places.getFirst());
        places = List.copyOf(next);
        List<Shape> shapes = new ArrayList<>();
        for (int i = 0; i < places.size(); i++) {
            var p = places.get(i);
            shapes.add(new Shape.Outline(Box.block(p.x(), p.y(), p.z()), COLOR, i == 0 && guess.sure(), true));
            if (i == 0) shapes.add(new Shape.Beam(p.point().add(.5, 0, .5), COLOR));
            shapes.add(new Shape.Label(p.point().add(.5, 2, .5), label(p, i), COLOR, true, true));
        }
        marks.set(shapes);
        if (first) {
            if (waypoint != null) waypoint.close();
            waypoint = null;
            // For warp suggestions, as with a shared egg.
            if (!places.isEmpty()) {
                var p = places.getFirst();
                waypoint = context.service(Waypoints.class).temporary(values.get(SkyblockValues.ISLAND).orElse(""),
                        new Waypoint("Egg", p.x(), p.y(), p.z(), COLOR));
            }
        }
        lead();
        changed.run();
    }

    private String label(EggSpots.Spot p, int index) {
        if (!guess.listed()) return "Egg near here";
        String text = index > 0 ? "Or here" : guess.sure() ? "Egg" : "Egg?";
        if (!p.name().isBlank()) text += " · " + p.name();
        return found.test(p) ? text + " · found before" : text;
    }

    /** Also while the player stands still: ways load in the background, and another guide can go first. */
    private void lead() {
        Vec3 feet = places.isEmpty() ? null : position.feet().orElse(null);
        Route way = Route.NONE;
        if (feet == null) ground.rest();
        else if (!ground.waits()) {
            var p = places.getFirst();
            boolean there = middle(p).distanceTo(feet) <= AT;
            if (!there) way = trail.to(feet, p.point().add(.5, 0, .5));
            ground.lead(!way.isEmpty() || there && ground.leads());
        }
        line.show(way, COLOR);
    }

    /** An egg was collected here. A sure guess somewhere else is still good. */
    void collected() {
        Vec3 feet = position.feet().orElse(null);
        if (active() && guess.sure() && feet != null && middle(places.getFirst()).distanceTo(feet) > 10) return;
        // A click right after the egg is answered after this message: its trail is for the next egg.
        if (cast != null && !cast.began()) forget();
        else clear();
    }

    private void listenNoMore() {
        cast = null;
        listening.forEach(Subscription::close);
        listening.clear();
    }

    private void stop() {
        if (ticks != null) ticks.close();
        ticks = null;
    }

    void clear() {
        listenNoMore();
        stop();
        forget();
    }

    private void forget() {
        said = null;
        arrived.clear();
        if (active()) show(List.of());
        guess = null;
    }
}
