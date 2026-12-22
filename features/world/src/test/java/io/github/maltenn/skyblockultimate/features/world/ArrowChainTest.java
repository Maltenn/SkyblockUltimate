package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.world.BurrowParticles.ArrowBand.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.world.SpadeCurve.Fit;
import java.util.List;
import org.junit.jupiter.api.Test;

class ArrowChainTest {
    private final List<Fit> blocks = ArrowLineTest.line(ArrowShapeTest.FLAT, MID);
    private final ArrowChain chain = new ArrowChain(blocks);
    private final Fit goal = new Fit(160, 72, 100);

    @Test void pruneAndConfirm() {
        assertTrue(chain.prune(blocks.stream().filter(b -> !b.equals(goal)).map(b ->
                HubGroundTest.column(new Vec3(b.x(), b.y(), b.z()), "stone", "air")).toList()));
        assertEquals(1, chain.size());
        assertEquals(goal, chain.current());
        var guess = new SpadeGuess(chain, "arrow", 22, 0);
        var real = new SpadeGuess(new Fit(160, 72, 101), 0, 0, 0).stop;
        assertEquals("found", guess.confirm(List.of(real)));
        assertEquals("dug", guess.dug(real.centre()));
        assertEquals("expired", guess.expire(600_000));
    }

    @Test void ambiguousFitsAndRadius() {
        Fit outside = new Fit(159, 72, 101);
        assertEquals(goal, chain.intersect(List.of(outside, goal), null).current());
        assertEquals(2, chain.intersect(List.of(goal, blocks.getFirst()), null).size());
        assertNull(chain.intersect(List.of(outside), null));
        var area = new SpadeGuess(outside, 4, 8, 0);
        var narrowed = chain.intersect(List.of(), area);
        assertEquals(goal, narrowed.current());
        assertEquals(1, narrowed.size());
        assertEquals(6, chain.size());
    }
}
