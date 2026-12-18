package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class MirrorCatalogTest {
    @Test void emptyBundle() {
        assertEquals("", MirrorCatalog.BUNDLED.book().encode());
        assertEquals(0, MirrorCatalog.BUNDLED.skipped());
    }

    @Test void orderingAndValidation() {
        var result = MirrorCatalog.parse("""
                # Synthetic test
                room,stop,x,y,z,source,note
                lava_maze,2,3,64,0,RECORDED,
                tubulator,2,5,64,0,RECORDED,
                lava_maze,1,0,64,0,RECORDED,
                tubulator,1,4,64,0,RECORDED,
                tubulator,3,4,320,0,RECORDED,
                lava_maze,1,7,64,0,RECORDED,
                bad
                """);
        assertEquals(3, result.skipped());
        assertEquals("lava_maze:0,64,0;3,64,0|tubulator:4,64,0;5,64,0", result.book().encode());
    }
}
