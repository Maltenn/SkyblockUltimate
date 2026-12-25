package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.BodySeen;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class DragonBoard {
    static final String TYPE = "minecraft:ender_dragon";
    static final int DELAY = 100;
    /** Ticks a broken statue waits for the health of its dragon to reach zero, and a kill for its statue. */
    static final int SETTLE = 40;
    /** Ticks without a body after which a dragon we thought alive no longer is. */
    private static final int GONE = 50, NEVER_SEEN = 100, AGAIN = 20;
    enum State { DEAD, SPAWNING, ALIVE }
    /**
     * @param together    where everyone goes without a split
     * @param split       one team takes the first of these, the other the last
     * @param power       from this Power on the party splits
     * @param purplePower the same when Purple is one of the two
     */
    record Choice(List<DragonKind> together, List<DragonKind> split, String side, long splitTicks,
            double power, double purplePower) {}
    record Priority(DragonKind kind, boolean split) {}
    record Change(DragonKind kind, State state, boolean real, double seconds) {}
    /** A kill whose statue has or has not broken. */
    record Verdict(DragonKind kind, boolean counted) {}

    static final class Slot {
        State state = State.DEAD;
        double spawnAt, aliveSince = Double.NaN, since, seen;
        int bodyId = -1;
        long health = -1, topHealth;
        Box box;
        boolean announced, high, sprayed;

        long remaining(double now) { return Math.max(0, (long) Math.ceil(spawnAt - now)); }
    }

    /** The statue broke before the dragon was seen to die. */
    private record Broken(DragonKind kind, int id, double aliveSince, double until) {}

    final List<DragonKind> order = new ArrayList<>(5);
    final Queue<Change> changes = new ArrayDeque<>();
    final Queue<Verdict> verdicts = new ArrayDeque<>();
    private final Slot[] slots = new Slot[5];
    private final EnumSet<DragonKind> done = EnumSet.noneOf(DragonKind.class);
    private final EnumMap<DragonKind, Double> judged = new EnumMap<>(DragonKind.class);
    private final List<Broken> broken = new ArrayList<>();
    private final Map<Integer, DragonKind> known = new HashMap<>();
    // A broken statue can precede removal of the corresponding body from the scan.
    private final Set<Integer> retired = new HashSet<>();
    private boolean statues;
    private int admissions;

    DragonBoard() {
        Arrays.setAll(slots, i -> new Slot());
    }

    Slot get(DragonKind k) { return slots[k.ordinal()]; }

    /** Statues broken since this board began. */
    int done() { return done.size(); }

    Change spawn(DragonKind k, double now) {
        var slot = get(k);
        if (slot.state == State.ALIVE && now - Math.max(slot.seen, slot.since) >= AGAIN) {
            // The same colour spawns again, so the last one is dead even if nobody saw it.
            remove(k, false, now);
            slot = get(k);
        }
        if (slot.state != State.DEAD) return null;
        slot.state = State.SPAWNING;
        slot.spawnAt = now + DELAY;
        order.add(k);
        judged.remove(k);
        return new Change(k, slot.state, false, -1);
    }

    private void alive(DragonKind k, double now) {
        var slot = get(k);
        slot.since = now;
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
        for (var it = broken.iterator(); it.hasNext();) {
            var b = it.next();
            if (now < b.until) continue;
            it.remove();
            changes.add(new Change(b.kind, State.DEAD, false, -1));
        }
        if (!judged.isEmpty()) {
            for (var k : DragonKind.ALL) {
                Double until = judged.get(k);
                if (until == null || now < until) continue;
                judged.remove(k);
                // Without one statue seen breaking, a missing one proves nothing.
                if (statues && !done.contains(k)) verdicts.add(new Verdict(k, false));
            }
        }
    }

    void bodies(List<BodySeen> bodies, double now) {
        for (int i = 0; i < bodies.size(); i++) {
            var body = bodies.get(i);
            if (!TYPE.equals(body.type())) continue;
            if (retired.contains(body.id())) {
                if (body.health().orElse(1) <= 0) confirmed(body.id(), now);
                continue;
            }
            var k = linked(body.id());
            if (k == null) {
                // A dragon that left our view keeps its id and may be anywhere when it returns.
                k = known.getOrDefault(body.id(), DragonKind.inBox(body.position()));
                if (k == null || get(k).bodyId != -1 || body.health().orElse(1) <= 0) continue;
                if (get(k).state != State.ALIVE) alive(k, now);
            }
            var s = get(k);
            s.bodyId = body.id();
            known.put(body.id(), k);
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
            if (s.bodyId != -1 ? now - s.seen >= GONE
                    : s.state == State.ALIVE && !known.isEmpty() && now - s.since >= NEVER_SEEN) remove(k, false, now);
        }
    }

    private DragonKind linked(int id) {
        for (var k : DragonKind.ALL) if (get(k).bodyId == id) return k;
        return null;
    }

    void confirmed(int id, double now) {
        var k = linked(id);
        if (k != null) {
            remove(k, true, now);
            return;
        }
        for (var it = broken.iterator(); it.hasNext();) {
            var b = it.next();
            if (b.id != id) continue;
            it.remove();
            changes.add(new Change(b.kind, State.DEAD, true, seconds(b.aliveSince, now)));
        }
    }

    /** True when this block belongs to a statue and its dragon is through. */
    boolean statue(Vec3 corner, double now) {
        var k = DragonKind.atStatue(corner);
        if (k == null) return false;
        count(k);
        removeBroken(k, now);
        return true;
    }

    /** The Wither King admits a kill. He does not say which one, so it is the one still in doubt. */
    void admitted(double now) {
        if (++admissions <= done.size()) return;
        DragonKind only = null;
        for (var k : judged.keySet()) {
            if (done.contains(k)) continue;
            if (only != null) return;
            only = k;
        }
        if (only != null) count(only);
    }

    private void count(DragonKind k) {
        statues = true;
        judged.remove(k);
        if (done.add(k)) verdicts.add(new Verdict(k, true));
    }

    /** Off the board at once. Whether it was a timed kill is known when its health reaches zero. */
    private void removeBroken(DragonKind k, double now) {
        var slot = get(k);
        if (slot.bodyId == -1) {
            remove(k, false, now);
            return;
        }
        order.remove(k);
        retired.add(slot.bodyId);
        broken.add(new Broken(k, slot.bodyId, slot.aliveSince, now + SETTLE));
        slots[k.ordinal()] = new Slot();
    }

    private void remove(DragonKind k, boolean real, double now) {
        if (!order.remove(k)) return;
        var slot = get(k);
        if (real) {
            retired.add(slot.bodyId);
            if (!done.contains(k)) judged.put(k, now + SETTLE);
        }
        changes.add(new Change(k, State.DEAD, real, real ? seconds(slot.aliveSince, now) : -1));
        slots[k.ordinal()] = new Slot();
    }

    private static double seconds(double aliveSince, double now) {
        return Double.isFinite(aliveSince) ? (now - aliveSince) / 20 : -1;
    }

    int count(State state) {
        int n = 0;
        for (var s : slots) if (s.state == state) n++;
        return n;
    }

    boolean danger() { return count(State.ALIVE) == 4 && count(State.SPAWNING) == 1; }

    /** The dragon to go to: the one that spawns next, or among several at once the one of this player's team. */
    Priority priority(Choice choice, OptionalDouble power) {
        State target = count(State.SPAWNING) > 0 ? State.SPAWNING : State.ALIVE;
        var group = new ArrayList<DragonKind>(5);
        for (var k : order) {
            if (get(k).state != target) continue;
            if (group.isEmpty() || Math.abs(get(k).spawnAt - get(group.getFirst()).spawnAt) <= choice.splitTicks) {
                group.add(k);
            }
        }
        if (group.size() < 2) return new Priority(group.isEmpty() ? null : group.getFirst(), false);
        double need = group.contains(DragonKind.PURPLE) ? Math.min(choice.power, choice.purplePower) : choice.power;
        // Unknown Power is not low Power.
        boolean split = !"none".equals(choice.side) && power.orElse(need) >= need;
        var rank = Comparator.<DragonKind>comparingInt((split ? choice.split : choice.together)::indexOf);
        return new Priority(split && "second".equals(choice.side) ? Collections.max(group, rank)
                : Collections.min(group, rank), split);
    }
}
