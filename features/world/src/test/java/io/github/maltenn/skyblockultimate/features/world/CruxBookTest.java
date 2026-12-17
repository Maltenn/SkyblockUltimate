package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.world.CruxBook.Kind;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CruxBookTest {
    private final CruxBook book = new CruxBook();
    private final List<Kind> rows = CruxBook.read("Accessory", "CRUX_RING", List.of(
            "IV Volt: 42/50 kills", "- Shadow: 995/1,000", "3 Shy: Maxed!",
            "Total bonuses:", "+1 Rift Time")).orElseThrow();

    @Test
    void accessoryOnly() {
        assertEquals(List.of(new Kind("Volt", 4, 42, 50, false, 0), new Kind("Shadow", 0, 995, 1000, false, 0),
                new Kind("Shy", 3, 0, 0, true, 0)), rows);
        assertTrue(CruxBook.read("Scribe Crux", "", List.of("Material")).isEmpty());
        assertTrue(CruxBook.read("Ring", "", List.of("Volt: 3/4")).isEmpty());
        assertEquals(List.of(new Kind("Volt", 0, 4, 4, false, 0)), CruxBook.read("Crux", "", List.of(
                "9999999999999999999999 Shy: Maxed", "Shadow: 2/0", "junk", "Volt: 5/4",
                "Scribe: 999999999999999999999999/9")).orElseThrow());
    }

    @Test
    void fractionsEstimatesAndSync() {
        assertEquals(0, book.overall());
        assertTrue(book.update(rows, 1).changes().isEmpty());
        assertEquals(.84, CruxBook.fraction(rows.getFirst()));
        assertEquals((.84 + .995 + 1) / 3, book.overall(), .00001);
        assertEquals("Shadow", book.next(Optional.empty()).orElseThrow().name());
        assertEquals("Volt", book.next(Optional.of("Volt")).orElseThrow().name());
        assertFalse(book.kill("Revolt"));
        assertFalse(book.kill("Voltage"));
        assertFalse(book.kill("Volt_1"));
        assertTrue(book.kill("Wild VOLT"));
        assertEquals(7, CruxBook.left(book.kind("Volt")));
        book.learnArea("Dreadfarm", "Volt");
        var copy = CruxBook.restore(book.labels());
        assertEquals(book.labels(), copy.labels());
        assertEquals(8, CruxBook.left(copy.here("Dreadfarm").orElseThrow()));
        assertFalse(book.update(rows, 2).allMaxed());
        assertEquals(0, book.kind("Volt").estimated());
        var done = book.update(CruxBook.read("Crux", "", List.of("V Volt: Maxed", "I Shadow: Maxed",
                "3 Shy: Maxed")).orElseThrow(), 3);
        assertTrue(done.allMaxed());
        assertEquals(new CruxBook.Change("Volt", 4, 5), done.changes().getFirst());
        assertTrue(book.next(Optional.of("Volt")).isEmpty());
    }
}
