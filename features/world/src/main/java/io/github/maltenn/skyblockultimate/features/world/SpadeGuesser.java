package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockArea;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.BurrowTracker.Burrow;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Owns the short packet watch separately from the lifetime of the displayed stop. */
final class SpadeGuesser {
    static final ValueKey<Long> DISTANCE = ValueKey.of("diana.guess_distance", Long.class);
    static final ValueKey<Boolean> EXACT = ValueKey.of("diana.guess_exact", Boolean.class);
    static final ValueKey<Long> RADIUS = ValueKey.of("diana.guess_radius", Long.class);
    static final ValueKey<String> SOURCE = ValueKey.of("diana.guess_source", String.class);
    static final ValueKey<Long> CANDIDATES = ValueKey.of("diana.guess_candidates", Long.class);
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
    private final Mobs mobs;
    private final ValuePublisher<String> source;
    private final ValuePublisher<Long> candidates;
    private ArrowShape shape;
    private Subscription dust, need, ground;
    private long hintUntil;

    SpadeGuesser(FeatureContext context, Values values, Particles particles, PlayerPosition position) {
        mobs = context.service(Mobs.class);
        source = context.own(values.publish(SOURCE));
        candidates = context.own(values.publish(CANDIDATES));
        this.particles = particles;
        this.position = position;
        distance = context.own(values.publish(DISTANCE));
        exact = context.own(values.publish(EXACT));
        radius = context.own(values.publish(RADIUS));
        triggers = context.service(Triggers.class);
    }

    void use(ItemUsed use) {
        if (trail != null && trail.doubleClick(use.atMillis())) return;
        if (recent == null) recent = new SpadeTrail.Recent();
        trail = new SpadeTrail(use, previous, recent);
        if (watch == null) watch = particles.watchSent(Set.of(BurrowParticles.TREASURE));
    }

    boolean watching() { return watch != null || dust != null; }
    boolean within(Vec3 player, long range) {
        if (guess == null) return false;
        if (guess.chain == null) return guess.stop.centre().distanceTo(player) <= range;
        for (var block : guess.chain.blocks()) if (block.top().distanceTo(player) <= range) return true;
        return false;
    }
    boolean near(Burrow b) { return guess != null && guess.stop.centre().distanceTo(b.centre()) <= 3; }
    int radius() { return guess == null ? 0 : guess.radius; }

    boolean excludes(ParticleSeen event) {
        return recent != null && BurrowParticles.TREASURE.equals(event.type()) && recent.contains(event.position(), event.atMillis());
    }

    /** Null leaves the current stop untouched, including when only an area disagrees. */
    static SpadeGuess combine(SpadeGuess current, SpadeGuess cast, List<SpadeCurve.Fit> fits, int points) {
        if (current == null || current.chain == null || cast == null && fits.size() < 2) return cast;
        ArrowChain narrowed = current.chain.intersect(fits, cast);
        if (narrowed == null) return cast != null && cast.exact() ? cast : null;
        if (narrowed == current.chain && current.source.equals("both")) return null;
        return new SpadeGuess(narrowed, "both", points, current.stop.first());
    }

    boolean sent(ParticleSent packet, BurrowTracker tracker, LongConsumer alert) {
        if (dust != null && BurrowParticles.DUST.equals(packet.type())) {
            var ray = shape.accept(packet);
            if (ray == null) return false;
            closeDust();
            var blocks = ArrowLine.candidates(ray);
            if (blocks.isEmpty()) {
                if (guess == null) hintUntil = packet.atMillis() + 10_000;
                return true;
            }
            if (guess != null) clear("replaced");
            var next = new SpadeGuess(ArrowChain.onGrass(blocks, HubTerrain.hub()), "arrow", shape.size(), packet.atMillis());
            if (next.confirm(tracker.burrows()) == null) {
                install(next);
                announce(position.feet().orElse(ray.origin()), alert);
            }
            return true;
        }
        if (trail == null || !trail.accept(packet)) return false;
        Vec3 feet = position.feet().orElse(null);
        if (feet == null) return false;
        boolean correction = guess != null && trail.owns(guess);
        SpadeGuess cast = trail.predict();
        SpadeGuess next = combine(guess, cast, trail.fits(), trail.count());
        if (next == null) return false;
        boolean known = next.confirm(tracker.burrows()) != null;
        if (cast != null && cast.exact()) casts.cast(trail.eye(), cast.stop.centre(), known);
        if (known) {
            trail.answer();
            if (guess == null) return false;
            clear(correction ? "found" : "replaced");
            return true;
        }
        if (cast != null && cast.exact() && old.test(new SpadeCurve.Fit(cast.stop.x(), cast.stop.y(), cast.stop.z()), packet.atMillis())) {
            // A chain that ran out: nothing to dig there, the next cast points at a new burrow.
            trail.answer();
            if (guess != null) clear("expired");
            hintUntil = packet.atMillis() + 10_000;
            return true;
        }
        if (guess != null && !correction) clear("replaced");
        install(next);
        if (!correction) announce(feet, next.chain == null ? alert : null);
        return true;
    }

    private Consumer<SpadeGuess> installed = ignored -> {};

    void onInstall(Consumer<SpadeGuess> listener) { installed = listener; }

    /** One settled cast: where it was made, the block it points at and whether that burrow was marked already. */
    interface Casts { void cast(Vec3 eye, Vec3 target, boolean known); }

    private Casts casts = (eye, target, known) -> {};

    void onCast(Casts listener) { casts = listener; }

    private BiPredicate<SpadeCurve.Fit, Long> old = (block, now) -> false;

    /** Tells whether a cast points at a chain that ran out. */
    void onOld(BiPredicate<SpadeCurve.Fit, Long> check) { old = check; }

    private Runnable cleared = () -> {};

    /** Every guess has the same id, so whoever remembers it must forget it here. */
    void onClear(Runnable listener) { cleared = listener; }

    private Runnable silent = () -> {};
    private int silentCasts;

    /** Runs when three casts in a row, each given its full time, left no trail at all. */
    void onSilent(Runnable listener) { silent = listener; }

    /** The other blocks an arrow may point at, at most twelve. */
    List<SpadeCurve.Fit> others() {
        if (guess == null || guess.chain == null) return List.of();
        var blocks = guess.chain.blocks();
        return blocks.subList(1, Math.min(13, blocks.size()));
    }

    private void install(SpadeGuess next) {
        display(next);
        installed.accept(next);
    }

    private void display(SpadeGuess next) {
        hintUntil = 0;
        release();
        guess = next;
        if (next.chain != null) {
            need = mobs.need();
            next.chain.watch(mobs);
        } else if (next.exact()) {
            need = mobs.need();
            ground = mobs.watchColumn(new Vec3(next.stop.x(), next.stop.y(), next.stop.z()));
        }
    }

    private void announce(Vec3 feet, LongConsumer alert) {
        Burrow b = guess.stop;
        long blocks = feet == null ? -1 : Math.round(feet.distanceTo(b.centre()));
        triggers.fire(GUESSED, Map.of("x", b.x(), "y", b.y(), "z", b.z(), "exact", guess.exact(),
                "radius", guess.radius, "distance", blocks, "points", guess.points, "source", guess.source,
                "candidate", guess.chain == null ? 1 : guess.chain.index()));
        if (alert != null) alert.accept(blocks);
    }

    Burrow refresh(List<Burrow> known, Vec3 player, long since, long now) {
        if (dust != null && shape.finished(now)) closeDust();
        if (trail != null && trail.finished(now)) {
            silentCasts = trail.count() > 0 ? 0 : silentCasts + 1;
            close();
            if (silentCasts == 3) silent.run();
        }
        previous = since < 0 ? null : position.look()
                .map(view -> TrailFit.lookFromAngles(view.yaw(), view.pitch())).orElse(null);
        if (guess == null) return null;
        String reason = guess.confirm(known);
        if (reason == null) reason = guess.expire(now);
        if (reason == null) reason = guess.disprove(player, particles.available() ? since : -1, now);
        ArrowChain chain = guess.chain;
        if (reason == null && ground != null && HubGround.check(column(guess.stop)) == HubGround.INVALID) {
            // No burrow can be on this block, so the curve matched by accident.
            clear("invalid");
            hintUntil = now + 10_000;
            return null;
        }
        if (chain != null && (reason == null || reason.equals("disproven"))) {
            var first = chain.current();
            if ("disproven".equals(reason)) chain.advance();
            boolean pruned = chain.prune(mobs.areas());
            if (chain.size() == 0 && chain.rest() != null) {
                chain.close();
                chain = chain.rest();
            }
            if (chain.size() == 0 || first != chain.current()) {
                SpadeGuess old = guess;
                clear(reason == null ? "invalid" : reason);
                if (chain.size() == 0) {
                    hintUntil = now + 10_000;
                    return null;
                }
                display(new SpadeGuess(chain, old.source, old.points, old.stop.first()));
                announce(player, null);
                installed.accept(guess);
                reason = guess.confirm(known);
            } else if (pruned) {
                chain.close();
                chain.watch(mobs);
            }
        }
        if (reason != null) {
            clear(reason);
            return null;
        }
        source.set(guess.source);
        if (chain != null && chain.size() > 1) candidates.set((long) chain.size());
        else candidates.clear();
        exact.set(guess.exact());
        radius.set((long) guess.radius);
        if (player != null) distance.set(Math.round(player.distanceTo(guess.stop.centre())));
        else distance.clear();
        return guess.stop;
    }

    private BlockArea column(Burrow b) {
        for (BlockArea area : mobs.areas()) {
            Vec3 at = area.min();
            if (at.x() == b.x() && at.y() == b.y() && at.z() == b.z()) return area;
        }
        return null;
    }

    boolean hint(long now) { return guess == null && now < hintUntil; }
    boolean arrow() { return guess != null && guess.chain != null; }

    String suffix() {
        if (!arrow() || guess.chain.size() <= 1) return "";
        int index = guess.chain.index();
        return " " + index + "/" + (index + guess.chain.size() - 1);
    }

    private void closeDust() {
        if (dust != null) dust.close();
        dust = null;
    }

    void disableArrow() {
        closeDust();
        shape = null;
        hintUntil = 0;
        if (arrow()) clear("reset");
    }

    void dug(Vec3 player, Burrow block, long now, boolean listen) {
        closeDust();
        hintUntil = 0;
        if (trail != null) trail.answer();
        if (listen) {
            if (shape == null) shape = new ArrowShape();
            shape.begin(block, player, now);
            dust = particles.watchSent(Set.of(BurrowParticles.DUST));
        }
        if (guess != null && guess.dug(player) != null) clear("dug");
    }

    private void release() {
        if (ground != null) ground.close();
        if (need != null) need.close();
        ground = need = null;
    }

    private void clear(String reason) {
        if (guess.chain != null) guess.chain.close();
        release();
        source.clear();
        candidates.clear();
        if (trail != null && trail.owns(guess)) trail.answer();
        Burrow b = guess.stop;
        guess = null;
        cleared.run();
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
        disableArrow();
        if (guess != null) clear("reset");
        close();
        previous = null;
        recent = null;
    }
}
