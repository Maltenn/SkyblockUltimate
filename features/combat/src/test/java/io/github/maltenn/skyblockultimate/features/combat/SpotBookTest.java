package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import java.util.List;
import org.junit.jupiter.api.Test;

class SpotBookTest {
    private final SpotBook book = new SpotBook();
    private final Vec3 point = new Vec3(0, 0, 0);
    private final NameTag open = new NameTag(1, "Place a supply chest here!", point.add(.4, 0, 0));

    @Test
    void statusAndCap() {
        book.learn(List.of(open, new NameTag(2, "Supply received!", point.add(2, 0, 0))));
        assertEquals(List.of(point), book.all());
        assertTrue(book.open().isEmpty());
        book.learn(List.of(open));
        assertEquals(book.all(), book.open());
        for (int i = 1; i < 16; i++) book.learn(List.of(new NameTag(i, "✔", point.add(i * 3, 0, 0))));
        assertEquals(12, book.all().size());
        book.newRun();
        assertEquals(book.all(), book.open());
        assertEquals(book.all(), SpotBook.decode(book.encode()).all());
        for (var bad : List.of("bad", "1,2,3,0,0;?", "a,1,2,3,4", "1,2,3,9,1")) {
            assertTrue(SpotBook.decode(bad).all().isEmpty());
        }
    }

    @Test
    void theKnownPlacesAreTargetsUntilTheyAreFilled() {
        assertEquals(CrateSpot.drops(), book.targets());
        var shop = CrateSpot.SHOP.drop.orElseThrow();
        book.learn(List.of(new NameTag(1, "✓ SUPPLIES RECEIVED ✓", new Vec3(-98.5, 81, -112.5))));
        assertEquals(List.of(shop), book.all(), "The tag names the place under it");
        assertEquals(5, book.targets().size());
        assertFalse(book.targets().contains(shop));
        for (var place : CrateSpot.drops()) book.learn(List.of(new NameTag(2, "✓ SUPPLIES RECEIVED ✓", place)));
        assertEquals(6, book.targets().size(), "With every place filled all of them");
        assertEquals(List.of(shop), SpotBook.decode("-98,81,-112,0,0").all());
    }

    /** Before the six places were known, two tags of one place could be saved as two spots. */
    @Test
    void twoOldSpotsOfOnePlaceBecomeOne() {
        var shop = CrateSpot.SHOP.drop.orElseThrow();
        assertEquals(List.of(shop, new Vec3(0, 70, 0)), SpotBook.decode("-98,81,-112,2,1;-97,78,-110,0,0;0,70,0,1,0").all());
        assertTrue(SpotBook.decode("0,70,0,1,0;0,70,0,1,0").all().isEmpty(), "the same row twice is damage");
    }

    @Test
    void requiresThreeNearbyMissesAcrossReloads() {
        book.learn(List.of(open));
        book.visit(point);
        book.newRun();
        book.visit(point.add(41, 0, 0));
        book.newRun();
        var current = book;
        for (int i = 0; i < 3; i++) {
            assertFalse(current.all().isEmpty());
            current.visit(point.add(40, 0, 0));
            current = SpotBook.decode(current.encode());
            current.newRun();
        }
        assertTrue(current.all().isEmpty());
    }
}
