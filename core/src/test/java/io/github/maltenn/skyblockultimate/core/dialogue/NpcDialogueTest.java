package io.github.maltenn.skyblockultimate.core.dialogue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class NpcDialogueTest {
    private final NpcDialogue d = new NpcDialogue();

    @Test
    void linesFromOneNpcFormOneDialogueAndTheKeyTypesThenAdvancesThenCloses() {
        d.offer("Farmer Jon", "Welcome to the Hub!", 0);
        d.offer("Farmer Jon", "Bring me 64 wheat.", 500);
        assertTrue(d.open());
        assertEquals("Farmer Jon", d.speaker());
        assertEquals(1, d.number());
        assertEquals(2, d.count());
        assertTrue(d.typedChars(100) < d.line().length(), "typing");
        assertEquals(NpcDialogue.Step.TYPED, d.advance(100), "the first press finishes the line");
        assertEquals(d.line().length(), d.typedChars(100));
        assertEquals(NpcDialogue.Step.NEXT, d.advance(200));
        assertEquals("Bring me 64 wheat.", d.line());
        assertEquals(2, d.number());
        d.advance(300);
        assertEquals(NpcDialogue.Step.CLOSED, d.advance(400), "the last line closes");
        assertFalse(d.open());
        assertEquals(NpcDialogue.Step.NONE, d.advance(500), "no box: the key is passed on");
    }

    @Test
    void linesAdvanceOnTheirOwnAndTheLastClosesItself() {
        d.offer("Jacob", "Hi.", 0);
        d.offer("Jacob", "The contest starts soon.", 100);
        double t = 0;
        while (d.number() == 1 && t < 10_000) {
            t += 50;
            d.tick(t);
        }
        assertEquals(2, d.number(), "moved on by itself after " + t + " ms");
        assertTrue(t < 5_000);
        while (d.open() && t < 20_000) {
            t += 50;
            d.tick(t);
        }
        assertFalse(d.open(), "closed itself");
    }

    @Test
    void escapeClosesTheWholeDialogueUntilTheNpcPauses() {
        d.offer("Farmer Jon", "One.", 0);
        assertTrue(d.close(100));
        assertFalse(d.open());
        assertFalse(d.offer("Farmer Jon", "Two.", 1_500), "the rest stays in chat only");
        assertFalse(d.offer("Farmer Jon", "Three.", 4_000), "still talking: each line extends the pause");
        assertTrue(d.offer("Someone Else", "Hello!", 4_100), "another NPC opens a box");
        assertTrue(d.offer("Farmer Jon", "Back again.", 20_000), "after a pause the NPC shows again");
        assertEquals(1, d.count());
    }

    @Test
    void anotherNpcOrALongPauseStartsANewDialogue() {
        d.offer("A", "one", 0);
        d.offer("A", "two", 100);
        d.offer("B", "hi", 200);
        assertEquals("B", d.speaker());
        assertEquals(1, d.count());
        d.offer("B", "later", 200 + NpcDialogue.CONTINUE_MS + 1);
        assertEquals(1, d.count(), "a long pause: a new dialogue");
    }

    @Test
    void aLineAfterTheBoxClosedItselfContinuesTheCount() {
        d.offer("A", "one", 0);
        d.advance(10);
        d.advance(20);
        assertFalse(d.open());
        d.offer("A", "two", 1_000);
        assertTrue(d.open());
        assertEquals(2, d.number());
        assertEquals(2, d.count());
    }

    @Test
    void reducedMotionShowsLinesInFull() {
        d.setInstant(true);
        d.offer("A", "a whole line", 0);
        assertTrue(d.typedOut(0));
    }

    @Test
    void wrappedRowsKeepEveryCharacterSoTypingMatches() {
        var measure = new FixedWidthMeasurer();
        String line = "Welcome to the Hub! The farms are just past the village, bring me wheat.";
        List<String> rows = DialogueView.wrap(line, 120, measure);
        assertTrue(rows.size() > 1);
        assertEquals(line, String.join("", rows));
    }

    @Test
    void theViewDrawsTheNamePlateTextAndKeyCaps() {
        d.offer("Farmer Jon", "Welcome to the Hub!", 0);
        d.offer("Farmer Jon", "Bring me 64 wheat.", 10);
        d.advance(20);
        d.advance(30);
        List<String> texts = new ArrayList<>();
        var painter = new io.github.maltenn.skyblockultimate.core.ui.Painter() {
            @Override
            public void fillRect(float x, float y, float width, float height, float radius, int argb) {
            }

            @Override
            public void strokeRect(float x, float y, float width, float height, float lineWidth, float radius, int argb) {
            }

            @Override
            public void text(String text, float x, float y, io.github.maltenn.skyblockultimate.core.ui.TextStyle style,
                    int argb, io.github.maltenn.skyblockultimate.api.ui.TextShadow shadow) {
                texts.add(text);
            }

            @Override
            public void item(String itemId, float x, float y, float size) {
            }

            @Override
            public void pushClip(float x, float y, float width, float height) {
            }

            @Override
            public void popClip() {
            }

            @Override
            public void pushTransform(float translateX, float translateY, float scale) {
            }

            @Override
            public void popTransform() {
            }
        };
        DialogueView.Layout layout = DialogueView.paint(painter, Themes.MODERN, new FixedWidthMeasurer(), d, 480, 270,
                "Enter", 10_000, true);
        // Round 5: symbols over words. The name in caps, pips instead of 2/2, the key as a cap.
        assertTrue(texts.containsAll(List.of("FARMER JON", "Enter")), texts.toString());
        assertTrue(texts.stream().noneMatch(t -> t.equals("Close") || t.equals("Next") || t.equals("2/2")), texts.toString());
        assertTrue(texts.stream().noneMatch(t -> t.equals("Esc")), "on the last line only Enter shows: it closes");
        // At the bottom, over the hotbar (22 tall) and the hearts above it.
        assertEquals(270 - DialogueView.BOTTOM, layout.box().bottom(), 0.5f);
        assertTrue(layout.box().y() < 270 - 22 - 17, "covers the hotbar and the hearts");
        assertTrue(layout.box().width() >= 182, "as wide as the hotbar at least");
        assertTrue(layout.frame().y() < layout.box().y(), "the portrait breaks out above the box");
        assertTrue(layout.portrait().width() >= 48, "a large portrait");
        assertEquals(240, layout.box().centerX(), 0.5f);

        // Before the last line: Enter and Esc as caps.
        texts.clear();
        d.offer("Farmer Jon", "One more thing.", 40);
        DialogueView.paint(painter, Themes.MODERN, new FixedWidthMeasurer(), d, 480, 270, "Enter", 10_000, true);
        assertTrue(texts.containsAll(List.of("Enter", "Esc")), texts.toString());
    }

    @Test
    void thePortraitLightFollowsTheLook() {
        assertEquals(DialogueView.PortraitStyle.LIT, DialogueView.PortraitStyle.of(Themes.MODERN));
        assertEquals(DialogueView.PortraitStyle.PIXEL, DialogueView.PortraitStyle.of(Themes.LITE));
        assertEquals(DialogueView.PortraitStyle.VANILLA, DialogueView.PortraitStyle.of(Themes.VANILLA));
    }

    @Test
    void anNpcWhoOpensAMenuGetsNoBox() {
        NpcDialogue d = new NpcDialogue(NpcDialogue.HOLD_MS);
        // Maddox in the recording: the line and the menu in one tick.
        assertTrue(d.offer("Maddox", "Hello?", 1000));
        assertFalse(d.open());
        d.menuOpened(1000);
        d.tick(5000);
        assertFalse(d.open());
        // The next time nothing even waits, also when their menu takes two seconds.
        assertFalse(d.offer("Maddox", "You hear the line pick up...", 20_000));
        d.menuOpened(22_000);
        assertFalse(d.offer("Maddox", "Hello?", 40_000));
        assertFalse(d.open());
    }

    @Test
    void aMenuThatOpensLateTakesTheBoxWithItAndTheNpcMayTalkAgain() {
        NpcDialogue d = new NpcDialogue(NpcDialogue.HOLD_MS);
        d.offer("Smith", "Let me see...", 0);
        d.tick(200);
        assertFalse(d.open());
        d.tick(300);
        assertTrue(d.open());
        assertEquals(300, d.openedAt());
        d.menuOpened(2000);
        assertFalse(d.open());
        // A line that brings no menu: they are only talking, so the line after it has the box again.
        assertFalse(d.offer("Smith", "Nice weather.", 10_000));
        assertTrue(d.offer("Smith", "Did you hear?", 14_000));
        d.tick(14_300);
        assertTrue(d.open());
    }

    @Test
    void aMenuLongAfterTheTalkChangesNothing() {
        NpcDialogue d = new NpcDialogue(NpcDialogue.HOLD_MS);
        d.offer("Guide", "Welcome.", 0);
        d.tick(300);
        d.menuOpened(3500);
        assertTrue(d.open());
        assertTrue(d.offer("Guide", "Look around.", 4000));
    }

    private List<String> calls(io.github.maltenn.skyblockultimate.core.ui.Theme theme, double now) {
        var painter = new io.github.maltenn.skyblockultimate.core.ui.RecordingPainter();
        DialogueView.paint(painter, theme, new FixedWidthMeasurer(), d, 480, 270, "Enter", now, false);
        return painter.calls;
    }

    @Test
    void aLongTalkCountsItsLinesInNumbers() {
        for (int i = 1; i <= 8; i++) d.offer("Farmer Jon", "Line " + i, i);
        assertTrue(calls(Themes.MODERN, 20).stream().noneMatch(c -> c.startsWith("text 1/8")), "a mark for each");
        d.offer("Farmer Jon", "Line 9", 9);
        assertTrue(calls(Themes.MODERN, 20).stream().anyMatch(c -> c.startsWith("text 1/9 ")));
    }

    @Test
    void aLineOfThreeRowsIsTypedRowByRow() {
        String line = "one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen";
        d.offer("Farmer Jon", line, 0);
        List<String> rows = DialogueView.wrap(line, DialogueView.Layout.of(480, 270).text().width(), new FixedWidthMeasurer());
        assertEquals(3, rows.size());
        double now = 0;
        while (d.typedChars(now) <= rows.getFirst().length()) now += 10;
        List<String> early = calls(Themes.MODERN, now);
        assertTrue(early.stream().anyMatch(c -> c.startsWith("text " + rows.getFirst())), early.toString());
        assertTrue(early.stream().noneMatch(c -> c.contains(rows.getLast())), "the last row is not there yet");
        List<String> late = calls(Themes.MODERN, 60_000);
        assertTrue(late.stream().anyMatch(c -> c.startsWith("text " + rows.getLast() + " ")), late.toString());
    }

    @Test
    void everyLookDrawsTheTextAndKeysAndStaysInsideTheWell() {
        d.offer("Farmer Jon", "Hello", 0);
        var layout = DialogueView.Layout.of(480, 270);
        for (var theme : List.of(Themes.MODERN, Themes.LITE, Themes.VANILLA)) {
            assertTrue(calls(theme, 10_000).stream().anyMatch(c -> c.startsWith("text Hello ")));
            assertTrue(calls(theme, 10_000).stream().anyMatch(c -> c.startsWith("text Enter ")));
            var over = new io.github.maltenn.skyblockultimate.core.ui.RecordingPainter();
            DialogueView.paintPortraitOverlay(over, theme, layout);
            assertEquals(theme == Themes.VANILLA, over.calls.isEmpty(), "vanilla adds nothing over the figure");
            for (String c : over.calls) {
                if (!c.startsWith("fill ")) continue;
                String[] at = c.split(" ")[1].split(","), size = c.split(" ")[2].split("x");
                float x = Float.parseFloat(at[0]), y = Float.parseFloat(at[1]);
                var well = layout.portrait();
                assertTrue(x >= well.x() && x + Float.parseFloat(size[0]) <= well.right() && y >= well.y()
                        && y + Float.parseFloat(size[1]) <= well.bottom() + 0.01f, c + " in " + well);
            }
        }
    }
}
