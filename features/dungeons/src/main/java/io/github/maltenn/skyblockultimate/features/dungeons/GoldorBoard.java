package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.*;

final class GoldorBoard {
    enum Kind {
        TERMINAL("Terminal", GoldorPatterns.TERMINAL, 0xFF9ECE6A),
        LEVER("Lever", GoldorPatterns.LEVER, 0xFFE0AF68),
        DEVICE("Device", GoldorPatterns.DEVICE, 0xFF7AA2F7);

        final String label;
        final TextPattern tag;
        final int color;

        Kind(String label, TextPattern tag, int color) {
            this.label = label;
            this.tag = tag;
            this.color = color;
        }

        String id() { return name().toLowerCase(Locale.ROOT); }
    }

    record Player(String name, int terminals, int levers, int devices, int early) {
        int tasks() { return terminals + levers + devices; }

        Player add(Kind kind, boolean ahead) {
            return new Player(name, terminals + (kind == Kind.TERMINAL ? 1 : 0),
                    levers + (kind == Kind.LEVER ? 1 : 0), devices + (kind == Kind.DEVICE ? 1 : 0),
                    early + (ahead ? 1 : 0));
        }
    }

    record Section(int number, int done, int total, int terminals, int levers, boolean device, boolean gate) {
        int left() { return total - done; }
        int unknown() { return done - terminals - levers - (device ? 1 : 0); }
        String gateState() { return number == 4 ? "none" : gate ? "destroyed" : "closed"; }
        String state() { return left() > 0 ? "working" : gate || number == 4 ? "done" : "waiting_gate"; }
        String remaining() {
            if (unknown() > 0) return "unknown";
            if (!device) return "device";
            return levers < 2 ? "lever" : "terminal";
        }
    }

    record Change(Section current, boolean early, boolean last, Section finished, int mine) {}

    private final Map<String, Player> tally = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final Queue<String> pending = new ArrayDeque<>();
    private final List<String> actors = new ArrayList<>();
    private int number, done, total, terminals, levers, available;
    private boolean gate, device, ended, warned, unsure;

    GoldorBoard(boolean known) {
        start(known ? 1 : 0);
    }

    private void start(int section) {
        number = section;
        total = number == 2 ? 8 : 7;
        terminals = levers = done = 0;
        gate = device = warned = false;
        actors.clear();
        // Devices reported early in this section can only fill gaps in subsequent sections.
        available = pending.size();
    }

    Section section() { return new Section(number, done, total, terminals, levers, device, gate); }
    boolean ended() { return ended; }

    /** After a disconnect: the team may be in a later section by now. */
    void resume() { unsure = number > 0; }
    boolean unsure() { return unsure; }
    /** An open task of this section was seen, so it still runs. */
    void confirm() { unsure = false; }

    int tasks() { return tally.values().stream().mapToInt(Player::tasks).sum(); }
    int mine(String self) { return tally.containsKey(self) ? tally.get(self).tasks() : 0; }

    List<Player> players(String self) {
        return tally.values().stream().sorted(Comparator.comparing((Player p) -> !p.name.equalsIgnoreCase(self))
                .thenComparing(Comparator.comparingInt(Player::tasks).reversed())).toList();
    }

    Change progress(String name, Kind kind, int count, int size, String self) {
        if (ended || size < 3 || count < 0 || count > size || count == 0 && kind != Kind.DEVICE) return null;
        boolean other = number != 0 && size != total;
        boolean early = count == done && !other && kind == Kind.DEVICE;
        Change boundary = null;
        if (!early && (count <= done || other)) {
            if (number != 4) boundary = finish(self);
            else if (size == 8) start(2);
            else return null;
        }
        if (size == 8) {
            number = 2;
            unsure = false;
        } else if (number == 2 || unsure && count > done + 1) {
            // Missed too much to tell the sections of seven apart.
            number = 0;
            unsure = false;
        }
        total = size;
        tally.computeIfAbsent(name, key -> new Player(key, 0, 0, 0, 0));
        tally.put(name, tally.get(name).add(kind, early));
        if (early) {
            pending.add(name);
        } else {
            done = count;
            actors.add(name);
            switch (kind) {
                case TERMINAL -> terminals = Math.min(total - 3, terminals + 1);
                case LEVER -> levers = Math.min(2, levers + 1);
                case DEVICE -> device = true;
            }
            if (available > 0 && !device && section().unknown() > 0) {
                actors.add(pending.remove());
                available--;
                device = true;
            }
        }
        if (done == total && (gate || number == 4)) return finish(self);
        boolean last = !warned && done == total - 1;
        warned |= last;
        return new Change(section(), early, last, boundary == null ? null : boundary.finished,
                boundary == null ? 0 : boundary.mine);
    }

    Change destroy(String self) {
        if (ended || gate || number == 4) return null;
        gate = true;
        return done == total ? finish(self) : new Change(section(), true, false, null, 0);
    }

    Change finish(String self) {
        if (ended) return null;
        Section completed = section();
        int mine = (int) actors.stream().filter(self::equalsIgnoreCase).count();
        if (number == 4) ended = true;
        else start(number == 0 ? 0 : number + 1);
        return new Change(completed, false, false, completed, mine);
    }
}
