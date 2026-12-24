package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BarnBookTest {
    private final BarnBook book = new BarnBook();
    private final Instant now = Instant.EPOCH;
    private final TreasureHints.Hint cave = new TreasureHints.Hint("test", "Cave",
            Optional.of(new SoulCatalog.Pos(0, 70, 0)));
    private final Optional<Vec3> origin = Optional.of(new Vec3(0, 70, 0));

    @Test
    void unknownAndReplacement() {
        assertFalse(book.treasure(null, now));
        assertNull(book.hint);
        assertEquals(1, book.unknownHints);
        book.treasure(cave, now);
        var second = new TreasureHints.Hint("next", "Well", Optional.empty());
        book.treasure(second, now.plusSeconds(1));
        assertSame(second, book.hint);
        assertFalse(book.approach(origin, now));
        assertNull(book.distance);
        assertFalse(book.expired(now.plusSeconds(1800)));
        assertTrue(book.expired(now.plusSeconds(1801)));
    }

    @Test
    void arrivalOnceAtTheRightHeightAndGracePeriod() {
        book.treasure(cave, now);
        assertFalse(book.approach(Optional.of(new Vec3(4.51, 70, .5)), now));
        assertFalse(book.approach(Optional.of(new Vec3(4.5, 64.4, .5)), now), "a floor below");
        assertFalse(book.approach(Optional.of(new Vec3(4.5, 100, .5)), now), "on the plateau above");
        assertTrue(book.approach(Optional.of(new Vec3(4.5, 64.5, .5)), now));
        assertFalse(book.approach(origin, now.plusSeconds(30)));
        assertFalse(book.expired(now.plusSeconds(59)));
        assertTrue(book.expired(now.plusSeconds(60)));
        book.treasure(cave, now);
        assertTrue(book.approach(origin, now));
    }

    @Test
    void lastStackMustDisappearNearby() {
        book.ask(HikerFood.APPLE, false, origin, now, true);
        book.ask(HikerFood.STEAK, true, origin, now, true);
        assertEquals(HikerFood.STEAK, book.request.food());
        assertTrue(book.request.reminder());
        book.inventory(false, Optional.of(new Vec3(0, 76, 0)));
        book.inventory(false, origin);
        assertNotNull(book.request);
        book.inventory(true, origin);
        book.inventory(false, Optional.of(new Vec3(0, 75, 0)));
        assertNull(book.request);
    }

    @Test
    void expiryAndReset() {
        book.ask(null, false, origin, now, false);
        book.treasure(null, now);
        assertEquals(1, book.unknownRequests);
        book.ask(HikerFood.BREAD, false, origin, now, true);
        assertFalse(book.requestExpired(now.plusSeconds(599)));
        assertTrue(book.requestExpired(now.plusSeconds(600)));
        book.treasure(cave, now);
        book.approach(origin, now);
        book.reset();
        assertNull(book.request);
        assertNull(book.hint);
        assertNull(book.distance);
        assertFalse(book.carried);
        assertEquals(0, book.unknownHints + book.unknownRequests);
    }
}
