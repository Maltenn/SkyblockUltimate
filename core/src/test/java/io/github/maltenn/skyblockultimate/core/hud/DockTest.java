package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.hud.editor.HudEditor;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Modifiers;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The docked HUD (round 17): one column a side, touching cards in one panel, and one size for all cards. */
class DockTest {
    private static final Dock.Widths WIDTHS = new Dock.Widths(122, 142, 122);
    private static final Id A = Id.of("test.a");
    private static final Id B = Id.of("test.b");
    private static final Id C = Id.of("test.c");
    private static final Id R = Id.of("test.r");

    private final Map<Id, Element> content = new HashMap<>();
    private final List<String> errors = new ArrayList<>();
    private AnimationClock clock;
    private HudLayout layout;
    private HudRuntime hud;
    private HudSpace space;

    @BeforeEach
    void setUp() {
        start(null);
    }

    private void start(AnimationClock with) {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        clock = with;
        layout = new HudLayout();
        space = new HudSpace(960, 540, 2, 1);
        hud = new HudRuntime(new ValueRegistry(thread), layout, new FixedWidthMeasurer(), Themes.MODERN,
                (owner, during, error) -> errors.add(owner + " " + during + ": " + error), thread, with);
        hud.setCardLook(CardLook.BADGE);
        hud.setDock(WIDTHS);
    }

    private void add(Id id, Placement at, String... rows) {
        say(id, rows);
        hud.add(HudWidget.builder(id.value()).show(Show.ALWAYS).rows(2).placement(at).content(v -> content.get(id)).build());
    }

    private void say(Id id, String... rows) {
        List<Element> lines = new ArrayList<>();
        for (String row : rows) {
            lines.add(Ui.line(row));
        }
        content.put(id, rows.length == 0 ? Element.EMPTY : Ui.card(lines.getFirst(), lines.subList(1, lines.size())));
        if (hud.widgets().contains(id)) {
            hud.invalidate(id);
        }
    }

    private List<String> frame() {
        RecordingPainter painter = new RecordingPainter();
        hud.frame(painter, space, Map.of(), null);
        assertEquals(List.of(), errors);
        return painter.calls;
    }

    private Rect at(Id id) {
        return hud.drawnRects().get(id);
    }

    private void rest() {
        for (int i = 0; i < 60; i++) {
            clock.advanceMillis(20);
            frame();
        }
        assertFalse(hud.animating());
    }

    private static Placement left(float y) {
        return Placement.screen(Anchor.TOP_LEFT, 4, y);
    }

    private static Placement right(float y) {
        return Placement.screen(Anchor.TOP_RIGHT, -4, y);
    }

    private static Placement under(Id id) {
        return new Placement(new Placement.Target.Widget(id), Anchor.BOTTOM_LEFT, Anchor.TOP_LEFT, 0, 4, 1);
    }

    @Test
    void theLeftCardsAreOneColumnAndOnePanel() {
        add(A, left(4), "One");
        add(B, left(90), "Two", "Three");
        add(C, under(A), "Four");
        frame();
        // By the height they ask for, and what hangs under a card stays under it.
        assertEquals(new Rect(8, 8, 122, at(A).height()), at(A));
        assertEquals(new Rect(8, at(A).bottom() + 1, 122, at(C).height()), at(C));
        assertEquals(new Rect(8, at(C).bottom() + 1, 122, at(B).height()), at(B));
        assertEquals(1, hud.panels());
    }

    @Test
    void aCardThatNeedsMoreMakesTheColumnWide() {
        add(A, left(4), "One");
        add(B, left(90), "Seventeen letters x");
        frame();
        float need = at(B).width();
        assertTrue(need >= 142, "" + need);
        assertEquals(need, at(A).width());
        say(B, "Two");
        frame();
        assertEquals(122, at(A).width());
        assertEquals(122, at(B).width());
    }

    @Test
    void oneCardIsAPanelToo() {
        add(A, left(4), "One");
        List<String> calls = frame();
        assertEquals(new Rect(8, 8, 122, at(A).height()), at(A));
        assertEquals(1, hud.panels());
        assertTrue(calls.stream().anyMatch(c -> c.startsWith("text One")), calls::toString);
        assertTrue(calls.size() > 2, calls::toString);
    }

    @Test
    void theRightSideHangsUnderTheScoreboardAndBothAreAsWide() {
        add(A, right(60), "One");
        add(B, right(120), "Two");
        hud.setBoard(new Rect(960 - 8 - 130, 150, 130, 140));
        hud.setReserved(List.of(new Rect(960 - 8 - 130, 150, 138, 140)));
        frame();
        assertEquals(new Rect(822, 291, 130, at(A).height()), at(A));
        assertEquals(new Rect(822, at(A).bottom() + 1, 130, at(B).height()), at(B));
        // What the cards need goes to the board, never the board's own width back to it.
        assertEquals(122, hud.dockRight());
        hud.setBoard(null);
        hud.setReserved(List.of());
        frame();
        assertEquals(new Rect(830, 60, 122, at(A).height()), at(A));
    }

    /** What the platform does each tick: the board goes up for its cards when there is room over it. */
    private Rect follow(Rect board) {
        float up = board.bottom() - hud.boardFoot();
        if (up <= 0 || board.y() - up < 8) {
            return board;
        }
        Rect at = board.translate(0, -up);
        Map<Id, Rect> before = Map.copyOf(hud.drawnRects());
        hud.setBoard(at);
        frame();
        assertEquals(before, hud.drawnRects(), "the cards already stood under the board's new place");
        return at;
    }

    /** A dungeon at Minecraft's Auto GUI scale: the score stands under the scoreboard, not in the middle of the view (#1703). */
    @Test
    void theBoardGoesUpWhenItsCardsHaveNoRoom() {
        for (float[] size : new float[][] {{480, 270}, {426, 240}}) {
            start(null);
            space = new HudSpace(size[0], size[1], 4, 1);
            add(A, right(60), "Score", "Secrets", "Crypts", "Blood");
            add(B, new Placement(Placement.Target.SCREEN, Anchor.TOP_CENTER, Anchor.TOP_CENTER, 0, 8, 1), "Next: Terminal 8 m");
            Rect board = new Rect(size[0] - 8 - 172, Math.round(size[1] / 2 - 126 * 2 / 3f), 172, 126);
            Rect bars = VanillaLayout.bottomZone((int) size[0], (int) size[1]);
            hud.setBoard(board);
            hud.setReserved(List.of(bars, new Rect(board.x(), board.y(), 180, 126)));
            frame();
            Rect up = follow(board);
            assertEquals(up.bottom() + 1, at(A).y());
            assertEquals(up.x(), at(A).x());
            assertTrue(at(A).bottom() <= size[1] - 44, "over the health bar: " + at(A));
            assertTrue(up.y() >= 8, up::toString);
            assertTrue(at(B).y() < 20 && !at(B).intersects(up), "the card at the top steps aside, never down: " + at(B));
        }
        // With room under it, it stays.
        start(null);
        space = new HudSpace(960, 540, 2, 1);
        add(A, right(60), "One");
        hud.setBoard(new Rect(822, 150, 130, 140));
        frame();
        assertTrue(hud.boardFoot() > 290);
        hud.setBoard(null);
        frame();
        assertEquals(Float.POSITIVE_INFINITY, hud.boardFoot());
    }

    /** Where the game writes health and mana over the bars, the cards go to the left instead, and come back later. */
    @Test
    void cardsLeaveTheLineOfHealthAndManaFree() {
        var line = io.github.maltenn.skyblockultimate.api.hud.VanillaElement.ACTION_BAR;
        space = new HudSpace(426, 240, 3, 1);
        add(A, right(60), "Score", "Secrets", "Crypts", "Blood");
        add(B, new Placement(Placement.Target.SCREEN, Anchor.TOP_CENTER, Anchor.TOP_CENTER, 0, 8, 1), "Next: Terminal 8 m");
        Rect board = new Rect(426 - 8 - 172, 36, 172, 126);
        hud.setBoard(board);
        hud.setReserved(List.of(VanillaLayout.bottomZone(426, 240), new Rect(board.x(), board.y(), 180, 126)));
        Rect stats = new Rect(75, 168, 276, 9);
        hud.frame(new RecordingPainter(), space, Map.of(line, stats), null);
        assertEquals(8, at(A).x());
        assertEquals(8, at(B).x());
        assertEquals(8, at(B).y());
        assertEquals(1, hud.panels());
        assertTrue(at(A).bottom() < stats.y(), () -> "" + at(A));
        assertEquals(Float.POSITIVE_INFINITY, hud.boardFoot());
        // A short line is no line of stats.
        hud.frame(new RecordingPainter(), space, Map.of(line, new Rect(153, 168, 120, 9)), null);
        assertTrue(at(A).x() > 200, () -> "" + at(A));
    }

    /** A new drop's door leaves most of a small screen free, and keeps the size the player gave it. */
    @Test
    void aDoorIsSmallerOnASmallScreen() {
        float[][] screens = {{640, 360, 3, 1}, {480, 270, 4, 0.75f}, {426, 240, 3, 2 / 3f}, {426, 240, 6, 4 / 6f}};
        for (float[] at : screens) {
            start(null);
            space = new HudSpace(at[0], at[1], at[2], 1);
            content.put(A, new Element.Reveal(Element.Reveal.Scene.DOOR, "HYPERION", "Hyperion", "Necron", 0xFFAA00, 0));
            hud.add(HudWidget.builder(A.value()).show(Show.ALWAYS)
                    .placement(new Placement(Placement.Target.SCREEN, Anchor.TOP_CENTER, Anchor.TOP_CENTER, 0, 8, 1))
                    .content(v -> content.get(A)).build());
            frame();
            assertEquals(Element.Reveal.HEIGHT * at[3], at(A).height(), 0.01f, at[1] + " at " + at[2]);
        }
        layout.put(null, A, WidgetLayout.byDefault(new Placement(Placement.Target.SCREEN, Anchor.TOP_CENTER, Anchor.TOP_CENTER, 0, 8, 1)).withSize(1));
        frame();
        assertEquals(Element.Reveal.HEIGHT, at(A).height(), 0.01f);
    }

    /** With no room to open where it is, a card the pointer opens still never jumps away from the pointer. */
    @Test
    void aCardOpensUnderThePointer() {
        add(A, right(60), "One", "Two", "Three", "Four");
        hud.setBoard(new Rect(960 - 8 - 130, 300, 130, 190));
        frame();
        Rect rest = at(A);
        assertEquals(491, rest.y(), "under the board");
        hud.setHovered(A);
        for (int i = 0; i < 3; i++) {
            frame();
            Rect open = at(A);
            assertTrue(open.height() > rest.height(), open::toString);
            assertTrue(open.intersects(rest) && open.right() == rest.right(), open::toString);
        }
        hud.setHovered(null);
        frame();
        assertEquals(rest, at(A));
    }

    /** Most cards at the right ask to be at the scoreboard: they dock under ours, and its width follows them. */
    @Test
    void cardsAtTheScoreboardDockUnderOurs() {
        var sidebar = io.github.maltenn.skyblockultimate.api.hud.VanillaElement.SIDEBAR;
        add(A, new Placement(new Placement.Target.Vanilla(sidebar), Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, -8, 8, 1),
                "A line that is really wide");
        add(B, right(120), "Two");
        Rect board = new Rect(960 - 8 - 130, 150, 130, 140);
        Map<io.github.maltenn.skyblockultimate.api.hud.VanillaElement, Rect> game =
                Map.of(sidebar, new Rect(board.x(), 150, 138, 140));
        hud.setBoard(board);
        hud.frame(new RecordingPainter(), space, game, null);
        assertEquals(291, at(A).y());
        assertEquals(952, at(A).right());
        assertEquals(at(A).bottom() + 1, at(B).y());
        assertEquals(at(A).width(), at(B).width());
        assertTrue(at(A).width() > 130);
        assertEquals(at(A).width(), hud.dockRight());
        assertEquals(1, hud.panels());
        // Without a board of ours it stays where its feature put it.
        hud.setBoard(null);
        hud.frame(new RecordingPainter(), space, game, null);
        assertEquals(298, at(A).y());
        assertEquals(List.of(), errors);
    }

    @Test
    void aFullColumnGoesOnBesideItAndNothingOverlaps() {
        for (float[] size : new float[][] {{960, 540}, {640, 360}, {854, 480}, {427, 240}}) {
            for (int boards = 0; boards < 2; boards++) {
                start(null);
                space = new HudSpace(size[0], size[1], 2, 1);
                for (int i = 0; i < 6; i++) {
                    add(Id.of("test.left" + i), left(4 + 30 * i), "Left " + i, "More");
                    if (i < 4) {
                        add(Id.of("test.right" + i), right(30 + 30 * i), "Right " + i, "More");
                    }
                }
                Rect board = new Rect(size[0] - 130, Math.round(size[1] / 2 - 60), 122, 90);
                if (boards == 1) {
                    hud.setBoard(board);
                }
                frame();
                board = follow(board);
                List<Rect> all = new ArrayList<>(hud.drawnRects().values());
                assertEquals(10, all.size());
                if (boards == 1) {
                    all.add(board);
                }
                for (int i = 0; i < all.size(); i++) {
                    Rect a = all.get(i);
                    assertTrue(a.x() >= 7.9f && a.y() >= 7.9f && a.right() <= size[0] - 7.9f && a.bottom() <= size[1] - 7.9f,
                            size[0] + ": " + a);
                    for (int j = i + 1; j < all.size(); j++) {
                        assertFalse(a.intersects(all.get(j)), size[0] + ": " + a + " on " + all.get(j));
                    }
                }
            }
        }
    }

    /** A card placed under one of a feature that is off, or that nobody has ever heard of. */
    @Test
    void aCardUnderOneThatIsNotHereDocksToo() {
        add(A, left(4), "One");
        add(B, under(Id.of("test.absent")), "Two");
        add(C, under(B), "Three");
        frame();
        assertEquals(8, at(B).x(), () -> at(A) + " " + at(B) + " " + hud.panels());
        assertEquals(1, hud.panels());
        HudEditor editor = editor();
        assertEquals(hud.drawnRects(), Map.of(A, editor.rects().get(A), B, editor.rects().get(B), C, editor.rects().get(C)));
        editor.pointerDown(mouse(60, 14));
        editor.pointerMove(mouse(300, 200));
        editor.pointerMove(mouse(360, 214));
        editor.pointerUp(mouse(360, 214));
        assertFalse(editor.docked(A));
    }

    /** 427 x 240 with the chat and both boss bars holds less than this: cards lie on the chat, never on each other. */
    @Test
    void aSmallScreenKeepsTheColumnAndGoesOverTheChat() {
        space = new HudSpace(427, 240, 2, 1);
        add(A, left(4), "One");
        add(B, left(40), "Two");
        add(C, left(80), "Three", "Four");
        add(R, left(120), "A line that is really wide", "Five", "Six", "Seven", "Eight");
        hud.setKeepClear(java.util.Set.of(io.github.maltenn.skyblockultimate.api.hud.VanillaElement.BOSS_BAR));
        Rect board = new Rect(297, 52, 122, 118); // so there is no room for a second column beside the first
        hud.setBoard(board);
        hud.setReserved(List.of(new Rect(121, 191, 184, 49), new Rect(0, 120, 250, 70), board));
        RecordingPainter painter = new RecordingPainter();
        Rect bars = new Rect(121, 0, 184, 36);
        hud.frame(painter, space, Map.of(io.github.maltenn.skyblockultimate.api.hud.VanillaElement.BOSS_BAR, bars), null);
        assertEquals(List.of(), errors);
        Rect last = null;
        for (Id id : List.of(A, B, C, R)) {
            Rect now = at(id);
            assertEquals(8, now.x());
            assertFalse(now.intersects(bars) || now.intersects(board), "" + now);
            assertTrue(now.bottom() <= 232, "" + now);
            if (last != null) {
                assertEquals(last.bottom() + 1, now.y(), 0.01f);
            }
            last = now;
        }
        assertEquals(1, hud.panels());
    }

    @Test
    void whatThePlayerPlacedStaysAndTheColumnGoesAroundIt() {
        add(A, left(4), "One");
        add(B, left(40), "Two");
        add(C, left(80), "Three");
        layout.put(null, B, WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 20, 30)));
        frame();
        assertEquals(20, at(B).x());
        assertEquals(30, at(B).y());
        assertEquals(8, at(A).y());
        assertFalse(at(C).intersects(at(B)));
        assertEquals(8, at(C).x());
    }

    /** A hud_layout.json from before the dock: what it holds is where it was, docked or not. */
    @Test
    void anOldLayoutLoadsToTheSamePlaces() {
        String old = """
                {"format":1,"hud_scale":1.0,"constant_pixel_size":false,"base":{
                 "test.a":{"target":"screen","at":"top_left","self":"top_left","x":30.0,"y":44.0,"scale":1.0},
                 "test.b":{"target":"screen","at":"bottom_right","self":"bottom_right","x":-12.0,"y":-70.0,"scale":1.5},
                 "test.c":{"target":"widget:test.a","at":"bottom_left","self":"top_left","x":0.0,"y":6.0,"scale":0.8}
                },"contexts":{"island.garden":{
                 "test.a":{"target":"screen","at":"top_right","self":"top_right","x":-3.0,"y":9.0,"scale":1.0}}}}""";
        Map<Id, Rect> before = null;
        for (Dock.Widths widths : new Dock.Widths[] {null, WIDTHS}) {
            start(null);
            hud.setDock(widths);
            LayoutCodec.Loaded loaded = LayoutCodec.read(old);
            assertEquals(List.of(), loaded.problems());
            layout.replaceWith(loaded.layout());
            add(A, left(4), "One");
            add(B, left(40), "Two");
            add(C, right(80), "Three");
            frame();
            Map<Id, Rect> places = new HashMap<>(hud.drawnRects());
            hud.frame(new RecordingPainter(), space, Map.of(), Id.of("island.garden"));
            places.put(R, at(A));
            if (before == null) {
                before = places;
            } else {
                assertEquals(before, places);
            }
        }
        assertEquals(30, before.get(A).x());
        assertEquals(957, before.get(R).right());
    }

    @Test
    void aCardAtItsSpotWithItsOwnSizeKeepsBoth() {
        add(A, left(4), "One");
        add(B, left(40), "Two");
        layout.put(null, A, hud.defaultLayout(A).withSize(1.5f));
        hud.setDock(null);
        frame();
        Rect before = at(A);
        hud.setDock(WIDTHS);
        frame();
        assertEquals(before, at(A));
        assertFalse(at(A).intersects(at(B)));
    }

    @Test
    void othersGlideWhenACardComesAndGoes() {
        start(new AnimationClock());
        add(A, left(4), "One");
        add(B, left(40));
        add(C, left(80), "Three");
        frame();
        rest();
        float before = at(C).y();
        say(B, "Two");
        List<String> first = frame();
        assertTrue(at(C).y() > before);
        assertEquals(before, drawnY(first, "Three"), 0.01f, "it starts from where it stood");
        clock.advanceMillis(40);
        float moving = drawnY(frame(), "Three");
        assertTrue(moving > before && moving < at(C).y(), before + " " + moving + " " + at(C).y());
        rest();
        assertEquals(at(C).y(), drawnY(frame(), "Three"), 0.01f);
        assertEquals(1, hud.panels());

        clock.setReducedMotion(true);
        say(B);
        assertEquals(before, drawnY(frame(), "Three"), 0.01f, "still: at once");
    }

    /** The y of the card's own transform, which is the last one before its text. */
    private static float drawnY(List<String> calls, String text) {
        float y = Float.NaN;
        for (String call : calls) {
            if (call.startsWith("transform")) {
                y = Float.parseFloat(call.split(" ")[1].split(",")[1]);
            } else if (call.startsWith("text " + text)) {
                return y;
            }
        }
        throw new AssertionError(text + " in " + calls);
    }

    @Test
    void aPanelThatStandsIsDrawnTheSameFromItsRecording() {
        start(new AnimationClock());
        add(A, left(4), "One");
        add(B, left(40), "Two");
        rest();
        List<String> recorded = frame();
        hud.setDock(null);
        frame();
        hud.setDock(WIDTHS);
        rest();
        assertEquals(recorded, frame());
    }

    private HudEditor editor() {
        HudEditor editor = new HudEditor(layout, hud, id -> { });
        editor.setScreen(960, 540, 2, Map.of());
        return editor;
    }

    private static PointerEvent mouse(float x, float y) {
        return new PointerEvent(x, y, PointerEvent.LEFT, Modifiers.NONE);
    }

    @Test
    void theEditorShowsTheSameAndLetsACardBePulledOut() {
        add(A, left(4), "One");
        add(B, left(40), "Two");
        add(C, right(40), "Three");
        frame();
        HudEditor editor = editor();
        assertEquals(hud.drawnRects(), Map.of(A, editor.rects().get(A), B, editor.rects().get(B), C, editor.rects().get(C)));
        assertTrue(editor.docked(A));

        editor.pointerDown(mouse(60, 14));
        editor.pointerMove(mouse(300, 200));
        editor.pointerMove(mouse(360, 214));
        assertEquals(at(B), editor.rects().get(B), "the others hold still during the drag");
        editor.pointerUp(mouse(360, 214));
        assertFalse(editor.docked(A));
        assertTrue(editor.rects().get(A).x() > 200);
        assertEquals(8, editor.rects().get(B).y(), "the column closes");
        editor.select(A);
        editor.resetSelected();
        assertEquals(at(A), editor.rects().get(A));
        assertTrue(editor.docked(A));
    }

    @Test
    void oneSizeForAllCardsButTheOnesWithTheirOwn() {
        add(A, left(4), "One");
        add(B, left(40), "Two");
        add(C, right(40), "Three");
        HudEditor editor = editor();
        editor.select(C);
        editor.setScale(1.5f);
        frame();
        Rect own = at(C);
        editor.setCardScale(0.8f);
        frame();
        assertEquals(own, at(C));
        assertEquals(122 * 0.8f, at(A).width(), 0.01f);
        assertEquals(at(A).bottom() + 1, at(B).y(), 0.01f);
        editor.setCardScale(1.2f);
        assertTrue(editor.undo());
        assertEquals(0.8f, layout.cardScale());
        assertTrue(editor.undo());
        assertEquals(1f, layout.cardScale());
        assertTrue(editor.redo());
        assertEquals(0.8f, layout.cardScale());

        HudLayout read = LayoutCodec.fromShareString(LayoutCodec.toShareString(layout)).layout();
        assertEquals(layout, read);
        assertEquals(0.8f, read.cardScale());
        editor.select(C);
        editor.resetSelected();
        frame();
        assertEquals(122 * 0.8f, at(C).width(), 0.01f);
    }

    @Test
    void aCardSetToExactlyItsOwnHundredKeepsIt() {
        add(A, left(4), "One");
        HudEditor editor = editor();
        editor.setCardScale(0.5f);
        editor.select(A);
        editor.setScale(1);
        assertEquals(1f, editor.entry(A).placement().scale());
        HudLayout read = LayoutCodec.read(LayoutCodec.write(layout)).layout();
        assertEquals(layout, read);
        assertTrue(read.at(null, A).orElseThrow().sized());
        // A card that was only moved goes on with all the others.
        editor.undo();
        editor.nudge(5, 0);
        assertEquals(1f, layout.at(null, A).orElseThrow().placement().scale());
        assertEquals(0.5f, editor.entry(A).placement().scale());
    }
}
