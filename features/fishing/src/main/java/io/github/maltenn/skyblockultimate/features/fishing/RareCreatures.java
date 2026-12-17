package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.fishing.SeaCreatureCatalog.Species;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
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

    sealed interface Event {}
    record Seen(Species species, boolean own) implements Event {}
    record Soon(Species species, long seconds) implements Event {}
    record Gone(Species species, boolean own, String reason, long alive) implements Event {}
    record Ended(Species species, boolean own, String reason, Instant first, Optional<Instant> firstHit,
                 Optional<Instant> lastFull, Instant end, boolean fresh, OptionalLong maximum) {}
    private record Claim(Species species, Instant start) {}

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

        Track(Species species, Instant first, boolean own) {
            this.species = species;
            this.first = first;
            this.own = own;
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

        long age(Instant now) {
            return Math.max(0, Duration.between(first, now).getSeconds());
        }
    }

    private final List<Track> tracks = new ArrayList<>();
    private final List<Claim> claims = new ArrayList<>();
    private final List<Event> events = new ArrayList<>();
    private final List<Ended> finished = new ArrayList<>();
    private boolean keepEnds;
    // An expired estimate or a dying body can still be in the next snapshot.
    private final Set<Integer> ended = new HashSet<>();
    private Optional<Vec3> player = Optional.empty();
    private int minimum = SeaCreatureCatalog.RARITIES.indexOf("legendary");
    private long lifetime = 360;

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
        return species.rare() || SeaCreatureCatalog.RARITIES.indexOf(species.rarity()) >= minimum;
    }

    void clear() {
        tracks.clear();
        claims.clear();
        ended.clear();
        finished.clear();
        events.clear();
        player = Optional.empty();
    }

    boolean tracking() {
        return !tracks.isEmpty();
    }

    void caught(Species species, int count, Instant now) {
        if (!eligible(species)) return;
        for (int i = 0; i < count; i++) claims.add(new Claim(species, now));
    }

    private double distance(Mob mob) {
        return player.map(p -> p.distanceTo(mob.position())).orElse(Double.POSITIVE_INFINITY);
    }

    private boolean claim(Species species, Mob mob, Instant now) {
        if (distance(mob) > 12) return false;
        for (var it = claims.iterator(); it.hasNext();) {
            Claim claim = it.next();
            if (claim.species().equals(species) && !now.isBefore(claim.start())) {
                it.remove();
                return true;
            }
        }
        return false;
    }

    void snapshot(List<Mob> mobs, Optional<Vec3> self, Instant now) {
        player = self;
        expireClaims(now);
        Set<Integer> present = new HashSet<>();
        record Candidate(Mob mob, Species species, double distance) {}
        List<Candidate> candidates = new ArrayList<>();
        for (Mob mob : mobs) {
            if (mob.boss() || mob.spawnedBy().isPresent()) continue;
            Species species = NAMES.get(normalize(mob.name()));
            if (species != null && eligible(species) && present.add(mob.id())) {
                candidates.add(new Candidate(mob, species, distance(mob)));
            }
        }
        ended.retainAll(present);
        tracks.forEach(t -> t.visible = false);
        candidates.sort(Comparator.comparingDouble(Candidate::distance));
        for (Candidate candidate : candidates) {
            Mob mob = candidate.mob();
            if (ended.contains(mob.id())) continue;
            Species species = candidate.species();
            Track track = find(species, mob, present, now);
            if (track == null) {
                if (mob.health().orElse(-1) == 0) continue;
                if (overlappingHydraPhase(species, mob, present, now)) continue;
                track = new Track(species, now, claim(species, mob, now));
                tracks.add(track);
            }
            track.update(mob, now);
        }
        for (Track t : tracks) {
            if (t.visible || distance(t.mob) > 20) t.missingNear = null;
            else if (t.missingNear == null) t.missingNear = now;
        }
        advance(now);
    }

    // During a phase swap the old body can still be in this read. Keep its id until it
    // disappears, then let normal relinking pick up the half-health replacement.
    private boolean overlappingHydraPhase(Species species, Mob mob, Set<Integer> present, Instant now) {
        if (!species.key().equals("water_hydra") || mob.maxHealth().orElse(0) <= 0
                || mob.health().orElse(-1) != mob.maxHealth().getAsLong() / 2.0) return false;
        return tracks.stream().anyMatch(t -> t.species.equals(species) && present.contains(t.mob.id())
                && !now.isAfter(t.last.plusSeconds(1)) && mob.position().distanceTo(t.mob.position()) <= 2);
    }

    private Track find(Species species, Mob mob, Set<Integer> present, Instant now) {
        Track closest = null;
        double best = 2;
        for (Track t : tracks) {
            if (t.visible || !species.equals(t.species)) continue;
            if (t.mob.id() == mob.id()) return t;
            // Reserve still-present ids even when the replacement is closer to the player.
            if (present.contains(t.mob.id()) || now.isAfter(t.last.plusSeconds(1))) continue;
            double delta = mob.position().distanceTo(t.mob.position());
            if (delta <= best) {
                closest = t;
                best = delta;
            }
        }
        return closest;
    }

    private void expireClaims(Instant now) {
        claims.removeIf(c -> now.isAfter(c.start().plusMillis(CLAIM_MS)));
    }

    /** Clock ticks are not observations. Never move last-seen or start a missing interval here. */
    void advance(Instant now) {
        expireClaims(now);
        for (var it = tracks.iterator(); it.hasNext();) {
            Track t = it.next();
            long seconds = lifetime - t.age(now);
            String reason = null;
            if (t.killed()) reason = "killed";
            else if (seconds <= 0) reason = "despawned";
            else if (t.missingNear != null && !now.isBefore(t.missingNear.plusSeconds(5))) reason = "gone";
            if (reason != null) {
                events.add(new Gone(t.species, t.own, reason, t.age(now)));
                if (keepEnds) finished.add(new Ended(t.species, t.own, reason, t.first,
                        Optional.ofNullable(t.firstHit), Optional.ofNullable(t.lastFull), now, t.fresh, t.maximum));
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
        List<Ended> result = List.copyOf(finished);
        finished.clear();
        return result;
    }

    List<Fight> fights(Instant now) {
        return tracks.stream().sorted(Comparator.comparing((Track t) -> t.own).reversed()
                        .thenComparing(t -> t.lastDamage, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparingDouble(t -> distance(t.mob)))
                .map(t -> new Fight(t.mob.id(), t.species, t.own, t.health, t.maximum,
                        Optional.ofNullable(t.firstHit), distance(t.mob), t.visible)).toList();
    }

    List<Event> drain() {
        List<Event> result = List.copyOf(events);
        events.clear();
        return result;
    }

    List<RareCreature> alive(Instant now) {
        return tracks.stream().map(t -> new RareCreature(t.species, t.own, t.first, t.health,
                Math.max(0, lifetime - t.age(now)), distance(t.mob), t.visible ? t.mob.box() : Optional.empty()))
                .sorted(Comparator.comparing(RareCreature::own).reversed().thenComparingDouble(RareCreature::distance))
                .toList();
    }

    static List<RareCreature> visible(List<RareCreature> alive, boolean others, long max) {
        return alive.stream().filter(c -> c.box().isPresent() && (others || c.own())).limit(max).toList();
    }
}
