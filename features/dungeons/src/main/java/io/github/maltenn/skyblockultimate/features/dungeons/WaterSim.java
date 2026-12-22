package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.WaterBoard.*;

import java.util.*;

/** Synchronous fronts. Each cell must be fed again to stay wet, so cutting a
 * supply drains one layer at a time, including branches with multiple feeders. */
final class WaterSim {
    static final int FALL_TICKS = 4; // assumed; calibrate from the playtest recording; live calibration wins
    static final int SPREAD_TICKS = 4; // assumed; calibrate from the playtest recording; live calibration wins
    static final int DRAIN_TICKS = 4; // assumed; calibrate from the playtest recording; live calibration wins
    record Gate(int gate, int tick) {}

    final WaterBoard board;
    int tick, extended, closed, outlets, decisions, lastToggle;
    boolean source;
    private int quiet;
    private final BitSet wet = new BitSet(SIZE);
    private final BitSet fed = new BitSet(SIZE);
    private final int[] since = new int[SIZE];
    private final int[] lost = new int[SIZE];
    // Signed distance from the last vertical feed. Side streams cannot feed backwards.
    private final byte[] side = new byte[SIZE];
    private final byte[] incoming = new byte[SIZE];
    private final List<Gate> events = new ArrayList<>();

    WaterSim(WaterBoard board, int elapsed) {
        this.board = board;
        tick = elapsed;
        extended = board.extended;
        closed = board.closed;
        wet.or(board.wet);
        source = wet.get(ENTRY);
        for (int g = 0; g < 5; g++) if (wet.get(board.outlets[g])) outlets |= 1 << g;
        for (int i = wet.nextSetBit(0); i >= 0; i = wet.nextSetBit(i + 1)) {
            since[i] = tick;
            if (i == ENTRY || wet.get(i + WIDTH)) continue;
            for (int distance = 1; distance <= 7; distance++) {
                int l = i - distance, r = i + distance;
                if (l >= i / WIDTH * WIDTH && wet.get(l) && (l == ENTRY || wet.get(l + WIDTH))) {
                    side[i] = (byte) distance;
                    break;
                }
                if (r / WIDTH == i / WIDTH && wet.get(r) && (r == ENTRY || wet.get(r + WIDTH))) {
                    side[i] = (byte) -distance;
                    break;
                }
            }
        }
    }

    private WaterSim(WaterSim other) {
        board = other.board;
        copyFrom(other);
    }

    WaterSim snapshot() { return new WaterSim(this); }

    void copyFrom(WaterSim other) {
        tick = other.tick;
        source = other.source;
        extended = other.extended;
        closed = other.closed;
        outlets = other.outlets;
        lastToggle = other.lastToggle;
        quiet = other.quiet;
        wet.clear();
        wet.or(other.wet);
        System.arraycopy(other.since, 0, since, 0, SIZE);
        System.arraycopy(other.side, 0, side, 0, SIZE);
        System.arraycopy(other.lost, 0, lost, 0, SIZE);
        events.clear();
        if (!other.events.isEmpty()) events.addAll(other.events);
    }

    BitSet wet() { return (BitSet) wet.clone(); }
    List<Gate> gateEvents() { return List.copyOf(events); }
    boolean settled() { return quiet >= Math.max(DRAIN_TICKS, Math.max(FALL_TICKS, SPREAD_TICKS)); }

    void startWater() {
        source = true;
        quiet = 0;
        if (open(ENTRY)) soak(ENTRY, 0);
    }

    void stopWater() {
        source = false;
        quiet = 0;
    }

    void flip(int type) {
        if (type == WaterFrame.SOURCE) {
            if (source) stopWater();
            else startWater();
            return;
        }
        extended ^= 1 << type;
        quiet = 0;
        for (int i = wet.nextSetBit(0); i >= 0; i = wet.nextSetBit(i + 1)) {
            if (!open(i)) wet.clear(i);
        }
    }

    private boolean open(int i) {
        int cell = board.cells[i];
        return cell != WALL && (cell < 0 || (extended & (1 << cell)) == 0);
    }

    private int drop(int i, int direction) {
        for (int n = 1; n <= 5; n++) {
            int j = i + direction * n;
            if (j / WIDTH != i / WIDTH || !open(j)) break;
            if (open(j - WIDTH)) return n;
        }
        return 8;
    }

    private void feed(int i, int offset) {
        if (!fed.get(i) || Math.abs(incoming[i]) > Math.abs(offset)) incoming[i] = (byte) offset;
        fed.set(i);
    }

    private void flow(int i) {
        if (i < WIDTH) return;
        if (open(i - WIDTH)) {
            if (Math.abs(side[i]) <= 5 && tick - since[i] >= FALL_TICKS) feed(i - WIDTH, 0);
            return;
        }
        if (tick - since[i] < SPREAD_TICKS || Math.abs(side[i]) >= 7) return;
        int origin = i - side[i];
        int left = drop(origin, -1), right = drop(origin, 1);
        if (side[i] <= 0 && left <= right && i % WIDTH > 0 && open(i - 1)) feed(i - 1, side[i] - 1);
        if (side[i] >= 0 && right <= left && i % WIDTH < WIDTH - 1 && open(i + 1)) feed(i + 1, side[i] + 1);
    }

    private void adjacent(int i) {
        int type = board.cells[i];
        if (type >= 0) decisions |= 1 << type;
    }

    private void soak(int i, int offset) {
        wet.set(i);
        since[i] = tick;
        side[i] = (byte) offset;
        lost[i] = 0;
        quiet = 0;
        adjacent(i);
        if (i >= WIDTH) adjacent(i - WIDTH);
        if (i % WIDTH > 0) adjacent(i - 1);
        if (i % WIDTH < WIDTH - 1) adjacent(i + 1);
        if (i >= WIDTH && !open(i - WIDTH) && offset == 0) decisions |= board.types;
    }

    void step() { advance(1); }

    // Planner branches are aligned to flow pulses. Skip unchanged intermediate ticks
    // only when all three rates agree. Observations can arrive between pulses.
    void pulse() {
        int interval = FALL_TICKS == SPREAD_TICKS && FALL_TICKS == DRAIN_TICKS ? FALL_TICKS : 1;
        advance(interval);
    }

    private void advance(int interval) {
        tick += interval;
        quiet += interval;
        decisions = 0;
        fed.clear();
        if (source && open(ENTRY)) feed(ENTRY, 0);
        for (int i = wet.nextSetBit(0); i >= 0; i = wet.nextSetBit(i + 1)) flow(i);
        for (int i = wet.nextSetBit(0); i >= 0; i = wet.nextSetBit(i + 1)) {
            if (fed.get(i)) lost[i] = 0;
            else if ((lost[i] += interval) >= DRAIN_TICKS) {
                wet.clear(i);
                quiet = 0;
            }
        }
        for (int i = fed.nextSetBit(0); i >= 0; i = fed.nextSetBit(i + 1)) {
            if (!wet.get(i) || side[i] != incoming[i]) soak(i, incoming[i]);
        }
        for (int g = 0; g < 5; g++) {
            int bit = 1 << g;
            if (!wet.get(board.outlets[g])) outlets &= ~bit;
            else if ((outlets & bit) == 0) {
                outlets |= bit;
                closed ^= bit;
                events.add(new Gate(g, tick));
                lastToggle = tick;
            }
        }
    }

    void run(int untilTick) {
        while (tick < untilTick && !settled()) step();
        tick = Math.max(tick, untilTick);
    }
}
