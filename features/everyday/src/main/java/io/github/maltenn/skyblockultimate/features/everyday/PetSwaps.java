package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Autopet swaps that another swap undid at once. Two rules for two activities take turns
 * too, but seldom within a second: those are not counted.
 */
final class PetSwaps {
    static final long AT_ONCE_MILLIS = 1_000, KEPT_MILLIS = 30 * 60_000;
    /** One of these happens on a normal day: an area entered while a hook is thrown. */
    static final int FIGHT = 5;

    private record Swap(String pets, long at) {}

    record Fight(String pets, int times) {}

    private final ArrayDeque<Swap> undone = new ArrayDeque<>();
    private String last = "";
    private long at;

    void swapped(String pet, long now) {
        if (!last.isEmpty() && !last.equals(pet) && now >= at && now - at <= AT_ONCE_MILLIS) {
            undone.add(new Swap(last.compareTo(pet) < 0 ? last + ", " + pet : pet + ", " + last, now));
            if (undone.size() > 200) undone.removeFirst();
        }
        last = pet;
        at = now;
    }

    Optional<Fight> fight(long now) {
        undone.removeIf(swap -> now - swap.at > KEPT_MILLIS);
        Map<String, Integer> times = new HashMap<>();
        for (var swap : undone) times.merge(swap.pets, 1, Integer::sum);
        return times.entrySet().stream().filter(entry -> entry.getValue() >= FIGHT)
                .max(Map.Entry.<String, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
                .map(entry -> new Fight(entry.getKey(), entry.getValue()));
    }
}
