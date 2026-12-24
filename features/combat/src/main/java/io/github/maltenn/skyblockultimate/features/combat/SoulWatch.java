package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

final class SoulWatch {
    record Soul(int headId, Vec3 position, String label) {}
    private record Death(String name, int level, long max, Vec3 position, long at) {
        String label() {
            return "Soul · " + (level > 0 ? "[Lv" + level + "] " : "") + name
                    + (max > 0 ? " · " + SlayerTracker.shortNumber(max) + "❤" : "");
        }
    }

    private final List<Death> recent = new ArrayList<>();
    private Map<Integer, String> labels = Map.of();
    /** Set at the first soul known by its skin. From then on nothing is guessed. */
    private final AtomicBoolean matched;

    SoulWatch() {
        this(new AtomicBoolean());
    }

    SoulWatch(AtomicBoolean matched) {
        this.matched = matched;
    }

    void deaths(String name, int level, long max, Vec3 position, long now) {
        recent.add(new Death(name, level, max, position, now));
    }

    List<Soul> update(List<HeadStand> heads, Set<String> textures, boolean guess, boolean summonerSeen, long now) {
        if (!recent.isEmpty()) recent.removeIf(d -> now - d.at > 2000);
        if (heads.isEmpty()) {
            labels = Map.of();
            return List.of();
        }
        boolean certain = false;
        for (int i = 0; i < heads.size() && !certain; i++) certain = textures.contains(heads.get(i).texture());
        if (certain) matched.set(true);
        boolean guessing = guess && summonerSeen && !matched.get();
        // Other heads are around most of the time, souls rarely.
        if (!certain && !guessing && labels.isEmpty()) return List.of();
        Map<Integer, String> next = new HashMap<>();
        List<Soul> souls = new ArrayList<>();
        for (HeadStand head : heads) {
            boolean exact = textures.contains(head.texture());
            if (!exact && (matched.get() || HeadSkins.known(head.texture()))) continue;
            String label = labels.get(head.id());
            if (label == null || label.equals("Soul")) {
                if (!exact && label == null && !(guessing && head.item().isEmpty()
                        && head.ageTicks().orElse(Long.MAX_VALUE) <= 40)) continue;
                var nearest = recent.stream().filter(d -> d.position.distanceTo(head.position()) <= 2.5)
                        .min(Comparator.comparingDouble(d -> d.position.distanceTo(head.position())));
                if (nearest.isEmpty() && !exact && label == null) continue;
                label = nearest.map(Death::label).orElse("Soul");
            }
            next.put(head.id(), label);
            souls.add(new Soul(head.id(), head.position(), label));
        }
        labels = next;
        return souls;
    }
}
