package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class SafeSpotsTest {
    @Test
    void bundledSpots() {
        var data = SafeSpots.bundled();
        assertEquals(0, data.skipped());
        assertEquals(3, data.spots().stream().filter(s -> !s.stand()).count());
        assertEquals(8, data.spots().stream().filter(SafeSpots.Spot::stand).count());
        for (var spot : data.spots()) {
            assertTrue(spot.uncertain() && spot.tier().isEmpty(), spot.toString());
            assertTrue(spot.block().y() >= 76 && spot.block().y() <= 79, spot.toString());
        }
    }

    @Test
    void ownSpotsWinAndNothingShowsTwice() {
        var bundled = SafeSpots.bundled().spots();
        // The two safe spots side by side and the throwing place next to them are one mark.
        var all = SafeSpots.merge(List.of(), bundled, "5", true, true);
        assertEquals(9, all.size());
        assertEquals(2, all.stream().filter(s -> !s.stand()).count());
        for (var a : all) for (var b : all) assertTrue(a == b || a.block().distanceTo(b.block()) > 2);
        var own = SafeSpots.own("-90 78 -128 Mine; -90 78 -128 Mine");
        var mine = SafeSpots.merge(own, bundled, "", true, false);
        assertEquals(2, mine.size());
        assertEquals("Mine", mine.getFirst().label());
        assertEquals(new Vec3(-141, 77, -91), mine.getLast().block());
        assertEquals(8, SafeSpots.merge(own, bundled, "", false, true).size());
        assertEquals(List.of(), SafeSpots.merge(own, bundled, "", false, false));
        var tiers = SafeSpots.parse("safe,1,2,3,A,1,recorded\nstand,9,2,3,B,,recorded").spots();
        assertEquals(1, SafeSpots.merge(List.of(), tiers, "2", true, true).size());
        assertEquals(2, SafeSpots.merge(List.of(), tiers, "1", true, true).size());
    }

    @Test
    void rowsAndComments() {
        var data = SafeSpots.parse("""
                # test
                kind,x,y,z,label,tier,status
                safe,1,2,3,A,,recorded
                safe,2,3,4,B,1,unverified
                safe,x,3,4,B,1,recorded
                safe,1,2,3,A,,other
                invalid
                """);
        assertEquals(3, data.skipped());
        assertEquals(2, data.spots().size());
        assertTrue(data.spots().getLast().uncertain());
    }

    @Test
    void personal() {
        String text = SafeSpots.add("0 0 0;bad", new Vec3(-.2, 1, 2), "a long label over sixteen");
        var own = SafeSpots.own(text);
        assertEquals(2, own.size());
        assertEquals(new Vec3(-1, 1, 2), own.getLast().block());
        assertEquals(16, own.getLast().label().length());
        String full = "1 2 3;".repeat(20);
        assertEquals(16, SafeSpots.own(full).size());
        assertEquals(full, SafeSpots.add(full, own.getFirst().block(), "test"));
    }

    @Test
    void everyBundledStandNamesItsPile() {
        var stands = SafeSpots.stands(SafeSpots.bundled().spots(), "");
        assertEquals(8, stands.size());
        for (var stand : stands) assertNotNull(stand.crate(), stand.toString());
        assertEquals("Throw · X Cannon (maybe)", stands.getLast().text());
        assertNull(new SafeSpots.Spot(new Vec3(0, 0, 0), "Shop", "", false).crate(), "An own mark is only a mark");
        assertEquals(6, CrateSpot.drops().size());
        assertEquals(CrateSpot.SHOP, CrateSpot.atDrop(new Vec3(-97, 70, -111)));
        assertNull(CrateSpot.atDrop(new Vec3(0, 78, 0)));
    }
}
