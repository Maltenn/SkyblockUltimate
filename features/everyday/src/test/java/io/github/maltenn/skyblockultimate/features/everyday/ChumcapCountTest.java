package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChumcapCountTest {
    private final Vec3 player = new Vec3(2, 64, 3);
    private final ChumcapCount counter = new ChumcapCount();

    private NameTag tag(int id, double height) {
        return new NameTag(id, "Sam's Chumcap Bucket", player.add(0, height, 0));
    }

    private int seen(double height) {
        var reading = counter.count(List.of(tag(1, height)), player, "Alex");
        assertFalse(reading.own());
        return reading.seen();
    }

    @Test
    void verticalRangeHasOneBlockOfHysteresis() {
        assertEquals(0, seen(31.1));
        assertEquals(0, seen(30.5));
        assertEquals(1, seen(30));
        assertEquals(1, seen(30.5));
        assertEquals(1, seen(31));
        assertEquals(0, seen(31.1));
        assertEquals(1, seen(30));
        counter.reset();
        assertEquals(0, seen(30.5));
    }

    @Test
    void countsDistinctStandsEvenForOneOwnerAndChecksOwnershipPastCap() {
        var tags = List.of(tag(1, 0), tag(1, 0), tag(2, 0), tag(3, 0), tag(4, 0), tag(5, 0),
                new NameTag(6, "[MVP+] Alex_7's Chumcap Bucket", player),
                new NameTag(7, "Sam's Chum Bucket", player));
        assertEquals(new ChumcapCount.Reading(4, 6, true), counter.count(tags, player, "Alex_7"));
        assertEquals(new ChumcapCount.Reading(4, 6, false), counter.count(tags, player, "Alex"));
    }
}
