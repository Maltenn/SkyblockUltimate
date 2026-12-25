package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.BlockArea;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.features.world.SpadeCurve.Fit;
import java.util.ArrayList;
import java.util.List;

/** Only the remaining ordered blocks survive. No terrain history or invalid-block cache. */
final class ArrowChain {
    private final ArrayList<Fit> blocks;
    private final ArrayList<Subscription> columns = new ArrayList<>();
    private int index = 1;

    ArrowChain(List<Fit> blocks) { this.blocks = new ArrayList<>(blocks); }
    List<Fit> blocks() { return List.copyOf(blocks); }
    Fit current() { return blocks.getFirst(); }
    int size() { return blocks.size(); }
    int index() { return index; }

    void watch(Mobs mobs, int limit) {
        while (columns.size() < Math.min(limit, size())) {
            Fit b = blocks.get(columns.size());
            columns.add(mobs.watchColumn(new Vec3(b.x(), b.y(), b.z())));
        }
    }

    void close() {
        for (var column : columns) column.close();
        columns.clear();
    }

    void advance() {
        blocks.removeFirst();
        index++;
    }

    boolean prune(List<BlockArea> areas) {
        int before = size();
        for (int i = Math.min(32, size()) - 1; i >= 0; i--) {
            Fit b = blocks.get(i);
            for (int j = 0; j < areas.size(); j++) {
                BlockArea area = areas.get(j);
                Vec3 p = area.min();
                if (p.x() == b.x() && p.y() == b.y() && p.z() == b.z()
                        && HubGround.check(area) == HubGround.INVALID) {
                    if (i == 0) advance();
                    else blocks.remove(i);
                    break;
                }
            }
        }
        return before != size();
    }

    ArrowChain intersect(List<Fit> fits, SpadeGuess cast) {
        var matches = new ArrayList<Fit>();
        int tolerance = cast == null || cast.exact() ? 0 : cast.radius + 1;
        for (Fit b : blocks) {
            boolean agrees = cast == null ? fits.contains(b) : b.top().distanceTo(cast.stop.centre()) <= tolerance;
            if (agrees) matches.add(b);
        }
        if (matches.isEmpty()) return null;
        return matches.size() == size() ? this : new ArrowChain(matches);
    }
}
