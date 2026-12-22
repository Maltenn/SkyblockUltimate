package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.BurrowTracker.Burrow;
import java.util.function.LongConsumer;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Owns the short packet watch separately from the lifetime of the displayed stop. */
final class SpadeGuesser {
    static final ValueKey<Long> DISTANCE = ValueKey.of("diana.guess_distance", Long.class);
    static final ValueKey<Boolean> EXACT = ValueKey.of("diana.guess_exact", Boolean.class);
    static final ValueKey<Long> RADIUS = ValueKey.of("diana.guess_radius", Long.class);
    static final Id GUESSED = Id.of("diana.burrow_guessed");
    static final Id CLEARED = Id.of("diana.guess_cleared");

    private final ValuePublisher<Long> distance, radius;
    private final ValuePublisher<Boolean> exact;
    private final Triggers triggers;
    private final Particles particles;
    private final PlayerPosition position;
    private SpadeTrail.Recent recent;
    private SpadeTrail trail;
    private Vec3 previous;
    private Subscription watch;
    private SpadeGuess guess;

    SpadeGuesser(FeatureContext context, Values values, Particles particles, PlayerPosition position) {
        this.particles = particles;
        this.position = position;
        distance = context.own(values.publish(DISTANCE));
        exact = context.own(values.publish(EXACT));
        radius = context.own(values.publish(RADIUS));
        triggers = context.service(Triggers.class);
    }

    void use(ItemUsed use) {
        if (!SpadeCheck.spade(use.item()) || trail != null && trail.doubleClick(use.atMillis())) return;
        if (recent == null) recent = new SpadeTrail.Recent();
        trail = new SpadeTrail(use, previous, recent);
        if (watch == null) watch = particles.watchSent(Set.of(BurrowParticles.TREASURE));
    }

    boolean watching() { return watch != null; }
    boolean near(Burrow b) { return guess != null && guess.stop.centre().distanceTo(b.centre()) <= 3; }
    int radius() { return guess == null ? 0 : guess.radius; }

    boolean excludes(ParticleSeen event) {
        return recent != null && BurrowParticles.TREASURE.equals(event.type()) && recent.contains(event.position(), event.atMillis());
    }

    boolean sent(ParticleSent packet, BurrowTracker tracker, LongConsumer alert) {
        if (trail == null || !trail.accept(packet)) return false;
        Vec3 feet = position.feet().orElse(null);
        if (feet == null) return false;
        boolean correction = guess != null && trail.owns(guess);
        SpadeGuess next = trail.predict();
        if (next == null) return false;
        if (next.confirm(tracker.burrows()) != null) {
            trail.answer();
            if (guess == null) return false;
            clear(correction ? "found" : "replaced");
            return true;
        }
        if (guess != null && !correction) clear("replaced");
        guess = next;
        Burrow b = guess.stop;
        long blocks = Math.round(feet.distanceTo(b.centre()));
        if (!correction) {
            triggers.fire(GUESSED, Map.of("x", b.x(), "y", b.y(), "z", b.z(), "exact", guess.exact(),
                    "radius", guess.radius, "distance", blocks, "points", guess.points));
            alert.accept(blocks);
        }
        return true;
    }

    Burrow refresh(List<Burrow> known, Vec3 player, long since, long now) {
        if (trail != null && trail.finished(now)) close();
        previous = since < 0 ? null : position.look()
                .map(view -> TrailFit.lookFromAngles(view.yaw(), view.pitch())).orElse(null);
        if (guess == null) return null;
        String reason = guess.confirm(known);
        if (reason == null) reason = guess.expire(now);
        if (reason == null) reason = guess.disprove(player, particles.available() ? since : -1, now);
        if (reason != null) {
            clear(reason);
            return null;
        }
        exact.set(guess.exact());
        radius.set((long) guess.radius);
        if (player != null) distance.set(Math.round(player.distanceTo(guess.stop.centre())));
        else distance.clear();
        return guess.stop;
    }

    boolean dug(Vec3 player) {
        if (guess == null || guess.dug(player) == null) return false;
        clear("dug");
        return true;
    }

    private void clear(String reason) {
        if (trail != null && trail.owns(guess)) trail.answer();
        Burrow b = guess.stop;
        guess = null;
        distance.clear();
        exact.clear();
        radius.clear();
        if (!reason.equals("reset"))
            triggers.fire(CLEARED, Map.of("x", b.x(), "y", b.y(), "z", b.z(), "reason", reason));
    }

    private void close() {
        if (watch != null) watch.close();
        watch = null;
        trail = null;
    }

    void reset() {
        if (guess != null) clear("reset");
        close();
        previous = null;
        recent = null;
    }
}
