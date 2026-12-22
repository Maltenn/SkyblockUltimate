package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class SnakeWatch {
    static final String LAPIS = "minecraft:lapis_block", GLASS = "minecraft:blue_stained_glass";
    static final int HORIZONTAL = 24, VERTICAL = 8;
    final Set<String> ids = new HashSet<>(Set.of(LAPIS, GLASS));
    final SnakeTiming timing = new SnakeTiming();
    final List<SnakeChain> snakes = new ArrayList<>();
    private final Map<Vec3, SnakeChain> owners = new HashMap<>();
    private final Map<Vec3, Long> breaks = new HashMap<>();
    private final Map<Vec3, Long> echoes = new HashMap<>();
    private Vec3 clicked;
    private long clickTime;
    String body;

    record Update(SnakeChain snake, long calm, boolean cleared, boolean own) {}

    void click(Vec3 p, long time, boolean broken) {
        clicked = p;
        clickTime = time;
        if (broken && owners.containsKey(p)) breaks.put(p, time);
    }

    private SnakeChain create(Vec3 p, String original, long now) {
        var snake = new SnakeChain(p, original, now);
        owners.put(p, snake);
        snakes.add(snake);
        return snake;
    }

    private SnakeChain adjacent(Vec3 p, long now) {
        SnakeChain best = null;
        double score = Double.POSITIVE_INFINITY;
        for (var s : snakes) {
            double d = p.distanceTo(s.head());
            if (d > 1.75) continue;
            if (s.state != SnakeChain.State.NEW && s.elapsed(now) > 0) d += 2;
            if (d < score) {
                best = s;
                score = d;
            }
        }
        return best;
    }

    Update change(BlockChanged e, Vec3 feet) {
        Vec3 p = e.position();
        long now = e.atMillis();
        if (feet == null || SnakeChain.distance(p, feet) > 32) return null;
        SnakeChain s = owners.get(p);
        if (e.to().equals(LAPIS)) {
            Long deadline = echoes.remove(p);
            if (deadline != null && now > deadline) {
                remove(s, p, false, now);
                s = null;
            }
            if (s != null) {
                return null;
            }
            s = adjacent(p, now);
            if (s == null) return new Update(create(p, e.from(), now), 0, false, false);
            long calm = s.move(p, e.from(), now);
            owners.put(p, s);
            if (s.size() > 64) {
                drop(s);
                return new Update(s, 0, false, false);
            }
            timing.record(calm);
            return new Update(s, calm, false, false);
        }
        if (s == null) return null;
        for (var cell : s.cells) {
            if (!cell.point().equals(p)) continue;
            // A head first seen in a scan has no recorded substrate. Once it has
            // become body, its departure from the watched material ends that cell.
            boolean scannedTail = cell.original() == null && !e.from().equals(LAPIS)
                    && ids.contains(e.from()) && !ids.contains(e.to());
            if (scannedTail || e.to().equals(cell.original()) || e.to().equals("minecraft:air")) {
                if (s.size() > 1 && s.head().equals(p) && p.equals(clicked)
                        && now >= clickTime && now - clickTime <= 300) {
                    echoes.putIfAbsent(p, now + 300);
                    return null;
                }
                boolean own = p.equals(s.tail()) && recentBreak(p, now);
                remove(s, p, own, now);
                return new Update(s, 0, s.size() == 0, own);
            }
            // The next head packet can arrive before the previous head becomes glass.
            if (e.from().equals(LAPIS) && (ids.contains(e.to()) || ids.size() < 6)) {
                ids.add(e.to());
                body = e.to();
                return new Update(s, 0, false, false);
            }
            break;
        }
        return null;
    }

    private boolean recentBreak(Vec3 p, long now) {
        Long at = breaks.get(p);
        return at != null && now >= at && now - at <= 1000;
    }

    private void forget(Vec3 p) {
        owners.remove(p);
        breaks.remove(p);
        echoes.remove(p);
    }

    private void remove(SnakeChain s, Vec3 p, boolean own, long now) {
        if (own) s.broken++;
        s.clearedBlocks++;
        if (p.equals(s.head())) s.missingSince = -1;
        if (p.equals(s.tail())) {
            s.oldTail = p;
            s.tailMoved = now;
        }
        s.cells.removeIf(c -> c.point().equals(p));
        forget(p);
        s.revision++;
        if (s.size() == 0 || !s.valid()) drop(s);
    }

    private void drop(SnakeChain s) {
        snakes.remove(s);
        for (var cell : s.cells) forget(cell.point());
    }

    void expire(long now, Vec3 feet) {
        if (!echoes.isEmpty()) {
            for (var p : List.copyOf(echoes.keySet())) {
                Long until = echoes.get(p);
                if (until != null && now >= until) remove(owners.get(p), p, false, now);
            }
        }
        if (feet != null) {
            for (int i = snakes.size() - 1; i >= 0; i--) {
                var s = snakes.get(i);
                if (SnakeChain.distance(s.head(), feet) > 32) drop(s);
            }
        }
    }

    void scan(List<BlockSeen> blocks, Vec3 feet, long now) {
        Set<Vec3> seen = new HashSet<>();
        for (var block : blocks) {
            Vec3 p = block.position();
            if (block.holder() != BlockSeen.Holder.PLACED || !LAPIS.equals(block.block())
                    || SnakeChain.distance(p, feet) > 32) continue;
            seen.add(p);
            if (!owners.containsKey(p)) create(p, null, now);
        }
        for (int i = snakes.size() - 1; i >= 0; i--) {
            var s = snakes.get(i);
            Vec3 p = s.head();
            if (seen.contains(p) || Math.abs(p.x() - Math.floor(feet.x())) > HORIZONTAL
                    || Math.abs(p.z() - Math.floor(feet.z())) > HORIZONTAL
                    || Math.abs(p.y() - Math.floor(feet.y())) > VERTICAL) s.missingSince = -1;
            else if (s.missingSince < 0) s.missingSince = now;
            else if (now - s.missingSince >= 1000) drop(s);
        }
    }
}
