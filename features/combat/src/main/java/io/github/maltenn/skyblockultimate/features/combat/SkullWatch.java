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

final class SkullWatch {
    record Skull(int id, Vec3 position, double distance) {}
    record Snapshot(List<Skull> skulls, boolean spawned, boolean cleared) {}

    private final Map<Integer, Boolean> candidates = new HashMap<>();
    private boolean present;

    Snapshot update(List<HeadStand> heads, Optional<Mob> boss, Optional<Vec3> player,
            Set<String> known, String extra, boolean guess) {
        var textures = new HashSet<>(known);
        for (String id : extra.split(",")) {
            if (!id.isBlank()) textures.add(id.strip());
        }
        var live = new ArrayList<Skull>();
        var seen = new HashSet<Integer>();
        if (boss.isPresent() && player.isPresent()) {
            for (var head : heads) {
                seen.add(head.id());
                boolean young = candidates.computeIfAbsent(head.id(), ignored -> head.item().isEmpty()
                        && head.ageTicks().orElse(60) < 60 && head.position().distanceTo(boss.get().position()) <= 8);
                double distance = head.position().distanceTo(player.get());
                boolean guessed = textures.isEmpty() && guess && young && head.item().isEmpty();
                if (distance <= 20 && (textures.contains(head.texture()) || guessed)) {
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
}
