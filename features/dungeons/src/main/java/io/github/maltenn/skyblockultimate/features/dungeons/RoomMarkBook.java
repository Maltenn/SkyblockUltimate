package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import java.util.stream.Collectors;

final class RoomMarkBook {
    static final int MAX = 600;
    static final Set<String> ROOMS = RoomCatalog.CORES.values().stream().map(RoomCatalog.Room::name)
            .collect(Collectors.toUnmodifiableSet());
    private final List<RoomMark> marks = new ArrayList<>();

    List<RoomMark> all() { return List.copyOf(marks); }

    List<RoomMark> inRoom(String room) {
        return marks.stream().filter(m -> m.room().equals(room)).toList();
    }

    void load(String text) {
        marks.clear();
        var seen = new HashSet<RoomMark.Spot>();
        for (String row : text.split(";")) {
            if (marks.size() == MAX) break;
            String[] f = row.split("\\|", -1);
            if (f.length != 8 || !ROOMS.contains(f[0])) continue;
            try {
                var m = new RoomMark(f[0], f[1], Integer.parseInt(f[2]), Integer.parseInt(f[3]),
                        Integer.parseInt(f[4]), f[7], Integer.parseInt(f[5]), f[6]);
                if (seen.add(m.spot()) && !full(m.room())) marks.add(m);
            } catch (IllegalArgumentException damaged) {
                // Keep unrelated rooms and intact rows.
            }
        }
    }

    String save() {
        return marks.stream().map(m -> m.room() + "|" + m.kind() + "|" + m.x() + "|" + m.y() + "|"
                + m.z() + "|" + m.hits() + "|" + m.source() + "|" + m.label()).collect(Collectors.joining(";"));
    }

    private boolean full(String room) {
        return marks.size() >= MAX || inRoom(room).size() >= 24;
    }

    boolean place(String room, Vec3 p, String label) {
        for (var m : inRoom(room)) {
            if (!m.learned() && m.position().equals(p)) {
                rename(m, label);
                return false;
            }
        }
        if (full(room)) throw new IllegalArgumentException("This room is full");
        marks.add(new RoomMark(room, "mark", (int) p.x(), (int) p.y(), (int) p.z(), label, 0, "own"));
        return true;
    }

    void rename(RoomMark m, String label) {
        marks.set(marks.indexOf(m), new RoomMark(m.room(), m.kind(), m.x(), m.y(), m.z(), label, m.hits(), "own"));
    }

    void remove(RoomMark m) { marks.remove(m); }

    int clear(String room, String source) {
        int before = marks.size();
        marks.removeIf(m -> (room == null || m.room().equals(room)) && m.source().equals(source));
        return before - marks.size();
    }

    record Find(RoomMark mark, boolean fresh) {}

    /** Empty for loot, a repeat this run or a find we cannot store. */
    Optional<Find> learn(String room, String type, Vec3 p, Set<RoomMark.Spot> taken, boolean learning) {
        String kind = type.equals("trapped_chest") ? "chest" : type;
        double limit = switch (kind) {
            case "chest" -> 1;
            case "item" -> 3;
            case "bat" -> 8;
            default -> 0;
        };
        RoomMark nearest = null;
        for (var m : inRoom(room)) {
            double distance = m.position().distanceTo(p);
            if (kind.equals("item") && m.kind().equals("chest") && distance <= 3) return Optional.empty();
            if (!kind.equals(m.kind()) || distance > limit || (kind.equals("chest") && p.y() != m.y())) continue;
            nearest = m;
            limit = distance;
        }
        if (nearest != null) {
            if (!taken.add(nearest.spot())) return Optional.empty();
            if (learning && nearest.hits() < Integer.MAX_VALUE) {
                var updated = new RoomMark(room, kind, nearest.x(), nearest.y(), nearest.z(),
                        nearest.label(), nearest.hits() + 1, "learned");
                marks.set(marks.indexOf(nearest), updated);
                nearest = updated;
            }
            return Optional.of(new Find(nearest, false));
        }
        if (!learning || full(room) || !RoomMark.inBounds((int) p.x(), (int) p.y(), (int) p.z()))
            return Optional.empty();
        var mark = new RoomMark(room, kind, (int) p.x(), (int) p.y(), (int) p.z(), "", 1, "learned");
        if (!taken.add(mark.spot())) return Optional.empty();
        marks.add(mark);
        return Optional.of(new Find(mark, true));
    }

    /** Stage the entire change, including duplicates within the code, before touching the book. */
    int merge(List<RoomMark> incoming, boolean apply) {
        var staged = new ArrayList<RoomMark>();
        var counts = new HashMap<String, Integer>();
        record Block(String room, Vec3 position) {}
        var occupied = new HashSet<Block>();
        for (var m : marks) {
            occupied.add(new Block(m.room(), m.position()));
            counts.merge(m.room(), 1, Integer::sum);
        }
        for (var m : incoming) {
            if (m.learned() || !occupied.add(new Block(m.room(), m.position()))) continue;
            if (counts.merge(m.room(), 1, Integer::sum) > 24)
                throw new IllegalArgumentException(m.room() + " would exceed 24 marks");
            if (marks.size() + staged.size() >= MAX)
                throw new IllegalArgumentException("Would exceed 600 marks");
            staged.add(new RoomMark(m.room(), "mark", m.x(), m.y(), m.z(), m.label(), 0, "imported"));
        }
        if (apply) marks.addAll(staged);
        return staged.size();
    }
}
