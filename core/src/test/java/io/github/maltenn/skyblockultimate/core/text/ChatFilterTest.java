package io.github.maltenn.skyblockultimate.core.text;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Inline;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Insert;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Range;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Span;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ChatFilterTest {
    @Test
    void rejectsInvalidRangeArgumentsAndSnapshotsLayouts() {
        assertThrows(IllegalArgumentException.class, () -> Range.keep(-1, 1));
        assertThrows(IllegalArgumentException.class, () -> Range.keep(1, 1));
        assertThrows(IllegalArgumentException.class, () -> Range.keep(0, 1, null));
        assertThrows(IllegalArgumentException.class, () -> Range.keep(0, 1, "x"));
        assertThrows(IllegalArgumentException.class, () -> Range.keep(0, 1, "   "));
        assertThrows(IllegalArgumentException.class, () -> new Range(0, 1, "", -2, -1));
        assertThrows(IllegalArgumentException.class, () -> new Range(0, 1, "", 0x1000000, -1));
        assertThrows(IllegalArgumentException.class, () -> new Range(0, 1, "", -1, -2));
        var ranges = new ArrayList<>(List.of(Range.keep(0, 1)));
        var decision = Decision.layout(ranges);
        ranges.clear();
        assertTrue(decision.decorates());
        assertFalse(decision.keeps());
        assertEquals(List.of(Range.keep(0, 1)), decision.layout());
    }

    @Test
    void rejectsTooManyRangesAndMissingColourSource() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var errors = new ArrayList<Id>();
        var filters = new ChatFilterRegistry(thread, (owner, where, error) -> errors.add(owner));
        List<Range> ranges = new ArrayList<>();
        for (int i = 0; i < 25; i++) ranges.add(Range.keep(i, i + 1));
        filters.add(Id.of("size"), line -> Decision.layout(ranges));
        filters.add(Id.of("colour"), line -> Decision.layout(List.of(new Range(0, 1, "", -1, 25))));
        assertEquals(Decision.KEEP, filters.decide("x".repeat(25)));
        assertEquals(List.of(Id.of("size"), Id.of("colour")), errors);
    }

    @Test
    void theLastFilterStaysLastWhoeverComesLater() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var filters = new ChatFilterRegistry(thread, (owner, where, error) -> fail(error));
        var hides = filters.addLast(Id.of("a"), line -> Decision.HIDE);
        var folds = filters.add(Id.of("b"), line -> line.equals("edge") ? Decision.replace("folded") : Decision.KEEP);
        assertEquals("folded", filters.decide("edge").replacement().orElseThrow());
        assertTrue(filters.decide("other").hide());
        hides.close();
        hides.close();
        filters.addLast(Id.of("a"), line -> Decision.HIDE);
        folds.close();
        filters.add(Id.of("b"), line -> Decision.replace("again"));
        assertEquals("again", filters.decide("edge").replacement().orElseThrow());
    }

    @Test
    void firstValidLayoutWinsAndInsertsSurviveUntilHide() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var errors = new ArrayList<Id>();
        var filters = new ChatFilterRegistry(thread, (owner, where, error) -> errors.add(owner));
        var a = Id.of("a");
        var b = Id.of("b");
        var c = Id.of("c");
        filters.add(a, line -> Decision.layout(List.of(Range.keep(0, 2), Range.keep(1, 3))));
        filters.add(b, line -> Decision.layout(List.of(Range.keep(0, 4))));
        assertEquals(Decision.KEEP, filters.decide("abc"));
        var first = Decision.layout(List.of(Range.keep(1, 3)));
        filters.add(c, line -> first);
        assertEquals(first, filters.decide("abc"));
        filters.add(c, line -> Decision.insert(List.of(insert(1, "x"))));
        filters.add(c, line -> new Decision(false, Optional.empty(), List.of(), Optional.empty(),
                List.of(insert(2, "y")), List.of(Range.keep(0, 1))));
        assertEquals(first.layout(), filters.decide("abc").layout());
        assertEquals(List.of(insert(1, "x"), insert(2, "y")), filters.decide("abc").inserts());
        assertEquals(List.of(a, b, c), errors);
        filters.add(c, line -> Decision.HIDE);
        assertEquals(Decision.HIDE, filters.decide("abc"));
    }

    @Test
    void styledRetainsPlainReplacementAndSnapshotsSpans() {
        var spans = new ArrayList<>(List.of(new Span("two ", 0, true), new Span("fish", 1, false)));
        var decision = Decision.styled(spans, " ");
        spans.clear();
        assertEquals(2, decision.spans().size());
        assertEquals(Optional.of("two fish"), decision.replacement());
        assertFalse(decision.keeps());
        assertTrue(decision.hover().isEmpty());
        assertEquals(Decision.KEEP, new Decision(false, Optional.empty()));
    }

    @Test
    void mergesStablyUntilAnOverrideAndReportsInvalidInsertsOnce() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var errors = new ArrayList<Id>();
        var filters = new ChatFilterRegistry(thread, (owner, where, error) -> errors.add(owner));
        var a = Id.of("a");
        var b = Id.of("b");
        var first = insert(2, "first");
        var second = insert(2, "second");
        var early = insert(0, "early");
        filters.add(a, line -> Decision.insert(List.of(insert(-1, "!"), insert(4, "!"), insert(1, "x".repeat(33)))));
        assertEquals(Decision.KEEP, filters.decide("abc"));
        filters.add(a, line -> Decision.insert(List.of(first)));
        filters.add(b, line -> Decision.insert(List.of(second, early)));
        assertEquals(List.of(early, first, second), filters.decide("abc").inserts());
        assertTrue(filters.status().endsWith(", 1 decorated"));
        filters.add(b, line -> Decision.HIDE);
        assertEquals(Decision.HIDE, filters.decide("abc"));
        assertEquals(List.of(a), errors);
    }

    @Test
    void remembersWhatItHidAndTellsWhatIsLeft() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var errors = new ArrayList<Id>();
        var filters = new ChatFilterRegistry(thread, (owner, where, error) -> errors.add(owner));
        var shown = new ArrayList<String>();
        var done = new ArrayList<String>();
        var a = Id.of("a");
        var b = Id.of("b");
        var listening = filters.onShown(b, shown::add);
        assertFalse(filters.isEmpty());
        filters.decide("before any filter");
        filters.add(a, ChatFilter.Filter.named(new ChatFilter.Kind("Noise", () -> done.add("again")),
                line -> line.startsWith("noise") ? Decision.HIDE : Decision.KEEP));
        filters.add(b, line -> line.equals("old") ? Decision.replace("new")
                : line.equals("gone") ? Decision.HIDE : Decision.inline(List.of(Inline.color(0, 1, 0xFF0000))));
        for (String line : List.of("noise 1", "old", "gone", "hello")) filters.decide(line);
        assertEquals(List.of("before any filter", "hello"), shown);
        var hidden = filters.hiddenLines();
        assertEquals(List.of("gone", "noise 1"), hidden.entries().stream().map(HiddenLines.Entry::text).toList());
        assertEquals(List.of(b, a), hidden.entries().stream().map(HiddenLines.Entry::owner).toList());
        assertTrue(hidden.entries().getFirst().kind().isEmpty());
        var kind = hidden.entries().getLast().kind().orElseThrow();
        assertEquals("Noise", kind.name());
        filters.decide("noise 2");
        var groups = hidden.groups();
        assertEquals(List.of(a, b), groups.stream().map(HiddenLines.Group::owner).toList());
        assertEquals("noise 2", groups.getFirst().last());
        assertEquals(2, groups.getFirst().count());
        assertFalse(hidden.showAgain(groups.getLast()));
        assertTrue(hidden.showAgain(groups.getFirst()));
        assertEquals(List.of("again"), done);
        assertEquals(List.of("gone"), hidden.entries().stream().map(HiddenLines.Entry::text).toList());
        for (int i = 0; i < 400; i++) filters.decide("noise " + i);
        filters.decide("noise");
        assertEquals(HiddenLines.LIMIT, hidden.entries().size());
        hidden.clear();
        assertTrue(hidden.entries().isEmpty());
        listening.close();
        filters.decide("later");
        filters.onShown(b, line -> { throw new IllegalStateException(); });
        filters.decide("later");
        assertEquals(List.of("before any filter", "hello"), shown);
        assertEquals(List.of(b), errors);
    }

    @Test
    void aFoldedGroupIsHiddenOnlyWithoutALabel() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var filters = new ChatFilterRegistry(thread, (owner, where, error) -> fail(error));
        filters.addFold(Id.of("a"), (line, sink) -> sink.apply(List.of("one", "two"), "",
                line.equals("labelled") ? "Sum" : ""));
        filters.fold("labelled", (preceding, clickable, label) -> true);
        filters.fold("refused", (preceding, clickable, label) -> false);
        assertTrue(filters.hiddenLines().entries().isEmpty());
        filters.fold("three", (preceding, clickable, label) -> true);
        assertEquals(List.of("three", "two", "one"),
                filters.hiddenLines().entries().stream().map(HiddenLines.Entry::text).toList());
    }

    @Test
    void colourOverlay() {
        var ink = ChatLayout.overlay(5, List.of(Inline.color(1, 3, 0x12AB34)), i -> false, i -> false);
        assertEquals(0x12AB34, ink[1].rgb());
        assertEquals(0x12AB34, ink[2].rgb());
        assertThrows(IllegalArgumentException.class, () -> new Inline(0, 1, 0, ChatFilter.Effect.COLOR));
        assertThrows(IllegalArgumentException.class, () -> new Inline(0, 1, 0, ChatFilter.Effect.BOLD, 5));
    }

    static Insert insert(int at, String text) {
        return new Insert(at, List.of(new Span(text, 1, false)), Optional.empty());
    }
}
