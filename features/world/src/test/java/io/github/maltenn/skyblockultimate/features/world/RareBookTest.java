package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.RareBook.Outcome.*;
import static io.github.maltenn.skyblockultimate.features.world.RareBook.Owner.*;
import static io.github.maltenn.skyblockultimate.features.world.RareKind.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class RareBookTest {
    private final Vec3 here = new Vec3(0, 64, 0);
    private final RareBook book = new RareBook(m -> RareKind.of(m.name()).orElseThrow());

    private Mob mob(int id, double x) {
        return new Mob(id, "Sphinx", OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(),
                false, Optional.empty(), false, List.of(), here.add(x, 0, 0), Optional.empty());
    }

    private void dig() {
        book.seen(List.of(), here, 0);
        book.dug(SPHINX, here, 1);
    }

    @Test
    void lateSphinxAndDeath() {
        dig();
        book.seen(List.of(mob(1, 15)), here, 85_000);
        assertEquals(MAYBE, book.get(1).owner());
        book.tick(here, 86_000);
        assertEquals(OWN, book.get(1).owner());
        assertEquals(KILLED, book.died(1, 87_000).getFirst().encounter().outcome());
        assertEquals(1, book.kills());
        assertTrue(book.died(1, 88_000).isEmpty());
        book.tick(here, 96_999);
        assertEquals(1, book.recent().size());
        book.tick(here, 97_000);
        assertTrue(book.recent().isEmpty());
    }

    @Test
    void closePairStaysUncertain() {
        dig();
        book.seen(List.of(mob(1, 3)), here, 10);
        book.seen(List.of(mob(1, 1), mob(2, 5)), here, 500);
        book.tick(here, 1010);
        assertEquals(MAYBE, book.get(1).owner());
        assertEquals(MAYBE, book.get(2).owner());
        book.died(2, 1100);
        assertEquals(1, book.kills());
    }

    @Test
    void clearWinnerAtWindowEnd() {
        dig();
        book.seen(List.of(mob(2, 7), mob(1, 4), mob(3, 20)), here, 89_900);
        book.tick(here, 90_001);
        assertEquals(OWN, book.get(1).owner());
        assertEquals(OTHER, book.get(2).owner());
        assertEquals(OTHER, book.get(3).owner());
        assertEquals(2, book.seenOthers());
    }

    @Test
    void firstReadAndExistingCannotBeClaimed() {
        book.dug(SPHINX, here, 1);
        book.seen(List.of(mob(1, 2)), here, 2);
        book.dug(SPHINX, here, 3);
        book.seen(List.of(mob(1, 1)), here, 4);
        book.tick(here, 1100);
        assertEquals(OTHER, book.get(1).owner());
        assertEquals(RESET, book.reset(1200).getFirst().encounter().outcome());
        assertFalse(book.busy());
        assertEquals(2, book.ownSpawns());
        book.seen(List.of(mob(1, 1)), here, 1300);
        assertEquals(OTHER, book.get(1).owner());
    }

    @Test
    void explicitOwnerAndDistanceOnLoss() {
        var mine = new Mob(1, "Sphinx", OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(),
                false, Optional.of("Me"), true, List.of(), here, Optional.empty());
        book.seen(List.of(mine, mob(2, 25)), here, 0);
        assertEquals(OWN, book.get(1).owner());
        assertTrue(book.tick(here, 4999).isEmpty());
        var ends = book.tick(here, 5000);
        assertEquals(GONE, ends.getFirst().encounter().outcome());
        assertEquals(LEFT, ends.getLast().encounter().outcome());
        assertFalse(book.busy());
    }

    @Test
    void aReturningIdIsNotANewSpawn() {
        book.seen(List.of(mob(1, 1)), here, 0);
        book.tick(here, 5000);
        book.dug(SPHINX, here, 6000);
        book.seen(List.of(mob(1, 1), mob(2, 6)), here, 6500);
        book.tick(here, 7500);
        assertEquals(OTHER, book.get(1).owner());
        assertEquals(OWN, book.get(2).owner());
    }

    @Test
    void explicitOwnerConsumesOneDig() {
        dig();
        book.dug(SPHINX, here, 2);
        var mine = new Mob(1, "Sphinx", OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(),
                false, Optional.of("Me"), true, List.of(), here, Optional.empty());
        book.seen(List.of(mob(2, 2), mine), here, 10);
        assertEquals(OWN, book.get(1).owner());
        book.tick(here, 1010);
        assertEquals(OWN, book.get(2).owner());
    }

    @Test
    void noTagStillCounts() {
        book.dug(KING, here, 0);
        book.tick(here, 8000);
        assertFalse(book.busy());
        assertEquals(1, book.ownSpawns());
    }

    @Test
    void whatHatchesFromYourCocoonIsStillYours() {
        dig();
        book.seen(List.of(mob(1, 1)), here, 500);
        book.tick(here, 2000);
        assertEquals(OWN, book.get(1).owner());
        book.died(1, 5000);
        assertTrue(book.cocooned(SPHINX, 5100)); // The line may also come first.
        book.seen(List.of(mob(2, 1)), here, 11_400);
        book.tick(here, 12_500);
        assertEquals(OWN, book.get(2).owner());
        assertEquals(1, book.ownSpawns());
        assertEquals(0, book.seenOthers());
        assertTrue(book.cocooned(SPHINX, 13_000));
        book.died(2, 13_100);
        book.tick(here, 29_000);
        assertFalse(book.busy());
        book.seen(List.of(mob(3, 1)), here, 29_100);
        assertEquals(OTHER, book.get(3).owner());
    }

    @Test
    void aCocoonDoesNotMakeSomeoneElsesMobYours() {
        book.seen(List.of(), here, 0);
        assertFalse(book.cocooned(SPHINX, 10));
        book.seen(List.of(mob(1, 1)), here, 20);
        assertFalse(book.cocooned(SPHINX, 30));
        book.died(1, 40);
        assertFalse(book.cocooned(SPHINX, 50));
        book.seen(List.of(mob(2, 1)), here, 6000);
        assertEquals(OTHER, book.get(2).owner());
    }

    /** Killed within its first second, before it was clear whose it is. The kill timer calls it "maybe yours" too. */
    @Test
    void whatHatchesFromAnUncertainMobStaysUncertain() {
        dig();
        book.seen(List.of(mob(1, 1)), here, 500);
        assertEquals(MAYBE, book.get(1).owner());
        book.died(1, 700);
        assertTrue(book.cocooned(SPHINX, 750));
        assertEquals(MAYBE, book.pendingOwner());
        book.seen(List.of(mob(2, 1)), here, 7000);
        assertEquals(MAYBE, book.get(2).owner());
        book.tick(here, 8100);
        assertEquals(MAYBE, book.get(2).owner());
        assertEquals(0, book.seenOthers());
        assertFalse(book.pending() != null);
    }
}
