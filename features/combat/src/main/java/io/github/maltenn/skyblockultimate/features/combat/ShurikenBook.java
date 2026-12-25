package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

final class ShurikenBook {
    record Options(Set<String> names, boolean missing, boolean tagged, long range, int red, int green) {
        static Set<String> parse(String csv) {
            var names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            for (String entry : csv.split(",")) {
                if (!entry.isBlank()) names.add(entry.strip());
            }
            return names;
        }

        boolean listed(String name) {
            int space = name.indexOf(' ');
            return names.contains(name) || space > 0 && names.contains(name.substring(space + 1));
        }
    }

    static final String APPLIED = "✯";

    record Result(List<Shape.Label> labels, Optional<Boolean> nearest, List<String> applied) {}

    private static final class Seen {
        final long first;
        long last;
        boolean tagged;

        Seen(long now) {
            first = now;
        }
    }

    private final Map<Integer, Seen> seen = new HashMap<>();
    private final TextMemo<Boolean> stars = new TextMemo<>(line -> ShurikenPatterns.TAG.compiled().matcher(line).matches());
    private final TextMemo<Boolean> hits = new TextMemo<>(line -> FightPatterns.HITS.compiled().matcher(line).find());

    boolean hasTagged() {
        for (Seen mob : seen.values()) if (mob.tagged) return true;
        return false;
    }

    // The shared read is nearest first. Continue past the label cap to keep tracking each id.
    Result read(List<Mob> mobs, Vec3 player, long carried, boolean held, Options options, long now) {
        seen.values().removeIf(state -> now - state.last >= 2000);
        stars.begin(ShurikenPatterns.TAG.compiled());
        hits.begin(FightPatterns.HITS.compiled());
        var labels = new ArrayList<Shape.Label>();
        var applied = new ArrayList<String>();
        Boolean nearest = null;
        for (Mob mob : mobs) {
            Seen state = seen.get(mob.id());
            if (carried == 0 && (state == null || !state.tagged)) continue;
            double distance = player.distanceTo(mob.position());
            if (distance > Math.max(12, options.range) && state == null) continue;
            String name = SpecialRead.baseName(mob);
            boolean listed = options.listed(name);
            if (!listed && !held && state == null) continue;
            if (mob.health().isEmpty() && !matches(hits, mob)) continue;

            boolean star = matches(stars, mob);
            if (state == null) {
                state = new Seen(now);
                seen.put(mob.id(), state);
            } else if (!state.tagged && star && distance <= 12 && (listed || held)) {
                applied.add(name);
            }
            state.last = now;
            state.tagged |= star;
            if (mob.health().orElse(1) == 0) continue;
            if (nearest == null && listed && distance <= 12) nearest = state.tagged;
            if (distance > options.range || labels.size() >= 12) continue;
            if (state.tagged) {
                if (options.tagged && (listed || held || carried == 0)) {
                    labels.add(new Shape.Label(position(mob, player), APPLIED, options.green, false, false));
                }
            } else if (options.missing && listed && carried > 0 && now - state.first >= 1000
                    && (mob.spawnedBy().isEmpty() || mob.ownedByPlayer())) {
                labels.add(new Shape.Label(position(mob, player), "No shuriken", options.red, false, false));
            }
        }
        return new Result(List.copyOf(labels), Optional.ofNullable(nearest), List.copyOf(applied));
    }

    private static boolean matches(TextMemo<Boolean> memo, Mob mob) {
        for (String line : mob.lines()) if (memo.get(line)) return true;
        return false;
    }

    private static Vec3 position(Mob mob, Vec3 player) {
        var box = mob.box().orElse(null);
        if (box == null) return mob.position().add(0, -0.5, 0);
        var center = box.center();
        double dx = player.x() - center.x();
        double dz = player.z() - center.z();
        double distance = Math.hypot(dx, dz);
        double offset = (box.max().x() - box.min().x()) / 2 + 0.4;
        double scale = distance == 0 ? 0 : offset / distance;
        return new Vec3(center.x() + dx * scale, box.min().y() + 0.3, center.z() + dz * scale);
    }
}
