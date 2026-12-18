package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.List;

class MirrorBookTest {
    private static final String ROUTE = "lava_maze:0,64,0;2,64,0";

    @Test void parseAndMerge() {
        var book = MirrorBook.parse(ROUTE + ";oops;20000,1,0|unknown:0,1,0");
        assertEquals(3, book.skipped());
        assertEquals(ROUTE, book.encode());
        var merged = book.merge(MirrorBook.parse("lava_maze:5,1,0;6,1,0|tubulator:2,1,0;4,1,0"));
        assertEquals(ROUTE + "|tubulator:2,1,0;4,1,0", merged.encode());
        assertEquals("Lava Maze 2", merged.route(MirrorRoom.LAVA_MAZE).orElseThrow()
                .stops().getLast().waypoint().name());
    }

    @Test void shortRunIgnored() {
        var book = MirrorBook.parse(ROUTE);
        book.put(MirrorRoom.LAVA_MAZE, List.of(new MirrorPoint(1, 1, 1), new MirrorPoint(2, 1, 1)));
        assertEquals(ROUTE, book.encode());
    }
}
