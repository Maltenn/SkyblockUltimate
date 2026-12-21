package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class SafariSight {
    record Tag(int id, String name, boolean sparkling, Vec3 position) {
        boolean hideyho() { return name.equalsIgnoreCase("Hideyho"); }
    }

    private final Map<Integer, Tag> tags = new LinkedHashMap<>();
    private final Map<Integer, Long> seen = new HashMap<>();

    boolean update(List<NameTag> names, long now) {
        boolean changed = expire(now);
        for (var name : names) {
            var match = SafariPatterns.TAG.compiled().matcher(name.text());
            if (!match.matches()) continue;
            var tag = new Tag(name.id(), match.group("name"), match.group("sparkling") != null, name.position());
            changed |= !tag.equals(tags.put(tag.id(), tag));
            seen.put(tag.id(), now);
        }
        return changed;
    }

    boolean expire(long now) {
        return tags.keySet().removeIf(id -> {
            if (now - seen.get(id) < 3000) return false;
            seen.remove(id);
            return true;
        });
    }

    List<Tag> nearest(Vec3 player) {
        return tags.values().stream().sorted(Comparator.comparingDouble(t -> t.position.distanceTo(player))).toList();
    }
}
