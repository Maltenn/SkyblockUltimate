package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import java.util.ArrayList;
import java.util.List;

final class TunnelsFootprint {
    static final int LIMIT = 4000, BYTES = 65536;
    enum Area {
        TUNNELS("Glacite Tunnels", 0x8fe6ff), LAKE("Great Glacite Lake", 0x448eff),
        CAMP("Dwarven Base Camp", 0xffbd61), CENTER("Fossil Research Center", 0xbd9aff);

        // Fixed meaning colours identify areas independently of the theme.
        final String label;
        final ColorRef bright, dim;

        Area(String label, int rgb) {
            this.label = label;
            bright = ColorRef.argb(0x8c000000 | rgb);
            dim = ColorRef.argb(0x30000000 | rgb);
        }

        static Area of(String name) {
            if (MiningPatterns.GLACITE.compiled().matcher(name).matches()) {
                return LAKE.label.equalsIgnoreCase(name) ? LAKE : TUNNELS;
            }
            if (MiningPatterns.CAMP.compiled().matcher(name).matches()) return CAMP;
            return MiningPatterns.FOSSIL_CENTER.compiled().matcher(name).matches() ? CENTER : null;
        }
    }

    record Cell(int x, int z, Area area, int low, int high) {
        String encode() {
            return digit(x) + "," + digit(z) + "," + area.ordinal() + "," + digit(low) + "," + digit(high);
        }

        private static String digit(int n) { return Integer.toString(n, 36); }
    }

    // Open addressing, no deletions. Slots index the stable insertion order plus one.
    private final int[] slots = new int[8192];
    private final List<Cell> cells = new ArrayList<>();
    private int bytes = 3, borderSamples, borderSlot = -1;
    private long version;
    private boolean blocked;

    static int cell(double coord) { return Math.floorDiv((int) Math.floor(coord), 6); }
    int size() { return cells.size(); }
    Cell get(int i) { return cells.get(i); }
    long version() { return version; }
    boolean full() { return blocked || size() == LIMIT || bytes == BYTES; }

    void mark(int x, int z, Area area, int y) {
        put(x, z, area, y, y, false);
    }

    private void put(int x, int z, Area area, int low, int high, boolean loading) {
        if (full() || x < -1000 || x > 1000 || z < -1000 || z > 1000 || low > high) return;
        int key = (x << 16) | (z & 0xffff);
        int slot = (key * 0x9e3779b9) >>> 19;
        Cell old = null;
        while (slots[slot] != 0) {
            old = cells.get(slots[slot] - 1);
            if (old.x == x && old.z == z) break;
            slot = (slot + 1) & (slots.length - 1);
        }
        boolean exists = slots[slot] != 0;
        if (exists && loading) return;
        if (slot != borderSlot || area != Area.TUNNELS) borderSamples = 0;
        borderSlot = slot;
        if (exists) {
            if ((old.area == Area.CAMP || old.area == Area.CENTER) && area == Area.TUNNELS
                    && ++borderSamples <= 2) area = old.area;
            low = Math.min(low, old.low);
            high = Math.max(high, old.high);
            if (area == old.area && low == old.low && high == old.high) return;
        }
        Cell next = new Cell(x, z, area, low, high);
        // Canonical base-36 is ASCII. Only the changed entry needs measuring.
        int delta = next.encode().length() + (exists ? -old.encode().length() : size() == 0 ? 0 : 1);
        if (bytes + delta > BYTES) {
            blocked = true;
            return;
        }
        if (exists) cells.set(slots[slot] - 1, next);
        else {
            cells.add(next);
            slots[slot] = size();
        }
        bytes += delta;
        version++;
    }

    String save() {
        var out = new StringBuilder(bytes).append("v1;");
        for (Cell c : cells) {
            if (out.length() > 3) out.append(';');
            out.append(c.encode());
        }
        return out.toString();
    }

    static TunnelsFootprint load(String text) {
        var map = new TunnelsFootprint();
        if (!text.startsWith("v1;")) return map;
        Area[] areas = Area.values();
        for (int start = 3; start < text.length() && !map.full();) {
            int end = text.indexOf(';', start);
            if (end < 0) end = text.length();
            int from = start;
            start = end + 1;
            if (end - from > 64) continue;
            String[] f = text.substring(from, end).split(",", -1);
            if (f.length != 5) continue;
            try {
                int tag = Integer.parseInt(f[2], 36);
                if (tag >= 0 && tag < areas.length) {
                    map.put(Integer.parseInt(f[0], 36), Integer.parseInt(f[1], 36), areas[tag],
                            Integer.parseInt(f[3], 36), Integer.parseInt(f[4], 36), true);
                }
            } catch (NumberFormatException ignored) {
                // A damaged entry does not invalidate the rest of a shared map.
            }
        }
        return map;
    }
}
