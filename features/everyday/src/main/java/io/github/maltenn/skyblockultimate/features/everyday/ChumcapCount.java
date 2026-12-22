package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class ChumcapCount {
    // Feesh NearbyEntitiesCounter uses 30. Skysoft EMPTY_CHUMCAP_BUCKET says +4 speed, up to +16.
    private static final int RADIUS = 30;
    static final int CAP = 4;
    static final int SPEED = 4;

    record Reading(int buckets, int seen, boolean own) {}

    private Set<Integer> previous = new HashSet<>();
    private Set<Integer> current = new HashSet<>();
    private final TextMemo<String> owners = new TextMemo<>(text -> {
        var match = NearbyPatterns.CHUMCAP.compiled().matcher(text);
        return match.matches() ? match.group("owner") : null;
    });

    Reading count(List<NameTag> tags, Vec3 player, String self) {
        var title = NearbyPatterns.CHUMCAP;
        var pattern = title.compiled();
        owners.begin(pattern);
        boolean builtIn = pattern.pattern().equals(title.regex());
        boolean own = false;
        current.clear();
        for (var tag : tags) {
            if (builtIn && !tag.text().contains(title.anchor().orElseThrow())) continue;
            double distance = player.distanceTo(tag.position());
            if (distance > RADIUS + 1 || (distance > RADIUS && !previous.contains(tag.id()))) continue;
            String owner = owners.get(tag.text());
            if (owner == null) continue;
            current.add(tag.id());
            own |= owner.equalsIgnoreCase(self);
        }
        var old = previous;
        previous = current;
        current = old;
        return new Reading(Math.min(previous.size(), CAP), previous.size(), own);
    }

    void reset() {
        previous.clear();
        current.clear();
        owners.clear();
    }
}
