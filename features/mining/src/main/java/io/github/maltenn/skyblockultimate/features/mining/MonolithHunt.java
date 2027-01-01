package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.mining.MonolithSpots.Spot;
import java.util.*;

final class MonolithHunt {
    static final String EGG = "minecraft:dragon_egg";
    final MonolithSpots book;
    final Map<Vec3, Spot> eggs = new LinkedHashMap<>();
    final Map<Spot, Long> checked = new LinkedHashMap<>();
    private final Set<Spot> sampled = new HashSet<>();
    /** When the player last collected one. Walking past an egg is no hunt. */
    private Long active;
    private Vec3 touched;
    /** Where the player was sent last. */
    private Spot held;
    private long touchTime;

    MonolithHunt(String saved) { book = new MonolithSpots(saved); }

    Spot scan(Vec3 feet) {
        List<Spot> nearby = new ArrayList<>();
        for (Spot s : book.spots) if (feet.distanceTo(s.cell()) <= 24) nearby.add(s);
        if (nearby.isEmpty()) {
            sampled.clear();
            return null;
        }
        sampled.retainAll(nearby);
        if (sampled.size() == nearby.size()) sampled.clear();
        Spot next = nearest(nearby, feet, sampled);
        if (next != null) sampled.add(next);
        return next;
    }

    /** Of two as near as each other the first. */
    private static Spot nearest(List<Spot> spots, Vec3 feet, Collection<Spot> without) {
        Spot best = null;
        double least = 0;
        for (Spot s : spots) {
            double far = feet.distanceTo(s.cell());
            if ((best == null || far < least) && !without.contains(s)) {
                best = s;
                least = far;
            }
        }
        return best;
    }

    void read(Vec3 feet, double eyeY, Spot spot, Optional<BlockCube> cube, List<VisibleBlock> near,
              String area, long now) {
        eggs.clear();
        for (VisibleBlock b : near) if (EGG.equals(b.block())) see(b.position(), area);
        if (cube.isEmpty() || spot == null) return;
        List<TargetBlock> blocks = cube.get().visible();
        boolean present = false;
        for (TargetBlock b : blocks) {
            if (EGG.equals(b.block())) {
                see(b.position(), area);
                present = true;
            }
        }
        if (present || eggs.containsValue(spot) || blocks.isEmpty() || !book.spots.contains(spot)) return;
        Vec3 p = spot.cell();
        boolean close = Math.hypot(feet.x() - p.x(), feet.z() - p.z()) <= 4 && Math.abs(feet.y() - p.y()) <= 3;
        if (close || eyeY >= p.y() + 1 && floor(blocks, p)) checked.putIfAbsent(spot, now);
    }

    private static boolean floor(List<TargetBlock> blocks, Vec3 p) {
        Set<Vec3> seen = new HashSet<>();
        for (TargetBlock b : blocks) {
            Vec3 q = b.position();
            if (q.y() == p.y() - 1 && Math.abs(q.x() - p.x()) <= 1 && Math.abs(q.z() - p.z()) <= 1
                    && seen.add(q) && seen.size() >= 6) return true;
        }
        return false;
    }

    private void see(Vec3 cell, String area) {
        Spot spot = book.learn(cell, area);
        eggs.put(cell, spot);
        // A find can take the place of a bundled spot.
        checked.keySet().retainAll(book.spots);
        checked.remove(spot);
    }

    void touch(Vec3 cell, long now) {
        touched = cell;
        touchTime = now;
    }

    Spot find(Vec3 feet, String area, long now) {
        active = now;
        checked.clear();
        Vec3 nearest = feet == null ? null : nearestEgg(feet);
        Spot result = eggs.remove(nearest);
        if (touched != null && now >= touchTime && now - touchTime <= 3000) {
            result = book.learn(touched, area);
            eggs.remove(touched);
        }
        touched = null;
        return result;
    }

    Vec3 nearestEgg(Vec3 feet) {
        if (eggs.isEmpty()) return null;
        return eggs.keySet().stream().min(Comparator.comparingDouble(feet::distanceTo)).orElse(null);
    }

    boolean hunting(long now, long minutes) { return active != null && now - active < minutes * 60000; }

    void expire(long now, long minutes) {
        if (checked.isEmpty()) return;
        checked.values().removeIf(time -> now - time >= minutes * 60000);
    }

    /** The one the player is sent to, then nearest first. */
    List<Spot> unchecked(Vec3 feet) {
        return book.spots.stream().filter(s -> !checked.containsKey(s) && (eggs.isEmpty() || !eggs.containsValue(s)))
                .sorted(Comparator.comparing((Spot s) -> !s.equals(held))
                        .thenComparingDouble(s -> feet.distanceTo(s.cell()))).toList();
    }

    /**
     * The nearest unchecked spot, without sorting them all; when none is left, the one checked longest ago. The player
     * is sent on only when that one is checked or another is less than half as far: with teleports the nearest one
     * changed every few seconds.
     */
    Spot next(Vec3 feet) {
        Set<Spot> without = checked.keySet();
        if (!eggs.isEmpty()) {
            without = new HashSet<>(without);
            without.addAll(eggs.values());
        }
        Spot open = nearest(book.spots, feet, without);
        if (open != null) {
            boolean stays = held != null && book.spots.contains(held) && !without.contains(held)
                    && feet.distanceTo(open.cell()) * 2 >= feet.distanceTo(held.cell());
            if (!stays) held = open;
            return held;
        }
        held = null;
        return checked.isEmpty() || !eggs.isEmpty() ? null : checked.keySet().iterator().next();
    }
}
