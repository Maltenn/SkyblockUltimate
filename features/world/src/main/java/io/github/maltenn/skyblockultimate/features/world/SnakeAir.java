package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.BlockArea;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;

/** Reads the blocks around the nearest snake to see whether all of it still touches air. */
final class SnakeAir {
    private static final int CELLS = 1024;
    private static final String AIR = "minecraft:air";

    private final Mobs mobs;
    private SnakeChain snake;
    private int revision;
    private Vec3 low, high;
    private Subscription watch;

    SnakeAir(Mobs mobs) { this.mobs = mobs; }

    /** Follows this snake; null stops. */
    void follow(SnakeChain next) {
        if (next == snake && (next == null || next.revision == revision)) return;
        if (snake != null && next != snake) snake.enclosed = false;
        snake = next;
        if (next == null) {
            close();
            low = high = null;
            return;
        }
        revision = next.revision;
        Vec3 a = next.head(), b = a;
        for (var cell : next.cells) {
            Vec3 p = cell.point();
            Vec3 lo = new Vec3(Math.min(a.x(), p.x()), Math.min(a.y(), p.y()), Math.min(a.z(), p.z()));
            Vec3 hi = new Vec3(Math.max(b.x(), p.x()), Math.max(b.y(), p.y()), Math.max(b.z(), p.z()));
            // A long snake is followed from its head as far as one read goes.
            if ((hi.x() - lo.x() + 3) * (hi.y() - lo.y() + 3) * (hi.z() - lo.z() + 3) > CELLS) break;
            a = lo;
            b = hi;
        }
        a = a.add(-1, -1, -1);
        b = b.add(1, 1, 1);
        if (a.equals(low) && b.equals(high)) return;
        close();
        low = a;
        high = b;
        watch = mobs.watchArea(a, b);
    }

    private void close() {
        if (watch != null) watch.close();
        watch = null;
    }

    /** Judges the snake by the latest read. Without one it counts as touching air. */
    void read() {
        if (snake == null || low == null) return;
        for (var area : mobs.areas()) {
            if (!area.min().equals(low) || !area.contains((int) high.x(), (int) high.y(), (int) high.z())) continue;
            snake.enclosed = snake.state != SnakeChain.State.NEW && enclosed(area, snake.cells);
            return;
        }
        if (!mobs.areasAvailable()) snake.enclosed = false;
    }

    static boolean enclosed(BlockArea area, List<SnakeChain.Cell> cells) {
        for (var cell : cells) {
            Vec3 p = cell.point();
            int x = (int) p.x(), y = (int) p.y(), z = (int) p.z();
            if (!open(area, x + 1, y, z) && !open(area, x - 1, y, z) && !open(area, x, y + 1, z)
                    && !open(area, x, y - 1, z) && !open(area, x, y, z + 1) && !open(area, x, y, z - 1)) return true;
        }
        return false;
    }

    /** A side outside the read counts as open. */
    private static boolean open(BlockArea area, int x, int y, int z) {
        if (!area.contains(x, y, z)) return true;
        return area.at(x, y, z).orElse(AIR).equals(AIR);
    }
}
