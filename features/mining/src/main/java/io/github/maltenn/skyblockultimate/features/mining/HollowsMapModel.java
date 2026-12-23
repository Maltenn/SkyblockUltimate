package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.HollowsGrid.*;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

record HollowsMapModel(List<HollowsZone> zones, BitSet walked, List<Pin> pins, int compass,
                       int player, String heading, HollowsZone here, boolean below, String wanted,
                       int size, HollowsSearch search, String missing, boolean tracking, int turn, HollowsTerrain terrain) {
    /** Not turned. Otherwise the heading in steps of 15 degrees, clockwise from north. */
    static final int NORTH_UP = -1, STEPS = 24;
    private static final int[] SEEN = {0x40, 0x68, 0x94, 0xd0};
    static final HollowsMapModel PREVIEW = preview();

    /** Whole cells only. */
    HollowsMapModel(List<HollowsZone> zones, BitSet walked, List<Pin> pins, int compass, int player, String heading,
                    HollowsZone here, boolean below, String wanted, int size, HollowsSearch search, String missing,
                    boolean tracking, int turn) {
        this(zones, walked, pins, compass, player, heading, here, below, wanted, size, search, missing, tracking, turn,
                HollowsTerrain.NONE);
    }

    record Pin(HollowsPlace place, int start, boolean unsure, long meters, String arrow) {
        boolean covers(int i) {
            int d = i - start;
            return d == 0 || place.area && (d == 1 || d == SIDE || d == SIDE + 1);
        }
    }

    static int turn(double yaw) {
        return Math.floorMod((int) Math.round((yaw + 180) * STEPS / 360), STEPS);
    }

    private static double degrees(int turn) { return turn == NORTH_UP ? 0 : turn * 360.0 / STEPS; }

    /** The way north points on a turned map. */
    String north() { return ZoneCard.octant(-degrees(turn)); }

    static String facing(double yaw) { return ZoneCard.octant(yaw + 180); }

    private static int origin(double coordinate) {
        int c = cell(coordinate);
        return Math.clamp(coordinate < centre(c) ? c - 1 : c, 0, SIDE - 2);
    }

    static List<Pin> pins(Map<HollowsPlace, HollowsBook.Spot> spots, Vec3 feet, int turn) {
        var result = new ArrayList<Pin>();
        spots.forEach((place, spot) -> {
            Vec3 p = spot.pos();
            int start = place.area ? origin(p.z()) * SIDE + origin(p.x()) : index(p.x(), p.z());
            boolean unsure = spot.evidence() == HollowsBook.Evidence.AREA_ENTRY
                    || spot.evidence() == HollowsBook.Evidence.CHAT_SHARE;
            double angle = Math.toDegrees(Math.atan2(p.x() - feet.x(), feet.z() - p.z()));
            result.add(new Pin(place, start, unsure, Math.round(p.distanceTo(feet)), ZoneCard.octant(angle - degrees(turn))));
        });
        result.sort(Comparator.comparingLong(Pin::meters));
        return List.copyOf(result);
    }

    ColorRef color(int i) {
        return i == player ? ThemeTokens.TEXT : ground(i);
    }

    /** Without the player. */
    ColorRef ground(int i) {
        if (i == compass) return Tone.WARNING.color();
        Pin estimate = null;
        for (int k = 0; k < pins.size(); k++) {
            Pin pin = pins.get(k);
            if (!pin.covers(i)) continue;
            if (!pin.unsure) return tint(pin.place.argb, 255);
            if (estimate == null) estimate = pin;
        }
        if (estimate != null) return tint(estimate.place.argb, 0x99);
        HollowsZone zone = zones.get(i);
        int alpha = walked.get(i) ? 0x8c : 0x30;
        return tint(zone.argb, wanted.contains(zone.label) ? alpha + 0x20 : alpha);
    }

    /** One square of the caves: higher is brighter, and the Magma Fields show only from below. */
    ColorRef square(int s) {
        int i = s / HollowsTerrain.SIDE / HollowsTerrain.PART * SIDE + s % HollowsTerrain.SIDE / HollowsTerrain.PART;
        if (i == player || i == compass) return color(i);
        for (int k = 0; k < pins.size(); k++) if (pins.get(k).covers(i)) return color(i);
        if (below && terrain.magma(s)) return shade(0xb0 << 24 | HollowsZone.MAGMA.argb & 0xffffff);
        HollowsZone zone = zones.get(i);
        int level = below ? 0 : terrain.level(s);
        int alpha = level == 0 && !walked.get(i) ? 0x30 : SEEN[level];
        return tint(zone.argb, wanted.contains(zone.label) ? alpha + 0x20 : alpha);
    }

    private ColorRef tint(int rgb, int alpha) {
        return shade((below ? alpha / 2 : alpha) << 24 | rgb & 0xffffff);
    }

    /** The map asks for thousands of squares in about a hundred colours, so each colour is made once. */
    private static final ColorRef.Fixed[] SHADES = new ColorRef.Fixed[256];

    static ColorRef shade(int argb) {
        int at = argb * 0x9e3779b9 >>> 24;
        var known = SHADES[at];
        if (known == null || known.argb() != argb) SHADES[at] = known = new ColorRef.Fixed(argb);
        return known;
    }

    private static HollowsMapModel preview() {
        BitSet path = new BitSet();
        for (int i = 7; i <= 16; i++) path.set(i * SIDE + i);
        return new HollowsMapModel(HollowsGrid.zones(new ZoneMap()), path, List.of(
                new Pin(HollowsPlace.FAIRY_GROTTO, 9 * SIDE + 5, true, 61, "↙"),
                new Pin(HollowsPlace.MINES_OF_DIVAN, 8 * SIDE + 23, false, 318, "→")),
                -1, 7 * SIDE + 7, "↗", HollowsZone.JUNGLE, false, "", 3,
                new HollowsSearch(Crystal.AMBER, 12), "Amber", true, NORTH_UP, example());
    }

    /** A winding cave with a side room, for the editor. */
    private static HollowsTerrain example() {
        var terrain = new HollowsTerrain();
        for (int k = 0; k <= 120; k++) {
            double t = k / 120.0, x = 345 + 175 * t + 14 * Math.sin(t * 9), z = 345 + 170 * t + 16 * Math.sin(t * 7);
            for (int yaw = 0; yaw < 360; yaw += 45) {
                double wide = 5 + 9 * Math.abs(Math.sin(t * 5 + yaw));
                var feet = new Vec3(x, 90 + 80 * t, z);
                double turn = Math.toRadians(yaw);
                terrain.see(feet, new Look(yaw, 0), feet.add(-Math.sin(turn) * wide, 1.62, Math.cos(turn) * wide), 64);
            }
        }
        return terrain;
    }
}
