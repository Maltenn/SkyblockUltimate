package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class FruitBoardTest {
    @Test void digsRevealsAndStacking() {
        var b = new FruitBoard();
        Vec3 origin = new Vec3(-112,72,19);
        b.change(new BlockChanged("minecraft:sand","minecraft:sandstone_stairs",origin,0));
        assertEquals(0,b.digs);
        int x = 0;
        for (var f : List.of(FruitBoard.Fruit.Apple, FruitBoard.Fruit.Cherry, FruitBoard.Fruit.Pomegranate,
                FruitBoard.Fruit.Durian, FruitBoard.Fruit.Coconut)) {
            var pos = origin.add(++x,0,0);
            var change = new BlockChanged("minecraft:sand","minecraft:sandstone",pos,0);
            b.change(change);
            b.change(change);
            b.reveal(pos.add(.5,1,.5),f.name() + " (+300)");
            assertEquals(f,b.cells[x]);
            b.clue(1,null);
            assertEquals(x,b.clues.getLast().cell());
            assertEquals(x,b.digs);
            if (x == 3) assertEquals(300,b.points(FruitBoard.Fruit.Apple));
            if (x == 4) assertEquals(250,b.points(FruitBoard.Fruit.Cherry));
        }
        assertEquals(200,b.points(FruitBoard.Fruit.Apple));
        assertEquals(500,b.points(FruitBoard.Fruit.Cherry));
        assertEquals(5,b.unique());
    }
}
