package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.GuideLines.Rank;
import io.github.maltenn.skyblockultimate.core.Kernel;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class GuideLineOrderTest {
    private final Kernel kernel = new Kernel(List.of(), (owner, during, error) -> fail(error));
    private final GuideLineOrder order = new GuideLineOrder(kernel.clientThread(), kernel.features(),
            kernel.scheduler().scopedTo(Id.of("test.order")));
    private final List<String> said = new ArrayList<>();

    /** A guide as the features write them. */
    private final class Guide {
        final String name;
        final GuideLines.Line line;
        boolean found;

        Guide(String owner, Rank rank) {
            name = owner + " " + rank;
            line = order.join(Id.of("test." + owner), rank, this::look);
        }

        void look() {
            said.add(name + (line.waits() ? " waits" : " looks"));
            if (!line.waits()) line.lead(found);
        }

        Guide begins() {
            found = true;
            look();
            return this;
        }
    }

    private void ticks(int count) {
        for (int i = 0; i < count; i++) kernel.tick();
    }

    private void leads(Guide leader, Guide... others) {
        assertTrue(leader.line.leads(), leader.name);
        for (var other : others) {
            assertFalse(other.line.leads(), other.name);
            assertTrue(other.line.waits(), other.name);
        }
    }

    @Test void aHigherRankTakesTheLineAndGivesItBack() {
        for (var low : Rank.values()) for (var high : Rank.values()) {
            if (high.compareTo(low) >= 0) continue;
            for (boolean highFirst : List.of(true, false)) {
                Guide a = new Guide("a", highFirst ? high : low).begins(), b = new Guide("b", highFirst ? low : high).begins();
                Guide first = highFirst ? a : b, second = highFirst ? b : a;
                leads(first, second);
                assertTrue(order.outranked(low));
                assertFalse(order.outranked(high));
                first.line.rest();
                assertTrue(second.line.leads(), "at once");
                first.begins();
                leads(first, second);
                a.line.close();
                b.line.close();
            }
        }
        assertFalse(order.outranked(Rank.COLLECTIBLE));
    }

    @Test void equalRanksNeverSwap() {
        var a = new Guide("a", Rank.TASK).begins();
        var b = new Guide("b", Rank.TASK).begins();
        for (int i = 0; i < 10; i++) {
            b.look();
            a.look();
            leads(a, b);
        }
        a.line.rest();
        leads(b, a);
        a.begins();
        leads(b, a);
    }

    @Test void aShortGapKeepsTheLineAndALongOneDoesNot() {
        var a = new Guide("a", Rank.TASK).begins();
        var b = new Guide("b", Rank.COLLECTIBLE).begins();
        a.found = false;
        a.look();
        ticks(GuideLineOrder.PATIENCE_TICKS - 2);
        leads(a, b);
        a.begins();
        ticks(GuideLineOrder.PATIENCE_TICKS * 2);
        leads(a, b);
        a.found = false;
        for (int i = 0; i < 5; i++) {
            a.look();
            ticks(10);
        }
        assertTrue(b.line.leads(), "asking again does not make the gap longer");
        assertFalse(a.line.waits(), "it goes before the other and still looks for a way");
        a.begins();
        leads(a, b);
    }

    @Test void theNextInOrderIsAskedFirstAndNobodyTwice() {
        var asked = new Guide("asked", Rank.ASKED);
        var soul = new Guide("soul", Rank.COLLECTIBLE);
        var task = new Guide("task", Rank.TASK);
        soul.found = task.found = true;
        asked.begins();
        said.clear();
        asked.line.rest();
        assertEquals(List.of("task TASK looks"), said, "the soul goes on waiting and is not told");
        leads(task, soul);
        said.clear();
        task.line.close();
        task.line.close();
        assertEquals(List.of("soul COLLECTIBLE looks"), said);
        assertFalse(task.line.lead(true), "closed");
        assertTrue(soul.line.leads());
    }

    @Test void linesOfOneFeatureDoNotWaitForEachOtherAndAreNotCalledBack() {
        var danger = new Guide("a", Rank.GUARDED);
        var calm = new Guide("a", Rank.TIMED);
        var asked = new Guide("b", Rank.ASKED).begins();
        danger.begins();
        leads(danger, asked);
        said.clear();
        calm.found = true;
        assertFalse(calm.line.waits());
        assertTrue(danger.line.leads());
        calm.line.lead(true);
        assertEquals(List.of("b ASKED looks"), said);
        leads(asked, calm);
        assertFalse(danger.line.waits());
    }

    @Test void onlyOnTheClientThread() throws Exception {
        var a = new Guide("a", Rank.TASK);
        var failed = new ArrayList<Throwable>();
        var thread = new Thread(() -> {
            try {
                a.line.lead(true);
            } catch (IllegalStateException e) {
                failed.add(e);
            }
        });
        thread.start();
        thread.join();
        assertEquals(1, failed.size());
    }
}
