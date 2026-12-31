package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.SlayerTags;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Which of the four Alpha Chiefs a Packmaster Soul sits in (patch 0.28, tier V). While it possesses one, its own
 * body is gone and only its name tag floats on. The tag over a wolf, soul particles at it and attacks that only
 * a possessed wolf makes add up to a guess. Only a wolf in the player's sight counts and is named: nothing is learned
 * from behind a wall. A short overlap of two wolves never moves the mark at once.
 */
final class PackFight {
    static final String SOUL = "Packmaster Soul";
    /** Health the soul has left when its next phase begins (Maddox menu text). */
    static final int VANISH = 66, POLTERAGE = 33;
    static final double SURE = 8;
    private static final double TAG_REACH = 1.5, TAG = 6, SOULS = 4, ACTED = 10, LEAD = 2;
    /** What is left of the evidence after each read, four ticks apart. */
    private static final double KEEP = .65;
    /** The body has to be gone this long before sounds can tell anything. */
    private static final long SETTLED_MS = 400;
    private static final long MISSING_MS = 3000, SPITS_MS = 2000;
    /** A wolf that runs behind a tree keeps its name this long. */
    private static final long SIGHT_MS = 1000;
    private static final double SOUND_REACH = 24;

    enum State { SEEN, POSSESSING, VULNERABLE }

    record Chief(int id, String type, Vec3 position, Box box, boolean stunned) {
        /** Around the middle of a wolf. */
        Vec3 middle() {
            return position.add(0, .5, 0);
        }
    }

    record View(State state, Optional<Chief> target, PackmasterPatterns.State tag, OptionalLong percent) {
        int phase() {
            long left = percent.orElse(100);
            return left > VANISH ? 1 : left > POLTERAGE ? 2 : 3;
        }
    }

    private final Predicate<Box> sight;
    /** When each wolf was last in sight, while the boss is out of its body. */
    private final Map<Integer, Long> seen = new HashMap<>();
    private long readAt;
    private final Map<Integer, Double> evidence = new HashMap<>();
    private final Set<Integer> ruledOut = new HashSet<>();
    private final Deque<Long> spits = new ArrayDeque<>();
    private List<Chief> chiefs = List.of();
    private long hiddenSince = -1, lastSeen = -1;
    private int guess = -1;
    private boolean teleported;
    private View last;

    /** @param sight whether the player can see a body */
    PackFight(Predicate<Box> sight) {
        this.sight = sight;
    }

    /** The fight now, or empty without a Packmaster Soul of your own. */
    Optional<View> read(List<Mob> mobs, long now) {
        Mob soul = null;
        var wolves = new ArrayList<Chief>();
        boolean inside = false;
        for (Mob mob : mobs) {
            if (!mob.ownedByPlayer()) continue;
            Optional<String> type = chief(mob);
            boolean named = mob.name().equalsIgnoreCase(SOUL);
            if (named && soul == null) {
                soul = mob;
                // Its tags hang over a wolf when it has no body of its own.
                inside = mob.box().isEmpty() || type.isPresent();
            }
            if (type.isPresent() && mob.box().isPresent()) {
                boolean stunned = !named && mob.health().orElse(2) <= 1;
                wolves.add(new Chief(mob.id(), type.get(), mob.position(), mob.box().get(), stunned));
            }
        }
        chiefs = List.copyOf(wolves);
        if (soul == null) {
            if (last == null || now - lastSeen >= MISSING_MS) {
                reset();
                return Optional.empty();
            }
            // The tag blinked away: keep the numbers, never a mark that may be old.
            return Optional.of(new View(last.state(), Optional.empty(), last.tag(), last.percent()));
        }
        lastSeen = now;
        var tag = PackmasterPatterns.state(soul.lines());
        OptionalLong percent = soul.health().isPresent() && soul.maxHealth().orElse(0) > 0
                ? OptionalLong.of(Math.round(100.0 * soul.health().getAsLong() / soul.maxHealth().getAsLong()))
                : last == null ? OptionalLong.empty() : last.percent();
        if (!inside || tag.vulnerable().isPresent()) {
            forget();
            last = new View(tag.vulnerable().isPresent() ? State.VULNERABLE : State.SEEN, Optional.empty(), tag, percent);
            return Optional.of(last);
        }
        if (hiddenSince < 0) hiddenSince = now;
        readAt = now;
        for (Chief wolf : chiefs) if (sight.test(wolf.box())) seen.put(wolf.id(), now);
        evidence.replaceAll((id, score) -> score * KEEP);
        var over = soul.position();
        nearest(TAG_REACH, wolf -> Math.hypot(wolf.position().x() - over.x(), wolf.position().z() - over.z()))
                .ifPresent(wolf -> clue(wolf, TAG));
        var target = choose().filter(wolf -> now - seen.getOrDefault(wolf.id(), now - SIGHT_MS - 1) <= SIGHT_MS);
        last = new View(State.POSSESSING, target, tag, percent);
        return Optional.of(last);
    }

    boolean hidden() {
        return hiddenSince >= 0;
    }

    /** Two soul particles in one packet trail the spirit. */
    void souls(Vec3 at, int count) {
        if (hidden() && count == 2) {
            nearest(2, wolf -> wolf.middle().distanceTo(at)).ifPresent(wolf -> clue(wolf, SOULS));
        }
    }

    /** What happens at a wolf nobody can see right now tells nothing, and never speaks for another one. */
    private void clue(Chief wolf, double weight) {
        if (inSight(wolf)) evidence.merge(wolf.id(), weight, Double::sum);
    }

    private boolean inSight(Chief wolf) {
        return seen.getOrDefault(wolf.id(), -1L) == readAt;
    }

    void sound(String id, Vec3 at, long now) {
        if (!hidden() || now - hiddenSince < SETTLED_MS) return;
        switch (id) {
            case "minecraft:entity.evoker_fangs.attack" -> acted("Howling", at);
            case "minecraft:entity.enderman.teleport" -> {
                teleported = true;
                acted("Explosive", at);
            }
            case "minecraft:entity.llama.spit" -> {
                spits.removeIf(time -> now - time > SPITS_MS);
                spits.add(now);
                // An ordinary Ranger Wolf spits once at a time.
                if (spits.size() >= 3) acted("Ranger", at);
            }
            case "minecraft:entity.generic.explode" -> {
                // An ordinary Explosive Wolf blows up where it stands.
                if (!teleported) of("Explosive").filter(wolf -> inSight(wolf) && wolf.position().distanceTo(at) < 4).ifPresent(wolf -> {
                    ruledOut.add(wolf.id());
                    evidence.remove(wolf.id());
                });
            }
            default -> { }
        }
    }

    void reset() {
        forget();
        chiefs = List.of();
        last = null;
        lastSeen = -1;
    }

    private void forget() {
        evidence.clear();
        seen.clear();
        ruledOut.clear();
        spits.clear();
        teleported = false;
        hiddenSince = -1;
        guess = -1;
    }

    private void acted(String type, Vec3 at) {
        of(type).filter(wolf -> inSight(wolf) && !wolf.stunned() && !ruledOut.contains(wolf.id())
                && wolf.position().distanceTo(at) <= SOUND_REACH)
                .ifPresent(wolf -> evidence.merge(wolf.id(), ACTED, (old, more) -> Math.min(old + more, 2 * ACTED)));
    }

    private Optional<Chief> of(String type) {
        return chiefs.stream().filter(wolf -> wolf.type().equals(type)).findFirst();
    }

    private Optional<Chief> nearest(double reach, java.util.function.ToDoubleFunction<Chief> distance) {
        return chiefs.stream().filter(wolf -> !wolf.stunned() && !ruledOut.contains(wolf.id())
                && distance.applyAsDouble(wolf) <= reach).min(java.util.Comparator.comparingDouble(distance));
    }

    private Optional<Chief> choose() {
        Chief best = null, current = null;
        for (Chief wolf : chiefs) {
            if (wolf.stunned() || ruledOut.contains(wolf.id())) continue;
            if (wolf.id() == guess) current = wolf;
            if (best == null || score(wolf) > score(best)) best = wolf;
        }
        if (best == null || score(best) < SURE) return Optional.ofNullable(current);
        if (current != null && score(best) < score(current) + LEAD) return Optional.of(current);
        guess = best.id();
        return Optional.of(best);
    }

    private double score(Chief wolf) {
        return evidence.getOrDefault(wolf.id(), 0.0);
    }

    static Optional<String> chief(Mob mob) {
        // Its own name first. A soul floating over the wolf leaves the wolf's name in the lines.
        var match = SlayerTags.CHIEF.compiled().matcher(mob.name());
        if (match.matches()) return Optional.of(match.group("type"));
        for (String line : mob.lines()) {
            match = SlayerTags.CHIEF.compiled().matcher(line);
            if (match.find()) return Optional.of(match.group("type"));
        }
        return Optional.empty();
    }
}
