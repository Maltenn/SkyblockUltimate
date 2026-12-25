package io.github.maltenn.skyblockultimate.features.world;

import java.util.*;

final class PunchBook {
    private final Map<String, Long> firstPunch = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private long max = 20, seconds, repeats;
    private boolean limited;

    boolean punched(String name, long amount, long atMillis) {
        if (firstPunch.putIfAbsent(name, atMillis) != null) return false;
        seconds += amount;
        return true;
    }

    boolean has(String name) { return firstPunch.containsKey(name); }

    void limit(long maximum) {
        max = maximum;
        limited = true;
    }

    void repeat() { repeats++; }
    long repeats() { return repeats; }
    long max() { return max; }
    long seconds() { return seconds; }
    long count() { return limited ? Math.max(max, firstPunch.size()) : firstPunch.size(); }
    boolean full() { return count() >= max; }

    List<String> leftHere(List<String> lobbyNames, String self) {
        var left = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (String name : lobbyNames)
            if (!name.equalsIgnoreCase(self) && !firstPunch.containsKey(name)) left.add(name);
        return List.copyOf(left);
    }
}
