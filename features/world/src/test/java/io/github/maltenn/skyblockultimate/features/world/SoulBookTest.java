package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Map;
import java.util.Optional;

class SoulBookTest {
    private final SoulBook book = new SoulBook();

    private static Vec3 at(int x) { return new Vec3(x + .5, 70.5, .5); }
    private SoulBook.Find find(int x) { return book.find(Optional.of(at(x)), "Z", false); }

    @Test
    void priorityAndDeduplication() {
        var bundled = SoulCatalog.csv("Z,A,80,70,0,WIKI,").souls();
        book.merge(bundled);
        book.merge(SoulCatalog.imports("z/a=40,70,0").souls());
        assertEquals(0, book.named("A").orElseThrow().distance(at(40)));
        assertTrue(find(0).learned());
        book.merge(SoulCatalog.imports("Z/A=3,70,0").souls());
        book.merge(bundled);
        assertEquals(1, book.known());
        assertEquals(0, book.named("A").orElseThrow().distance(at(0)));
        assertEquals(1, book.found());
    }

    @Test
    void nearestAndGuideCorrections() {
        book.merge(SoulCatalog.imports("Z/A=8,70,0;Z/B=4,70,0;Y/C=-3,70,0").souls());
        assertEquals(2, book.nearestMissing(at(0), 2, Optional.empty(), 0).size());
        var near = book.nearestMissing(at(0), 3, Optional.of("z"), 6);
        assertEquals(1, near.size());
        assertEquals("B", near.getFirst().name());
        assertEquals("C", find(0).soul().orElseThrow().name());
        assertEquals("B", find(0).soul().orElseThrow().name());
        assertEquals("A", find(0).soul().orElseThrow().name());
        book.page("Z", Map.of("A", false, "B", true));
        assertFalse(book.done(book.named("A").orElseThrow()));
        assertEquals(2, book.found());
        book.count(1, 60);
        assertEquals(2, book.found());
        book.count(31, 60);
        assertEquals(29, book.missing());
    }

    @Test
    void bindingAndRestart() {
        book.page("Z", Map.of("A", false));
        assertTrue(find(-9).learned());
        var restored = SoulBook.restore(SoulCatalog.BUNDLED.souls(), book.learned(), book.labels());
        assertEquals(book.labels(), restored.labels());
        assertEquals(book.learned(), restored.learned());
        restored.page("z", Map.of("A", true));
        assertEquals("z|A|-9,70,0|LEARNED", restored.learned());
        assertEquals(1, restored.found());
        assertEquals("", restored.labels().get("found_at"));
        assertEquals("1/1", restored.zone("Z").orElseThrow().encode());
    }

    @Test
    void ambiguousChangesStaySeparate() {
        book.page("Z", Map.of("A", false, "B", false));
        find(0);
        book.page("Z", Map.of("A", true, "B", true));
        assertTrue(book.named("A").orElseThrow().pos().isEmpty());
        book.page("Z", Map.of("C", false));
        find(20);
        find(40);
        book.page("Z", Map.of("C", true));
        assertTrue(book.named("C").orElseThrow().pos().isEmpty());
    }

    @Test
    void alreadyAndCorruption() {
        var hit = book.find(Optional.of(at(0)), "Z", true);
        assertTrue(hit.learned());
        assertFalse(hit.fresh());
        assertEquals(0, book.found());
        assertTrue(book.done(hit.soul().orElseThrow()));
        var empty = SoulBook.restore(java.util.List.of(), "bad", Map.of("found_at", "bad", "found", "A"));
        assertEquals(0, empty.known());
        assertEquals(0, empty.found());
        assertEquals(52, empty.total());
    }
}
