package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

/**
 * Blocks of the Crystal Hollows where a natural vein can be, from Coleweight's list: nearly all in the Precursor
 * Remnants, and without a gem. Not every lobby has a vein at each. Read once, when somebody first asks.
 */
final class NaturalPlaces {
    /** The Hollows are 0 to 1023 on both axes, in squares of 32 blocks. */
    private static final int SIDE = 32;
    /** Sorted by square, then packed as x, z and y. */
    private final int[] places;
    private final int[] first = new int[SIDE * SIDE + 1];

    private static final class Bundled {
        static final NaturalPlaces ALL = read();
    }

    static NaturalPlaces bundled() { return Bundled.ALL; }

    NaturalPlaces(List<Vec3> all) {
        long[] sorted = new long[all.size()];
        for (int i = 0; i < sorted.length; i++) {
            int x = (int) all.get(i).x(), y = (int) all.get(i).y(), z = (int) all.get(i).z();
            int square = (z >> 5) * SIDE + (x >> 5);
            first[square + 1]++;
            sorted[i] = (long) square << 32 | x << 18 | z << 8 | y;
        }
        for (int i = 0; i < SIDE * SIDE; i++) first[i + 1] += first[i];
        Arrays.sort(sorted);
        places = Arrays.stream(sorted).mapToInt(n -> (int) n).toArray();
    }

    private static NaturalPlaces read() {
        var all = new ArrayList<Vec3>();
        try (var in = NaturalPlaces.class.getResourceAsStream("/data/mining/natural_veins.csv")) {
            if (in == null) return new NaturalPlaces(List.of());
            var rows = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String row; (row = rows.readLine()) != null;) {
                if (row.startsWith("#") || row.equals("x,y,z")) continue;
                String[] f = row.split(",");
                all.add(new Vec3(Integer.parseInt(f[0]), Integer.parseInt(f[1]), Integer.parseInt(f[2])));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new NaturalPlaces(all);
    }

    int size() { return places.length; }

    /** The nearest blocks that pass, nearest first and never two of one vein. */
    List<Vec3> near(Vec3 p, int range, int most, Predicate<Vec3> wanted) {
        List<Vec3> found = new ArrayList<>();
        int x0 = square(p.x() - range), x1 = square(p.x() + range), z1 = square(p.z() + range);
        for (int z = square(p.z() - range); z <= z1; z++) {
            for (int i = first[z * SIDE + x0]; i < first[z * SIDE + x1 + 1]; i++) {
                int n = places[i];
                double dx = (n >>> 18) + .5 - p.x(), dy = (n & 255) + .5 - p.y(), dz = (n >>> 8 & 1023) + .5 - p.z();
                if (dx * dx + dy * dy + dz * dz <= range * range) found.add(new Vec3(n >>> 18, n & 255, n >>> 8 & 1023));
            }
        }
        found.sort(Comparator.comparingDouble(v -> v.add(.5, .5, .5).distanceTo(p)));
        List<Vec3> best = new ArrayList<>();
        for (Vec3 v : found) {
            if (best.size() == most) break;
            if (wanted.test(v) && best.stream().noneMatch(b -> b.distanceTo(v) <= 4)) best.add(v);
        }
        return best;
    }

    private static int square(double at) { return Math.clamp((int) Math.floor(at) >> 5, 0, SIDE - 1); }
}
