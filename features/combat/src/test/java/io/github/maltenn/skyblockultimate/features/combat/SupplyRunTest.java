package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class SupplyRunTest {
    private static final Vec3 ORIGIN = new Vec3(0, 64, 0);
    private static final Instant NOW = Instant.EPOCH;
    private final SupplyRun.Arena arena = new SupplyRun.Arena(List.of());
    private final SupplyRun run = new SupplyRun(arena);

    @Test
    void elleKeywordsAndUnrelatedLines() {
        run.elle("Look at that lava!");
        assertEquals(SupplyRun.Phase.ARRIVAL, run.snapshot().phase());
        run.elle("The lava swallowed our SUPPLIES!");
        assertEquals(SupplyRun.Phase.SUPPLIES, run.snapshot().phase());
        run.picked(NOW);
        run.elle("The ballista isn't built.");
        run.elle("The ballista isn't ready!");
        run.elle("Have you already started the ballista?");
        assertTrue(run.snapshot().carrying());
        run.elle("We finished the ballista!");
        assertEquals(SupplyRun.Phase.FUEL, run.snapshot().phase());
        assertFalse(run.snapshot().carrying());
        run.elle("Quick, into the lair!");
        assertEquals(SupplyRun.Phase.BOSS, run.snapshot().phase());
        run.elle("We defeated Kuudra!");
        assertEquals(SupplyRun.Phase.DONE, run.snapshot().phase());
    }

    @Test
    void rankedDeliveryAndMonotoneProgress() {
        run.picked(NOW);
        assertFalse(run.recovered("Alex", 3, 5, "Me"));
        assertTrue(run.snapshot().carrying());
        var m = KuudraPatterns.RECOVERED.compiled().matcher("✦ [MVP++] Me recovered one of Elle's supplies! (2/5)");
        assertTrue(m.matches());
        assertTrue(run.recovered(m.group("player"), Long.parseLong(m.group("count")),
                Long.parseLong(m.group("total")), "Me"));
        assertFalse(run.snapshot().carrying());
        assertEquals(3, run.snapshot().delivered());
        assertEquals(5, run.snapshot().total());
        run.recovered("Alex", 5, 5, "Me");
        assertEquals(SupplyRun.Phase.BUILD, run.snapshot().phase());
        run.scan(List.of(chest(1, 10)), List.of(), ORIGIN, NOW);
        assertEquals(SupplyRun.Phase.FUEL, run.snapshot().phase());
    }

    private static BlockSeen chest(int id, double x) {
        return new BlockSeen("minecraft:chest", ORIGIN.add(x, 0, 0), BlockSeen.Holder.CARRIED, OptionalInt.of(id));
    }

    @Test
    void disappearanceUsesPreviousDistanceAndTimesOut() {
        run.scan(List.of(chest(1, 4), chest(1, 4), chest(2, 5),
                new BlockSeen("minecraft:chest", ORIGIN, BlockSeen.Holder.PLACED, OptionalInt.empty()),
                new BlockSeen("minecraft:stone", ORIGIN, BlockSeen.Holder.CARRIED, OptionalInt.of(3))),
                List.of(), ORIGIN, NOW);
        assertEquals(SupplyRun.Phase.SUPPLIES, run.snapshot().phase());
        assertEquals(2, run.snapshot().piles().size());
        run.scan(List.of(chest(1, 4)), List.of(), ORIGIN, NOW);
        assertFalse(run.snapshot().carrying());
        run.scan(List.of(), List.of(), ORIGIN.add(20, 0, 0), NOW);
        assertTrue(run.snapshot().carrying());
        run.scan(List.of(), List.of(), ORIGIN, NOW.plusSeconds(59));
        assertTrue(run.snapshot().carrying());
        run.scan(List.of(), List.of(), ORIGIN, NOW.plusSeconds(60));
        assertFalse(run.snapshot().carrying());
    }

    @Test
    void aGiantUnderTheLavaMarksTheHeadItHoldsUp() {
        assertTrue(SupplyRun.PILE_BLOCKS.contains("minecraft:player_head"));
        run.scan(List.of(new BlockSeen("minecraft:player_head", new Vec3(-90, 62, -110), BlockSeen.Holder.CARRIED,
                OptionalInt.of(9))), List.of(), new Vec3(-80, 78, -110), NOW);
        assertEquals(SupplyRun.Phase.SUPPLIES, run.snapshot().phase());
        assertEquals(List.of(new Vec3(-90, 75, -110)), run.snapshot().piles());
    }

    @Test
    void learnsRoundedSpotsAcrossRuns() {
        var tags = new ArrayList<NameTag>();
        tags.add(new NameTag(1, "Supply here", ORIGIN.add(.2, 0, 0)));
        tags.add(new NameTag(2, "Supply received", ORIGIN.add(2, 0, 0)));
        for (int i = 1; i <= 15; i++) tags.add(new NameTag(i + 4, "Supply here", ORIGIN.add(i * 5, 0, 0)));
        run.scan(List.of(), tags, ORIGIN, NOW);
        assertEquals(11, run.snapshot().open().size());
        assertFalse(run.snapshot().open().contains(ORIGIN));
        run.recovered("Alex", 6, 6, "Me");
        assertTrue(run.snapshot().open().isEmpty());
        var next = new SupplyRun(arena).snapshot();
        assertEquals(12, next.open().size());
        assertTrue(next.open().contains(ORIGIN));
    }

    @Test
    void theSixPlacesAreKnownBeforeAnyTagAndCloseUnderAReceivedTag() {
        var known = new SupplyRun(new SupplyRun.Arena(CrateSpot.drops()));
        var shop = CrateSpot.SHOP.drop.orElseThrow();
        assertEquals(6, known.snapshot().open().size());
        known.scan(List.of(), List.of(new NameTag(1, "✓ SUPPLIES RECEIVED ✓", new Vec3(-98.5, 81, -112.5))), ORIGIN, NOW);
        assertEquals(5, known.snapshot().open().size());
        assertFalse(known.snapshot().open().contains(shop));
        // An open tag beside a place is that place, not a seventh.
        known.scan(List.of(), List.of(new NameTag(2, "Supply here", new Vec3(-94, 80, -105))), ORIGIN, NOW);
        assertEquals(5, known.snapshot().open().size());
        assertTrue(known.snapshot().open().contains(CrateSpot.TRIANGLE.drop.orElseThrow()));
        known.recovered("Alex", 6, 6, "Me");
        assertTrue(known.snapshot().open().isEmpty());
        // A tag anywhere else is still a place of its own.
        assertEquals(new Vec3(-60, 78, -60), CrateSpot.drop(new Vec3(-60, 78, -60)));
    }

    @Test
    void theCrateIsBesideTheGiantOnTheSideItFaces() {
        var giant = new Vec3(-120, 62, -110);
        for (double yaw : new double[] {0, 90, -135, 400}) {
            var run = new SupplyRun(new SupplyRun.Arena(List.of()));
            run.scan(List.of(new BlockSeen("minecraft:player_head", giant, BlockSeen.Holder.CARRIED, OptionalInt.of(9))),
                    id -> id == 9 ? OptionalDouble.of(yaw) : OptionalDouble.empty(), List.of(), new Vec3(-100, 78, -110), NOW);
            var crate = run.snapshot().piles().getFirst();
            assertEquals(75, crate.y());
            // Skyblocker's and Odin's own marks for a giant that faces this way.
            for (double[] mark : new double[][] {{4.5, 115}, {3.7, 130}}) {
                double turn = Math.toRadians(yaw + mark[1]);
                assertTrue(CrateSpot.distance(crate, giant.add(mark[0] * Math.cos(turn), 0, mark[0] * Math.sin(turn))) < .75);
            }
        }
    }

    @Test
    void examplesAndChatBoundaries() {
        for (var pattern : List.of(KuudraPatterns.ELLE, KuudraPatterns.PICKED, KuudraPatterns.SLIPPED, KuudraPatterns.RECOVERED,
                KuudraPatterns.OPEN, KuudraPatterns.DONE, KuudraPatterns.BUILD)) {
            for (String example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example).matches());
                assertFalse(pattern.compiled().matcher("Alex: " + example).matches() && pattern.anchor().isPresent());
            }
        }
    }

    @Test
    void ellesPhaseAnnouncements() {
        for (var phase : List.of(KuudraPatterns.SUPPLIES, KuudraPatterns.COLLECTED, KuudraPatterns.READY,
                KuudraPatterns.LAIR, KuudraPatterns.END)) {
            var chat = KuudraPatterns.ELLE.compiled().matcher("[NPC] Elle: " + phase.examples().getFirst());
            assertTrue(chat.matches());
            run.elle(chat.group("text"));
            assertEquals(phase == KuudraPatterns.SUPPLIES ? SupplyRun.Phase.SUPPLIES
                    : phase == KuudraPatterns.COLLECTED ? SupplyRun.Phase.BUILD
                    : phase == KuudraPatterns.READY ? SupplyRun.Phase.FUEL
                    : phase == KuudraPatterns.LAIR ? SupplyRun.Phase.BOSS : SupplyRun.Phase.DONE, run.snapshot().phase());
        }
    }

    @Test
    void elleThanksForSuppliesEndsTheHaul() {
        run.elle("ARGH! All of the supplies fell into the lava! You need to retrieve them quickly!");
        run.recovered("Alex", 2, 6, "Me");
        run.elle("OMG! Great work collecting my supplies!");
        var state = run.snapshot();
        assertEquals(SupplyRun.Phase.BUILD, state.phase());
        assertEquals(6, state.delivered());
        assertTrue(state.open().isEmpty());
        for (var pattern : List.of(KuudraPatterns.SUPPLIES, KuudraPatterns.READY, KuudraPatterns.LAIR,
                KuudraPatterns.END, KuudraPatterns.COLLECTED)) {
            for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches(), line);
        }
        assertFalse(KuudraPatterns.COLLECTED.compiled().matcher("Okay adventurers, I will go and fish up Kuudra!")
                .matches());
    }
}
