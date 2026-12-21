package io.github.maltenn.skyblockultimate.core.alert;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class ToastStackTest {
    private final ToastStack stack = new ToastStack();

    @Test
    void repeatsRefreshAndMoveToFront() {
        stack.offer(0, "A", "x", 20);
        stack.offer(1, "B", "x", 30);
        stack.offer(10, "A", "x", 20);
        stack.advance(20);
        assertEquals(List.of(new ToastStack.Card("A", "x", 2), new ToastStack.Card("B", "x", 1)), stack.cards());
        stack.advance(30);
        assertEquals(1, stack.cards().size());
        stack.advance(31);
        assertEquals(List.of(), stack.cards());
    }

    @Test
    void fourthDisplacesOldestThenTenWaitForRateAndSpace() {
        for (int i = 0; i < 15; i++) {
            stack.offer(0, "Rule", Integer.toString(i), 25);
        }
        assertEquals(List.of("3", "2", "1"), texts());
        stack.advance(20);
        assertEquals(List.of("3", "2", "1"), texts());
        stack.advance(25);
        assertEquals(List.of("7", "6", "5"), texts());
        stack.advance(50);
        stack.advance(75);
        stack.advance(100);
        assertEquals(List.of("14"), texts());
    }

    @Test
    void freeSpaceStillWaitsForRollingSecond() {
        for (int i = 0; i <= 4; i++) stack.offer(i, "", "" + i, 10);
        stack.advance(19);
        assertEquals(List.of(), texts());
        stack.advance(20);
        assertEquals(List.of("4"), texts());
    }

    @Test
    void aNoticeCountsDownAndARepeatStartsItAgain() {
        stack.offer(0, "minecraft:chest", "Inventory full", "", 40);
        assertEquals(20, stack.card(0).left());
        stack.advance(10);
        assertEquals(15, stack.card(0).left());
        stack.advance(39);
        assertEquals(1, stack.card(0).left());
        stack.offer(39, "minecraft:chest", "Inventory full", "", 40);
        assertEquals(new ToastStack.Card("minecraft:chest", "Inventory full", "", 2, 20), stack.card(0));
        stack.advance(79);
        assertEquals(0, stack.size());
    }

    private List<String> texts() {
        return stack.cards().stream().map(ToastStack.Card::text).toList();
    }
}
