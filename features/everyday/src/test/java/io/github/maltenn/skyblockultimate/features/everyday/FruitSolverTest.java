package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class FruitSolverTest {
    @Test void seededZeroAndLimits() {
        var b = new FruitBoard();
        b.change(new BlockChanged("minecraft:sand","minecraft:sandstone",new Vec3(-112,72,19),0));
        b.clue(0,null);
        var r = FruitSolver.solve(b,4000,()->0);
        assertEquals(r.pick(),FruitSolver.solve(b,4000,()->0).pick());
        assertFalse(r.low());
        assertEquals(0,r.bombs()[8]);
        b.clue(3,null);
        var low = FruitSolver.solve(b,20000,()->0);
        assertEquals(4000,low.attempts());
        assertTrue(low.low());
        var clock = new java.util.concurrent.atomic.AtomicLong();
        assertEquals(2,FruitSolver.solve(b,500,()->clock.getAndAdd(1_000_000)).attempts());
    }

    @Test void forcedBoard() {
        var b = new FruitBoard();
        int i = 0;
        for (var f : FruitBoard.Fruit.values()) {
            for (int j = 0; j < f.count; j++) b.cells[i++] = f;
        }
        b.cells[48] = null;
        var r = FruitSolver.solve(b,500,()->0);
        assertEquals(48,r.pick());
        assertEquals(FruitBoard.Fruit.Dragonfruit,r.likely()[48]);
        assertEquals(1200,r.expected());
        assertEquals(50,b.shapes(r,true).size());
    }
}
