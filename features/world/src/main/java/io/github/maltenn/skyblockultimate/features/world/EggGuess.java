package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.world.collect.LeadLine;
import java.time.InstantSource;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Where the player's own Egglocator points: the known place at the end of its sparks, or the spot itself. */
final class EggGuess {
    static final Setting<Boolean> LOCATOR = Setting.toggle("world.hoppity_eggs.locator", true);
    static final ValueKey<Long> DISTANCE = ValueKey.of("world.hoppity_guess_distance", Long.class);
    static final ValueKey<String> PLACE = ValueKey.of("world.hoppity_guess_place", String.class);
    private static final int COLOR = 0xFF9ECE6A;
    /** The sparks end this close to the egg they point at. */
    private static final double SNAP = 5;
    /** Without a known place the end has to stay put while this many sparks come in. */
    private static final int SURE = 8;
    private static final double STEADY = 4;
    private static final long KEEP = 600_000;

    private final Settings settings;
    private final InstantSource clock;
    private final PlayerPosition position;
    private final Particles particles;
    private final Alerts alerts;
    private final Triggers triggers;
    private final BooleanSupplier hunting;
    private final Supplier<List<EggSpots.Spot>> places;
    private final Predicate<EggSpots.Spot> foundBefore;
    private final WorldShapes.Handle shapes;
    private final LeadLine line;
    private final GuideLines.Line guide;
    private final WalkedPaths.Trail way;
    private final ValuePublisher<Long> distance;
    private final ValuePublisher<String> placeName;
    private Subscription watch;
    private EggTrail trail;
    private Vec3 loose;
    private EggSpots.Spot nearly;

    private record Target(Vec3 point, EggSpots.Spot place, long since) {}
    private Target target;
    private boolean reached;

    EggGuess(FeatureContext context, BooleanSupplier hunting, Supplier<List<EggSpots.Spot>> places,
            Predicate<EggSpots.Spot> foundBefore) {
        this.hunting = hunting;
        this.places = places;
        this.foundBefore = foundBefore;
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        position = context.service(PlayerPosition.class);
        particles = context.service(Particles.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        distance = context.own(values.publish(DISTANCE));
        placeName = context.own(values.publish(PLACE));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        line = new LeadLine(context);
        way = context.service(WalkedPaths.class).trail();
        guide = context.own(context.service(GuideLines.class).join(context.featureId(), GuideLines.Rank.SEARCH, this::lead));
        context.own(this::stop);
        context.own(settings.onChange(LOCATOR, on -> {
            if (!on) reset();
        }));
        context.on(ItemUsed.class, this::used);
        context.on(ParticleSent.class, this::sent);
        context.scheduler().every(10, this::tick);
    }

    /** Also when the egg was taken or none is left. */
    void reset() {
        stop();
        clear();
    }

    private void stop() {
        if (watch != null) watch.close();
        watch = null;
        trail = null;
        loose = null;
        nearly = null;
    }

    private void clear() {
        if (target == null) return;
        target = null;
        shapes.set(List.of());
        distance.clear();
        placeName.clear();
        guide.rest();
        lead();
    }

    private void used(ItemUsed use) {
        if (use.item() == null || !"EGGLOCATOR".equals(use.item().id())) return;
        if (!settings.get(LOCATOR) || !hunting.getAsBoolean() || !particles.sentAvailable()) return;
        // A double click must not cut the sparks in two.
        if (trail != null && trail.size() > 0) return;
        stop();
        trail = new EggTrail(use);
        watch = particles.watchSent(Set.of(EggTrail.SPARK));
    }

    private void sent(ParticleSent spark) {
        if (trail == null || !trail.accept(spark)) return;
        Vec3 end = trail.end().orElse(null);
        if (end == null) return;
        var place = places.get().stream()
                .min(Comparator.comparingDouble(p -> middle(p).distanceTo(end)))
                .filter(p -> middle(p).distanceTo(end) <= SNAP).orElse(null);
        boolean steady = loose != null && loose.distanceTo(end) <= STEADY;
        loose = end;
        // The first few sparks carry rounding errors a long way, so two in a row have to agree.
        boolean same = place != null && place.equals(nearly);
        nearly = place;
        if (same) aim(middle(place), place);
        else if (place == null && trail.size() >= SURE && steady) aim(end, null);
    }

    private static Vec3 middle(EggSpots.Spot place) { return place.point().add(.5, .5, .5); }

    private void aim(Vec3 point, EggSpots.Spot place) {
        if (target != null && target.point.distanceTo(point) <= STEADY && Objects.equals(target.place, place)) return;
        boolean announced = target != null && target.since >= clock.millis() - EggTrail.WATCH;
        target = new Target(point, place, clock.millis());
        reached = false;
        String name = place == null ? "" : place.name();
        String label = place == null ? "Egg near here" : "Egg" + (name.isBlank() ? "" : " · " + name)
                + (place != null && foundBefore.test(place) ? " · found before" : "");
        // The game's own item points here, so the mark may show from afar.
        shapes.set(List.of(new Shape.Beam(point, COLOR),
                new Shape.Outline(Box.around(point.add(0, -.5, 0), place == null ? 3 : 1, 1), COLOR, false, false),
                new Shape.Label(point.add(0, 1.5, 0), label, COLOR, true, true)));
        if (name.isBlank()) placeName.clear();
        else placeName.set(name);
        track();
        if (!announced) triggers.fire(Id.of("world.hoppity_egg_guessed"), Map.of("place", name,
                "distance", position.feet().map(f -> Math.round(f.distanceTo(point))).orElse(-1L)));
    }

    private void tick() {
        if (trail != null && trail.finished(clock.millis())) {
            boolean lost = trail.size() >= 4 && (target == null || target.since < clock.millis() - 2 * EggTrail.WATCH);
            stop();
            if (lost) alerts.line("No egg place read · use the Egglocator again", 3);
        }
        if (target == null) return;
        if (!hunting.getAsBoolean() || clock.millis() - target.since >= KEEP) clear();
        else track();
    }

    private void track() {
        Vec3 feet = position.feet().orElse(null);
        if (feet == null || target == null) return;
        double far = feet.distanceTo(target.point);
        if (far <= 4) reached = true;
        else if (reached && far > 15) {
            // You were there and went on, so it held nothing.
            clear();
            return;
        }
        distance.set(Math.round(far));
        lead();
    }

    private void lead() {
        Vec3 feet = target == null ? null : position.feet().orElse(null);
        var route = feet == null || guide.waits() ? WalkedPaths.Route.NONE : way.to(feet, target.point);
        if (feet != null && !guide.lead(!route.isEmpty())) route = WalkedPaths.Route.NONE;
        line.show(route, COLOR);
    }
}
