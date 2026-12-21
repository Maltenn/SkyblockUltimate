package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlock;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class SpreadMapScoreTest {
    private static VisibleBlock block(int x, int z, int score) {
        return new VisibleBlock("metal", new Vec3(x, 0, z), Math.min(2, score), score);
    }

    private static SpreadMapScore.View rank(List<VisibleBlock> blocks, int level, Vec3 old) {
        return SpreadMapScore.rank(blocks, false, level, new Vec3(.5, .5, .5), new Look(0, 0), old, 40);
    }

    @Test
    void capsAndTierBoundaries() {
        var blocks = List.of(block(0, 1, 5), block(1, 2, 6), block(1, 3, 9), block(1, 4, 10));
        assertEquals(2, SpreadMapScore.score(blocks.getLast(), true));
        for (int level : List.of(-1, 1, 100)) {
            var marks = rank(blocks, level, null).marks();
            assertEquals(List.of(10, 9, 6, 5), marks.stream().map(SpreadMapScore.Mark::score).toList());
            assertEquals(level < 0 ? 10 : level == 1 ? 1 : 4, marks.getFirst().useful());
            assertEquals(List.of("BEST", "BEST", "GOOD", "REST"),
                    marks.stream().map(m -> m.tier().name()).toList());
        }
        assertEquals(1, rank(List.of(block(0, 1, 1)), 100, null).marks().getFirst().useful());
    }

    @Test
    void angleThenDistanceAndStableUntilTwoAhead() {
        var near = block(0, 2, 6);
        var old = block(1, 2, 5);
        var blocks = List.of(block(1, 1, 6), block(0, 3, 6), near, old, block(1, 3, 4));
        assertEquals(near.position(), rank(blocks, 1, null).pick());
        assertEquals(old.position(), rank(blocks, 1, old.position()).pick());
        assertEquals(near.position(), rank(blocks, 1, blocks.getLast().position()).pick());
    }

    @Test
    void emptyUniformAndBounded() {
        for (int count : List.of(0, 1, 200)) {
            var view = rank(IntStream.range(0, count).mapToObj(i -> block(i, 1, 3)).toList(), -1, null);
            assertNull(view.pick());
            assertEquals(Math.min(count, 40), view.marks().size());
            assertTrue(view.marks().stream().allMatch(m -> m.tier() == SpreadMapScore.Tier.GOOD));
        }
        var top = rank(IntStream.range(0, 200).mapToObj(i -> block(i, 1, i / 10)).toList(), -1, null);
        assertEquals(16, top.marks().getLast().score());
    }
}
