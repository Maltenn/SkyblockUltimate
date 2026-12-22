package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.BodySeen;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One visit. SkyHanni MatriarchHelper.kt identifies HEAVY_PEARL skulls and intersecting
 * minecraft:slime bodies. HeadStand.item() resolves the skull through our catalogue.
 */
final class MatriarchPiles {
    static final String ITEM = "HEAVY_PEARL";
    static final String SLIME = "minecraft:slime";

    record Pile(int id, Box box, String source) {
        Vec3 centre() {
            return box.center();
        }

        double height() {
            return centre().y();
        }
    }

    record Ending(Pile pile, boolean near) {}
    private record Missing(Instant since, boolean near) {}

    private final Map<Integer, Missing> missing = new HashMap<>();
    private List<Pile> route = List.of();
    private boolean seenSlime;
    private boolean bodyMode;

    List<Pile> route() {
        return route;
    }

    Pile next() {
        return route.isEmpty() ? null : route.getFirst();
    }

    boolean pending() {
        return !missing.isEmpty();
    }

    void reset() {
        forgetPiles();
        seenSlime = false;
        bodyMode = false;
    }

    void forgetPiles() {
        route = List.of();
        missing.clear();
    }

    List<Ending> read(List<HeadStand> heads, Set<String> textures, List<BodySeen> bodies,
            boolean available, Vec3 feet, Instant now, long near) {
        var slimes = bodies.stream().filter(b -> SLIME.equals(b.type())).toList();
        seenSlime |= !slimes.isEmpty();
        if (bodyMode != (available && seenSlime)) {
            // Reclassification can discard decorative stacks. It is never a pickup.
            forgetPiles();
            bodyMode = available && seenSlime;
        }
        var found = detect(heads, textures, slimes);
        var ends = new ArrayList<Ending>();
        for (var old : route) {
            if (found.stream().anyMatch(p -> p.id() == old.id()
                    || !bodyMode && close(p.centre(), old.centre()))) {
                missing.remove(old.id());
                continue;
            }
            var gap = missing.computeIfAbsent(old.id(),
                    ignored -> new Missing(now, old.centre().distanceTo(feet) <= near));
            if (now.isBefore(gap.since().plusSeconds(1))) {
                found.add(old);
            } else {
                ends.add(new Ending(old, gap.near()));
                missing.remove(old.id());
            }
        }
        found.sort(Comparator.comparingDouble(Pile::height).thenComparingInt(Pile::id));
        if (found.size() > 3) found.subList(3, found.size()).clear();
        missing.keySet().removeIf(id -> found.stream().noneMatch(p -> p.id() == id));
        route = order(found, feet);
        return ends;
    }

    private List<Pile> detect(List<HeadStand> heads, Set<String> textures, List<BodySeen> slimes) {
        var candidates = heads.stream()
                .filter(h -> h.item().filter(ITEM::equals).isPresent() || textures.contains(h.texture()))
                .sorted(Comparator.comparingDouble((HeadStand h) -> h.position().y()).thenComparingInt(HeadStand::id))
                .toList();
        var piles = new ArrayList<Pile>();
        var used = new HashSet<Integer>();
        for (var base : candidates) {
            if (!used.add(base.id())) continue;
            Vec3 low = base.position();
            double top = low.y();
            int size = 1;
            for (var head : candidates) {
                if (close(low, head.position()) && used.add(head.id())) {
                    top = head.position().y();
                    size++;
                }
            }
            if (bodyMode) {
                for (var slime : slimes) {
                    if (touches(slime.box(), low, top) && used.add(slime.id())) {
                        piles.add(new Pile(slime.id(), slime.box().grow(0.25), "body"));
                        break;
                    }
                }
            } else if (size >= 2) {
                piles.add(new Pile(base.id(), Box.around(low.add(0, -0.5, 0), 1.2, 1.4), "stack"));
            }
        }
        return piles;
    }

    private static boolean close(Vec3 a, Vec3 b) {
        return Math.abs(a.y() - b.y()) <= 3 && Math.hypot(a.x() - b.x(), a.z() - b.z()) <= 0.75;
    }

    private static boolean touches(Box box, Vec3 low, double top) {
        return box.min().y() <= top && box.max().y() >= low.y()
                && box.min().x() <= low.x() && box.max().x() >= low.x()
                && box.min().z() <= low.z() && box.max().z() >= low.z();
    }

    private static List<Pile> order(List<Pile> sorted, Vec3 previous) {
        var result = new ArrayList<Pile>();
        while (!sorted.isEmpty()) {
            var best = sorted.getFirst();
            double ceiling = best.height() + 1.5;
            for (var pile : sorted) {
                if (pile.height() > ceiling) break;
                if (pile.centre().distanceTo(previous) < best.centre().distanceTo(previous)) best = pile;
            }
            result.add(best);
            sorted.remove(best);
            previous = best.centre();
        }
        return List.copyOf(result);
    }
}
