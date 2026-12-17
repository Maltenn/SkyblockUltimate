package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.BlockSeen.Holder;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class GlyphTrackerTest {
    static final Vec3 HERE = new Vec3(0, 64, 0);
    static final Optional<Mob> BOSS = Optional.of(new Mob(7, "Voidgloom Seraph", OptionalInt.empty(),
            OptionalLong.empty(), OptionalLong.empty(), true, Optional.of("Me"), true, List.of(), HERE, Optional.empty()));
    private final GlyphTracker.Timing timing = new GlyphTracker.Timing();
    private final GlyphTracker tracker = new GlyphTracker(timing);

    private static BlockSeen block(Holder holder, int id, int x) {
        return new BlockSeen(GlyphTracker.BEACON, HERE.add(x, 0, 0), holder,
                holder == Holder.PLACED ? OptionalInt.empty() : OptionalInt.of(id));
    }

    private static BlockSeen placed(int x) { return block(Holder.PLACED, 0, x); }

    private GlyphTracker.Snapshot read(long now, BlockSeen... blocks) {
        return tracker.update(BOSS, List.of(blocks), Optional.of(HERE), now);
    }

    @Test
    void onlyOwnPickupAndNewLinkedBlocks() {
        assertEquals("none", read(0, placed(1), block(Holder.CARRIED, 6, 0)).state());
        var carried = block(Holder.CARRIED, 7, 0);
        assertEquals("carried", read(100, carried).state());
        assertTrue(read(200, carried).events().isEmpty());
        assertEquals("none", read(300, placed(1), placed(30)).state());
        assertEquals(List.of(new GlyphTracker.Carried(HERE)), read(400, carried).events());
        assertEquals("thrown", read(500, block(Holder.WORN, 9, 24)).state());
    }

    @Test
    void flightLinksLandingOutsideBossRange() {
        assertEquals("thrown", read(0, block(Holder.WORN, 8, 1)).state());
        for (int i = 2; i <= 25; i++) read(i, block(Holder.WORN, 8, i));
        assertEquals(20, read(100, block(Holder.WORN, 8, 26)).trails().getFirst().size());
        var landing = read(200, placed(28));
        assertEquals("placed", landing.state());
        assertTrue(landing.trails().isEmpty());
        assertEquals(5200, landing.glyphs().getFirst().deadline());
    }

    @Test
    void nearestFirstAndOneBreakOnlyClearsOne() {
        read(0);
        assertEquals(placed(2).position(), read(100, placed(3), placed(2)).glyphs().getFirst().block());
        tracker.broken(new BlockBroken(GlyphTracker.BEACON, placed(2).position(), 2100));
        assertEquals(List.of(new GlyphTracker.Cleared(3)), read(2300, placed(3)).events());
        assertEquals(List.of(new GlyphTracker.Missed()), read(5000).events());
        assertEquals(4900, tracker.lifetime());
    }

    @Test
    void earlyAndStaleAreNeitherMissesNorRepeated() {
        read(0);
        read(100, placed(2), placed(4));
        assertEquals(List.of(new GlyphTracker.Gone()), read(1100, placed(4)).events());
        assertEquals(List.of(new GlyphTracker.Gone()), read(8100, placed(4)).events());
        assertEquals("none", read(8300, placed(4)).state());
        assertEquals(5000, tracker.lifetime());
    }

    @Test
    void rollingMedianUsesOnlyLastFiveAndClampsAfterSampling() {
        read(0);
        read(100, placed(2));
        read(5500);
        read(6000, placed(2));
        read(11600);
        assertTrue(timing.learned());
        assertEquals(5500, tracker.lifetime());
        for (int i = 0; i < 3; i++) timing.observe(9000);
        assertEquals(8000, tracker.lifetime());
        for (int i = 0; i < 3; i++) timing.observe(2000);
        assertEquals(3000, tracker.lifetime());
    }
}
