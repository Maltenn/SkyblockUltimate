package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.StringJoiner;

/**
 * The way a capsule flies. It starts just under the eyes and falls faster the further it gets; how much is
 * a fitted estimate (checked against the range Skyblocker's preview draws) corrected by the player's own throws.
 */
final class CapsuleAim {
    static final int REACH = 50;
    private static final double START = .2, FALL = 1.3, DRAG = .029;
    private static final double STEP = .25;
    private static final int KEEP = 30, ENOUGH = 5;

    record Hit(int index, double along) {}

    private final ArrayDeque<Double> samples = new ArrayDeque<>();
    private double factor = 1;
    private List<Double> drops = table(1);

    private static double fall(double along) {
        return FALL * (along - (1 - Math.exp(-DRAG * along)) / DRAG);
    }

    private static List<Double> table(double factor) {
        var result = new ArrayList<Double>();
        for (int i = 0; i <= REACH; i++) result.add(START + factor * fall(i));
        return List.copyOf(result);
    }

    double factor() { return factor; }

    boolean learned() { return samples.size() >= ENOUGH; }

    /** How far the capsule has fallen after 0, 1, 2… blocks along the look. */
    List<Double> drops() { return drops; }

    private double drop(double along) {
        int i = Math.min((int) along, REACH - 1);
        return drops.get(i) + (drops.get(i + 1) - drops.get(i)) * (along - i);
    }

    private Vec3 at(Vec3 eye, Vec3 look, double along) {
        return eye.add(look.x() * along, look.y() * along - drop(along), look.z() * along);
    }

    List<Vec3> path(Vec3 eye, Vec3 look) {
        var points = new ArrayList<Vec3>();
        for (int i = 0; i <= REACH; i++) points.add(at(eye, look, i));
        return points;
    }

    /** The first of these boxes the capsule meets before {@code reach}. */
    Optional<Hit> first(Vec3 eye, Vec3 look, double reach, List<Box> boxes) {
        for (double along = 1; along <= Math.min(reach, REACH); along += STEP) {
            double x = eye.x() + look.x() * along, y = eye.y() + (look.y() * along - drop(along)),
                    z = eye.z() + look.z() * along;
            for (int i = 0; i < boxes.size(); i++) if (contains(boxes.get(i), x, y, z)) return Optional.of(new Hit(i, along));
        }
        return Optional.empty();
    }

    private static boolean contains(Box box, double x, double y, double z) {
        return x >= box.min().x() && x <= box.max().x() && y >= box.min().y() && y <= box.max().y()
                && z >= box.min().z() && z <= box.max().z();
    }

    /** The correction one sight of the player's own flying capsule asks for, when it can be told. */
    static OptionalDouble measure(Vec3 eye, Vec3 look, Vec3 seen) {
        double level = Math.hypot(look.x(), look.z());
        if (level < .3) return OptionalDouble.empty();
        double x = seen.x() - eye.x(), z = seen.z() - eye.z();
        double along = (x * look.x() + z * look.z()) / (level * level);
        double aside = Math.abs(x * look.z() - z * look.x()) / level;
        if (along < 6 || along > REACH || aside > .6) return OptionalDouble.empty();
        double ratio = (eye.y() + look.y() * along - seen.y() - START) / fall(along);
        return ratio >= .4 && ratio <= 2.5 ? OptionalDouble.of(ratio) : OptionalDouble.empty();
    }

    void learn(double ratio) {
        samples.addLast(ratio);
        if (samples.size() > KEEP) samples.removeFirst();
        settle();
    }

    private void settle() {
        var sorted = samples.stream().sorted().toList();
        factor = learned() ? sorted.get(sorted.size() / 2) : 1;
        drops = table(factor);
    }

    String encode() {
        var text = new StringJoiner(",");
        for (double sample : samples) text.add(Long.toString(Math.round(sample * 1000)));
        return text.toString();
    }

    void decode(String text) {
        samples.clear();
        if (text.length() <= 200) {
            for (String part : text.split(",")) {
                try {
                    double ratio = Integer.parseInt(part) / 1000.0;
                    if (ratio >= .4 && ratio <= 2.5 && samples.size() < KEEP) samples.add(ratio);
                } catch (NumberFormatException broken) {
                    // One unreadable sample costs nothing.
                }
            }
        }
        settle();
    }
}
