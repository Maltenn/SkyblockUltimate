package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class SparkWatchTest {
    private final SparkWatch watch = new SparkWatch();
    private final HeadStand near = head(1, 3, OptionalLong.of(259));
    private final HeadStand far = head(2, 4, OptionalLong.empty());

    private HeadStand head(int id, int x, OptionalLong age) {
        return new HeadStand(id, Optional.empty(), SparkTextures.KNOWN.iterator().next(), new Vec3(x, 64, 0), age);
    }

    private SparkWatch.Snapshot read(long now, List<HeadStand> held, List<HeadStand> worn) {
        return watch.update(held, worn, Optional.of(new Vec3(0, 64, 0)), SparkTextures.KNOWN, now, 3);
    }

    @Test
    void bothSlotsOneBatchNearestFirstAndIndependentAges() {
        var unknown = new HeadStand(3, Optional.empty(), "other", near.position(), OptionalLong.empty());
        var first = read(1000, List.of(far, unknown), List.of(near, far));
        assertEquals(2, first.appeared());
        assertEquals(List.of(1, 2), first.live().stream().map(SparkWatch.Spark::id).toList());
        assertEquals(12, first.live().getFirst().ageSeconds());
        assertEquals(0, first.live().getLast().ageSeconds());
        var next = read(3900, List.of(near), List.of(far));
        assertEquals(2, next.live().getLast().ageSeconds());
        assertEquals(0, next.appeared());
        assertEquals(0, next.missed());
    }

    @Test
    void disappearancesUseLastDistanceOnceAndClearDoesNotCount() {
        assertEquals(1, read(0, List.of(near), List.of()).appeared());
        assertEquals(0, read(100, List.of(near, far), List.of()).appeared());
        var gone = read(200, List.of(), List.of());
        assertTrue(gone.live().isEmpty());
        assertEquals(1, gone.collected());
        assertEquals(1, gone.missed());
        assertEquals(2, read(300, List.of(near, far), List.of()).appeared());
        watch.clear();
        assertEquals(new SparkWatch.Snapshot(List.of(), 0, 0, 0), read(400, List.of(), List.of()));
    }
}
