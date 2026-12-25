package io.github.maltenn.skyblockultimate.domain.world;

import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Decides which blocks the player mined, from two signals: the break the client predicts, and the
 * server taking away a block the player was digging a moment ago. On the mining islands only the
 * second one is expected: SkyHanni's MiningApi.kt finds the ore still in place when the server's
 * change arrives. One block counts once, whichever signal comes first.
 */
public final class MinedBlocks {
    /** From the last tick of digging to the server's answer, for a slow connection. */
    static final long DIG_MILLIS = 750;
    /** A predicted break that the server refuses is the same break until the block is gone. */
    static final long PREDICTED_MILLIS = 10_000;
    /** The server puts a refused block back within a round trip. A mined one grows back later. */
    static final long REGROWN_MILLIS = 1_500;
    static final long SAME_MILLIS = 1_000;
    private static final Set<String> GONE = Set.of("minecraft:air", "minecraft:cave_air", "minecraft:bedrock");
    /** Mined Mithril can turn into Titanium (SkyHanni MiningApi.kt), mined stone into a treasure chest (PowderChestTimer.kt). */
    private static final Set<String> TURNED = Set.of("minecraft:polished_diorite", "minecraft:chest");

    /** A broken block of a Living Metal Snake in the Rift shows the wall again (SkyHanni LivingCaveSnakeFeatures.kt). */
    private static final Set<String> SNAKE = Set.of("minecraft:lapis_block", "minecraft:blue_stained_glass");

    private record Counted(long at, boolean predicted) {}

    private final Consumer<BlockMined> mined;
    private final BooleanSupplier wanted;
    private final Map<Vec3, Long> dug = new HashMap<>();
    private final Map<Vec3, Counted> counted = new HashMap<>();
    private boolean server;

    public MinedBlocks(Consumer<BlockMined> mined, BooleanSupplier wanted) {
        this.mined = Objects.requireNonNull(mined);
        this.wanted = Objects.requireNonNull(wanted);
    }

    /** Whether the server's changes are seen. Without them nothing tells when a block grew back. */
    public void seesChanges(boolean available) {
        server = available;
    }

    /** Whether anything listens, so that the platform can skip the work. */
    public boolean wanted() {
        return wanted.getAsBoolean();
    }

    /** The player is digging this block right now, or began to with a click. */
    public void digging(Vec3 block, long now) {
        dug.values().removeIf(at -> stale(at, now, DIG_MILLIS));
        dug.put(block, now);
    }

    /** Whether a server change at this block can matter. */
    public boolean follows(Vec3 block) {
        return dug.containsKey(block) || counted.containsKey(block);
    }

    /** The client broke the block on its own. */
    public void predicted(String block, Vec3 at, long now) {
        if (!wanted()) return;
        Counted before = counted.get(at);
        if (before != null && !stale(before.at, now, server && before.predicted ? PREDICTED_MILLIS : SAME_MILLIS)) return;
        count(block, at, now, true);
    }

    /** The server replaced a block. Call it for every change, or for those that {@link #follows}. */
    public void changed(String from, String to, Vec3 at, long now) {
        Counted before = counted.get(at);
        if (GONE.contains(from)) {
            if (before != null && !GONE.contains(to)
                    && (!before.predicted || stale(before.at, now, REGROWN_MILLIS))) counted.remove(at);
            return;
        }
        if (from.equals("minecraft:chest") || !GONE.contains(to) && !TURNED.contains(to) && !brokenSnake(from, to)) return;
        if (before != null && before.predicted && !stale(before.at, now, PREDICTED_MILLIS)) {
            counted.put(at, new Counted(now, false));
            return;
        }
        if (before != null && !stale(before.at, now, SAME_MILLIS)) return;
        Long last = dug.get(at);
        if (last == null || stale(last, now, DIG_MILLIS)) return;
        count(from, at, now, false);
    }

    /** Head to body is only the snake moving on. */
    private static boolean brokenSnake(String from, String to) {
        return SNAKE.contains(from) && !SNAKE.contains(to) && !to.contains("stained_glass");
    }

    private void count(String block, Vec3 at, long now, boolean predicted) {
        counted.values().removeIf(other -> stale(other.at, now, PREDICTED_MILLIS));
        counted.put(at, new Counted(now, predicted));
        mined.accept(new BlockMined(block, at, now));
    }

    /** Older than the limit. A clock that went back proves nothing either. */
    private static boolean stale(long at, long now, long limit) {
        return now < at || now - at > limit;
    }

    /** Another world: the same coordinates are another block there. */
    public void clear() {
        dug.clear();
        counted.clear();
    }
}
