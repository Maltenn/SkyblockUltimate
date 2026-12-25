package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

/** One run. The feature mirrors pending requests to subscriptions on the client thread. */
final class RoomScan {
    record Request(Vec3 min, int cell, long started) {
        boolean column() { return cell >= 0; }
        Vec3 max() { return column() ? min.add(0, 128, 0) : min; }
        /** The roof corners of the room the player is in are read at any distance, columns only up to 40 blocks away. */
        boolean reachable(Vec3 feet) {
            return !column() || min.add(.5, 64.5, .5).distanceTo(feet) <= 40;
        }
    }

    static final class Match {
        final RoomCatalog.Room room;
        final int top;
        final Set<Integer> cells = new LinkedHashSet<>();
        final Set<Integer> candidates = new LinkedHashSet<>();
        final Set<Vec3> checked = new HashSet<>();
        List<Vec3> corners;
        List<Integer> turns = List.of();
        RoomInfo info;
        int rounds;
        boolean failed;

        Match(RoomCatalog.Room room, int top) {
            this.room = room;
            this.top = top;
        }

        void add(int cell) {
            if (!cells.add(cell)) return;
            if (room.shape().equals("2x2") && cells.size() == 3) cells.add(fourth());
            boolean whole = cells.size() == room.size();
            RoomFrame frame = null;
            if (whole) {
                turns = RoomFrame.turns(room.shape(), cells);
                corners = RoomFrame.corners(cells, top);
                if (turns.size() == 1) frame = RoomFrame.at(corners, turns.getFirst());
                candidates.clear();
            }
            info = new RoomInfo(room.name(), room.type(), room.shape(), cells, frame);
            if (!whole) {
                candidates.addAll(RoomGrid.neighbours(cell));
                candidates.removeAll(cells);
            }
        }

        /** The cell that makes three of a square whole. */
        private int fourth() {
            int x = 0, z = 0;
            for (int cell : cells) {
                x ^= cell % 6;
                z ^= cell / 6;
            }
            return x + 6 * z;
        }

        /** The corners of the roof where the blue clay may be. */
        List<Vec3> clay() { return turns.stream().map(turn -> corners.get(turn / 90)).toList(); }

        /**
         * One corner of the roof is blue, the others never are. In a room of several cells the last corner left is it,
         * even before it is read. Not in a single cell: Fairy has no clay at all.
         */
        void probe(Vec3 p, boolean blue) {
            checked.add(p);
            var left = clay().stream().filter(corner -> !checked.contains(corner)).toList();
            if (!blue && (left.size() != 1 || room.size() == 1)) {
                if (!left.isEmpty()) return;
                rounds++;
                failed = true;
                return;
            }
            info = new RoomInfo(room.name(), room.type(), room.shape(), cells, RoomFrame.at(corners, corners.indexOf(blue ? p : left.getFirst()) * 90));
        }

        /** Coming back to the room looks at the corners again. */
        void retry() {
            if (!failed) return;
            failed = false;
            checked.clear();
        }

        boolean finished() {
            return info.frame() != null || rounds >= 8 || failed;
        }
    }

    private final Map<Integer, RoomCatalog.Room> catalog;
    private final Map<String, Match> rooms = new HashMap<>();
    private final Map<Integer, Optional<RoomCore.Core>> cores = new HashMap<>();
    private final Map<Integer, Match> known = new HashMap<>();
    private final Map<Request, BlockArea> first = new HashMap<>();
    private final Set<Request> pending = new LinkedHashSet<>();
    private int here = -1;
    private long next;
    private Match current;
    private RoomCore.Core core;

    RoomScan(Map<Integer, RoomCatalog.Room> catalog) { this.catalog = catalog; }

    RoomScan restart() {
        var fresh = new RoomScan(catalog);
        fresh.next = next;
        return fresh;
    }

    Set<Request> requests() { return pending; }
    RoomCore.Core core() { return core; }
    Match current() { return current; }
    int cell() { return here; }

    void step(long tick, Vec3 feet, List<BlockArea> reads) {
        int cell = feet == null ? -1 : RoomGrid.cell(feet);
        if (here != cell) {
            cancel();
            here = cell;
            var again = known.get(cell);
            if (again != null) again.retry();
        }
        current = null;
        core = null;
        if (here < 0) return;
        if (!cores.containsKey(here)) {
            if (!pending.isEmpty()) consume(tick, feet, reads);
            if (pending.isEmpty() && !cores.containsKey(here)) request(tick, feet, here);
            if (!cores.containsKey(here)) return;
        }
        var value = cores.get(here).orElse(null);
        if (value == null || !RoomGrid.inside(feet, value.top())) {
            cancel();
            return;
        }
        core = value;
        var room = catalog.get(core.hash());
        if (room == null) return;
        current = known.get(here);
        if (current == null) attach(here, value, room);
        if (current.finished()) return;
        if (!pending.isEmpty()) consume(tick, feet, reads);
        if (tick < next || current.finished()) return;
        if (current.corners == null) {
            if (pending.size() >= 3) return;
            for (int n : current.candidates) {
                if (!cores.containsKey(n) && request(tick, feet, n)) return;
            }
        } else {
            for (var p : current.clay()) {
                if (!current.checked.contains(p) && offer(new Request(p, -1, tick), feet)) return;
            }
        }
    }

    private void attach(int cell, RoomCore.Core value, RoomCatalog.Room room) {
        var match = rooms.computeIfAbsent(room.name(), ignored -> new Match(room, value.top()));
        match.add(cell);
        known.put(cell, match);
        cores.put(cell, Optional.of(value));
        if (cell == here) current = match;
    }

    private boolean request(long tick, Vec3 feet, int cell) {
        return tick >= next && offer(new Request(RoomGrid.centre(cell, 12), cell, tick), feet);
    }

    private boolean offer(Request candidate, Vec3 feet) {
        if (!candidate.reachable(feet)) return false;
        for (var r : pending) if (r.min.equals(candidate.min)) return false;
        pending.add(candidate);
        next = candidate.started + 10;
        return true;
    }

    private void consume(long tick, Vec3 feet, List<BlockArea> reads) {
        for (var it = pending.iterator(); it.hasNext();) {
            var r = it.next();
            BlockArea area = null;
            for (var a : reads) {
                if (a.min().equals(r.min) && a.sizeX() == 1 && a.sizeZ() == 1
                        && a.sizeY() == (r.column() ? 129 : 1)) {
                    area = a;
                    break;
                }
            }
            if (area == null) {
                first.remove(r);
                if (tick - r.started < 20 && r.reachable(feet)) continue;
                // Keep missing chunks from starving other reachable neighbours.
                if (r.column() && r.cell != here) {
                    current.candidates.remove(r.cell);
                    current.candidates.add(r.cell);
                }
            } else if (!r.column()) {
                var p = r.min;
                current.probe(p, area.at((int) p.x(), (int) p.y(), (int) p.z())
                        .orElseThrow().equals("minecraft:blue_terracotta"));
            } else {
                // MobState retains the same snapshot between reads. Never count it twice.
                var prior = first.put(r, area);
                if (prior == area || !area.equals(prior)) continue;
                var result = RoomCore.read(area.ids().reversed());
                if (r.cell == here) cores.put(here, result);
                else if (result.isPresent() && current.room.equals(catalog.get(result.get().hash()))) {
                    attach(r.cell, result.get(), current.room);
                    if (current.candidates.isEmpty()) {
                        cancel();
                        return;
                    }
                } else current.candidates.remove(r.cell);
            }
            first.remove(r);
            it.remove();
        }
    }

    private void cancel() {
        pending.clear();
        first.clear();
    }
}
