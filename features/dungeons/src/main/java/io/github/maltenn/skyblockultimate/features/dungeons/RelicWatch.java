package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;

final class RelicWatch {
    static final int CORNER_SLACK = 1;
    static final long CONFIRM_MS = 2000;
    private static final RelicKind[] KINDS = RelicKind.values();

    record Carry(RelicKind kind, long start, boolean partial) {}
    record Placement(Carry carry, long millis, Double ticks) {}

    private Carry current;
    private Placement pending;
    private boolean seenInventory;

    Carry current() { return current; }

    static boolean eligible(String floor) { return floor.isEmpty() || floor.equals("M7"); }

    private RelicKind find(InventorySnapshot snapshot) {
        RelicKind found = null;
        int slot = Integer.MAX_VALUE;
        for (var entry : snapshot.slots().entrySet()) {
            String id = entry.getValue().id();
            if (!id.endsWith("_KING_RELIC")) continue;
            for (var kind : KINDS) {
                if (!kind.item.equals(id)) continue;
                if (current != null && current.kind == kind) return kind;
                if (entry.getKey() == 8 || slot != 8 && entry.getKey() < slot) {
                    slot = entry.getKey();
                    found = kind;
                }
            }
        }
        return found;
    }

    Placement inventory(String floor, InventorySnapshot snapshot, long now) {
        if (!eligible(floor)) {
            reset();
            return null;
        }
        var kind = find(snapshot);
        boolean partial = !seenInventory;
        seenInventory = true;
        if (pending != null) {
            long age = now - current.start - pending.millis;
            if (age < 0 || age > CONFIRM_MS) pending = null;
        }
        if (current != null && current.kind == kind) return null;
        var placed = pending;
        pending = null;
        current = kind == null ? null : new Carry(kind, now, partial);
        return placed;
    }

    void use(BlockUsed use, TickClock clock) {
        if (current == null || use.atMillis() < current.start) return;
        String id = use.block();
        if (!id.equals("minecraft:anvil") && !id.equals("minecraft:cauldron")
                && !(id.startsWith("minecraft:") && id.endsWith("_cauldron"))) return;
        var corner = current.kind.block.min();
        var p = use.position();
        if (Math.abs(p.x() - corner.x()) > CORNER_SLACK || Math.abs(p.y() - corner.y()) > CORNER_SLACK
                || Math.abs(p.z() - corner.z()) > CORNER_SLACK) return;
        var reading = clock.since(current.start, use.atMillis());
        pending = new Placement(current, use.atMillis() - current.start,
                reading.source() == TickClock.Source.CLIENT ? null : reading.ticks());
    }

    void clearCarry() {
        current = null;
        pending = null;
    }

    void reset() {
        clearCarry();
        seenInventory = false;
    }
}
