package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class CreeperMatch {
    /** The real beams pass 0.3 to 1.7 blocks from the middle of the body, most of them over it. */
    static final double TOLERANCE = 1.85;
    static final Comparator<Vec3> ORDER = Comparator.comparingDouble(Vec3::x)
            .thenComparingDouble(Vec3::y).thenComparingDouble(Vec3::z);

    record Beam(Vec3 a, Vec3 b, double miss, boolean done) {
        boolean contains(Vec3 p) { return a.equals(p) || b.equals(p); }
        double distance(Vec3 player) {
            return Math.min(mid(a).distanceTo(player), mid(b).distanceTo(player));
        }
    }

    record Result(List<Beam> beams, Set<Vec3> unmatched, Set<Vec3> isolated, int outOfReach, boolean greedy, boolean tentative) {}

    static Vec3 mid(Vec3 p) { return p.add(.5, .5, .5); }
    static Vec3 diff(Vec3 a, Vec3 b) { return a.add(-b.x(), -b.y(), -b.z()); }
    static double dot(Vec3 a, Vec3 b) { return a.x()*b.x() + a.y()*b.y() + a.z()*b.z(); }
    static Vec3 along(Vec3 a, Vec3 d, double t) { return a.add(d.x()*t, d.y()*t, d.z()*t); }

    static Beam link(Vec3 a, Vec3 b, Vec3 centre, boolean done) {
        if (ORDER.compare(a, b) > 0) return link(b, a, centre, done);
        Vec3 d = diff(b, a);
        double t = dot(diff(centre, mid(a)), d) / dot(d, d);
        double miss = centre.distanceTo(along(mid(a), d, t));
        return new Beam(a, b, miss * miss, done);
    }

    static Result solve(CreeperRoom room, Vec3 player, List<Beam> history) {
        var positions = room.endpoints().keySet().stream().sorted(ORDER).toList();
        var free = new LinkedHashSet<>(positions);
        var selected = new ArrayList<Beam>();
        for (Beam beam : history) {
            if (beam.done() && Boolean.TRUE.equals(room.endpoints().get(beam.a()))
                    && Boolean.TRUE.equals(room.endpoints().get(beam.b()))
                    && free.contains(beam.a()) && free.contains(beam.b())) {
                take(beam, free, selected);
            }
        }
        var edges = new ArrayList<Beam>();
        var active = new TreeSet<>(ORDER);
        for (int i = 0; i < positions.size(); i++) {
            Vec3 a = positions.get(i);
            for (int j = i + 1; j < positions.size(); j++) {
                Vec3 b = positions.get(j);
                Vec3 d = diff(b, a);
                if (dot(d, d) < 16) continue;
                double t = dot(diff(room.centre(), mid(a)), d) / dot(d, d);
                if (t < .05 || t > .95) continue;
                Beam beam = link(a, b, room.centre(), room.endpoints().get(a) && room.endpoints().get(b));
                if (beam.miss() > TOLERANCE * TOLERANCE) continue;
                active.add(a);
                active.add(b);
                if (free.contains(a) && free.contains(b)) edges.add(beam);
            }
        }
        boolean greedy = active.size() > 24;
        // Resolve already-dark pairs before planning any remaining shots.
        for (boolean done : List.of(true, false)) {
            var candidates = edges.stream().filter(e -> e.done() == done
                    && free.contains(e.a()) && free.contains(e.b())).toList();
            if (greedy) {
                candidates.stream().sorted(Comparator.comparingDouble(Beam::miss)).forEach(e -> {
                    if (free.contains(e.a()) && free.contains(e.b())) take(e, free, selected);
                });
            } else {
                for (Beam e : new Search(candidates).best()) take(e, free, selected);
            }
        }
        selected.sort(Comparator.comparing(Beam::a, ORDER).thenComparing(Beam::b, ORDER));
        var isolated = new HashSet<>(free);
        isolated.removeAll(active);
        isolated.remove(room.base());
        return new Result(List.copyOf(selected), Set.copyOf(free), Set.copyOf(isolated),
                outOfReach(room, player, isolated), greedy, greedy || !room.centreFromBody());
    }

    static int outOfReach(CreeperRoom room, Vec3 player, Set<Vec3> isolated) {
        int high = 0;
        for (Vec3 p : isolated) if (exitsAbove(mid(p), room.centre(), player)) high++;
        return high;
    }
    private static boolean exitsAbove(Vec3 start, Vec3 centre, Vec3 player) {
        Vec3 d = diff(centre, start);
        if (d.y() <= 0) return false;
        double t = (Math.floor(player.y()) + CreeperScan.VERTICAL + 1 - start.y()) / d.y();
        if (t <= 0) return false;
        Vec3 exit = along(start, d, t);
        return Math.abs(exit.x() - Math.floor(player.x()) - .5) <= CreeperScan.HORIZONTAL + .5
                && Math.abs(exit.z() - Math.floor(player.z()) - .5) <= CreeperScan.HORIZONTAL + .5;
    }

    private static void take(Beam beam, Set<Vec3> free, List<Beam> selected) {
        free.remove(beam.a());
        free.remove(beam.b());
        selected.add(beam);
    }

    /** Branch on the first remaining vertex. Equal optima keep the first sorted edge. */
    private static final class Search {
        private record Choice(int count, double score, Beam beam, Choice tail) {}
        private final Map<Integer, Choice> memo = new HashMap<>();
        private final Beam[][] edges;

        Search(List<Beam> candidates) {
            var points = new TreeSet<>(ORDER);
            for (Beam e : candidates) {
                points.add(e.a());
                points.add(e.b());
            }
            var vertices = List.copyOf(points);
            edges = new Beam[vertices.size()][vertices.size()];
            for (Beam e : candidates) edges[vertices.indexOf(e.a())][vertices.indexOf(e.b())] = e;
            memo.put(0, new Choice(0, 0, null, null));
        }

        List<Beam> best() {
            var result = new ArrayList<Beam>();
            for (Choice c = solve((1 << edges.length) - 1); c.count > 0; c = c.tail) result.add(c.beam);
            return result;
        }

        private Choice solve(int mask) {
            Choice best = memo.get(mask);
            if (best != null) return best;
            int i = Integer.numberOfTrailingZeros(mask);
            int rest = mask & (mask - 1);
            for (int bits = rest; bits != 0; bits &= bits - 1) {
                int j = Integer.numberOfTrailingZeros(bits);
                Beam edge = edges[i][j];
                if (edge == null) continue;
                Choice tail = solve(rest ^ (1 << j));
                double score = tail.score + edge.miss();
                if (best == null || tail.count + 1 > best.count
                        || tail.count + 1 == best.count && score < best.score)
                    best = new Choice(tail.count + 1, score, edge, tail);
            }
            if (best == null || best.count * 2 < Integer.bitCount(mask)) {
                Choice skip = solve(rest);
                if (best == null || skip.count > best.count || skip.count == best.count && skip.score < best.score)
                    best = skip;
            }
            memo.put(mask, best);
            return best;
        }
    }
}
