package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.BlockArea;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.features.world.SpadeCurve.Fit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Only the remaining ordered blocks survive. No terrain history or invalid-block cache. */
final class ArrowChain {
    private final ArrayList<Fit> blocks;
    private final ArrayList<Subscription> columns = new ArrayList<>();
    private int index = 1;
    /** Blocks nobody is known to have dug a burrow on. The list can be old, so they count once the others are used up. */
    private List<Fit> spare = List.of();

    ArrowChain(List<Fit> blocks) { this.blocks = new ArrayList<>(blocks); }

    /** The blocks burrows are on most often first. As likely ones keep their order. */
    static ArrowChain likely(List<Fit> blocks, HubTerrain terrain) {
        var grass = new ArrayList<>(terrain.spots(blocks));
        if (grass.isEmpty()) return new ArrowChain(blocks);
        grass.sort(Comparator.comparingInt(terrain::frequency).reversed());
        var chain = new ArrowChain(grass);
        if (grass.size() < blocks.size()) chain.spare = blocks.stream().filter(block -> !grass.contains(block)).toList();
        return chain;
    }

    /** Goes on with the blocks the map left out, or null without any. */
    ArrowChain rest() {
        if (spare.isEmpty()) return null;
        var chain = new ArrowChain(spare);
        chain.index = index;
        return chain;
    }
    List<Fit> blocks() { return List.copyOf(blocks); }
    /** Also a block the map left out. */
    boolean holds(Fit block) { return blocks.contains(block) || spare.contains(block); }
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
        if (matches.isEmpty()) return spare.isEmpty() ? null : new ArrowChain(spare).intersect(fits, cast);
        return matches.size() == size() ? this : new ArrowChain(matches);
    }
}
