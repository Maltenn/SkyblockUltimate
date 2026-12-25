package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.EffigyCatalog.Effigy;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.StringJoiner;

final class EffigyBook {
    static final int MATCH_RADIUS = 6;
    enum State { UNKNOWN, STANDING, BROKEN, DUE }

    static final class Slot {
        final int index;
        Effigy position;
        /** The bundled place, or null. {@link #position} is the player's own when there is one. */
        Effigy bundled;
        State state = State.UNKNOWN;
        long respawnAt;
        private long fallbackStart = -1;
        private long previousSeconds;
        private long lastCountdown = -1;
        private boolean warned;
        /** What the sidebar said last, or null; and whether nobody saw it break, so that the time is the longest it can be. */
        private Boolean said;
        boolean atMost;

        Slot(int index) { this.index = index; }

        long seconds(long now) { return Math.max(0, (respawnAt - now + 999) / 1000); }

        boolean soon(long now, long threshold) {
            long left = seconds(now);
            boolean crossed = !warned && left > 0 && left <= threshold && previousSeconds > threshold;
            previousSeconds = left;
            warned |= crossed;
            return crossed;
        }

        private void reset(State next) {
            state = next;
            respawnAt = previousSeconds = 0;
            fallbackStart = -1;
            lastCountdown = -1;
            warned = atMost = false;
        }
    }

    record Observation(Slot slot, State before, boolean learned, long previousDeadline) {
        boolean changed() { return learned || before != slot.state || previousDeadline != slot.respawnAt; }
    }

    final List<Slot> slots = List.of(new Slot(1), new Slot(2), new Slot(3), new Slot(4), new Slot(5), new Slot(6));
    private long fallbackMillis = 20 * 60_000L;

    static EffigyBook restore(List<Effigy> bundled, String learned) {
        var book = new EffigyBook();
        for (Effigy row : bundled) {
            Slot slot = book.slots.get(row.index() - 1);
            slot.position = row;
            slot.bundled = row;
        }
        for (String entry : learned.split(";")) {
            String[] xyz = entry.split(",", -1);
            if (xyz.length != 3) continue;
            try {
                Vec3 base = new Vec3(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]));
                Slot slot = book.locate(base);
                if (slot != null && (slot.position == null || slot.position.equals(slot.bundled))) learn(slot, base);
            } catch (NumberFormatException ignored) {
                // Keep the other discoveries.
            }
        }
        return book;
    }

    String learned() {
        var out = new StringJoiner(";");
        for (Slot slot : slots) {
            Effigy p = slot.position;
            if (p != null && !p.equals(slot.bundled)) out.add(p.x() + "," + p.y() + "," + p.z());
        }
        return out.toString();
    }

    void respawnMinutes(long minutes) {
        fallbackMillis = minutes * 60_000;
        for (Slot slot : slots) {
            if (slot.fallbackStart >= 0) slot.respawnAt = slot.fallbackStart + fallbackMillis;
        }
    }

    boolean near(Vec3 player) {
        for (Slot slot : slots) {
            Effigy p = slot.position;
            if (p != null && player.distanceTo(new Vec3(p.x(), p.y(), p.z())) <= 64) return true;
        }
        return false;
    }

    private Slot locate(Vec3 base) {
        Slot free = null, nearest = null;
        double best = Double.POSITIVE_INFINITY;
        for (Slot slot : slots) {
            Effigy p = slot.position;
            if (p == null) {
                if (free == null) free = slot;
                continue;
            }
            double horizontal = Math.hypot(base.x() - p.x(), base.z() - p.z());
            double vertical = Math.abs(base.y() - p.y());
            double distance = horizontal * horizontal + vertical * vertical;
            if (horizontal <= MATCH_RADIUS && vertical <= 8 && distance < best) {
                best = distance;
                nearest = slot;
            }
        }
        return nearest == null ? free : nearest;
    }

    private static void learn(Slot slot, Vec3 base) {
        slot.position = new Effigy(slot.index, (int) Math.floor(base.x()), (int) Math.floor(base.y()),
                (int) Math.floor(base.z()));
    }

    private record Tag(boolean standing, OptionalLong time) {}
    private final TextMemo<Tag> tags = new TextMemo<>(EffigyBook::parse);

    void beginScan() {
        tags.begin(EffigyPatterns.STANDING.compiled(), EffigyPatterns.RESPAWN.compiled(),
                EffigyPatterns.TIME.compiled());
    }

    private static Tag parse(String text) {
        if (EffigyPatterns.STANDING.compiled().matcher(text).matches()) return new Tag(true, OptionalLong.empty());
        var broken = EffigyPatterns.RESPAWN.compiled().matcher(text);
        return broken.matches() ? new Tag(false, EffigyTime.parse(broken.group("time"))) : null;
    }

    Observation observe(String text, Vec3 tag, long now) {
        Tag reading = tags.get(text);
        if (reading == null) return null;
        // Estimated two blocks from base to name tag, pending a recording.
        Vec3 base = new Vec3(Math.floor(tag.x()), Math.floor(tag.y()) - 2, Math.floor(tag.z()));
        Slot slot = locate(base);
        if (slot == null) return null;
        var hit = new Observation(slot, slot.state, slot.position == null, slot.respawnAt);
        if (hit.learned()) learn(slot, base);
        if (reading.standing()) {
            slot.reset(State.STANDING);
            return hit;
        }
        var time = reading.time();
        if (slot.state == State.DUE && time.orElse(0) == 0) return hit;
        boolean fresh = slot.state != State.BROKEN;
        if (fresh) {
            slot.reset(State.BROKEN);
            slot.fallbackStart = now;
            slot.respawnAt = now + fallbackMillis;
        }
        // Repeated identical reads must not keep pushing the deadline forward.
        if (time.isPresent() && slot.lastCountdown != time.getAsLong()) {
            slot.fallbackStart = -1;
            slot.atMost = false;
            slot.lastCountdown = time.getAsLong();
            slot.respawnAt = now + slot.lastCountdown;
        }
        if (fresh) slot.previousSeconds = slot.seconds(now);
        return hit;
    }

    /**
     * One symbol of the sidebar changed, or is read for the first time. A tag and the sidebar change a moment apart,
     * so an unchanged symbol says nothing against a tag.
     */
    Observation said(int index, boolean broken, long now) {
        Slot slot = slots.get(index);
        Boolean before = slot.said;
        slot.said = broken;
        if (before != null && before == broken || broken == (slot.state == State.BROKEN) && slot.state != State.UNKNOWN
                && slot.state != State.DUE) return null;
        var hit = new Observation(slot, slot.state, false, slot.respawnAt);
        slot.reset(broken ? State.BROKEN : State.STANDING);
        if (broken) {
            slot.fallbackStart = now;
            slot.respawnAt = now + fallbackMillis;
            slot.atMost = before == null;
            slot.previousSeconds = slot.seconds(now);
        }
        return hit;
    }

    /** The sidebar no longer shows them. */
    void silent() { slots.forEach(slot -> slot.said = null); }

    List<Slot> tick(long now) {
        List<Slot> due = new ArrayList<>();
        for (Slot slot : slots) {
            if (slot.state == State.BROKEN && now >= slot.respawnAt && slot.said != Boolean.TRUE) {
                slot.reset(State.DUE);
                due.add(slot);
            }
        }
        return due;
    }

    void resetStates() {
        silent();
        slots.forEach(slot -> slot.reset(State.UNKNOWN));
    }

    void forget() {
        for (Slot slot : slots) {
            slot.position = slot.bundled;
            if (slot.bundled == null) slot.reset(State.UNKNOWN);
        }
    }
}
