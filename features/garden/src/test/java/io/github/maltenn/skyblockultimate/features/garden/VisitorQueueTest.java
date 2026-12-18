package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.garden.VisitorQueue.Outcome.*;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;

class VisitorQueueTest {
    private final VisitorQueue queue = new VisitorQueue();
    private void tab(long time, String... names) { queue.widget(Optional.of(Set.of(names)), time); }

    @Test void laggingTabAndRepeat() {
        tab(0, "Sam");
        assertEquals(ACCEPTED, queue.accepted("Sam", "RARE").orElseThrow().outcome());
        assertTrue(queue.accepted("Sam", "RARE").isEmpty());
        tab(1, "Sam");
        assertTrue(queue.waiting().isEmpty());
        tab(2);
        assertTrue(queue.settle(4000).isEmpty());
        tab(5000, "Sam");
        assertTrue(queue.accepted("Sam", "RARE").isPresent());
    }

    @Test void missingWidgetReturnAndLateChat() {
        tab(0, "Sam");
        queue.widget(Optional.empty(), 300);
        assertFalse(queue.pending());
        tab(1000);
        assertTrue(queue.pending());
        assertTrue(queue.settle(3999).isEmpty());
        tab(3999, "Sam");
        assertFalse(queue.pending());
        tab(4000);
        assertTrue(queue.accepted("Sam", "RARE").isPresent());
        assertTrue(queue.accepted("Sam", "RARE").isEmpty());
        assertTrue(queue.settle(9000).isEmpty());
        tab(10000, "Sam");
        assertEquals(Set.of("Sam"), queue.waiting());
        assertTrue(queue.accepted("Duke", "UNCOMMON").orElseThrow().stay().offer().isEmpty());
    }

    @Test void openingAfterDepartureDoesNotChangeTheEarlierOutcome() {
        tab(0, "Duke");
        tab(500);
        var offer = new VisitorOffer("Duke", List.of(), List.of(), 2);
        queue.menu(Optional.of(offer), new Menu("", "Duke", Optional.empty(), 54, List.of()), 600);
        assertEquals(LEFT, queue.settle(3500).getFirst().outcome());
    }

    @Test void recentOpenVersusLeft() {
        var offer = new VisitorOffer("Duke", List.of(), List.of(), 2);
        queue.menu(Optional.of(offer), new Menu("", "Duke", Optional.empty(), 54, List.of()), 0);
        queue.menu(Optional.empty(), null, 20000);
        tab(21000, "Sam", "Duke");
        tab(22000);
        assertEquals(List.of(REFUSED, LEFT), queue.settle(25000).stream().map(VisitorQueue.Result::outcome).toList());
        assertFalse(queue.pending());
        queue.menu(Optional.of(offer), new Menu("", "Duke", Optional.empty(), 54, List.of()), 30000);
        queue.menu(Optional.empty(), null, 30001);
        tab(46000);
        assertEquals(LEFT, queue.settle(49000).getFirst().outcome());
    }
}
