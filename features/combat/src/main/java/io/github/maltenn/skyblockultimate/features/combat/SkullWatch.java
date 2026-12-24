package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/** Heads of your fight: those with a known skin, or young ones beside your boss until a known skin was seen. */
final class SkullWatch {
    /** A head this close to your boss when it first shows is your fight's. */
    private static final double BESIDE = 8;

    private record First(boolean young, boolean others) {}

    record Skull(int id, Vec3 position, double distance) {}
    record Snapshot(List<Skull> skulls, boolean spawned, boolean cleared) {}

    private final Map<Integer, First> candidates = new HashMap<>();
    /** Set at the first certain match. From then on the skin is proven, and nothing is guessed. */
    private final AtomicBoolean matched;
    private boolean present;

    SkullWatch() {
        this(new AtomicBoolean());
    }

    SkullWatch(AtomicBoolean matched) {
        this.matched = matched;
    }

    Snapshot update(List<HeadStand> heads, Optional<Mob> boss, Optional<Vec3> player,
            Set<String> known, String extra, boolean guess) {
        return update(heads, boss, player, List.of(), known, extra, guess);
    }

    /** @param rivals where other players' bosses of this kind are */
    Snapshot update(List<HeadStand> heads, Optional<Mob> boss, Optional<Vec3> player, List<Vec3> rivals,
            Set<String> known, String extra, boolean guess) {
        var textures = AshfangTextures.with(known, extra);
        if (!matched.get() && heads.stream().anyMatch(head -> textures.contains(head.texture()))) matched.set(true);
        // A player who lists skins has chosen exact matches over guesses.
        boolean guessing = guess && !matched.get() && extra.replace(",", "").isBlank();
        var live = new ArrayList<Skull>();
        var seen = new HashSet<Integer>();
        if (boss.isPresent() && player.isPresent()) {
            for (var head : heads) {
                seen.add(head.id());
                var first = candidates.computeIfAbsent(head.id(),
                        ignored -> first(head, boss.get().position(), rivals));
                double distance = head.position().distanceTo(player.get());
                boolean guessed = guessing && first.young && head.item().isEmpty();
                if (distance <= 20 && !first.others && (textures.contains(head.texture()) || guessed)) {
                    live.add(new Skull(head.id(), head.position(), distance));
                }
            }
        }
        candidates.keySet().retainAll(seen);
        live.sort(Comparator.comparingDouble(Skull::distance));
        boolean had = present;
        present = !live.isEmpty();
        return new Snapshot(List.copyOf(live), present && !had, had && !present);
    }

    private static First first(HeadStand head, Vec3 boss, List<Vec3> rivals) {
        double own = head.position().distanceTo(boss);
        boolean young = head.item().isEmpty() && !HeadSkins.known(head.texture())
                && head.ageTicks().orElse(60) < 60 && own <= BESIDE;
        boolean others = own > BESIDE && rivals.stream().anyMatch(at -> head.position().distanceTo(at) < own);
        return new First(young, others);
    }
}
