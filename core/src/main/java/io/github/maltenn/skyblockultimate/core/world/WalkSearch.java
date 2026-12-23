package io.github.maltenn.skyblockultimate.core.world;

import java.util.Arrays;

/** The shortest way over a {@link WalkGraph} to wherever comes nearest to a target. Reuses its arrays. */
final class WalkSearch {
    /** Learned this close to the target, the way counts as leading there. */
    static final double THERE = 4;
    /** Places this much further from the target than the nearest one compete on the length of the way. */
    private static final double BAND = 2;
    /** An incomplete way must save this much and leave at most this share of the straight distance. */
    private static final double SAVES = 16, LEFT = 0.6, DETOUR = 5;

    private double[] cost = new double[0];
    private int[] from = new int[0], heap = new int[0], slot = new int[0];
    private int queued;

    /** Places from the start to where the way ends, or null when no known way helps. */
    int[] find(WalkGraph graph, int start, double x, double y, double z) {
        int size = graph.size();
        if (cost.length < size) {
            cost = new double[size];
            from = new int[size];
            heap = new int[size];
            slot = new int[size];
        }
        Arrays.fill(cost, 0, size, Double.POSITIVE_INFINITY);
        Arrays.fill(slot, 0, size, -1);
        queued = 0;
        cost[start] = 0;
        from[start] = -1;
        push(start);
        double nearest = Double.POSITIVE_INFINITY;
        while (queued > 0) {
            int node = pop();
            nearest = Math.min(nearest, graph.distance(node, x, y, z));
            for (int s = 0; s < WalkGraph.DEGREE; s++) {
                int next = graph.link(node, s);
                if (next < 0) break;
                double total = cost[node] + graph.distance(node, next);
                if (total >= cost[next]) continue;
                cost[next] = total;
                from[next] = node;
                push(next);
            }
        }
        int end = -1;
        double best = Double.POSITIVE_INFINITY;
        for (int n = 0; n < size; n++) {
            if (cost[n] == Double.POSITIVE_INFINITY) continue;
            double left = graph.distance(n, x, y, z);
            if (left <= nearest + BAND && cost[n] + left < best) {
                best = cost[n] + left;
                end = n;
            }
        }
        double straight = graph.distance(start, x, y, z), left = graph.distance(end, x, y, z);
        if (end == start || left > THERE && (straight - left < SAVES || left > straight * LEFT
                || cost[end] > DETOUR * (straight - left))) return null;
        int length = 0;
        for (int n = end; n >= 0; n = from[n]) length++;
        int[] way = new int[length];
        for (int n = end; n >= 0; n = from[n]) way[--length] = n;
        return way;
    }

    private void push(int node) {
        int at = slot[node];
        if (at < 0) at = queued++;
        while (at > 0) {
            int parent = (at - 1) / 2;
            if (cost[heap[parent]] <= cost[node]) break;
            put(at, heap[parent]);
            at = parent;
        }
        put(at, node);
    }

    private int pop() {
        int top = heap[0], last = heap[--queued];
        int at = 0;
        while (2 * at + 1 < queued) {
            int child = 2 * at + 1;
            if (child + 1 < queued && cost[heap[child + 1]] < cost[heap[child]]) child++;
            if (cost[heap[child]] >= cost[last]) break;
            put(at, heap[child]);
            at = child;
        }
        if (queued > 0) put(at, last);
        return top;
    }

    private void put(int at, int node) {
        heap[at] = node;
        slot[node] = at;
    }
}
