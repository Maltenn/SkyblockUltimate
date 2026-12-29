package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.world.BlockCube;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Optional;
import java.util.OptionalInt;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/** One bordered snapshot. Only positions passing the ray test escape this class. */
final class VisibleCube {
    record Cell(String match, boolean open) {}
    interface Lookup { Cell at(int x, int y, int z); }
    private record Candidate(int index, Vec3 center, double distance, int faces) {}
    private static final int[][] SIDES = {{1,0,0}, {-1,0,0}, {0,1,0}, {0,-1,0}, {0,0,1}, {0,0,-1}};

    private VisibleCube() {}

    static List<VisibleBlock> read(Vec3 eye, int radius, Lookup lookup, Predicate<Vec3> clear) {
        var result = new ArrayList<VisibleBlock>();
        scan(eye, eye, Math.clamp(radius, 1, 8), 200, lookup, clear, result);
        return List.copyOf(result);
    }

    /** Up to {@code enough} blocks in view around a place. Empty when the rays ran out before that. */
    static OptionalInt inSight(Vec3 eye, Vec3 middle, int radius, int enough, Lookup lookup, Predicate<Vec3> clear) {
        var result = new ArrayList<VisibleBlock>();
        int most = Math.clamp(enough, 1, 64);
        boolean whole = scan(eye, middle, Math.clamp(radius, 1, 12), most, lookup, clear, result);
        return whole || result.size() == most ? OptionalInt.of(result.size()) : OptionalInt.empty();
    }

    /** False when it ended before every candidate was looked at. */
    private static boolean scan(Vec3 eye, Vec3 middle, int r, int most, Lookup lookup, Predicate<Vec3> clear,
                                List<VisibleBlock> result) {
        int width = 2 * r + 3;
        int plane = width * width;
        int x0 = (int) Math.floor(middle.x()) - r - 1;
        int y0 = (int) Math.floor(middle.y()) - r - 1;
        int z0 = (int) Math.floor(middle.z()) - r - 1;
        Cell[] cells = new Cell[width * plane];
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                for (int y = 0; y < width; y++) {
                    cells[x * plane + z * width + y] = lookup.at(x0 + x, y0 + y, z0 + z);
                }
            }
        }
        int[] offsets = {plane, -plane, 1, -1, width, -width};
        var candidates = new ArrayList<Candidate>();
        for (int i = 0; i < cells.length; i++) {
            if (cells[i].match() == null) continue;
            Vec3 center = new Vec3(x0 + i / plane + .5, y0 + i % width + .5, z0 + i / width % width + .5);
            double distance = center.distanceTo(eye);
            if (center.distanceTo(middle) > r) continue; // also excludes the entire border
            int faces = 0;
            for (int f = 0; f < SIDES.length; f++) {
                int[] d = SIDES[f];
                double toward = (eye.x() - center.x()) * d[0] + (eye.y() - center.y()) * d[1]
                        + (eye.z() - center.z()) * d[2];
                if (toward > .5 && cells[i + offsets[f]].open()) faces |= 1 << f;
            }
            if (faces != 0) candidates.add(new Candidate(i, center, distance, faces));
        }
        candidates.sort(Comparator.comparingDouble(Candidate::distance));
        int rays = 0;
        for (var candidate : candidates) {
            for (int f = 0; f < SIDES.length; f++) {
                if ((candidate.faces() & (1 << f)) == 0) continue;
                if (rays == 400) return false;
                rays++;
                int[] d = SIDES[f];
                if (!clear.test(candidate.center().add(.51 * d[0], .51 * d[1], .51 * d[2]))) continue;
                result.add(count(cells, candidate, width));
                if (result.size() == most) return false;
                break;
            }
        }
        return true;
    }

    /** Tests open faces nearest first. After 400 rays the pass ends, so farther blocks
     * may be omitted. A null cell means unloaded and only air has a null id. */
    static Optional<BlockCube> cube(Vec3 eye, Vec3 corner, int low, int high, Lookup lookup, Predicate<Vec3> clear) {
        int pad = Math.clamp(low, 0, 4) + 1;
        int width = pad + Math.clamp(high, 0, 4) + 2;
        int plane = width * width;
        int x0 = (int) Math.floor(corner.x()) - pad;
        int y0 = (int) Math.floor(corner.y()) - pad;
        int z0 = (int) Math.floor(corner.z()) - pad;
        Cell[] cells = new Cell[width * plane];
        for (int i = 0; i < cells.length; i++) {
            cells[i] = lookup.at(x0 + i / plane, y0 + i % width, z0 + i / width % width);
            if (cells[i] == null) return Optional.empty();
        }
        var candidates = new ArrayList<Candidate>();
        int[] offsets = {plane, -plane, 1, -1, width, -width};
        for (int i = 0; i < cells.length; i++) {
            String id = cells[i].match();
            if (id == null) continue;
            int x = i / plane, y = i % width, z = i / width % width;
            int edge = width - 1;
            if (x == 0 || y == 0 || z == 0 || x == edge || y == edge || z == edge) continue;
            Vec3 center = new Vec3(x0 + x + .5, y0 + y + .5, z0 + z + .5);
            boolean air = false;
            int faces = 0;
            for (int f = 0; f < SIDES.length; f++) {
                Cell neighbour = cells[i + offsets[f]];
                air |= neighbour.match() == null;
                int[] d = SIDES[f];
                double toward = (eye.x() - center.x()) * d[0] + (eye.y() - center.y()) * d[1]
                        + (eye.z() - center.z()) * d[2];
                if (neighbour.open() && toward > .5) faces |= 1 << f;
            }
            if (!air) continue;
            if (faces != 0) candidates.add(new Candidate(i, center, center.distanceTo(eye), faces));
        }
        candidates.sort(Comparator.comparingDouble(Candidate::distance));
        var visible = new ArrayList<TargetBlock>();
        int rays = 0;
        for (var candidate : candidates) {
            for (int f = 0; f < SIDES.length && rays < 400; f++) {
                if ((candidate.faces() & (1 << f)) == 0) continue;
                int[] d = SIDES[f];
                rays++;
                if (clear.test(candidate.center().add(.51 * d[0], .51 * d[1], .51 * d[2]))) {
                    visible.add(new TargetBlock(cells[candidate.index()].match(), candidate.center().add(-.5, -.5, -.5)));
                    break;
                }
            }
            if (rays == 400) break;
        }
        return Optional.of(new BlockCube(corner, visible));
    }

    private static VisibleBlock count(Cell[] cells, Candidate candidate, int width) {
        int faces = 0;
        int neighbours = 0;
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                for (int y = -1; y <= 1; y++) {
                    int delta = (x * width + z) * width + y;
                    if (delta == 0 || cells[candidate.index() + delta].match() == null) continue;
                    neighbours++;
                    if (Math.abs(x) + Math.abs(y) + Math.abs(z) == 1) faces++;
                }
            }
        }
        return new VisibleBlock(cells[candidate.index()].match(), candidate.center().add(-.5, -.5, -.5),
                faces, neighbours);
    }
}
