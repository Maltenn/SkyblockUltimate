package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.mining.HollowsBook.Evidence;
import org.junit.jupiter.api.Test;

class HollowsShareTest {
    @Test
    void selectionAndDrafts() {
        var book = new HollowsBook();
        var p = new Vec3(512, 70, 512);
        var area = HollowsPlace.DRAGONS_LAIR;
        book.learn("a", area, p.add(45, 0, 0), Evidence.NPC, 0);
        book.learn("a", HollowsPlace.FAIRY_GROTTO, p, Evidence.NPC, 0);
        var spots = book.spots("a");
        assertEquals("/pc Dragon's Lair: 557, 70, 512", HollowsShare.hint("!ch", "!ch", "skyblocker",
                area, spots, p, "").orElseThrow().hint().replacement().orElseThrow());
        assertEquals("/gc Fairy Grotto: 512, 70, 512", HollowsShare.hint("/gc !ch", "!ch", "skyblocker",
                null, spots, p, "").orElseThrow().hint().replacement().orElseThrow());
        assertEquals("/cc x: 512, y: 70, z: 512 | Fairy Grotto", HollowsShare.hint("/cc !ch grotto", "!ch",
                "patcher", area, spots, p, "").orElseThrow().hint().replacement().orElseThrow());
        assertEquals("No place called \"xyz\"", HollowsShare.hint("!ch xyz", "!ch", "patcher",
                area, spots, p, "").orElseThrow().hint().label());
        var far = HollowsShare.hint("!ch", "!ch", "patcher", null, spots, p.add(-101, 0, 0), "").orElseThrow();
        assertEquals("No place found near you yet", far.hint().label());
        assertTrue(far.hint().replacement().isEmpty());
    }
}
