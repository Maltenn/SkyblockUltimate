package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.BurrowTracker.Burrow;
import java.util.function.LongConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Owns the short packet watch separately from the lifetime of the displayed stops. The newest guess
 * is the active one. A guess of another running chain waits in {@link #parked} until its turn.
 */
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
    private Subscription dust, need;
    /** The last arrow drawn at a dug burrow, while its words belong beside it. */
    private Arrow arrow;
    record Arrow(Vec3 top, BurrowParticles.ArrowBand band, long until) {}
    /** Hypixel redraws an arrow for about this long. */
    static final long ARROW_SHOWN = 18_000;
    private static final double ARROW_NEAR = 12;
    /** Columns watched for each guess: the active one and the waiting ones. */
    private static final int ACTIVE = 32, WAITING = 8;
    private final BurrowChains chains;
    /** Outlives this object, which every warp makes anew. */
    private final List<SpadeGuess> parked;
    private long hintUntil;

    SpadeGuesser(FeatureContext context, Values values, Particles particles, PlayerPosition position,
                 BurrowChains chains, List<SpadeGuess> parked) {
        this.chains = chains;
        this.parked = parked;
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

    /** {@code dig}: the click is on a burrow, so no trail follows. */
    void use(ItemUsed use, boolean dig) {
        if (trail != null && trail.doubleClick(use.atMillis())) return;
        if (recent == null) recent = new SpadeTrail.Recent();
        trail = new SpadeTrail(use, previous, recent);
        digging = dig;
        if (watch == null) watch = particles.watchSent(Set.of(BurrowParticles.TREASURE));
    }

    boolean watching() { return watch != null || dust != null; }
    boolean within(Vec3 player, long range) {
        if (guess != null && within(guess, player, range)) return true;
        for (SpadeGuess other : parked) if (within(other, player, range)) return true;
        return false;
    }

    private static boolean within(SpadeGuess guess, Vec3 player, long range) {
        if (guess.chain == null) return guess.stop.centre().distanceTo(player) <= range;
        for (var block : guess.chain.blocks()) if (block.top().distanceTo(player) <= range) return true;
        return false;
    }

    boolean near(Burrow b) {
        if (guess != null && close(guess, b)) return true;
        for (SpadeGuess other : parked) if (close(other, b)) return true;
        return false;
    }

    private static boolean close(SpadeGuess guess, Burrow b) { return guess.stop.centre().distanceTo(b.centre()) <= 3; }

    /** Every open guess as a stop of the route, the active one first. */
    List<Burrow> stops() {
        if (guess == null) return List.of();
        if (parked.isEmpty()) return List.of(guess.stop);
        var stops = new ArrayList<Burrow>(parked.size() + 1);
        stops.add(guess.stop);
        for (SpadeGuess other : parked) stops.add(other.parked());
        return stops;
    }

    int radius(Burrow b) { return b.id().equals(SpadeGuess.ID) ? radius() : 0; }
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
            silentCasts = 0;
            closeDust();
            arrow = new Arrow(ray.origin().add(0, 3, 0), ray.band(), packet.atMillis() + ARROW_SHOWN);
            var blocks = ArrowLine.candidates(ray);
            if (blocks.isEmpty()) {
                if (guess == null) hintUntil = packet.atMillis() + 10_000;
                return true;
            }
            var next = new SpadeGuess(ArrowChain.likely(blocks, HubTerrain.hub()), "arrow", shape.size(), packet.atMillis());
            if (next.confirm(tracker.burrows()) == null) {
                replace(next, null, false, packet.atMillis());
                announce(guess, position.feet().orElse(ray.origin()), alert);
            } else if (guess != null && !foreign(guess)) clear("replaced");
            return true;
        }
        if (trail == null || !trail.accept(packet)) return false;
        silentCasts = 0;
        Vec3 feet = position.feet().orElse(null);
        if (feet == null) return false;
        boolean correction = guess != null && trail.owns(guess);
        SpadeGuess cast = trail.predict();
        boolean exact = cast != null && cast.exact();
        SpadeGuess base = guess;
        if (exact && !correction) {
            for (SpadeGuess other : parked) if (other.holds(cast.stop)) base = other;
        }
        // The spade points along the chain of the last dig, so it says nothing about another chain's arrow.
        SpadeGuess next = base != null && foreign(base) && !(exact && base.holds(cast.stop)) ? cast
                : combine(base, cast, trail.fits(), trail.count());
        if (next == null) return false;
        boolean known = next.confirm(tracker.burrows()) != null;
        if (exact) {
            boolean first = told != trail;
            again = known || collecting && (!first && again || opens(cast.stop, correction));
            told = trail;
            casts.cast(trail.eye(), cast.stop.centre(), again, first);
        }
        if (known) {
            // The first estimates are often far off. Only a block ends the cast, an area waits for its later points.
            if (next.exactBlocks()) trail.answer();
            if (guess == null || !correction && foreign(guess)) return false;
            clear(correction ? "found" : "replaced");
            return true;
        }
        if (exact && chains.ranOut(new SpadeCurve.Fit(cast.stop.x(), cast.stop.y(), cast.stop.z()), packet.atMillis())) {
            // Nothing is left to dig there. The next cast points at a new burrow. What another running chain needs stays.
            trail.answer();
            if (guess != null && (correction || !chains.running(guess.owner))) clear("expired");
            hintUntil = packet.atMillis() + 10_000;
            return true;
        }
        replace(next, base, correction, packet.atMillis());
        if (!correction) announce(guess, feet, next.chain == null ? alert : null);
        return true;
    }

    /** Whether this guess continues another chain than the one of the last dig. */
    private boolean foreign(SpadeGuess other) {
        return other.owner != 0 && chains.current() != 0 && other.owner != chains.current();
    }

    private int link(SpadeGuess next, long now) {
        var b = next.stop;
        return next.chain != null ? chains.linkArrow(next.chain.blocks(), now)
                : chains.linkSpade(new SpadeCurve.Fit(b.x(), b.y(), b.z()), now);
    }

    /** Makes this the active guess. What another running chain still needs waits instead of going away. */
    private void replace(SpadeGuess next, SpadeGuess base, boolean correction, long now) {
        boolean narrowed = next.source.equals("both") && base != null && base.owner != 0;
        next.owner = narrowed ? base.owner : link(next, now);
        if (narrowed && !foreign(base)) link(next, now);
        for (int i = parked.size() - 1; i >= 0; i--) {
            SpadeGuess other = parked.get(i);
            if (other == base || (other.owner == 0 ? !collecting : other.owner == next.owner) || close(other, next.stop)) {
                other.close();
                parked.remove(i);
            }
        }
        if (guess != null && !correction) {
            boolean waits = guess.owner == 0 ? collecting && !close(guess, next.stop)
                    : guess.owner != next.owner && chains.running(guess.owner);
            if (guess.exactBlocks() && waits) park();
            else clear("replaced");
        }
        display(next);
    }

    /** Off the active place without an answer. The route keeps the stop. */
    private void park() {
        SpadeGuess old = guess;
        old.close();
        hide();
        parked.add(old);
    }

    /**
     * One settled cast: where it was made, the block it points at and whether that burrow was marked already. Later points
     * of the same cast can correct it: then {@code first} is false.
     */
    interface Casts { void cast(Vec3 eye, Vec3 target, boolean known, boolean first); }

    private Casts casts = (eye, target, known, first) -> {};
    /** The cast last told about, and whether it brought nothing new. */
    private SpadeTrail told;
    private boolean again;
    private boolean collecting;

    /** For somebody who wants all chains first: a guess that no chain needs yet waits too instead of making room for the next. */
    void collect(boolean on) { collecting = on; }

    /** Whether an open guess of an earlier cast is this burrow. */
    private boolean opens(Burrow b, boolean correction) {
        if (guess != null && !correction && guess.exactBlocks() && close(guess, b)) return true;
        for (SpadeGuess other : parked) if (close(other, b)) return true;
        return false;
    }

    void onCast(Casts listener) { casts = listener; }

    private Runnable cleared = () -> {};

    /** Every active guess has the same id, so whoever remembers it must forget it here. */
    void onClear(Runnable listener) { cleared = listener; }

    private Runnable silent = () -> {};
    private int silentCasts;
    private boolean digging;

    /** Runs when three casts without a known burrow, each given its full time, left no trail at all. */
    void onSilent(Runnable listener) { silent = listener; }

    /** The other blocks the arrow of this stop may point at, at most twelve. */
    List<SpadeCurve.Fit> others(Burrow b) {
        SpadeGuess at = of(b);
        if (at == null || at.chain == null) return List.of();
        var blocks = at.chain.blocks();
        return blocks.subList(1, Math.min(13, blocks.size()));
    }

    private void display(SpadeGuess next) {
        hintUntil = 0;
        if (guess != null) guess.close();
        guess = next;
        watch(next, ACTIVE);
    }

    private void watch(SpadeGuess next, int limit) {
        if (next.chain == null && !next.exact()) return;
        if (need == null) need = mobs.need();
        next.watch(mobs, limit);
    }

    private void announce(SpadeGuess guess, Vec3 feet, LongConsumer alert) {
        Burrow b = guess.stop;
        long blocks = feet == null ? -1 : Math.round(feet.distanceTo(b.centre()));
        triggers.fire(GUESSED, Map.of("x", b.x(), "y", b.y(), "z", b.z(), "exact", guess.exact(),
                "radius", guess.radius, "distance", blocks, "points", guess.points, "source", guess.source,
                "candidate", guess.chain == null ? 1 : guess.chain.index()));
        if (alert != null) alert.accept(blocks);
    }

    void refresh(List<Burrow> known, Vec3 player, long since, long now) {
        if (dust != null && shape.finished(now)) closeDust();
        if (trail != null && trail.finished(now)) {
            // The spade shows nothing while a burrow it could point at is close (SkyHanni DianaFixChat.kt), nor for a dig.
            boolean open = guess == null && parked.isEmpty() && known.isEmpty() && !digging;
            if (trail.count() > 0) silentCasts = 0;
            else if (open) silentCasts++;
            close();
            if (open && silentCasts == 3) silent.run();
        }
        previous = since < 0 ? null : position.look()
                .map(view -> TrailFit.lookFromAngles(view.yaw(), view.pitch())).orElse(null);
        long held = particles.available() ? since : -1;
        if (guess != null) {
            SpadeGuess next = check(guess, known, player, held, now, ACTIVE);
            if (next == null) hide();
            else if (next != guess) {
                guess = next;
                cleared.run();
            }
        }
        for (int i = parked.size() - 1; i >= 0; i--) {
            SpadeGuess next = check(parked.get(i), known, player, held, now, WAITING);
            if (next == null) parked.remove(i);
            else parked.set(i, next);
        }
        if (guess == null && !parked.isEmpty()) {
            long hint = hintUntil;
            display(parked.removeLast());
            hintUntil = hint;
        }
        if (guess == null) {
            release();
            return;
        }
        source.set(guess.source);
        if (guess.chain != null && guess.chain.size() > 1) candidates.set((long) guess.chain.size());
        else candidates.clear();
        exact.set(guess.exact());
        radius.set((long) guess.radius);
        if (player != null) distance.set(Math.round(player.distanceTo(guess.stop.centre())));
        else distance.clear();
    }

    /** The same guess, its next candidate, or null when nothing is left of it. */
    private SpadeGuess check(SpadeGuess at, List<Burrow> known, Vec3 player, long held, long now, int limit) {
        watch(at, limit);
        String reason = at.confirm(known);
        // A guess lasts as long as its chain.
        if (reason == null) reason = at.owner == 0 ? at.expire(now) : chains.running(at.owner) ? null : "chain";
        if (reason == null) reason = at.disprove(player, held, now);
        if (reason == null && at.grounded(mobs.areas()) == HubGround.INVALID) {
            // No burrow can be on this block, so the curve matched by accident.
            drop(at, "invalid");
            if (at == guess) hintUntil = now + 10_000;
            return null;
        }
        ArrowChain chain = at.chain;
        if (chain != null && (reason == null || reason.equals("disproven"))) {
            var first = chain.current();
            if ("disproven".equals(reason)) chain.advance();
            boolean pruned = chain.prune(mobs.areas());
            if (chain.size() == 0 && chain.rest() != null) {
                chain.close();
                chain = chain.rest();
            }
            if (chain.size() == 0 || first != chain.current()) {
                drop(at, reason == null ? "invalid" : reason);
                if (chain.size() == 0) {
                    if (at == guess) hintUntil = now + 10_000;
                    return null;
                }
                var next = new SpadeGuess(chain, at.source, at.points, at.stop.first());
                next.owner = at.owner;
                watch(next, limit);
                announce(next, player, null);
                if (next.owner != 0 && next.owner == chains.current()) chains.linkArrow(chain.blocks(), now);
                at = next;
                reason = next.confirm(known);
            } else if (pruned) {
                chain.close();
                chain.watch(mobs, limit);
            }
        }
        if (reason == null) return at;
        drop(at, reason);
        return null;
    }

    /** The arrow the player still stands at, or null. */
    Arrow arrowAt(Vec3 player, long now) {
        if (arrow != null && (now >= arrow.until || player != null && player.distanceTo(arrow.top) > ARROW_NEAR)) arrow = null;
        return arrow;
    }

    boolean hint(long now) { return guess == null && now < hintUntil; }
    boolean arrow() { return guess != null && guess.chain != null; }

    /** The guess behind a stop of {@link #stops}. */
    private SpadeGuess of(Burrow b) {
        for (SpadeGuess other : parked) if (other.parked() == b) return other;
        return guess;
    }

    String suffix(Burrow b) {
        SpadeGuess at = of(b);
        if (at == null || at.chain == null || at.chain.size() <= 1) return "";
        int chance = HubTerrain.hub().chance(at.chain.blocks());
        if (chance > 0) return " " + chance + "%";
        int index = at.chain.index();
        return " " + index + "/" + (index + at.chain.size() - 1);
    }

    private void closeDust() {
        if (dust != null) dust.close();
        dust = null;
    }

    void disableArrow() {
        closeDust();
        arrow = null;
        shape = null;
        hintUntil = 0;
        if (arrow()) clear("reset");
        for (SpadeGuess other : parked) if (other.chain != null) other.close();
        parked.removeIf(other -> other.chain != null);
    }

    /** {@code counted}: the dig named its step, so what was expected at this step of its chain is answered. */
    void dug(Vec3 player, Burrow block, long now, boolean listen, boolean counted) {
        closeDust();
        arrow = null;
        hintUntil = 0;
        if (trail != null) trail.answer();
        digging = true;
        if (listen) {
            if (shape == null) shape = new ArrowShape();
            shape.begin(block, player, now);
            dust = particles.watchSent(Set.of(BurrowParticles.DUST));
        }
        int chain = counted ? chains.current() : 0;
        if (guess != null && answered(guess, player, chain)) clear("dug");
        for (int i = parked.size() - 1; i >= 0; i--) {
            if (answered(parked.get(i), player, chain)) drop(parked.remove(i), "dug");
        }
    }

    private static boolean answered(SpadeGuess at, Vec3 player, int chain) {
        return at.dug(player) != null || chain != 0 && at.owner == chain;
    }

    private void release() {
        if (need != null) need.close();
        need = null;
    }

    private void clear(String reason) {
        drop(guess, reason);
        hide();
    }

    private void hide() {
        if (guess == null) return;
        if (trail != null && trail.owns(guess)) trail.answer();
        guess = null;
        cleared.run();
        source.clear();
        candidates.clear();
        distance.clear();
        exact.clear();
        radius.clear();
        if (parked.isEmpty()) release();
    }

    private void drop(SpadeGuess at, String reason) {
        at.close();
        Burrow b = at.stop;
        if (!reason.equals("reset"))
            triggers.fire(CLEARED, Map.of("x", b.x(), "y", b.y(), "z", b.z(), "reason", reason));
    }

    private void close() {
        if (watch != null) watch.close();
        watch = null;
        trail = null;
    }

    /** Another lobby has the same burrows, so solved guesses wait for the return. A search area does not. */
    void leave() {
        closeDust();
        arrow = null;
        shape = null;
        hintUntil = 0;
        close();
        if (guess != null) {
            if (guess.exactBlocks()) park();
            else clear("reset");
        }
        for (SpadeGuess other : parked) other.close();
        release();
        previous = null;
        recent = null;
    }

    void reset() {
        leave();
        parked.clear();
    }
}
