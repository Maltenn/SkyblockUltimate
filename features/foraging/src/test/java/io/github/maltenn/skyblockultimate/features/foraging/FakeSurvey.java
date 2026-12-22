package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.SightedBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlock;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;

/** Far blocks a test puts in the player's sight. */
final class FakeSurvey implements VisibleBlocks {
    List<SightedBlock> sighted = List.of();
    int age, open, range;
    Set<String> ids = Set.of();

    void see(String block, String above, int count, Vec3... at) {
        sighted = java.util.Arrays.stream(at)
                .map(p -> new SightedBlock(block, p, above, count < 0 ? OptionalInt.empty() : OptionalInt.of(count))).toList();
    }

    @Override public boolean available() { return true; }
    @Override public List<VisibleBlock> near(Set<String> ids, int radius) { return List.of(); }

    @Override public Survey survey(Set<String> blockIds, int reach) {
        open++;
        ids = blockIds;
        range = reach;
        return new Survey() {
            private boolean closed;
            @Override public List<SightedBlock> sighted() { return sighted; }
            @Override public OptionalInt age(Vec3 corner) { return OptionalInt.of(age); }
            @Override public void close() {
                if (!closed) open--;
                closed = true;
            }
        };
    }
}
