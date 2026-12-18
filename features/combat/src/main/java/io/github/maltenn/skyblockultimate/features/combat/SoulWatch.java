package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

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

    void deaths(String name, int level, long max, Vec3 position, long now) {
        recent.add(new Death(name, level, max, position, now));
    }

    List<Soul> update(List<HeadStand> heads, Set<String> textures, boolean guess, boolean summonerSeen, long now) {
        recent.removeIf(d -> now - d.at > 2000);
        Map<Integer, String> next = new HashMap<>();
        List<Soul> souls = new ArrayList<>();
        for (HeadStand head : heads) {
            String label = labels.get(head.id());
            if (label == null || label.equals("Soul")) {
                boolean exact = !head.texture().isBlank() && textures.contains(head.texture());
                if (!exact && label == null && !(guess && summonerSeen && head.item().isEmpty()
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
