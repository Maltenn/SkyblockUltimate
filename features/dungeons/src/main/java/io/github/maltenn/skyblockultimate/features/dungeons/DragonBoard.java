package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.BodySeen;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class DragonBoard {
    static final String TYPE = "minecraft:ender_dragon";
    static final int DELAY = 100;
    enum State { DEAD, SPAWNING, ALIVE }
    record Choice(List<DragonKind> order, String side, long splitTicks) {}
    record Priority(DragonKind kind, boolean split) {}
    record Change(DragonKind kind, State state, boolean real, double seconds) {}

    static final class Slot {
        State state = State.DEAD;
        double spawnAt, aliveSince = Double.NaN, seen;
        int bodyId = -1;
        long health = -1, topHealth;
        Box box;
        boolean announced;

        long remaining(double now) { return Math.max(0, (long) Math.ceil(spawnAt - now)); }
    }

    final List<DragonKind> order = new ArrayList<>(5);
    final Queue<Change> changes = new ArrayDeque<>();
    private final Slot[] slots = new Slot[5];
    // A broken statue can precede removal of the corresponding body from the scan.
    private int[] retired = new int[8];
    private int retiredCount;

    private boolean retired(int id) {
        for (int i = 0; i < retiredCount; i++) if (retired[i] == id) return true;
        return false;
    }

    DragonBoard() {
        Arrays.setAll(slots, i -> new Slot());
    }

    Slot get(DragonKind k) { return slots[k.ordinal()]; }

    Change spawn(DragonKind k, double now) {
        var slot = get(k);
        if (slot.state != State.DEAD) return null;
        slot.state = State.SPAWNING;
        slot.spawnAt = now + DELAY;
        order.add(k);
        return new Change(k, slot.state, false, -1);
    }

    private void alive(DragonKind k, double now) {
        var slot = get(k);
        if (slot.state == State.DEAD) {
            slot.spawnAt = Double.NaN;
            order.add(k);
        } else {
            slot.aliveSince = Math.min(now, slot.spawnAt);
            changes.add(new Change(k, State.ALIVE, false, -1));
        }
        slot.state = State.ALIVE;
    }

    void tick(double now) {
        for (var k : DragonKind.ALL) {
            var s = get(k);
            if (s.state == State.SPAWNING && now >= s.spawnAt) alive(k, now);
        }
    }

    void bodies(List<BodySeen> bodies, double now) {
        for (int i = 0; i < bodies.size(); i++) {
            var body = bodies.get(i);
            if (!TYPE.equals(body.type()) || retired(body.id())) continue;
            var k = linked(body.id());
            if (k == null) {
                k = DragonKind.inBox(body.position());
                if (k == null || get(k).bodyId != -1 || body.health().orElse(1) <= 0) continue;
                if (get(k).state != State.ALIVE) alive(k, now);
            }
            var s = get(k);
            s.bodyId = body.id();
            s.seen = now;
            s.box = body.box();
            if (body.health().isPresent()) {
                double hp = body.health().getAsDouble();
                if (hp <= 0) remove(k, true, now);
                else {
                    s.health = Math.round(hp);
                    s.topHealth = Math.max(s.topHealth, s.health);
                }
            }
        }
        for (var k : DragonKind.ALL) {
            var s = get(k);
            if (s.bodyId != -1 && now - s.seen >= 50) remove(k, false, now);
        }
    }

    private DragonKind linked(int id) {
        for (var k : DragonKind.ALL) if (get(k).bodyId == id) return k;
        return null;
    }

    void confirmed(int id, double now) {
        var k = linked(id);
        if (k != null) remove(k, true, now);
    }

    void statue(Vec3 corner) {
        for (var k : DragonKind.ALL) if (k.statue.equals(corner)) remove(k, false, Double.NaN);
    }

    private void remove(DragonKind k, boolean real, double now) {
        if (!order.remove(k)) return;
        var slot = get(k);
        if (slot.bodyId != -1 && (real || Double.isNaN(now))) {
            if (retiredCount == retired.length) retired = Arrays.copyOf(retired, retiredCount * 2);
            retired[retiredCount++] = slot.bodyId;
        }
        double seconds = real && Double.isFinite(slot.aliveSince) ? (now - slot.aliveSince) / 20 : -1;
        changes.add(new Change(k, State.DEAD, real, seconds));
        slots[k.ordinal()] = new Slot();
    }

    int count(State state) {
        int n = 0;
        for (var s : slots) if (s.state == state) n++;
        return n;
    }

    boolean danger() { return count(State.ALIVE) == 4 && count(State.SPAWNING) == 1; }

    Priority priority(Choice choice) {
        State target = count(State.SPAWNING) > 0 ? State.SPAWNING : State.ALIVE;
        DragonKind earliest = null, first = null, second = null;
        for (int i = 0; i < order.size(); i++) {
            var k = order.get(i);
            if (get(k).state != target) continue;
            if (earliest == null) {
                earliest = first = k;
                continue;
            }
            if (!(Math.abs(get(k).spawnAt - get(earliest).spawnAt) <= choice.splitTicks)) continue;
            int rank = choice.order.indexOf(k);
            if (rank < choice.order.indexOf(first)) {
                second = first;
                first = k;
            } else if (second == null || rank < choice.order.indexOf(second)) second = k;
        }
        return new Priority(switch (choice.side) {
            case "first" -> first;
            case "second" -> second == null ? first : second;
            default -> earliest;
        }, second != null);
    }
}
