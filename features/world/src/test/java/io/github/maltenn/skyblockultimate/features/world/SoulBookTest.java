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
        assertEquals(0, book.named("", "A").orElseThrow().distance(at(40)));
        assertTrue(find(0).learned());
        book.merge(SoulCatalog.imports("Z/A=3,70,0").souls());
        book.merge(bundled);
        assertEquals(1, book.known());
        assertEquals(0, book.named("", "A").orElseThrow().distance(at(0)));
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
        assertFalse(book.done(book.named("", "A").orElseThrow()));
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
        assertTrue(book.named("", "A").orElseThrow().pos().isEmpty());
        book.page("Z", Map.of("C", false));
        find(20);
        find(40);
        book.page("Z", Map.of("C", true));
        assertTrue(book.named("", "C").orElseThrow().pos().isEmpty());
    }

    @Test
    void sameNameInTwoZones() {
        book.merge(SoulCatalog.csv("Low,Fly,0,70,0,SKYHANNI_REPO,\nHigh,Fly,90,70,0,SKYHANNI_REPO,").souls());
        assertEquals(2, book.known());
        book.page("Low", Map.of("Fly", true));
        book.page("High", Map.of("Fly", false));
        assertTrue(book.done(book.named("Low", "Fly").orElseThrow()));
        assertFalse(book.done(book.named("High", "Fly").orElseThrow()));
        assertEquals(1, book.found());
        assertTrue(book.named("", "Fly").isEmpty());
        book.page("", Map.of("Fly", true));
        assertEquals(1, book.found());
        var places = SoulCatalog.csv("Low,Fly,0,70,0,SKYHANNI_REPO,\nHigh,Fly,90,70,0,SKYHANNI_REPO,").souls();
        var again = SoulBook.restore(places, "", book.labels());
        assertEquals(book.labels(), again.labels());
        // A save from before had names alone.
        var labels = new java.util.HashMap<>(book.labels());
        labels.put("found", "Fly");
        assertEquals(book.labels(), SoulBook.restore(places, "", labels).labels());
    }

    @Test
    void pointsOnlyAtSoulsStillToGet() {
        var places = SoulCatalog.csv("Z,A,0,70,0,SKYHANNI_REPO,\nZ,B,6,70,0,SKYHANNI_REPO,\nY,C,40,70,0,SKYHANNI_REPO,\nY,D,60,70,0,SKYHANNI_REPO,").souls();
        book.merge(places);
        assertFalse(book.hasWanted());
        assertTrue(book.nearestMissing(at(0), 9, Optional.empty(), 0).isEmpty());
        find(0);
        assertFalse(book.hasWanted());
        // The game counts more than we saw, so any other place may be found already.
        book.count(31, 52);
        find(5);
        assertFalse(book.hasWanted());
        book.page("Y", Map.of("C", true, "D", false));
        assertEquals("D", book.nearestMissing(at(0), 9, Optional.empty(), 0).getFirst().name());
        var fresh = new SoulBook();
        fresh.merge(places);
        fresh.find(Optional.of(at(0)), "Z", false);
        fresh.find(Optional.of(at(5)), "Z", false);
        assertEquals(2, fresh.nearestMissing(at(0), 9, Optional.empty(), 0).size());
        assertFalse(fresh.checked(fresh.named("Y", "C").orElseThrow()));
    }

    @Test
    void secondClickLeavesTheNeighbour() {
        book.merge(SoulCatalog.csv("Z,A,0,70,0,SKYHANNI_REPO,\nZ,B,6,70,0,SKYHANNI_REPO,").souls());
        assertEquals("A", find(1).soul().orElseThrow().name());
        assertTrue(book.find(Optional.of(at(1)), "Z", true).soul().isEmpty());
        assertFalse(book.done(book.named("Z", "B").orElseThrow()));
        assertEquals("B", book.find(Optional.of(at(5)), "Z", true).soul().orElseThrow().name());
    }

    /** Finds from before the list were saved where the player stood, under the name of the area. */
    @Test
    void oldFindsFoldIntoTheList() {
        book.merge(SoulCatalog.csv("Z,Far,-90,70,0,WIKI,").souls());
        book.find(Optional.of(at(5)), "Some Hut", false);
        book.find(Optional.of(at(42)), "Some Hut", false);
        book.find(Optional.of(at(200)), "Some Hut", false);
        var places = SoulCatalog.csv("Z,A,0,70,0,SKYHANNI_REPO,\nZ,B,40,70,0,SKYHANNI_REPO,\nZ,C,80,70,0,SKYHANNI_REPO,").souls();
        var restored = SoulBook.restore(places, book.learned(), book.labels());
        assertTrue(restored.done(restored.named("Z", "A").orElseThrow()));
        assertTrue(restored.done(restored.named("Z", "B").orElseThrow()));
        assertEquals(java.util.List.of("C"), restored.nearestMissing(at(0), 9, Optional.empty(), 0).stream()
                .map(SoulCatalog.Soul::name).toList());
        assertEquals(3, restored.found());
        assertEquals(4, restored.known());
        assertEquals("Some Hut||200,70,0|LEARNED", restored.learned());
        // A second profile still has to get them, and at the soul itself.
        var other = SoulBook.restore(places, book.learned(), Map.of());
        assertEquals(0, other.named("Z", "A").orElseThrow().distance(at(0)));
        assertFalse(other.done(other.named("Z", "A").orElseThrow()));
        // The shared places go with the next save. This profile's finds must not.
        var later = SoulBook.restore(places, restored.learned(), book.labels());
        assertTrue(later.done(later.named("Z", "A").orElseThrow()));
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
