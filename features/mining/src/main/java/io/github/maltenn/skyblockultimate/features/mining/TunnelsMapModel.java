package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.TunnelsFootprint.cell;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.mining.TunnelsFootprint.Area;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

record TunnelsMapModel(Grid local, Grid fitted, int size, String here, String heading, String level,
                       Hint camp, List<Hint> gems, Hint landmark, int count, int ground, boolean full, boolean portal) {
    // Gold-white identifies fixed wiki landmarks across themes.
    static final ColorRef LANDMARK = ColorRef.rgb(0xffefac);
    static final ColorRef UNKNOWN = ColorRef.argb(0);
    // Without the hue of any area, and weaker than walked ground of another level.
    static final ColorRef GROUND = ColorRef.argb(0x20ffffff), GROUND_FAR = ColorRef.argb(0x10ffffff);
    static final List<Pin> LANDMARKS = landmarks();
    static final TunnelsMapModel PREVIEW = preview();

    /** @param spot a bundled place for a vein the player has not seen */
    record Pin(String name, Vec3 pos, Gem.Type gem, boolean spot, int x, int z) {
        Pin(String name, Vec3 pos, Gem.Type gem) {
            this(name, pos, gem, false);
        }

        Pin(String name, Vec3 pos, Gem.Type gem, boolean spot) {
            this(name, pos, gem, spot, cell(pos.x()), cell(pos.z()));
        }
    }

    record Hint(String name, long meters, String arrow) {
        static Hint to(String name, Vec3 feet, Vec3 pos) {
            double angle = Math.toDegrees(Math.atan2(pos.x() - feet.x(), feet.z() - pos.z()));
            return new Hint(name, Math.round(feet.distanceTo(pos)), ZoneCard.octant(angle));
        }

        String text() { return meters < 0 ? "not seen yet" : meters + " m " + arrow; }
    }

    TunnelsMapModel facing(String arrow) {
        return new TunnelsMapModel(local, fitted, size, here, arrow, level, camp, gems, landmark, count, ground, full, portal);
    }

    Hint caption() {
        if (camp != null) return camp;
        Hint best = null;
        for (Hint gem : gems) {
            if (gem.meters >= 0 && (best == null || gem.meters < best.meters)) best = gem;
        }
        return best;
    }

    record Grid(int cols, int rows, int scale, List<ColorRef> colors) {
        /** The player's square, which nothing is painted over; -1 without one. */
        int you() { return colors.indexOf(ThemeTokens.TEXT); }
    }

    private static final class Window {
        final int x, z, cols, rows, scale;
        final ColorRef[] colors;
        final byte[] ranks;

        Window(int x, int z, int cols, int rows, int scale) {
            this.x = x;
            this.z = z;
            this.cols = cols;
            this.rows = rows;
            this.scale = scale;
            colors = new ColorRef[cols * rows];
            Arrays.fill(colors, UNKNOWN);
            ranks = new byte[colors.length];
        }

        void paint(int cx, int cz, int rank, ColorRef color) {
            int col = Math.floorDiv(cx - x, scale), row = Math.floorDiv(cz - z, scale);
            if (col < 0 || col >= cols || row < 0 || row >= rows) return;
            int i = row * cols + col;
            if (rank > ranks[i]) {
                ranks[i] = (byte) rank;
                colors[i] = color;
            }
        }

        Grid finish() { return new Grid(cols, rows, scale, List.of(colors)); }
    }

    /** @param ground known to be there, but not walked by the player */
    record Layers(List<Pin> veins, List<Pin> places, List<Pin> landmarks, List<String> wanted, Pin portal,
                  List<TunnelsGround.Cell> ground) {}

    static TunnelsMapModel build(TunnelsFootprint map, Vec3 feet, Area area, String heading,
                                 String window, int size, boolean cold, Layers layers) {
        int x = cell(feet.x()), z = cell(feet.z());
        int cols = switch (window) { case "small" -> 24; case "large" -> 40; default -> 32; };
        int rows = cols / 2 + 4;
        Window local = new Window(x - cols / 2, z - rows / 2, cols, rows, 1);
        int west = x, east = x, north = z, south = z;
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        Vec3 nearestCamp = null;
        for (int i = 0; i < map.size(); i++) {
            var c = map.get(i);
            west = Math.min(west, c.x());
            east = Math.max(east, c.x());
            north = Math.min(north, c.z());
            south = Math.max(south, c.z());
            if (Math.abs(c.x() - x) <= 2 && Math.abs(c.z() - z) <= 2) {
                low = Math.min(low, c.low());
                high = Math.max(high, c.high());
            }
            if (cold && c.area() == Area.CAMP) {
                Vec3 p = new Vec3(c.x() * 6 + 3, (c.low() + (double) c.high()) / 2, c.z() * 6 + 3);
                if (nearestCamp == null || feet.distanceTo(p) < feet.distanceTo(nearestCamp)) nearestCamp = p;
            }
        }
        for (var c : layers.ground) {
            west = Math.min(west, c.x());
            east = Math.max(east, c.x());
            north = Math.min(north, c.z());
            south = Math.max(south, c.z());
        }
        String level = (long) high - low < 12 ? "" : feet.y() >= (low + (double) high) / 2 ? "upper" : "lower";
        int scale = 1;
        while ((east - west) / scale >= 40 || (south - north) / scale >= 24) scale *= 2;
        Window fitted = new Window(west, north, (east - west) / scale + 1, (south - north) / scale + 1, scale);
        for (Window w : new Window[] {local, fitted}) {
            for (var c : layers.ground) {
                boolean near = near(c.low(), c.high(), feet);
                w.paint(c.x(), c.z(), near ? 2 : 1, near ? GROUND : GROUND_FAR);
            }
            for (int i = 0; i < map.size(); i++) {
                var c = map.get(i);
                boolean near = near(c.low(), c.high(), feet);
                w.paint(c.x(), c.z(), near ? 4 : 3, near ? c.area().bright : c.area().dim);
            }
            for (Pin p : layers.places) w.paint(p.x, p.z, 5, Tone.ACCENT.color());
            for (Pin p : layers.veins) {
                boolean wanted = layers.wanted.contains(p.name);
                // Half as strong as a vein the player saw, and never over one or over a known commission place.
                int alpha = (wanted ? 0xff : 0x66) / (p.spot ? 2 : 1);
                w.paint(p.x, p.z, (wanted ? 7 : 6) - (p.spot ? 1 : 0), ColorRef.argb(alpha << 24 | TunnelGems.rgb(p.gem)));
            }
            for (Pin p : layers.landmarks) w.paint(p.x, p.z, 8, LANDMARK);
            if (layers.portal != null) w.paint(layers.portal.x, layers.portal.z, 9, Tone.WARNING.color());
            w.paint(x, z, 10, ThemeTokens.TEXT);
        }
        var gems = new ArrayList<Hint>();
        for (String name : layers.wanted) {
            Hint hint = nearest(feet, layers.veins, name);
            gems.add(hint == null ? new Hint(name, -1, "") : hint);
        }
        return new TunnelsMapModel(local.finish(), fitted.finish(), size, area.label, heading, level,
                nearestCamp == null ? null : Hint.to("Camp", feet, nearestCamp), List.copyOf(gems),
                nearest(feet, layers.landmarks, null), map.size(), layers.ground.size(), map.full(), layers.portal != null);
    }

    private static boolean near(int low, int high, Vec3 feet) {
        return high >= feet.y() - 12 && low <= feet.y() + 12;
    }

    private static Hint nearest(Vec3 feet, List<Pin> pins, String name) {
        Pin best = null;
        for (Pin pin : pins) {
            if (name != null && !name.equals(pin.name)) continue;
            if (best == null || feet.distanceTo(pin.pos) < feet.distanceTo(best.pos)) best = pin;
        }
        return best == null ? null : Hint.to(best.name, feet, best.pos);
    }

    private static List<Pin> landmarks() {
        var pins = new ArrayList<Pin>();
        var input = TunnelsMapModel.class.getResourceAsStream("/data/mining/tunnel_landmarks.csv");
        if (input == null) return List.of();
        try (var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            for (String row; (row = reader.readLine()) != null;) {
                if (row.startsWith("#") || row.startsWith("island,")) continue;
                String[] f = row.split(",");
                pins.add(new Pin(f[1], new Vec3(Double.parseDouble(f[2]), Double.parseDouble(f[3]),
                        Double.parseDouble(f[4])), null));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return List.copyOf(pins);
    }

    private static TunnelsMapModel preview() {
        var map = new TunnelsFootprint();
        for (int i = -12; i <= 0; i++) {
            map.mark(i, 0, i < -9 ? Area.CAMP : Area.TUNNELS, 100);
            if (i < -9) map.mark(i, 1, Area.CAMP, 100);
        }
        for (int i = 1; i <= 9; i++) {
            map.mark(i, i, Area.TUNNELS, 80);
            map.mark(i, -i, Area.TUNNELS, 100);
        }
        var veins = List.of(new Pin("Onyx", new Vec3(24, 100, -24), Gem.Type.ONYX),
                new Pin("Onyx", new Vec3(42, 80, 42), Gem.Type.ONYX));
        var ground = new ArrayList<TunnelsGround.Cell>();
        for (int i = -10; i <= 10; i++) {
            ground.add(new TunnelsGround.Cell(i, -6, 100, 100));
            ground.add(new TunnelsGround.Cell(-6, i / 2, 100, 100));
        }
        return build(map, new Vec3(0, 100, 0), Area.TUNNELS, HollowsMapModel.facing(-135),
                "normal", 3, false, new Layers(veins, List.of(), List.of(), List.of("Onyx"),
                        new Pin("Mineshaft", new Vec3(-24, 100, 0), null), ground));
    }
}
