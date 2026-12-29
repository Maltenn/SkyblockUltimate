package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import java.util.stream.Collectors;

final class RoomMarkBook {
    static final int MAX = 600, PACKS = 20;
    static final Set<String> ROOMS = RoomCatalog.CORES.values().stream().map(RoomCatalog.Room::name)
            .collect(Collectors.toUnmodifiableSet());
    private static final int PER_ROOM = 24, PER_BOSS = 100;
    /** Packs of other mods are counted apart, so that they never take the room of what the player marks and finds. */
    static final int FOREIGN = 3000, FOREIGN_ROOM = 60;
    private final List<RoomMark> marks = new ArrayList<>();
    private final Set<String> off = new TreeSet<>();
    /** The height of the roof in rooms that marks of another mod have waited for. */
    private final Map<String, Integer> tops = new TreeMap<>();
    private String current = RoomMark.MINE;

    static boolean known(String room) { return ROOMS.contains(room) || BossRoom.is(room); }

    /** A boss room holds the marks of all phases and classes. */
    private static int most(String room) { return BossRoom.is(room) ? PER_BOSS : PER_ROOM; }

    List<RoomMark> all() { return List.copyOf(marks); }

    List<RoomMark> inRoom(String room) {
        return marks.stream().filter(m -> m.room().equals(room)).toList();
    }

    void load(String text) {
        marks.clear();
        off.clear();
        tops.clear();
        current = RoomMark.MINE;
        var counts = new HashMap<String, Integer>();
        int own = 0;
        var waiting = new HashSet<RoomMark.Spot>();
        var packs = new HashSet<String>();
        var seen = new HashSet<RoomMark.Spot>();
        var placed = new HashSet<RoomMark.Spot>();
        for (String row : text.split(";")) {
            String[] f = row.split("\\|", -1);
            // No room is called "pack".
            if (f.length == 3 && f[0].equals("pack")) state(f[1], f[2]);
            if (f.length == 3 && f[0].equals("top") && ROOMS.contains(f[1]) && f[2].matches("\\d{1,3}")) tops.put(f[1], Integer.parseInt(f[2]));
            if (f.length != 8 && f.length != 12 && f.length != 14 || !known(f[0])) continue;
            try {
                int x = Integer.parseInt(f[2]), y = Integer.parseInt(f[3]), z = Integer.parseInt(f[4]), hits = Integer.parseInt(f[5]);
                var m = f.length == 8 ? new RoomMark(f[0], f[1], x, y, z, f[7], hits, f[6])
                        : new RoomMark(f[0], f[1], x, y, z, f[7], hits, f[6],
                                new RoomMarkLook(RoomMarkLook.color(f[9]), f[10], f[11]), f[8],
                                f.length == 14 ? f[12] : "", f.length == 14 ? f[13] : "");
                if (!m.learned() && !packs.contains(m.pack()) && packs.size() >= PACKS) continue;
                // A placed chest may stand on a learned one.
                String count = m.foreign() ? m.room() + "|" : m.room();
                int here = counts.getOrDefault(count, 0);
                if (m.foreign() ? marks.size() - own >= FOREIGN || here >= FOREIGN_ROOM : own >= MAX || here >= most(m.room())) continue;
                if (!(m.learned() ? seen : m.waiting() ? waiting : placed).add(m.spot())) continue;
                counts.put(count, here + 1);
                if (!m.foreign()) own++;
                marks.add(m);
                if (!m.learned()) packs.add(m.pack());
            } catch (IllegalArgumentException damaged) {
                // Keep unrelated rooms and intact rows.
            }
        }
    }

    private void state(String name, String state) {
        try {
            String pack = RoomMark.packName(name);
            if (state.equals("off") && off.size() < PACKS) off.add(pack);
            if (state.equals("use")) current = pack;
        } catch (IllegalArgumentException damaged) {
            // The pack stays on.
        }
    }

    String save() {
        var rows = new ArrayList<String>();
        for (var m : marks) {
            String row = m.room() + "|" + m.kind() + "|" + m.x() + "|" + m.y() + "|" + m.z() + "|" + m.hits() + "|" + m.source() + "|" + m.label();
            rows.add(m.plain() ? row : row + "|" + m.pack() + "|" + m.look().hex() + "|" + m.look().shape() + "|" + m.look().size()
                    + (m.limited() ? "|" + m.phase() + "|" + m.cls() : ""));
        }
        tops.forEach((room, top) -> rows.add("top|" + room + "|" + top));
        for (String pack : off) if (packs().containsKey(pack)) rows.add("pack|" + pack + "|off");
        if (!current.equals(RoomMark.MINE)) rows.add("pack|" + current + "|use");
        return String.join(";", rows);
    }

    /** Marks per pack, over all rooms, by name. */
    SortedMap<String, Integer> packs() {
        var packs = new TreeMap<String, Integer>();
        for (var m : marks) if (!m.learned()) packs.merge(m.pack(), 1, Integer::sum);
        return packs;
    }

    /** The saved spelling of a pack, whatever the case typed. */
    Optional<String> pack(String name) {
        return packs().keySet().stream().filter(name.strip()::equalsIgnoreCase).findFirst();
    }

    List<RoomMark> inPack(String pack) {
        return marks.stream().filter(m -> !m.learned() && m.pack().equals(pack)).toList();
    }

    String current() { return current; }

    /** New marks go here from now on. */
    String use(String name) {
        String pack = pack(name).orElseGet(() -> RoomMark.packName(name));
        room(pack);
        current = pack;
        off.remove(pack);
        return pack;
    }

    private void room(String pack) {
        if (!packs().containsKey(pack) && packs().size() >= PACKS) throw new IllegalArgumentException("At most " + PACKS + " packs");
    }

    boolean shown(RoomMark m) { return m.learned() || !off.contains(m.pack()); }

    boolean on(String pack) { return !off.contains(pack); }

    void show(String pack, boolean shown) {
        if (shown) off.remove(pack);
        else off.add(pack);
    }

    int removePack(String pack) {
        int before = marks.size();
        marks.removeIf(m -> !m.learned() && m.pack().equals(pack));
        off.remove(pack);
        if (current.equals(pack)) current = RoomMark.MINE;
        return before - marks.size();
    }

    /** Puts a changed mark where the old one was. False when the old one is gone. */
    boolean replace(RoomMark old, RoomMark next) {
        int at = marks.indexOf(old);
        if (at < 0) return false;
        if (!old.pack().equals(next.pack())) room(next.pack());
        marks.set(at, next);
        return true;
    }

    private boolean full(String room) {
        return own() >= MAX || inRoom(room).stream().filter(m -> !m.foreign()).count() >= most(room);
    }

    private long own() { return marks.stream().filter(m -> !m.foreign()).count(); }

    boolean place(String room, Vec3 p, String label) { return place(room, p, label, "mark"); }

    boolean place(String room, Vec3 p, String label, String kind) { return place(room, p, label, kind, ""); }

    /** @param phase of a boss fight a new mark belongs to, empty for the whole fight */
    boolean place(String room, Vec3 p, String label, String kind, String phase) {
        for (var m : inRoom(room)) {
            if (!m.learned() && m.position().equals(p)) {
                if (!shown(m)) throw new IllegalArgumentException("A mark of " + m.pack() + " is here, and that pack is off");
                if (kind.equals(RoomMark.WARP) && !m.warp()) {
                    replace(m, m.as(kind));
                    m = m.as(kind);
                }
                if (!label.isEmpty()) rename(m, label);
                return false;
            }
        }
        if (full(room)) throw new IllegalArgumentException("This room is full");
        room(current);
        off.remove(current);
        marks.add(new RoomMark(room, kind, (int) p.x(), (int) p.y(), (int) p.z(), label, 0, "own", RoomMarkLook.PLAIN, current, phase, ""));
        return true;
    }

    void rename(RoomMark m, String label) {
        marks.set(marks.indexOf(m), m.labelled(label));
    }

    void remove(RoomMark m) { marks.remove(m); }

    int clear(String room, String source) {
        int before = marks.size();
        marks.removeIf(m -> (room == null || m.room().equals(room)) && (source.equals("imported") ? m.imported() : m.source().equals(source)));
        return before - marks.size();
    }

    record Find(RoomMark mark, boolean fresh) {}

    /**
     * @param added those that are new, each as it is in the book
     * @param have on a block that has a mark already
     * @param over past the limits of a room or of the book, or outside the room
     */
    record Brought(List<RoomMark> added, int have, int over) {}

    /** Marks from a pack of another mod: what does not fit is left out, the rest comes. */
    Brought bring(List<RoomMark> incoming, boolean apply) {
        record Block(String room, boolean waiting, Vec3 position) {}
        var occupied = new HashSet<Block>();
        var counts = new HashMap<String, Integer>();
        int total = 0, have = 0, over = 0;
        for (var m : marks) {
            if (!m.learned()) occupied.add(new Block(m.room(), m.waiting(), m.position()));
            if (!m.foreign()) continue;
            counts.merge(m.room(), 1, Integer::sum);
            total++;
        }
        var added = new ArrayList<RoomMark>();
        var names = new HashMap<String, String>();
        for (var raw : incoming) {
            Integer top = tops.get(raw.room());
            RoomMark m = top == null ? raw : settled(raw, top).orElse(null);
            var block = m == null ? null : new Block(m.room(), m.waiting(), m.position());
            if (block != null && occupied.contains(block)) have++;
            else if (block == null || total >= FOREIGN || counts.getOrDefault(m.room(), 0) >= FOREIGN_ROOM) over++;
            else {
                occupied.add(block);
                counts.merge(m.room(), 1, Integer::sum);
                total++;
                added.add(m.in(names.computeIfAbsent(m.pack(), this::importName)));
            }
        }
        var packs = new HashSet<>(packs().keySet());
        for (var m : added) packs.add(m.pack());
        if (packs.size() > PACKS) throw new IllegalArgumentException("Would exceed " + PACKS + " packs");
        if (apply) {
            off.retainAll(packs().keySet());
            marks.addAll(added);
        }
        return new Brought(List.copyOf(added), have, over);
    }

    /** Empty when it lies above the roof or far below the room. */
    private static Optional<RoomMark> settled(RoomMark m, int top) {
        int y = m.y() - top;
        return RoomMark.inBounds(m.x(), y, m.z()) ? Optional.of(new RoomMark(m.room(), m.kind(), m.x(), y, m.z(), m.label(), 0,
                RoomMark.FOREIGN, m.look(), m.pack())) : Optional.empty();
    }

    /** The player stands in the room, so the marks that waited for its height get theirs. True when one did. */
    boolean settle(String room, int top) {
        if (marks.stream().noneMatch(m -> m.waiting() && m.room().equals(room))) return false;
        var occupied = new HashSet<Vec3>();
        for (var m : marks) if (!m.learned() && !m.waiting() && m.room().equals(room)) occupied.add(m.position());
        var next = new ArrayList<RoomMark>(marks.size());
        for (var m : marks) {
            if (!m.waiting() || !m.room().equals(room)) next.add(m);
            else settled(m, top).filter(s -> occupied.add(s.position())).ifPresent(next::add);
        }
        marks.clear();
        marks.addAll(next);
        tops.put(room, top);
        return true;
    }

    /** Takes back what an import added, also when it got its height, a look or a name since. A mark in another pack now stays. */
    int undo(List<RoomMark> added) {
        record Place(String room, String pack, Vec3 position) {}
        var gone = new HashSet<Place>();
        for (var m : added) {
            gone.add(new Place(m.room(), m.pack(), m.position()));
            Integer top = tops.get(m.room());
            if (m.waiting() && top != null) settled(m, top).ifPresent(s -> gone.add(new Place(s.room(), s.pack(), s.position())));
        }
        int before = marks.size();
        marks.removeIf(m -> m.imported() && gone.contains(new Place(m.room(), m.pack(), m.position())));
        off.retainAll(packs().keySet());
        return before - marks.size();
    }

    static double reach(String kind) {
        return switch (kind) {
            case "chest" -> 1;
            case "item" -> 3;
            case "bat" -> 8;
            default -> 0;
        };
    }

    /** Placed secrets near a find count as taken with it. True when one is new. */
    boolean take(String room, String type, Vec3 p, Set<RoomMark.Spot> taken) {
        String kind = type.equals("trapped_chest") ? "chest" : type;
        boolean fresh = false;
        for (var m : inRoom(room)) {
            if (!m.learned() && m.kind().equals(kind) && m.position().distanceTo(p) <= reach(kind)
                    && (!kind.equals("chest") || p.y() == m.y())) fresh |= taken.add(m.spot());
        }
        return fresh;
    }

    /** Empty for loot, a repeat this run or a find we cannot store. */
    Optional<Find> learn(String room, String type, Vec3 p, Set<RoomMark.Spot> taken, boolean learning) {
        return learn(room, type, p, taken, learning, false);
    }

    /** @param exact the place is known as a secret of its own, so one beside it is another */
    Optional<Find> learn(String room, String type, Vec3 p, Set<RoomMark.Spot> taken, boolean learning, boolean exact) {
        String kind = type.equals("trapped_chest") ? "chest" : type;
        double limit = exact ? 0 : reach(kind);
        RoomMark nearest = null;
        for (var m : inRoom(room)) {
            if (!m.learned()) continue;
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

    /**
     * Someone else's pack never mixes with one that holds the player's own marks: it gets a number, so
     * that removing it leaves those alone. A second copy of an imported pack joins the first.
     */
    private String importName(String name) {
        if (name.equalsIgnoreCase(RoomMark.MINE)) name = RoomMark.IMPORTED;
        String next = name;
        for (int n = 2; ; n++) {
            String known = pack(next).orElse(next);
            if (inPack(known).stream().noneMatch(m -> m.source().equals("own"))) return known;
            next = RoomMark.packName(name.substring(0, name.offsetByCodePoints(0, Math.min(13, name.codePointCount(0, name.length()))))) + " " + n;
        }
    }

    /** Stage the entire change, including duplicates within the code, before touching the book. */
    int merge(List<RoomMark> incoming, boolean apply) { return stage(incoming, apply).size(); }

    /** The same, with what was added. */
    List<RoomMark> stage(List<RoomMark> incoming, boolean apply) {
        var staged = new ArrayList<RoomMark>();
        var names = new HashMap<String, String>();
        var packs = new HashSet<>(packs().keySet());
        var counts = new HashMap<String, Integer>();
        record Block(String room, Vec3 position) {}
        var occupied = new HashSet<Block>();
        long own = own();
        for (var m : marks) {
            if (!m.waiting()) occupied.add(new Block(m.room(), m.position()));
            if (!m.foreign()) counts.merge(m.room(), 1, Integer::sum);
        }
        for (var m : incoming) {
            if (m.learned() || !occupied.add(new Block(m.room(), m.position()))) continue;
            if (counts.merge(m.room(), 1, Integer::sum) > most(m.room()))
                throw new IllegalArgumentException(m.room() + " would exceed " + most(m.room()) + " marks");
            if (own + staged.size() >= MAX)
                throw new IllegalArgumentException("Would exceed 600 marks");
            String pack = names.computeIfAbsent(m.pack(), this::importName);
            staged.add(new RoomMark(m.room(), m.kind(), m.x(), m.y(), m.z(), m.label(), 0, "imported", m.look(), pack, m.phase(), m.cls()));
            packs.add(pack);
            if (packs.size() > PACKS) throw new IllegalArgumentException("Would exceed " + PACKS + " packs");
        }
        if (apply) {
            // A pack that was off and lost all its marks starts over.
            off.retainAll(packs().keySet());
            marks.addAll(staged);
        }
        return staged;
    }
}
