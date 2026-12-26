package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** How long trees take to grow back, per kind and size, learned from those the player saw fall and come back. */
final class RegrowTimes {
    /** After the fall, in milliseconds: when the first log is back, and when the last one is. */
    record Time(long first, long full) {}

    /** So many of the latest count, so that a change in the game is learned within a few trees. */
    private static final int KEPT = 7;
    private static final int SURE = 3;
    /** Trees that agree this closely make a time certain. */
    private static final long CLOSE_MS = 2000;
    private static final long SHORTEST = 5000, LONGEST = 15 * 60_000;
    /**
     * Until a tree was seen, the longest it may take: the first log is back within 30 seconds, often sooner, and the
     * rest 13 or 25 seconds later. From Skyblock21 by sme6en (Tree.java and TreeWaypoints.java, commit cece97dd,
     * LGPL-3.0, data/foraging/trees.LICENSE.txt), not checked by us. Nobody published any for Helix.
     */
    private static final Time QUICK = new Time(30_000, 43_000), SLOW = new Time(30_000, 55_000);

    private final Map<String, List<Time>> seen = new TreeMap<>();

    private static String key(ForestTree tree) { return tree.kind + "." + tree.size; }

    boolean learn(ForestTree tree, long first, long full) {
        if (first < 0 || full < SHORTEST || full > LONGEST || first > full) return false;
        var list = seen.computeIfAbsent(key(tree), ignored -> new ArrayList<>());
        list.add(new Time(first, full));
        if (list.size() > KEPT) list.removeFirst();
        return true;
    }

    /** Whether the player saw one of these come back. Before that, {@link #of} is the longest it may take. */
    boolean learned(ForestTree tree) { return seen.containsKey(key(tree)); }

    /** Null where nobody knows. */
    Time of(ForestTree tree) {
        var list = seen.get(key(tree));
        if (list != null) return new Time(middle(list, true), middle(list, false));
        return switch (tree.kind) {
            case "fig" -> tree.size == ForestTree.Size.SMALL ? QUICK : SLOW;
            case "mangrove" -> SLOW;
            default -> null;
        };
    }

    /** Whether the time may be said without "about": at least three trees, and most agree. */
    boolean sure(ForestTree tree) {
        var list = seen.get(key(tree));
        if (list == null || list.size() < SURE) return false;
        long middle = middle(list, false);
        int close = 0;
        for (var time : list) if (Math.abs(time.full() - middle) <= CLOSE_MS) close++;
        return close * 3 >= list.size() * 2;
    }

    private static long middle(List<Time> list, boolean first) {
        long[] sorted = list.stream().mapToLong(first ? Time::first : Time::full).sorted().toArray();
        return sorted[sorted.length / 2];
    }

    String encode() {
        var text = new StringBuilder();
        seen.forEach((key, list) -> {
            text.append(text.isEmpty() ? "" : ";").append(key).append(':');
            for (int i = 0; i < list.size(); i++) {
                text.append(i == 0 ? "" : ",").append(list.get(i).first()).append('/').append(list.get(i).full());
            }
        });
        return text.toString();
    }

    void decode(String text) {
        seen.clear();
        for (String row : text.split(";")) {
            int colon = row.indexOf(':');
            if (colon < 1) continue;
            var list = new ArrayList<Time>();
            for (String pair : row.substring(colon + 1).split(",")) {
                String[] parts = pair.split("/");
                if (parts.length != 2) continue;
                try {
                    var time = new Time(Long.parseLong(parts[0]), Long.parseLong(parts[1]));
                    if (time.first() >= 0 && time.first() <= time.full() && time.full() >= SHORTEST && time.full() <= LONGEST
                            && list.size() < KEPT) list.add(time);
                } catch (NumberFormatException damaged) {
                    // The rest may still be good.
                }
            }
            if (!list.isEmpty()) seen.put(row.substring(0, colon), list);
        }
    }
}
