package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A single entity read, plus a short position history for positionless death events. */
final class AshfangScan {
    record Minion(String kind, Mob mob) {}
    record Sighting(Vec3 point, long at) {}
    record Colors(int follower, int underling, int acolyte, int soul, int orb) {}

    private final Map<Integer, Sighting> recent = new HashMap<>();
    private final List<Sighting> deaths = new ArrayList<>();

    void died(int id, long now) {
        var last = recent.remove(id);
        if (last != null && now - last.at <= 2000) deaths.add(new Sighting(last.point, now));
    }

    record Frame(Mob boss, Map<Integer, Minion> blazes, Map<Integer, Vec3> souls,
                 Map<Integer, Vec3> orbs, Vec3 player, String candidate) {
        static final Frame EMPTY = new Frame(null, Map.of(), Map.of(), Map.of(), null, null);

        long count(String kind) {
            return blazes.values().stream().filter(b -> b.kind.equals(kind)).count();
        }

        double nearestOrb() {
            return orbs.values().stream().mapToDouble(player::distanceTo).min().orElseThrow();
        }

        List<Shape> shapes(Colors colors, boolean markBlazes, boolean markSouls, boolean markOrbs) {
            var shapes = new ArrayList<Shape>();
            if (markBlazes) {
                for (var blaze : blazes.values()) {
                    if (shapes.size() >= 30) break;
                    int color = switch (blaze.kind) {
                        case "Follower" -> colors.follower;
                        case "Underling" -> colors.underling;
                        default -> colors.acolyte;
                    };
                    blaze.mob.box().ifPresent(box -> shapes.add(new Shape.Outline(box, color, false, false)));
                }
            }
            if (markSouls && !souls.isEmpty()) {
                var closest = souls.values().stream().min(java.util.Comparator.comparingDouble(player::distanceTo))
                        .orElseThrow();
                for (var point : souls.values()) {
                    int alpha = point == closest ? 0xAA000000 : 0x44000000;
                    var box = new Box(point.add(-.45, 1.2, -.45), point.add(.45, 2.1, .45));
                    shapes.add(new Shape.Outline(box, alpha | (colors.soul & 0xffffff), true, false));
                    shapes.add(new Shape.Label(point.add(0, 2.3, 0), "Soul", colors.soul, false, true));
                }
            }
            if (markOrbs) {
                for (var point : orbs.values()) {
                    // The ground it pulls you off: a disc says it better than the box around it.
                    shapes.add(new Shape.Round(point.add(0, .1, 0), 3.5, 0x66000000 | colors.orb & 0xffffff, false));
                    shapes.add(new Shape.Label(point.add(0, 4.6, 0), "Gravity Orb", colors.orb, false, true));
                }
            }
            return shapes;
        }
    }

    Frame read(List<Mob> mobs, List<HeadStand> heads, Vec3 player, long now,
               Set<String> soulHashes, Set<String> orbHashes) {
        recent.values().removeIf(s -> now - s.at > 2000);
        deaths.removeIf(s -> now - s.at > 2000);
        Mob boss = null;
        var blazes = new LinkedHashMap<Integer, Minion>();
        for (var mob : mobs) {
            var match = AshfangPatterns.FAMILY.compiled().matcher(mob.name());
            if (!match.matches()) continue;
            String kind = match.group("kind");
            if (kind.isEmpty()) boss = mob;
            else {
                blazes.put(mob.id(), new Minion(kind, mob));
                recent.put(mob.id(), new Sighting(mob.position(), now));
            }
        }
        String candidate = null;
        var souls = new HashMap<Integer, Vec3>();
        var orbs = new HashMap<Integer, Vec3>();
        for (var head : heads) {
            String hash = head.texture();
            if (hash.isBlank()) continue;
            if (orbHashes.contains(hash)) orbs.put(head.id(), head.position());
            else if (soulHashes.contains(hash)) souls.put(head.id(), head.position());
            else if (head.ageTicks().orElse(Long.MAX_VALUE) <= 40
                    && deaths.stream().anyMatch(s -> s.point.distanceTo(head.position()) <= 3)) candidate = hash;
        }
        return new Frame(boss, blazes, souls, orbs, player, candidate);
    }
}
