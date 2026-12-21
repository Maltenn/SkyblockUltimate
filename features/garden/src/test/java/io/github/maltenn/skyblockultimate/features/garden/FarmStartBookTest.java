package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.garden.FarmStartBook.Farm;
import io.github.maltenn.skyblockultimate.features.garden.FarmStartBook.Start;
import io.github.maltenn.skyblockultimate.features.garden.FarmStartBook.Stop;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FarmStartBookTest {
    private final FarmStartBook book = new FarmStartBook();
    private final Farm farm = new Farm("Sugar Cane", "24");
    private long time;

    private Start add(int x) {
        var start = new Start(new Vec3(x, 70, -96), Optional.of(new Look(90, 3)), ++time);
        book.store(farm, start, new Stop(start.feet().add(10, 0, 0), time, 30));
        return start;
    }

    @Test
    void clusterWinsUntilOldRunsFallOut() {
        assertEquals(add(0), book.start(farm));
        add(1);
        var close = add(2);
        add(30);
        assertEquals(close, book.start(farm));
        add(31);
        assertEquals(add(32), book.start(farm));
        assertEquals(5, book.encode().get("start_sugar_cane_24").chars().filter(c -> c == ';').count() + 1);
        book.pin(farm, close);
        assertEquals(close, book.start(farm));
        var labels = book.encode();
        var restored = FarmStartBook.decode(k -> Optional.ofNullable(labels.get(k)));
        assertEquals(labels, restored.encode());
        assertEquals(close, restored.start(farm));
        restored.unpin(farm);
        assertEquals(32, restored.start(farm).feet().x());
    }

    @Test
    void newestTieAndStopExpiry() {
        add(1);
        var newest = add(20);
        assertEquals(newest, book.start(farm));
        assertEquals(30, book.stop(farm).feet().x());
        assertFalse(book.expire(5_000_000, 0));
        assertFalse(book.expire(3_600_002, 1));
        assertTrue(book.expire(3_600_003, 1));
        assertNull(book.stop(farm));
        assertEquals(newest, book.start(farm));
    }

    @Test
    void malformedLabels() {
        for (String s : List.of("", "garbage", "1,2,3", "1,,3,4", "1,2,3,-1", "1,2,3,4,NaN,8",
                "1,2,3,4,90,91", "1,2,3,4,0", "9".repeat(600))) {
            assertTrue(FarmStartBook.decode(k -> Optional.of(s)).encode().isEmpty(), s);
        }
        assertTrue(FarmStartBook.decode(k -> Optional.empty()).encode().isEmpty());
    }
}
