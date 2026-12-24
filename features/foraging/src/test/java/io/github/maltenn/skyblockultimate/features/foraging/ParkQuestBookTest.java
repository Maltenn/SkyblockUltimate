package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class ParkQuestBookTest {
    private final ParkQuestChain charlie = ParkQuestChain.ALL.get(1);
    private final ParkQuestChain kelly = ParkQuestChain.ALL.get(2);

    @Test
    void gateInfersEarlierTasksOnlyAndNeverGuessesNext() {
        var book = new ParkQuestBook();
        assertTrue(book.gate(kelly));
        assertEquals(List.of("Foraging Tutorial", "Into the Woods"), book.completed());
        assertFalse(book.gate(charlie));
        assertSame(kelly, book.open());
        assertTrue(book.task(kelly, true));
        assertNull(book.open());
        assertFalse(book.task(kelly, true));
        assertTrue(book.task(kelly, false));
        assertNull(book.open());
        assertTrue(book.gate(kelly));
        var copy = ParkQuestBook.decode(book.encode(), "");
        assertSame(kelly, copy.open());
        assertEquals(book.completed(), copy.completed());
        assertNull(ParkQuestBook.decode("1:2:2", "").open());
        assertNull(ParkQuestBook.decode("1:abc:1", "").open());
        assertNull(ParkQuestBook.decode("2:2:1", "").open());
    }

    @Test
    void theFirstOfTwoGiversIsRememberedForThatQuestOnly() {
        var rebuild = ParkQuestChain.ALL.get(4);
        var book = new ParkQuestBook();
        book.gate(rebuild);
        assertFalse(ParkQuestBook.decode(book.encode(), "").met());
        assertTrue(book.meet());
        assertFalse(book.meet());
        assertTrue(ParkQuestBook.decode(book.encode(), "").met());
        assertFalse(ParkQuestBook.decode("1:5:15:damaged", "").met());
        assertSame(rebuild, ParkQuestBook.decode("1:5:15:damaged", "").open());
        var again = new ParkQuestBook();
        again.gate(rebuild);
        book.applyPending(again);
        assertTrue(book.met(), "the gate said it once more");
        book.gate(ParkQuestChain.ALL.get(5));
        assertFalse(book.met());
    }

    @Test
    void pendingCorrectionsAndSpotsBelongOnlyToTheirProfile() {
        var apple = new ParkQuestBook();
        apple.task(charlie, true);
        var pending = new ParkQuestBook();
        pending.task(charlie, false);
        pending.gate(charlie);
        pending.learn("Charlie", new Vec3(.1, 1, 0));
        pending.learn("Charlie", new Vec3(4, 1, 0));
        apple.applyPending(pending);
        apple.mergeSpots(pending);
        var banana = new ParkQuestBook();
        assertNull(banana.open());
        assertTrue(banana.nearest(charlie, null).isEmpty());
        var copy = ParkQuestBook.decode(apple.encode(), apple.sightings() + ";Charlie,NaN,0,0,1;bad");
        assertSame(charlie, copy.open());
        var spot = copy.nearest(charlie, null).orElseThrow();
        assertEquals(new Vec3(2, 1, 0), spot.position());
        assertEquals(2, spot.count());
        assertEquals(apple.sightings(), copy.sightings());
        for (int i = 1; i <= 16; i++) copy.learn("Charlie", new Vec3(i * 10, 1, 0));
        assertEquals(17, copy.sightings().split(";").length);
        assertEquals(10, copy.nearest(charlie, new Vec3(0, 1, 0)).orElseThrow().position().x());
    }
}
