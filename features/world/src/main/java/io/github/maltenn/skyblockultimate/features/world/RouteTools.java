package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** Command-only transformations of a numeric-order snapshot. */
final class RouteTools {
    private static final int PAIRS = 160_000;
    private static final double EPSILON = 1e-7;

    record Loop(List<Waypoint> points, double before, double after, boolean limited) {
        boolean shorter() {
            return before - after > Math.max(EPSILON, before * 1e-12);
        }
    }

    private RouteTools() {}

    static Loop optimize(List<Waypoint> source, double height) {
        Waypoint[] order = source.toArray(Waypoint[]::new);
        double before = length(order, height);
        // The unsorted tail is the pool. Ties keep the first candidate encountered.
        for (int i = 1; i < order.length; i++) {
            int best = i;
            double nearest = Double.POSITIVE_INFINITY;
            for (int j = i; j < order.length; j++) {
                double d = squared(order[i - 1], order[j], height);
                if (d < nearest) {
                    nearest = d;
                    best = j;
                }
            }
            swap(order, i, best);
        }
        if (length(order, height) >= before) source.toArray(order);
        boolean limited = improve(order, height);
        return new Loop(List.of(order), before, length(order, height), limited);
    }

    // Reverse [left, right]. Never move index zero. Start each span at the closing
    // edge so even a partial pass covers the whole loop, concentrating on local fixes.
    private static boolean improve(Waypoint[] order, double height) {
        int budget = PAIRS;
        int n = order.length;
        boolean changed;
        do {
            changed = false;
            for (int span = 2; span <= n - 2; span++) {
                for (int right = n - 1; right >= span; right--) {
                    if (--budget < 0) return true;
                    int left = right - span + 1;
                    Waypoint a = order[left - 1], b = order[left];
                    Waypoint c = order[right], d = order[right == n - 1 ? 0 : right + 1];
                    double old = distance(a, b, height) + distance(c, d, height);
                    double next = distance(a, c, height) + distance(b, d, height);
                    if (old - next <= EPSILON) continue;
                    for (int i = left, j = right; i < j; i++, j--) swap(order, i, j);
                    changed = true;
                }
            }
        } while (changed);
        return false;
    }

    private static void swap(Waypoint[] points, int i, int j) {
        Waypoint temp = points[i];
        points[i] = points[j];
        points[j] = temp;
    }

    private static double length(Waypoint[] order, double height) {
        double total = 0;
        Waypoint previous = order[order.length - 1];
        for (Waypoint point : order) {
            total += distance(previous, point, height);
            previous = point;
        }
        return total;
    }

    private static double distance(Waypoint a, Waypoint b, double height) {
        return Math.sqrt(squared(a, b, height));
    }

    private static double squared(Waypoint a, Waypoint b, double height) {
        double dx = (double) a.x() - b.x();
        double dy = ((double) a.y() - b.y()) * height;
        double dz = (double) a.z() - b.z();
        return dx * dx + dy * dy + dz * dz;
    }

    static List<Waypoint> structure(List<Waypoint> source, int count) {
        if (count < 2 || count >= source.size())
            throw new IllegalArgumentException(source.size() < 3 ? "This route is too short to shorten"
                    : "Choose 2 to " + (source.size() - 1) + " stops");
        var points = new ArrayList<Waypoint>(count);
        int start = 0;
        for (int i = 1; i <= count; i++) {
            int end = i * source.size() / count;
            double x = 0, y = 0, z = 0;
            for (int j = start; j < end; j++) {
                Waypoint point = source.get(j);
                x += point.x();
                y += point.y();
                z += point.z();
            }
            Waypoint first = source.get(start);
            int size = end - start;
            points.add(new Waypoint(first.name(), (int) Math.round(x / size), (int) Math.round(y / size),
                    (int) Math.round(z / size), first.argb(), first.mark()));
            start = end;
        }
        return points;
    }

    static String freeName(List<Waypoint> saved, String base, String kind) {
        var used = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Waypoint point : saved) RouteBook.parse(point.name()).ifPresent(p -> used.add(p.key()));
        for (int i = 1; ; i++) {
            String suffix = " " + kind + (i == 1 ? "" : " " + i);
            int end = Math.min(base.length(), 28 - suffix.length());
            if (Character.isHighSurrogate(base.charAt(end - 1))) end--;
            String name = base.substring(0, end).stripTrailing() + suffix;
            if (!used.contains(RouteBook.fold(name))) return name;
        }
    }
}
