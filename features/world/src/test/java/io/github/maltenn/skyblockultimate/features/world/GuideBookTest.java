package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.world.GuideBook.Objective;
import io.github.maltenn.skyblockultimate.features.world.GuideBook.Progress;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GuideBookTest {
    private final GuideBook book = new GuideBook();

    private Objective item(String category, String name, boolean done) {
        return new Objective(category, name, done, GuideBook.zone(name));
    }

    @Test
    void replacesPagesAndOnlyReportsObservedTransitions() {
        book.overview(Map.of("A", new Progress(1, 9)), 1);
        assertEquals(8, book.left());
        var first = item("A", "First", true);
        var second = item("A", "Second", false);
        assertTrue(book.page("A", List.of(first, second), 2).isEmpty());
        book.overview(Map.of("A", new Progress(1, 9)), 3);
        assertEquals(1, book.left());
        var finished = item("A", "Second", true);
        assertEquals(List.of(finished), book.page("A", List.of(finished), 4));
        assertEquals(1, book.total());
        assertTrue(book.page("A", List.of(finished, first), 5).isEmpty());
    }

    @Test
    void guideOrderAndZoneTakePriority() {
        var order = new LinkedHashMap<String, Progress>();
        for (String c : List.of("A", "B", "C")) order.put(c, new Progress(0, 2));
        book.overview(order, 1);
        var local = new Objective("C", "Explore", false, GuideBook.zone("From STILLGORE CHATEAU to Wyld Woods"));
        assertEquals(Optional.of("Stillgore Château"), local.zone());
        assertEquals(Optional.of("Wyld Woods"), GuideBook.zone("From STILLGORE CHATEAU to Wyld Woods", true));
        assertTrue(GuideBook.zone("Wyld Woods entry", true).isEmpty());
        book.page("C", List.of(item("C", "Elsewhere", false), local), 2);
        book.page("B", List.of(item("B", "Two", false)), 3);
        var first = item("A", "One", false);
        book.page("A", List.of(first), 4);
        assertEquals(List.of("C", "A", "B"), book.categoriesByLeft());
        assertEquals(1, book.leftIn("Stillgore Château").orElseThrow());
        assertTrue(book.leftIn("Wyld Woods").isEmpty());
        assertEquals(local, book.next("Stillgore Chateau").orElseThrow());
        assertEquals(first, book.next("").orElseThrow());
    }

    @Test
    void labelsRoundTripAndRejectBrokenRows() {
        String c = "A/B=|";
        var objective = item(c, "Find | %7C\nWizard Tower", false);
        book.page(c, List.of(objective), 123);
        book.overview(Map.of("Other", new Progress(3, 4)), 456);
        var saved = book.labels();
        var restored = GuideBook.restore(saved);
        assertEquals(saved, restored.labels());
        assertEquals(objective, restored.next("").orElseThrow());
        assertEquals(456, restored.lastSync());
        for (String key : saved.keySet()) {
            var broken = new LinkedHashMap<>(saved);
            broken.put(key, "garbage");
            assertEquals(-1, GuideBook.restore(broken).lastSync());
        }
        assertTrue(GuideBook.restore(Map.of()).labels().isEmpty());
    }
}
