package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;

/**
 * One way to a secret, from another secret or from anywhere, in the room's own blocks, so that it fits every rotation.
 * A saved row may hold several in a chain: {@link #split}.
 *
 * @param imported it came from another player's code
 */
record RoomRoute(String room, boolean imported, List<Step> steps) {
    static final int STEPS = 72;
    static final String WALK = "walk", WARP = "warp", PEARL = "pearl";
    /** Through blocks that a Dungeonbreaker takes. Only in a way that was worked out, never in a saved one. */
    static final String DIG = "dig";
    /** The way out of the room: the end of a way that was worked out, never saved. */
    static final String DOOR = "door";
    private static final List<String> KINDS = List.of(WALK, WARP, PEARL, "chest", "essence", "lever", "item", "bat");
    private static final String LETTERS = ".wpcelib";
    /** What one warp or pearl weighs against walking, in blocks. */
    static final int THROW = 4;
    /** Ways that begin this close to each other come from the same door. */
    private static final int NEAR_DOOR = 6;
    private static final int BIAS = 140, WIDTH = 7;

    /** A block to stand in on the way, a block to land on, or the block of a secret. */
    record Step(String kind, int x, int y, int z) {
        Step {
            if (!KINDS.contains(kind) && !kind.equals(DOOR) || !RoomMark.inBounds(x, y, z)) throw new IllegalArgumentException("Invalid step");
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

    Step to() { return steps.getLast(); }

    /** The secret it begins at, null for a way from a door or from somewhere in the room. */
    Step from() { return steps.getFirst().secret() && steps.size() > 1 ? steps.getFirst() : null; }

    /** What lies between: blocks to walk through and to land on. */
    List<Step> between() { return steps.subList(from() == null ? 0 : 1, steps.size() - 1); }

    /** The same way with one secret at each end at most. */
    List<RoomRoute> split() {
        var out = new ArrayList<RoomRoute>();
        int begin = 0;
        for (int i = 0; i < steps.size(); i++) {
            if (!steps.get(i).secret() || i == 0 && steps.size() > 1) continue;
            out.add(new RoomRoute(room, imported, steps.subList(begin, i + 1)));
            begin = i;
        }
        return out;
    }

    static boolean same(Step a, Step b) {
        return a.kind.equals(b.kind) && a.distance(b) <= Math.max(2, RoomMarkBook.reach(a.kind));
    }

    /** Between the same two secrets, or from the same door to the same secret. */
    boolean joins(RoomRoute other) {
        if (!same(to(), other.to()) || (from() == null) != (other.from() == null)) return false;
        return from() == null ? steps.getFirst().distance(other.steps.getFirst()) <= NEAR_DOOR : same(from(), other.from());
    }

    /** Clearly shorter. */
    boolean beats(RoomRoute old) { return cost() < old.cost() - Math.max(1.5, old.cost() / 10); }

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
