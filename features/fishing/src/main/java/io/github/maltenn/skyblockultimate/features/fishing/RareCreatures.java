package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.fishing.SeaCreatureCatalog.Species;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Correlates chat with fresh bodies, independently of the rendering and alert settings. */
final class RareCreatures {
    private static final Map<String, Species> NAMES = SeaCreatureCatalog.all().stream()
            .collect(Collectors.toUnmodifiableMap(s -> normalize(s.name()), Function.identity()));
    private static final int CLAIM_MS = 1500;
    static final int IMMUNE_MS = 5000;
    /** Another player's creature counts as just spawned only this close, and not in the first reads: those
     * show what was there before you came. */
    private static final int SPAWN_BLOCKS = 20, SETTLE_MS = 2000;

    /** Cocoons open after about 6.4 seconds (SkyHanni CocoonAPI.kt). */
    private static final int HATCH_MS = 15_000;

    sealed interface Event {}
    record Seen(Species species, boolean own) implements Event {}
    record Soon(Species species, long seconds) implements Event {}
    record Gone(Species species, boolean own, String reason, long alive) implements Event {}
    record Ended(Species species, boolean own, String reason, Instant first, Optional<Instant> firstHit,
                 Optional<Instant> lastFull, Instant end, boolean fresh, OptionalLong maximum) {}
    /** A claim with a place waits for a body hatching from a cocoon there. */
    private record Claim(Species species, Instant start, Instant until, Vec3 place) {}
    private record Fallen(Species species, Vec3 place, Instant at) {}
    /** Your cocoon while several of that species still stand: the one that goes is in it. */
    private record Wrapped(Species species, Instant at) {}
    /** How long the body may still be in the snapshots after the cocoon line. */
    private static final int WRAP_MS = 2000;

    private static final class Track {
        final Species species;
        final Instant first;
        final boolean own;
        Mob mob;
        Instant last;
        Instant firstHit;
        Instant lastFull;
        Instant lastDamage;
        boolean fresh;
        boolean confirmed;
        Instant missingNear;
        OptionalLong health = OptionalLong.empty();
        OptionalLong maximum = OptionalLong.empty();
        boolean visible;
        boolean announced;
        boolean warned;
        boolean spawned;
        final JawbusShield shield;

        Track(Species species, Instant first, boolean own) {
            this.species = species;
            this.first = first;
            this.own = own;
            shield = species.key().equals(JawbusShield.SPECIES) ? new JawbusShield() : null;
        }

        String shield(Instant now) {
            return shield == null ? "" : shield.text(now);
        }

        /** For the card about the fight: also the next shield. */
        String shieldOrNext(Instant now) {
            String up = shield(now);
            return shield != null && up.isEmpty() ? JawbusShield.soon(health, maximum) : up;
        }

        void update(Mob next, Instant now) {
            boolean initial = mob == null;
            long previous = health.orElse(Long.MAX_VALUE);
            mob = next;
            last = now;
            visible = true;
            missingNear = null;
            if (next.health().isPresent()) health = next.health();
            if (next.maxHealth().isPresent()) maximum = next.maxHealth();
            if (next.health().isEmpty() || maximum.orElse(0) <= 0) return;
            if (health.getAsLong() == maximum.getAsLong()) {
                lastFull = now;
                if (initial) fresh = true;
            } else if (health.getAsLong() < maximum.getAsLong() && !killed()) {
                // A lethal sample alone gives no start time. Use the last full read as a bound.
                if (firstHit == null) firstHit = now;
                if (health.getAsLong() < previous || lastDamage == null) lastDamage = now;
            }
        }

        boolean killed() {
            return confirmed || health.isPresent()
                    && (health.getAsLong() == 0 || health.getAsLong() < maximum.orElse(0) * .02);
        }

        /** Seconds until it takes damage, 0 when it does or when nobody saw it appear. */
        long immune(Instant now) {
            if (!spawned || firstHit != null || !species.immuneAtFirst()) return 0;
            long left = IMMUNE_MS - Duration.between(first, now).toMillis();
            return left <= 0 ? 0 : Math.min(5, (left + 999) / 1000);
        }

        long age(Instant now) {
            return Math.max(0, Duration.between(first, now).getSeconds());
        }
    }

    // Cache only catalog identity. Eligibility, claims and positions change independently.
    private final TextMemo<Species> names = new TextMemo<>(name -> NAMES.get(normalize(name)));
    private final List<Track> tracks = new ArrayList<>();
    private final List<Claim> claims = new ArrayList<>();
    private final List<Fallen> fallen = new ArrayList<>();
    private final List<Wrapped> wrapped = new ArrayList<>();
    private CreaturePick pick = CreaturePick.NONE;
    private final List<Event> events = new ArrayList<>();
    private final List<Ended> finished = new ArrayList<>();
    private boolean keepEnds;
    // An expired estimate or a dying body can still be in the next snapshot.
    private final Set<Integer> ended = new HashSet<>();
    private Optional<Vec3> player = Optional.empty();
    private Instant reading, lastRead;
    private int minimum = SeaCreatureCatalog.RARITIES.indexOf("legendary");
    private long lifetime = 360;

    void configure(String rarity, long minutes, String names) {
        pick = CreaturePick.of(names);
        configure(rarity, minutes);
    }

    void configure(String rarity, long minutes) {
        minimum = SeaCreatureCatalog.RARITIES.indexOf(normalize(rarity));
        if (minimum < 0) minimum = SeaCreatureCatalog.RARITIES.indexOf("legendary");
        lifetime = minutes * 60;
        tracks.removeIf(t -> !eligible(t.species));
    }

    private static String normalize(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }

    private boolean eligible(Species species) {
        return pick.listed() ? pick.wants(species) : !pick.skips(species)
                && (species.rare() || SeaCreatureCatalog.RARITIES.indexOf(species.rarity()) >= minimum);
    }

    void clear() {
        names.clear();
        tracks.clear();
        claims.clear();
        fallen.clear();
        wrapped.clear();
        ended.clear();
        finished.clear();
        events.clear();
        player = Optional.empty();
        reading = lastRead = null;
    }

    boolean tracking() {
        return !tracks.isEmpty();
    }

    void caught(Species species, int count, Instant now) {
        if (!eligible(species)) return;
        for (int i = 0; i < count; i++) claims.add(new Claim(species, now, now.plusMillis(CLAIM_MS), null));
    }

    /** Your own cocoon: the next body of that species at the same place is yours again. */
    void cocooned(Species species, Instant now) {
        if (!eligible(species)) return;
        wrapped.add(new Wrapped(species, now));
        unwrap(now);
    }

    /** A twin of a double hook that still stands is never the one in the cocoon while another one is gone. */
    private void unwrap(Instant now) {
        for (var it = wrapped.iterator(); it.hasNext();) {
            Wrapped cocoon = it.next();
            var dead = fallen.stream().filter(f -> f.species().equals(cocoon.species())).reduce((a, b) -> b).orElse(null);
            var own = tracks.stream().filter(t -> t.own && t.species.equals(cocoon.species())).toList();
            var missing = own.stream().filter(t -> !t.visible).max(Comparator.comparing(t -> t.last)).orElse(null);
            Vec3 place;
            if (dead != null) {
                fallen.remove(dead);
                place = dead.place();
            } else if (missing != null) place = missing.mob.position();
            else if (own.size() == 1) place = own.getFirst().mob.position();
            else {
                // Never guess between two that both still stand.
                if (own.isEmpty() || now.isAfter(cocoon.at().plusMillis(WRAP_MS))) it.remove();
                continue;
            }
            claims.add(new Claim(cocoon.species(), cocoon.at(), cocoon.at().plusMillis(HATCH_MS), place));
            it.remove();
        }
    }

    private double distance(Mob mob) {
        return player.isPresent() ? player.get().distanceTo(mob.position()) : Double.POSITIVE_INFINITY;
    }

    private boolean claim(Species species, Mob mob, Instant now) {
        for (var it = claims.iterator(); it.hasNext();) {
            Claim claim = it.next();
            boolean near = claim.place() == null ? distance(mob) <= 12 : mob.position().distanceTo(claim.place()) <= 5;
            if (near && claim.species().equals(species) && !now.isBefore(claim.start())) {
                it.remove();
                return true;
            }
        }
        return false;
    }

    private static final class Candidate {
        final Mob mob;
        final Species species;
        final double distance;
        Track existing;

        Candidate(Mob mob, Species species, double distance) {
            this.mob = mob;
            this.species = species;
            this.distance = distance;
        }
    }

    void snapshot(List<Mob> mobs, Optional<Vec3> self, Instant now) {
        player = self;
        if (lastRead == null || now.isAfter(lastRead.plusMillis(SETTLE_MS))) reading = now;
        lastRead = now;
        names.begin();
        expireClaims(now);
        Map<Integer, Candidate> byId = new HashMap<>();
        List<Candidate> candidates = new ArrayList<>();
        for (Mob mob : mobs) {
            if (mob.boss() || mob.spawnedBy().isPresent()) continue;
            Species species = names.get(mob.name());
            if (species == null || !eligible(species)) continue;
            Candidate candidate = new Candidate(mob, species, distance(mob));
            if (byId.putIfAbsent(mob.id(), candidate) == null) candidates.add(candidate);
        }
        if (!ended.isEmpty()) ended.retainAll(byId.keySet());
        if (candidates.isEmpty() && tracks.isEmpty()) return;

        // Reserve exact ids first. Only absent bodies can relink to a replacement.
        List<Track> missing = new ArrayList<>();
        for (Track track : tracks) {
            track.visible = false;
            Candidate candidate = byId.get(track.mob.id());
            if (candidate == null) missing.add(track);
            else if (candidate.species.equals(track.species)) candidate.existing = track;
        }
        candidates.sort(Comparator.comparingDouble(c -> c.distance));
        for (Candidate candidate : candidates) {
            Mob mob = candidate.mob;
            if (ended.contains(mob.id())) continue;
            Species species = candidate.species;
            Track track = candidate.existing;
            if (track == null && !missing.isEmpty()) track = replacement(species, mob, missing, now);
            if (track == null) {
                if (mob.health().orElse(-1) == 0) continue;
                if (overlappingHydraPhase(species, mob, byId, now)) continue;
                track = new Track(species, now, claim(species, mob, now));
                tracks.add(track);
            }
            boolean initial = track.mob == null;
            track.update(mob, now);
            if (initial) track.spawned = track.own || track.fresh && candidate.distance <= SPAWN_BLOCKS
                    && !now.isBefore(reading.plusMillis(SETTLE_MS));
        }
        for (Track t : tracks) {
            if (t.visible || distance(t.mob) > 20) t.missingNear = null;
            else if (t.missingNear == null) t.missingNear = now;
        }
        shields(mobs, now);
        advance(now);
    }

    /** Every follower belongs to the Jawbus nearest to it. */
    private void shields(List<Mob> mobs, Instant now) {
        Map<Track, List<Mob>> nearby = new HashMap<>();
        for (Track track : tracks) {
            if (track.shield != null) nearby.put(track, new ArrayList<>());
        }
        if (nearby.isEmpty()) return;
        for (Mob mob : mobs) {
            if (!JawbusShield.follower(mob)) continue;
            nearby.keySet().stream()
                    .min(Comparator.comparingDouble(t -> t.mob.position().distanceTo(mob.position())))
                    .ifPresent(t -> nearby.get(t).add(mob));
        }
        nearby.forEach((track, followers) ->
                track.shield.read(track.mob.position(), followers, player.orElse(null), now));
    }

    // During a phase swap the old body can still be in this read. Keep its id until it
    // disappears, then let normal relinking pick up the half-health replacement.
    private boolean overlappingHydraPhase(Species species, Mob mob, Map<Integer, Candidate> present, Instant now) {
        if (!species.key().equals("water_hydra") || mob.maxHealth().orElse(0) <= 0
                || mob.health().orElse(-1) != mob.maxHealth().getAsLong() / 2.0) return false;
        return tracks.stream().anyMatch(t -> t.species.equals(species) && present.containsKey(t.mob.id())
                && !now.isAfter(t.last.plusSeconds(1)) && mob.position().distanceTo(t.mob.position()) <= 2);
    }

    private static Track replacement(Species species, Mob mob, List<Track> missing, Instant now) {
        Track closest = null;
        double best = 2;
        for (Track t : missing) {
            if (t.visible || !species.equals(t.species) || now.isAfter(t.last.plusSeconds(1))) continue;
            double delta = mob.position().distanceTo(t.mob.position());
            if (delta <= best) {
                closest = t;
                best = delta;
            }
        }
        return closest;
    }

    private void expireClaims(Instant now) {
        if (claims.isEmpty()) return;
        claims.removeIf(c -> now.isAfter(c.until()));
    }

    /** Clock ticks are not observations. Never move last-seen or start a missing interval here. */
    void advance(Instant now) {
        expireClaims(now);
        if (!wrapped.isEmpty()) unwrap(now);
        if (!fallen.isEmpty()) fallen.removeIf(f -> now.isAfter(f.at().plusSeconds(3)));
        for (var it = tracks.iterator(); it.hasNext();) {
            Track t = it.next();
            if (t.shield != null) t.shield.advance(now);
            long seconds = lifetime - t.age(now);
            String reason = null;
            if (t.killed()) reason = "killed";
            else if (seconds <= 0) reason = "despawned";
            else if (t.missingNear != null && !now.isBefore(t.missingNear.plusSeconds(5))) reason = "gone";
            if (reason != null) {
                events.add(new Gone(t.species, t.own, reason, t.age(now)));
                if (keepEnds) finished.add(new Ended(t.species, t.own, reason, t.first,
                        Optional.ofNullable(t.firstHit), Optional.ofNullable(t.lastFull), now, t.fresh, t.maximum));
                if (t.own) fallen.add(new Fallen(t.species, t.mob.position(), now));
                if (t.visible) ended.add(t.mob.id());
                it.remove();
                continue;
            }
            if (!t.announced && (t.own || (t.visible && !now.isBefore(t.first.plusMillis(CLAIM_MS))))) {
                t.announced = true;
                events.add(new Seen(t.species, t.own));
            }
            if (t.own && !t.warned && seconds <= 60) {
                t.warned = true;
                events.add(new Soon(t.species, seconds));
            }
        }
    }

    void keepEnds() {
        keepEnds = true;
    }

    void died(int mobId, Instant now) {
        for (Track track : tracks) {
            if (track.mob.id() == mobId) {
                track.confirmed = true;
                advance(now);
                return;
            }
        }
    }

    List<Ended> drainEnded() {
        if (finished.isEmpty()) return List.of();
        List<Ended> result = List.copyOf(finished);
        finished.clear();
        return result;
    }

    List<Fight> fights(Instant now) {
        if (tracks.isEmpty()) return List.of();
        return tracks.stream().sorted(Comparator.comparing((Track t) -> t.own).reversed()
                        .thenComparing(t -> t.lastDamage, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparingDouble(t -> distance(t.mob)))
                .map(t -> new Fight(t.mob.id(), t.species, t.own, t.health, t.maximum,
                        Optional.ofNullable(t.firstHit), distance(t.mob), t.visible, t.immune(now),
                        t.shieldOrNext(now))).toList();
    }

    List<Event> drain() {
        if (events.isEmpty()) return List.of();
        List<Event> result = List.copyOf(events);
        events.clear();
        return result;
    }

    List<RareCreature> alive(Instant now) {
        if (tracks.isEmpty()) return List.of();
        return tracks.stream().map(t -> new RareCreature(t.species, t.own, t.first, t.health,
                Math.max(0, lifetime - t.age(now)), distance(t.mob), t.visible ? t.mob.box() : Optional.empty(), t.immune(now),
                t.shield(now)))
                .sorted(Comparator.comparing(RareCreature::own).reversed().thenComparingDouble(RareCreature::distance))
                .toList();
    }

    static List<RareCreature> visible(List<RareCreature> alive, boolean others, long max) {
        return alive.stream().filter(c -> c.box().isPresent() && (others || c.own())).limit(max).toList();
    }
}
