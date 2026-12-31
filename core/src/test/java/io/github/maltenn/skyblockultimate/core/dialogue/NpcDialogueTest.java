package io.github.maltenn.skyblockultimate.core.dialogue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import java.util.List;
import org.junit.jupiter.api.Test;

class NpcDialogueTest {
    private final NpcDialogue d = new NpcDialogue();

    /** Ticks as the game does, every 50 ms. */
    private static double run(NpcDialogue d, double from, double to) {
        for (double t = from; t <= to; t += 50) d.tick(t);
        return to;
    }

    @Test
    void whatOneNpcSaysInARowIsOneText() {
        d.offer("Farmer Jon", "Welcome to the Hub!", 0);
        assertTrue(d.open());
        assertTrue(d.typedChars(50) < d.text().length(), "typing");
        run(d, 0, 1_400);
        d.offer("Farmer Jon", "Bring me 64 wheat", 1_400);
        d.offer("Farmer Jon", "and a hoe.", 1_450);
        assertEquals("Farmer Jon", d.speaker());
        assertEquals("Welcome to the Hub! Bring me 64 wheat\nand a hoe.", d.text());
        assertEquals(3, d.count());
        run(d, 1_450, 2_000);
        assertTrue(d.typedOut(2_000), "nobody waits for letters");
    }

    @Test
    void theKeyClosesTheBoxAtAnyMoment() {
        d.offer("Farmer Jon", "Welcome to the Hub!", 0);
        d.offer("Farmer Jon", "Bring me 64 wheat.", 10);
        assertEquals(NpcDialogue.Step.CLOSED, d.advance(100), "one press, however many lines");
        assertFalse(d.open());
        assertEquals(NpcDialogue.Step.NONE, d.advance(500), "no box: the key is passed on");
        assertEquals(List.of("Welcome to the Hub!", "Bring me 64 wheat."), d.takeHeard());
        assertEquals(List.of(), d.takeHeard());
    }

    @Test
    void theBoxGoesByItselfAfterTheTimeToRead() {
        String line = "The contest starts soon, so bring your hoe to me."; // 49 characters
        d.offer("Jacob", line, 0);
        run(d, 0, 3_000);
        assertTrue(d.open(), "still reading");
        run(d, 3_050, 4_000);
        assertFalse(d.open());
        assertEquals(List.of(line), d.takeHeard());
        d.offer("Jacob", "Oh, and one more thing.", 5_000);
        assertTrue(d.open());
        assertEquals("Oh, and one more thing.", d.text(), "what was read is not shown again");
    }

    @Test
    void moreThanFitsWaitsUntilTheStartIsRead() {
        d.setRoom(40);
        d.offer("Elder", "x".repeat(130), 0);
        run(d, 0, 500);
        assertTrue(d.typedChars(500) >= 40 && d.typedChars(500) < 60, "shown " + d.typedChars(500));
        assertEquals(NpcDialogue.Step.MORE, d.advance(500));
        assertTrue(d.typedChars(1_000) > 60);
        assertEquals(NpcDialogue.Step.MORE, d.advance(1_000));
        assertEquals(NpcDialogue.Step.CLOSED, d.advance(1_500));
    }

    @Test
    void steppingAsideForgetsWhatThereWasNoTimeToRead() {
        d.offer("Jon", "One.", 0);
        d.offer("Jon", "A much longer line that nobody could read in half a second.", 10);
        run(d, 0, 500);
        d.stepAside(500);
        assertFalse(d.open());
        assertEquals(List.of("One."), d.takeHeard());
        NpcDialogue waits = new NpcDialogue(NpcDialogue.HOLD_MS);
        waits.offer("Jon", "One.", 0);
        waits.stepAside(100);
        waits.tick(1_000);
        assertFalse(waits.open(), "it does not come later");
    }

    @Test
    void anotherNpcOrALongPauseStartsANewDialogue() {
        d.offer("A", "one", 0);
        d.offer("A", "two", 100);
        d.offer("B", "hi", 200);
        assertEquals("B", d.speaker());
        assertEquals("hi", d.text());
        d.offer("B", "later", 200 + NpcDialogue.CONTINUE_MS + 1);
        assertEquals("later", d.text(), "a long pause: a new dialogue");
    }

    @Test
    void reducedMotionShowsLinesInFull() {
        d.setInstant(true);
        d.offer("A", "a whole line", 0);
        assertTrue(d.typedOut(0));
    }

    @Test
    void aCallWaitsLongerForItsMenuAndHasOneSign() {
        NpcDialogue d = new NpcDialogue(NpcDialogue.HOLD_MS);
        // Recorded: two lines, then the Drill Anvil.
        d.offer("Jotraeline Greatforge", "✆ Pro Drill Maintenance, Jotraeline speaking.", 0);
        run(d, 0, 1_250);
        assertFalse(d.open());
        d.offer("Jotraeline Greatforge", "✆ Yes of course we can upgrade your drill.", 1_251);
        d.menuOpened(1_251);
        d.stepAside(1_251);
        run(d, 1_300, 5_000);
        assertFalse(d.open());
        assertEquals(2, d.takeHeard().size(), "these words announce a menu, tomorrow too");
        d.offer("Hoppity", "✆ What's up?", 50_000);
        d.offer("Hoppity", "✆ Nothing here.", 50_100);
        run(d, 50_100, 52_100);
        assertTrue(d.open());
        assertEquals("✆ What's up? Nothing here.", d.text());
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
    void theBoxStaysClearOfHotbarCrosshairAndChat() {
        float bossBars = 17;
        for (float[] screen : new float[][] {{960, 540, 260}, {640, 360, 223}, {640, 360, 300}, {480, 270, 245}, {480, 270, 0},
                {427, 240, 250}}) {
            float w = screen[0], h = screen[1], chat = screen[2];
            var place = DialogueView.Place.beside(chat, bossBars, 0, w, h);
            for (int rows = 1; rows <= DialogueView.MOST_ROWS; rows++) {
                var layout = DialogueView.Layout.of(w, h, place, rows);
                var all = layout.all();
                String at = w + " x " + h + ", chat " + chat + ", " + rows + " rows: " + all;
                var crosshair = new io.github.maltenn.skyblockultimate.api.ui.Rect(w / 2 - 8, h / 2 - 8, 16, 16);
                assertFalse(all.intersects(crosshair), at);
                assertFalse(all.intersects(new io.github.maltenn.skyblockultimate.api.ui.Rect(0, h - 140, chat, 100)), at);
                assertTrue(all.bottom() <= h - 40 && all.y() > bossBars && all.x() >= 0 && all.right() <= w, at);
                assertEquals(DialogueView.Layout.of(w, h, place, 1).frame(), layout.frame(), "the portrait stands still");
                assertTrue(layout.text().height() >= rows * DialogueView.LINE - 0.01f);
            }
        }
        assertEquals(-1, DialogueView.Place.beside(223, bossBars, 0, 640, 360).top(), "beside the chat, over the hotbar");
        assertEquals(22, DialogueView.Place.beside(300, bossBars, 0, 640, 360).top(), "the chat is too wide");
        assertEquals(22, DialogueView.Place.beside(0, bossBars, 0, 480, 270).top(), "the screen is too low");
    }

    @Test
    void theBoxGrowsSmoothlyAndTheTextMovesUpWhenItIsFull() {
        d.setInstant(true);
        d.offer("Farmer Jon", "One row.", 0);
        var page = new DialogueView.Page();
        assertEquals(1, shown(page, 0));
        d.offer("Farmer Jon", "Another line that needs a good deal more room than there is left in the first row.", 100);
        float half = shown(page, 50);
        assertTrue(half > 1 && half < 3, "" + half);
        d.offer("Farmer Jon", "word ".repeat(80), 200);
        shown(page, 5_000);
        var painter = new io.github.maltenn.skyblockultimate.core.ui.RecordingPainter();
        DialogueView.paint(painter, Themes.MODERN, new FixedWidthMeasurer(), d, page, 480, 270, DialogueView.Place.OVER_HOTBAR, "Enter", 10_000, true);
        assertEquals(DialogueView.MOST_ROWS, page.shown());
        assertTrue(painter.calls.stream().noneMatch(c -> c.startsWith("text One row.")), "the start has moved out");
        assertTrue(painter.calls.stream().anyMatch(c -> c.startsWith("text word")));
    }

    private float shown(DialogueView.Page page, double now) {
        DialogueView.paint(new io.github.maltenn.skyblockultimate.core.ui.RecordingPainter(), Themes.MODERN,
                new FixedWidthMeasurer(), d, page, 480, 270, DialogueView.Place.OVER_HOTBAR, "Enter", now, true);
        return page.shown();
    }

    /** The same words in a wider font: what fitted a row before would end outside the box. */
    @Test
    void anotherFontBreaksTheWordsAgain() {
        d.setInstant(true);
        d.offer("Farmer Jon", "The farms are just past the village, and the wheat out east is ready to cut.", 0);
        var page = new DialogueView.Page();
        shown(page, 0);
        float before = page.shown();
        var narrow = new FixedWidthMeasurer();
        var wide = new io.github.maltenn.skyblockultimate.core.ui.TextMeasurer() {
            @Override
            public float width(String text, io.github.maltenn.skyblockultimate.core.ui.TextStyle style) {
                return narrow.width(text, style) * 1.5f;
            }

            @Override
            public float lineHeight() {
                return narrow.lineHeight();
            }

            @Override
            public float lineHeight(io.github.maltenn.skyblockultimate.core.ui.TextStyle style) {
                return narrow.lineHeight(style);
            }
        };
        DialogueView.paint(new io.github.maltenn.skyblockultimate.core.ui.RecordingPainter(), Themes.MODERN, wide, d, page,
                480, 270, DialogueView.Place.OVER_HOTBAR, "Enter", 10_000, true);
        assertTrue(page.shown() > before, before + " rows, then " + page.shown());
    }

    @Test
    void theNameStandsInCapsAndALongOneIsCut() {
        d.offer("Farmer Jon", "Welcome!", 0);
        assertTrue(calls(Themes.MODERN, 10_000).stream().anyMatch(c -> c.startsWith("text FARMER JON ")));
        d.offer("The Very Long Named Keeper Of The Old Village Well", "Hm.", 0);
        assertTrue(calls(Themes.MODERN, 10_000).stream().anyMatch(c -> c.startsWith("text THE VERY") && c.contains("…")));
    }

    @Test
    void thePortraitLightFollowsTheLook() {
        assertEquals(DialogueView.PortraitStyle.LIT, DialogueView.PortraitStyle.of(Themes.MODERN));
        assertEquals(DialogueView.PortraitStyle.PIXEL, DialogueView.PortraitStyle.of(Themes.LITE));
        assertEquals(DialogueView.PortraitStyle.VANILLA, DialogueView.PortraitStyle.of(Themes.VANILLA));
    }

    /** What the platform does when a menu opens. */
    private static void menu(NpcDialogue d, double now) {
        d.menuOpened(now);
        d.stepAside(now);
    }

    @Test
    void anNpcWhoOpensAMenuGetsNoBox() {
        NpcDialogue d = new NpcDialogue(NpcDialogue.HOLD_MS);
        // Maddox in the recording: the line and the menu in one tick.
        assertTrue(d.offer("Maddox", "Hello?", 1000));
        assertFalse(d.open());
        menu(d, 1000);
        d.tick(5000);
        assertFalse(d.open());
        // The next time nothing even waits, also when their menu takes two seconds.
        assertFalse(d.offer("Maddox", "You hear the line pick up...", 20_000));
        menu(d, 22_000);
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
        menu(d, 2000);
        assertFalse(d.open());
        // A visit without a menu stays in chat as a whole, so no talk begins in its middle. The next has the box.
        assertFalse(d.offer("Smith", "Nice weather.", 20_000));
        assertFalse(d.offer("Smith", "Did you hear?", 24_000));
        assertTrue(d.offer("Smith", "You again!", 60_000));
        d.tick(60_300);
        assertTrue(d.open());
    }

    private List<String> calls(io.github.maltenn.skyblockultimate.core.ui.Theme theme, double now) {
        var painter = new io.github.maltenn.skyblockultimate.core.ui.RecordingPainter();
        DialogueView.paint(painter, theme, new FixedWidthMeasurer(), d, new DialogueView.Page(), 480, 270, DialogueView.Place.OVER_HOTBAR, "Enter", now, false);
        return painter.calls;
    }

    @Test
    void everyLookDrawsTheTextAndKeysAndStaysInsideTheWell() {
        d.setInstant(true);
        d.offer("Farmer Jon", "Hello", 0);
        var layout = DialogueView.Layout.of(480, 270, DialogueView.Place.OVER_HOTBAR, 1);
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

    @Test
    void aSizedBoxKeepsItsDistanceToHotbarAndChat() {
        for (float size : new float[] {.5f, 1, 1.5f}) {
            var screen = DialogueView.Screen.of(960, 540, size, 100, 0, 0);
            assertTrue(screen.place().top() < 0, "over the hotbar at " + size);
            var box = screen.real(DialogueView.Layout.of(screen.width(), screen.height(), screen.place(), 2).box());
            assertEquals(540 - DialogueView.BOTTOM, box.bottom(), .01, "its lower edge at " + size);
            assertTrue(box.x() >= 100 && box.right() <= 960, "beside the chat at " + size + ": " + box);
        }
        var hangs = DialogueView.Screen.of(480, 270, 2, 0, 20, 0);
        assertTrue(hangs.place().top() >= 0);
        var all = hangs.real(DialogueView.Layout.of(hangs.width(), hangs.height(), hangs.place(), 1).all());
        assertTrue(all.y() >= 20 && all.x() >= 0 && all.right() <= 480, "under the boss bars: " + all);
    }

    private static final List<NpcDialogue.Answer> LONG = List.of(
            new NpcDialogue.Answer("1", "How do I stay warm down here?", false),
            new NpcDialogue.Answer("2", "What can I find in the Glacite Tunnels?", false),
            new NpcDialogue.Answer("3", "Why do you enjoy the cold so very much, of all things in the world?", false),
            new NpcDialogue.Answer("4", "Bye.", false));

    @Test
    void answersStayUntilOneIsGiven() {
        NpcDialogue d = new NpcDialogue();
        d.offer("Bubu", "Hello there.", 0);
        d.ask("Bubu", "Hello there.", LONG, 100);
        assertEquals("Hello there.", d.text(), "not said twice");
        d.tick(20_000);
        assertTrue(d.asking(), "no hurry");
        d.offer("Bubu", "Well?", 21_000);
        assertTrue(d.asking() && d.text().equals("Hello there. Well?"));
        d.answered(22_000);
        assertFalse(d.asking());
        d.offer("Bubu", "Good choice.", 22_300);
        assertEquals("Good choice.", d.text());
        d.tick(22_300);
        d.ask("Bubu", "Another?", LONG, 22_400);
        assertEquals("Good choice. Another?", d.text());
        d.stepAside(23_000);
        assertFalse(d.asking());
        assertFalse(d.open());
        // Words read before stay in chat: then the box opens with the question.
        d.ask("Kat", "Which pet?", LONG, 40_000);
        assertTrue(d.open() && d.typedOut(40_000));
        d.answered(41_000);
        d.tick(42_000);
        assertFalse(d.open(), "gone soon after the answer");
    }

    @Test
    void answersKeepTheCrosshairFreeAndFit() {
        var measure = new FixedWidthMeasurer();
        for (int[] size : new int[][] {{480, 270}, {640, 360}, {960, 540}, {1280, 720}}) {
            for (int count : new int[] {2, 4, 6}) {
                NpcDialogue d = new NpcDialogue();
                var answers = new java.util.ArrayList<NpcDialogue.Answer>();
                for (int i = 0; i < count; i++) {
                    answers.add(LONG.get(i % 4));
                }
                d.ask("Cold Enjoyer", "A long story about the cold. ".repeat(12), answers, 0);
                var place = DialogueView.Place.beside(0, 22, 0, size[0], size[1]);
                var page = new DialogueView.Page();
                var painter = new io.github.maltenn.skyblockultimate.core.ui.RecordingPainter();
                var layout = DialogueView.paint(painter, Themes.MODERN, measure, d, page, size[0], size[1], place, "Enter", 10, true);
                boolean hangs = place.top() >= 0;
                float middle = size[1] / 2f;
                assertTrue(hangs ? layout.box().bottom() <= middle - 8 : layout.box().y() - 8 >= middle + 8,
                        size[0] + " with " + count + ": " + layout.box());
                var rows = DialogueView.answers(layout, answers, measure);
                assertEquals(count, rows.size());
                for (var row : rows) {
                    assertTrue(row.x() >= layout.text().x() && row.right() <= layout.text().right() + 0.01f
                            && row.y() >= layout.text().bottom() - 0.01f && row.bottom() <= layout.box().bottom(), row + " in " + layout);
                }
            }
        }
        // Short answers stand side by side.
        var layout = DialogueView.Layout.of(640, 360, DialogueView.Place.OVER_HOTBAR, 1);
        var rows = DialogueView.answers(layout, List.of(new NpcDialogue.Answer("1", "YES", false),
                new NpcDialogue.Answer("2", "NO", false)), measure);
        assertEquals(rows.get(0).y(), rows.get(1).y());
    }

    @Test
    void theNumberKeysBelongToWhomeverThePlayerTalksWith() {
        NpcTalk talk = new NpcTalk();
        assertFalse(talk.with("Trevor", 0));
        talk.clicked(() -> List.of("Trevor"), true, 0);
        assertTrue(talk.with("Trevor", 1_000) && !talk.with("Kat", 2_000));
        talk.hears("Trevor", "Hunt?", false, "the_farming_islands", 1_000);
        talk.over(); // a menu
        assertTrue(talk.with("Trevor", 20_000), "the question comes after the menu");
        talk.reset(); // a fight
        assertFalse(talk.with("Trevor", 20_000));
    }

    @Test
    void theQuestionStaysWholeOverItsAnswers() {
        var measure = new FixedWidthMeasurer();
        NpcDialogue d = new NpcDialogue();
        d.offer("Cold Enjoyer", "The tunnels are cold, and I would not have it any other way at all. What now?", 0);
        d.ask("Cold Enjoyer", "What now?", LONG, 10);
        var painter = new io.github.maltenn.skyblockultimate.core.ui.RecordingPainter();
        DialogueView.paint(painter, Themes.MODERN, measure, d, new DialogueView.Page(), 640, 360, DialogueView.Place.OVER_HOTBAR,
                "Enter", 20, true);
        assertTrue(painter.calls.toString().contains("What now?"), painter.calls.toString());
        assertFalse(painter.calls.toString().contains("at all"));
        // Beside the scoreboard where it hangs from the top.
        var place = DialogueView.Place.beside(0, 22, 350, 480, 270);
        assertTrue(DialogueView.Layout.of(480, 270, place, 1).box().right() <= 346);
        assertEquals(105, DialogueView.Layout.of(480, 270, DialogueView.Place.beside(0, 22, 0, 480, 270), 1).box().x());
    }

    @Test
    void remembersTheGamesWordsWhateverTheBoxShows() {
        var box = new NpcDialogue();
        box.setInstant(true);
        assertTrue(box.offer("Mort", "Good luck.", "Viel Glück.", 0));
        assertEquals("Viel Glück.", box.text());
        for (double at = 0; at < 20_000; at += 50) box.tick(at);
        assertEquals(List.of("Good luck."), box.takeHeard());
    }
}
