package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class VisitorMarksTest {
    private final VisitorMarks marks = new VisitorMarks();
    private final List<String> waiting = List.of("Jacob");
    private final Vec3 feet = new Vec3(0, 75, -20);
    private final NameTag desk = new NameTag(2, "Jacob", feet.add(0, 2, 0));
    private final NameTag visitor = new NameTag(3, "JACOB", feet.add(5, 2, 0));

    @Test
    void bodyAndOnlyTheStandBelow() {
        var box = Box.around(feet, .6, 1.8);
        var body = new Mob(1, "CLICK", OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(),
                false, Optional.empty(), false, List.of("Jacob", "CLICK"), feet, Optional.of(box));
        var tags = List.of(desk, new NameTag(4, "CLICK", feet.add(0, 1.7, 0)),
                new NameTag(5, "CLICK", feet.add(1, 1.7, 0)), new NameTag(6, "CLICK", feet.add(0, 2.2, 0)));
        assertEquals(List.of(new VisitorMarks.Mark("Jacob", feet.add(0, 2.3, 0), Optional.of(box), Set.of(4))),
                marks.scan(waiting, List.of(body), tags));
    }

    @Test
    void looseAndOutside() {
        var found = marks.scan(waiting, List.of(), List.of(visitor, new NameTag(7, "Jacob", feet.add(100, 0, 0))));
        assertEquals(List.of(new VisitorMarks.Mark("Jacob", visitor.position().add(0, .5, 0),
                Optional.empty(), Set.of())), found);
    }

    @Test
    void sameTextUsesCurrentQueuePositionsAndClickIds() {
        var click = new NameTag(7, "CLICK", feet.add(0, 1.7, 0));
        assertEquals(Set.of(7), marks.scan(waiting, List.of(), List.of(desk, click)).getFirst().clickTags());
        assertTrue(marks.scan(List.of("Sam"), List.of(), List.of(desk, click)).isEmpty());
        var moved = new NameTag(2, "Jacob", visitor.position());
        var next = new NameTag(8, "CLICK", feet.add(5, 1.7, 0));
        var mark = marks.scan(waiting, List.of(), List.of(moved, click, next)).getFirst();
        assertEquals(moved.position().add(0, .5, 0), mark.top());
        assertEquals(Set.of(8), mark.clickTags());
    }

    @Test
    void ambiguousUntilLearned() {
        var tags = List.of(desk, visitor);
        assertTrue(marks.scan(waiting, List.of(), tags).isEmpty());
        marks.learn(List.of("Sam"), List.of(desk));
        assertEquals(visitor.position().add(0, .5, 0), marks.scan(waiting, List.of(), tags).getFirst().top());
        marks.forget();
        assertTrue(marks.scan(waiting, List.of(), tags).isEmpty());
    }
}
