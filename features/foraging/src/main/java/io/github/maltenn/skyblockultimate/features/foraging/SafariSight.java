package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class SafariSight {
    record Tag(int id, String name, boolean sparkling, Vec3 position, String label) {
        Tag(int id, String name, boolean sparkling, Vec3 position) { this(id, name, sparkling, position, name); }

        boolean hideyho() { return name.equalsIgnoreCase("Hideyho"); }
    }

    private record Label(String name, boolean sparkling) {}
    private final TextMemo<Label> labels = new TextMemo<>(text -> {
        var match = SafariPatterns.TAG.compiled().matcher(text);
        return match.matches() ? new Label(match.group("name"), match.group("sparkling") != null) : null;
    });

    private final Map<Integer, Tag> tags = new LinkedHashMap<>();
    private final Map<Integer, Long> seen = new HashMap<>();

    boolean update(List<NameTag> names, long now) {
        boolean changed = expire(now);
        labels.begin(SafariPatterns.TAG.compiled());
        for (var name : names) {
            var label = labels.get(name.text());
            if (label == null) continue;
            var tag = new Tag(name.id(), label.name(), label.sparkling(), name.position());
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
