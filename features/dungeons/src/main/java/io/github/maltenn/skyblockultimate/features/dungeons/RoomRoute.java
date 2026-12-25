package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * One way through a room from secret to secret, in the room's own blocks, so that it fits every rotation.
 *
 * @param imported it came from another player's code
 */
record RoomRoute(String room, boolean imported, List<Step> steps) {
    static final int STEPS = 72;
    static final String WALK = "walk", WARP = "warp", PEARL = "pearl";
    private static final List<String> KINDS = List.of(WALK, WARP, PEARL, "chest", "essence", "lever", "item", "bat");
    private static final String LETTERS = ".wpcelib";
    /** What one warp or pearl weighs against walking, in blocks. */
    private static final int THROW = 4;
    private static final int BIAS = 140, WIDTH = 7;

    /** A block to stand in on the way, a block to land on, or the block of a secret. */
    record Step(String kind, int x, int y, int z) {
        Step {
            if (!KINDS.contains(kind) || !RoomMark.inBounds(x, y, z)) throw new IllegalArgumentException("Invalid step");
        }

        boolean secret() { return KINDS.indexOf(kind) > 2; }
        Vec3 position() { return new Vec3(x, y, z); }
        double distance(Step other) { return position().distanceTo(other.position()); }
    }

    RoomRoute {
        steps = List.copyOf(steps);
        if (!RoomMarkBook.ROOMS.contains(room) || steps.size() > STEPS || steps.isEmpty() || !steps.getLast().secret())
            throw new IllegalArgumentException("Invalid route");
    }

    long secrets() { return steps.stream().filter(Step::secret).count(); }

    /** Blocks to walk, with a little for every warp and pearl. */
    double cost() {
        double cost = 0;
        Step last = null;
        for (var step : steps) {
            if (step.secret()) continue;
            if (last != null) cost += step.kind.equals(WALK) ? step.distance(last) : THROW;
            last = step;
        }
        return cost;
    }

    /** More secrets first, then clearly less walking. */
    boolean beats(RoomRoute old) {
        if (old == null || secrets() != old.secrets()) return old == null || secrets() > old.secrets();
        return cost() < old.cost() - 3;
    }

    /** The secret of this route at that place, -1 for none. */
    int secret(String kind, Vec3 local, Set<Integer> taken) {
        int best = -1;
        double limit = RoomMarkBook.reach(kind);
        for (int i = 0; i < steps.size(); i++) {
            var step = steps.get(i);
            if (!step.kind.equals(kind) || taken.contains(i)) continue;
            double distance = step.position().distanceTo(local);
            if (distance > limit) continue;
            best = i;
            limit = distance;
        }
        return best;
    }

    /** The first one open after the last one taken, or else the first one open. */
    int next(Set<Integer> taken, int last) {
        int first = -1;
        for (int i = 0; i < steps.size(); i++) {
            if (!steps.get(i).secret() || taken.contains(i)) continue;
            if (i > last) return i;
            if (first < 0) first = i;
        }
        return first;
    }

    String write() {
        var row = new StringBuilder(room).append('|').append(imported ? "imported" : "own").append('|');
        for (var step : steps) {
            row.append(LETTERS.charAt(KINDS.indexOf(step.kind)));
            for (int v : new int[] {step.x, step.y, step.z}) {
                row.append(Character.forDigit((v + BIAS) / 36, 36)).append(Character.forDigit((v + BIAS) % 36, 36));
            }
        }
        return row.toString();
    }

    /** Throws for a damaged row. */
    static RoomRoute read(String row) {
        String[] f = row.split("\\|", -1);
        if (f.length != 3 || f[2].length() % WIDTH != 0 || f[2].length() > STEPS * WIDTH)
            throw new IllegalArgumentException("Damaged route");
        var steps = new ArrayList<Step>();
        for (int at = 0; at < f[2].length(); at += WIDTH) {
            int kind = LETTERS.indexOf(f[2].charAt(at));
            if (kind < 0) throw new IllegalArgumentException("Damaged route");
            steps.add(new Step(KINDS.get(kind), number(f[2], at + 1), number(f[2], at + 3), number(f[2], at + 5)));
        }
        return new RoomRoute(f[0], f[1].equals("imported"), steps);
    }

    private static int number(String text, int at) {
        int high = Character.digit(text.charAt(at), 36), low = Character.digit(text.charAt(at + 1), 36);
        if (high < 0 || low < 0) throw new IllegalArgumentException("Damaged route");
        return high * 36 + low - BIAS;
    }
}
