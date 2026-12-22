package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.Sounds.WornSource;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Client-thread rules. Only the immutable sound lookup is shared with other threads. */
public final class WornQuietRegistry {
    public record Wearer(String leggings, double x, double y, double z, boolean self) {}

    private final Map<Object, WornSource> rules = new HashMap<>();
    private final Map<String, Long> counts = new HashMap<>();
    private final Set<String> leggings = new HashSet<>();
    private volatile Set<String> ids = Set.of();

    public Subscription add(WornSource rule) {
        Object token = new Object();
        rules.put(token, rule);
        rebuild();
        return () -> {
            if (rules.remove(token) != null) rebuild();
        };
    }

    private void rebuild() {
        var names = new HashSet<String>();
        leggings.clear();
        for (var rule : rules.values()) {
            names.addAll(rule.ids());
            leggings.add(rule.leggings());
        }
        ids = Set.copyOf(names);
    }

    public boolean wants(String id) { return ids.contains(id); }
    public boolean tracks(String item) { return leggings.contains(item); }
    public boolean isEmpty() { return rules.isEmpty(); }
    public long stopped(String item) { return counts.getOrDefault(item, 0L); }

    public static boolean centered(double x, double y, double z) {
        return middle(x) && middle(y) && middle(z);
    }

    private static boolean middle(double coordinate) {
        return Math.abs(coordinate - (Math.floor(coordinate) + 0.5)) <= 0.001;
    }

    public boolean blocks(String id, double x, double y, double z, List<Wearer> wearers) {
        if (!centered(x, y, z)) return false;
        for (var rule : rules.values()) {
            if (rule.ids().contains(id) && matches(rule, x, y, z, wearers)) {
                counts.merge(rule.leggings(), 1L, Long::sum);
                return true;
            }
        }
        return false;
    }

    private static boolean matches(WornSource rule, double x, double y, double z, List<Wearer> wearers) {
        double best = rule.blocks() * rule.blocks();
        Wearer nearest = null;
        boolean tied = false;
        for (var wearer : wearers) {
            if (!rule.leggings().equals(wearer.leggings())) continue;
            double dx = wearer.x() - x, dy = wearer.y() - y, dz = wearer.z() - z;
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance > best) continue;
            tied = nearest != null && distance == best;
            nearest = wearer;
            best = distance;
        }
        return nearest != null && !tied && (nearest.self() ? rule.self() : rule.others());
    }
}
