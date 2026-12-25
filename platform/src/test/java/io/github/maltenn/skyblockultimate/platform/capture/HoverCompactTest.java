package io.github.maltenn.skyblockultimate.platform.capture;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HoverCompactTest {
    @Test void unsafeOrInterruptedPayoutsStayVisible() {
        String edge = "▬".repeat(64);
        for (var lines : List.of(List.of(edge, "  CHEST LOCKPICKED", "    Diamond Essence", edge),
                List.of("You claimed the Superpairs rewards!", " +Thunderlord V"),
                List.of("HOPPITY'S HUNT You found Arnie (COMMON)!", "DUPLICATE RABBIT! +512 Chocolate"))) {
            for (String obstacle : List.of("player", "signature", "click")) {
                var rows = new ArrayList<GuiMessage>();
                for (String line : lines) rows.addFirst(new GuiMessage(0, Component.literal(line), null, null, null));
                var first = rows.getLast().content();
                switch (obstacle) {
                    case "player" -> rows.add(1, new GuiMessage(0, Component.literal("Alex: hi"), null, null, null));
                    case "signature" -> rows.set(rows.size() - 1,
                            new GuiMessage(0, first, new MessageSignature(new byte[256]), null, null));
                    case "click" -> rows.set(rows.size() - 1, new GuiMessage(0, first.copy().withStyle(style ->
                            style.withClickEvent(new ClickEvent.RunCommand("/test"))), null, null, null));
                }
                var before = List.copyOf(rows);
                assertFalse(ChatFilterHook.compact(rows, Decision.compact(lines, "summary", () -> fail("displayed"))));
                assertEquals(before, rows);
            }
        }
    }

    private static List<GuiMessage> chat(String... lines) {
        var rows = new ArrayList<GuiMessage>();
        for (String line : lines) rows.addFirst(new GuiMessage(0, Component.literal(line), null, null, null));
        return rows;
    }

    private static List<String> texts(List<GuiMessage> rows) {
        return rows.reversed().stream().map(row -> row.content().getString()).toList();
    }

    @Test void anOldBlockGoesAsAWholeOrNotAtAll() {
        var block = List.of("", "Question", "Which?", "A) x", "", "Click", "");
        var rows = chat("old", "", "Question", "Which?", "Alex: hi", "A) x", "", "Click", "", "Bob: yo", "Right answer!");
        rows.set(5, new GuiMessage(0, Component.literal("A) x").withStyle(style ->
                style.withClickEvent(new ClickEvent.RunCommand("/test"))), null, null, null));
        assertTrue(ChatFilterHook.takeBack(rows, block));
        assertEquals(List.of("old", "Alex: hi", "Bob: yo", "Right answer!"), texts(rows));
        assertFalse(ChatFilterHook.takeBack(rows, block));
        var part = chat("Question", "Which?", "Click", "Right answer!");
        assertFalse(ChatFilterHook.takeBack(part, block));
        assertEquals(4, part.size());
        var signed = chat("Question", "Which?", "A) x", "Click");
        signed.set(1, new GuiMessage(0, Component.literal("A) x"), new MessageSignature(new byte[256]), null, null));
        assertFalse(ChatFilterHook.takeBack(signed, block));
        assertEquals(4, signed.size());
        assertTrue(ChatFilterHook.takeBack(chat("Question", "Which?", "A) x", "Click", "Alex: hi"), block));
    }

    @Test void rollingHoverContainsOnlyOriginalsEvenWithRepeatedLabels() {
        var rows = new ArrayList<GuiMessage>();
        rows.add(new GuiMessage(0, Component.literal("claim"), null, null, null));
        for (int i = 1; i < Decision.MAX_HOVER_LINES; i++) {
            rows.addFirst(new GuiMessage(0, Component.literal("drop"), null, null, null));
            var fold = Decision.compact(List.of(i == 1 ? "claim" : "summary", "drop"), "summary", () -> {});
            assertTrue(ChatFilterHook.compact(rows, fold));
            var hover = (HoverEvent.ShowText) rows.getFirst().content().getStyle().getHoverEvent();
            assertEquals("claim" + "\ndrop".repeat(i), hover.value().getString());
        }
    }

    @Test void preserveHoverOnceAndRefuseUnsafeRowsAtomically() {
        var calls = new AtomicInteger();
        var lines = Collections.nCopies(10, "reward");
        var fold = Decision.compact(lines, "gift", calls::incrementAndGet);
        var rows = new ArrayList<GuiMessage>();
        for (String line : lines) rows.add(new GuiMessage(0, Component.literal(line), null, null, null));
        var text = Component.literal("re").append("ward").withStyle(s ->
                s.withHoverEvent(new HoverEvent.ShowText(Component.literal("loot"))));
        rows.set(1, new GuiMessage(0, text, new MessageSignature(new byte[256]), null, null));
        assertFalse(ChatFilterHook.compact(rows, fold));
        rows.set(1, new GuiMessage(0, text.copy().withStyle(s ->
                s.withClickEvent(new ClickEvent.RunCommand("/test"))), null, null, null));
        assertFalse(ChatFilterHook.compact(rows, fold));
        rows.set(1, new GuiMessage(0, text, null, null, null));
        assertFalse(ChatFilterHook.compact(rows, Decision.compact(lines.subList(0, 2), "contest")));
        assertEquals(10, rows.size());
        assertEquals(0, calls.get());
        assertTrue(ChatFilterHook.compact(rows, fold));
        assertEquals(1, calls.get());
        assertEquals(1, rows.size());
        var hover = (HoverEvent.ShowText) rows.getFirst().content().getStyle().getHoverEvent();
        assertEquals("reward\n".repeat(9) + "loot\nreward", hover.value().getString());
        assertThrows(IllegalArgumentException.class, () -> Decision.compact(
                Collections.nCopies(Decision.MAX_HOVER_LINES + 1, "x"), "gift", () -> {}));
    }
}
