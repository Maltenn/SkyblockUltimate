package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

final class BeaconCycle {
    static final List<String> COLORS = List.of("White", "Orange", "Magenta", "Light Blue", "Yellow",
            "Lime", "Pink", "Cyan", "Purple", "Blue", "Brown", "Green", "Red");
    static final List<String> PITCHES = List.of("Low", "Normal", "High");
    static final List<String> PANES = COLORS.stream().map(c -> "minecraft:"
            + c.toLowerCase(Locale.ROOT).replace(' ', '_') + "_stained_glass_pane").toList();
    private final List<String> order = new ArrayList<>(COLORS);
    private final Set<Integer> edges = new TreeSet<>();
    private boolean changed;

    static int distance(int from, int to, int size) {
        int forward = Math.floorMod(to - from, size);
        return forward * 2 <= size ? forward : forward - size;
    }

    static int speed(int from, int to) {
        return distance(from, to, 5);
    }

    static int pitch(String from, String to) {
        return distance(PITCHES.indexOf(from), PITCHES.indexOf(to), 3);
    }

    int steps(String from, String to) {
        return distance(order.indexOf(from), order.indexOf(to), order.size());
    }

    boolean learning() {
        return changed && edges.size() < order.size();
    }

    // A transition reveals adjacency, not the mouse button. Preserve confirmed neighbours
    // by reversing a segment between two unconfirmed edges whenever possible.
    void observe(String before, String after) {
        if (!order.contains(before) || !order.contains(after) || before.equals(after)) return;
        if (Math.abs(steps(before, after)) != 1) {
            changed = true;
            java.util.Collections.rotate(order, -order.indexOf(before));
            int end = order.indexOf(after);
            int first = edge(order.getFirst(), order.get(1));
            int last = edge(after, order.get(end + 1));
            if (edges.contains(first) || edges.contains(last)) {
                java.util.Collections.reverse(order.subList(1, order.size()));
                end = order.indexOf(after);
            }
            edges.remove(edge(before, order.get(1)));
            edges.remove(edge(after, order.get(end + 1)));
            java.util.Collections.reverse(order.subList(1, end + 1));
        }
        edges.add(edge(before, after));
    }

    private static int edge(String a, String b) {
        int x = COLORS.indexOf(a), y = COLORS.indexOf(b);
        return Math.min(x, y) * COLORS.size() + Math.max(x, y);
    }

    String saved() {
        return (changed ? "1" : "0") + ":" + String.join(",", order) + ":"
                + edges.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    void restore(String data) {
        String[] parts = data.split(":", -1);
        if (parts.length != 3 || !parts[0].matches("[01]")) return;
        List<String> names = List.of(parts[1].split(","));
        if (names.size() != COLORS.size() || !names.containsAll(COLORS)) return;
        Set<Integer> known = new HashSet<>();
        var codes = List.of(parts[2].split(","));
        for (int i = 0; i < names.size(); i++) {
            int pair = edge(names.get(i), names.get((i + 1) % names.size()));
            if (codes.contains(String.valueOf(pair))) known.add(pair);
        }
        changed = parts[0].equals("1");
        order.clear();
        order.addAll(names);
        edges.clear();
        edges.addAll(known);
    }
}
