package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.hud.editor.HudEditor;
import io.github.maltenn.skyblockultimate.core.hud.editor.EditorChrome;
import io.github.maltenn.skyblockultimate.core.hud.editor.HudEditorView;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.Modifiers;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HudEditorTest {
    private final FakeCatalog catalog = new FakeCatalog();
    private final HudLayout layout = new HudLayout();
    private final List<Id> opened = new ArrayList<>();
    private Id purse;
    private Id bits;
    private Id timer;
    private HudEditor editor;

    @Test
    void heldEditsStayInTheirScope() {
        Id garden = Id.of("island.garden");
        editor.setCurrentContext(garden);
        editor.toggleHeld();
        assertEquals(HeldLayer.GLOBAL, editor.scope());
        assertEquals("Held", EditorChrome.shortContext(editor.scope()));
        assertFalse(editor.editingElsewhere());
        editor.select(purse);
        editor.toggleHidden();
        assertTrue(layout.at(editor.scope(), purse).orElseThrow().hidden());
        assertTrue(layout.base().isEmpty());
        editor.undo();
        assertTrue(layout.overrides().isEmpty());
        layout.put(null, purse, editor.entry(purse).withHidden(true));
        editor.toggleHidden();
        assertFalse(editor.entry(purse).hidden());
        assertTrue(layout.base().get(purse).hidden());
        editor.undo();
        assertTrue(editor.entry(purse).hidden());
        editor.toggleHeld();
        assertNull(editor.scope());
        editor.setScope(garden);
        editor.toggleHeld();
        assertEquals(HeldLayer.of(garden), editor.scope());
        assertEquals("Garden held", EditorChrome.shortContext(editor.scope()));
        assertFalse(editor.editingElsewhere());
        editor.setCurrentContext(Id.of("island.hub"));
        assertTrue(editor.editingElsewhere());
        editor.toggleHeld();
        assertEquals(garden, editor.scope());
        assertEquals("Garden", EditorChrome.shortContext(editor.scope()));
    }

    @BeforeEach
    void setUp() {
        purse = catalog.add("purse", 60, 10, Placement.screen(Anchor.TOP_LEFT, 10, 10));
        bits = catalog.add("bits", 40, 10, Placement.screen(Anchor.TOP_LEFT, 10, 100));
        timer = catalog.add("timer", 50, 20, Placement.screen(Anchor.TOP_RIGHT, -10, 10));
        editor = new HudEditor(layout, catalog, opened::add);
        editor.setScreen(400, 300, 2, Map.of(VanillaElement.HOTBAR, new Rect(109, 278, 182, 22)));
    }

    private static PointerEvent at(float x, float y) {
        return new PointerEvent(x, y, PointerEvent.LEFT, Modifiers.NONE);
    }

    private static PointerEvent at(float x, float y, int mods) {
        return new PointerEvent(x, y, PointerEvent.LEFT, mods);
    }

    private void drag(float x0, float y0, float x1, float y1, int mods) {
        editor.pointerDown(at(x0, y0, mods));
        editor.pointerMove(at((x0 + x1) / 2, (y0 + y1) / 2, mods));
        editor.pointerMove(at(x1, y1, mods));
        editor.pointerUp(at(x1, y1, mods));
    }

    /** A layout made on one island, on another one by copy and paste, or on all of them at once. */
    @Test
    void cardsGoToOtherIslands() {
        Id garden = Id.of("island.garden");
        Id hub = Id.of("island.hub");
        editor.setScope(garden);
        editor.select(purse);
        editor.nudge(30, 0);
        editor.toggleLocked();
        WidgetLayout made = layout.at(garden, purse).orElseThrow();
        String shared = LayoutCodec.cardsToShareString(editor.copySelected());
        assertTrue(LayoutCodec.isCards(shared));
        assertFalse(LayoutCodec.isCards(LayoutCodec.toShareString(layout)));

        editor.setScope(hub);
        editor.select(bits);
        editor.nudge(5, 0);
        WidgetLayout own = layout.at(hub, bits).orElseThrow();
        editor.paste(LayoutCodec.cardsFromShareString(shared));
        assertEquals(made, layout.at(hub, purse).orElseThrow());
        assertEquals(own, layout.at(hub, bits).orElseThrow(), "the other cards stay");
        assertEquals(Set.of(purse), editor.selection());
        assertTrue(editor.undo());
        assertTrue(layout.at(hub, purse).isEmpty());
        assertTrue(editor.redo());

        editor.select(purse);
        editor.nudge(0, 7);
        WidgetLayout best = layout.at(hub, purse).orElseThrow();
        assertEquals(1, editor.useEverywhere());
        assertEquals(best, layout.effective(purse, garden).orElseThrow());
        assertEquals(best, layout.effective(purse, null).orElseThrow());
        assertEquals(0, editor.useEverywhere(), "already the same");
        assertTrue(editor.undo());
        assertEquals(made, layout.at(garden, purse).orElseThrow());
        editor.setScope(HeldLayer.of(hub));
        assertEquals(0, editor.useEverywhere());
    }

    /** A card whose feature runs on one island only is not there where it is pasted. */
    @Test
    void cardsThatAreNotHereNowArePastedToo() {
        Id away = Id.of("test.away");
        WidgetLayout made = WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 44, 55));
        editor.paste(Map.of(away, made, purse, made));
        assertEquals(made, layout.at(null, away).orElseThrow());
        assertEquals(made, layout.at(null, purse).orElseThrow());
        assertEquals(Set.of(purse), editor.selection());
        assertTrue(editor.undo());
        assertTrue(layout.base().isEmpty());
    }

    /** The wheel, an arrow key or Delete while the button is still down edits the same card. */
    @Test
    void anEditInTheMiddleOfADragEndsTheDrag() {
        List<Runnable> edits = List.of(() -> editor.scaleSelected(1.1f),
                () -> editor.key(new KeyEvent(Key.LEFT, Modifiers.NONE)),
                () -> editor.key(new KeyEvent(Key.DELETE, Modifiers.NONE)));
        for (Runnable edit : edits) {
            editor.pointerDown(at(20, 15, Modifiers.ALT));
            editor.pointerMove(at(120, 65, Modifiers.ALT));
            edit.run();
            float x = editor.rects().get(purse).x();
            assertTrue(x > 100, "the move so far is kept");
            assertFalse(editor.dragging());
            editor.pointerMove(at(130, 65, Modifiers.ALT));
            editor.pointerUp(at(130, 65, Modifiers.ALT));
            assertEquals(x, editor.rects().get(purse).x());
            assertTrue(editor.undo());
            assertTrue(editor.undo());
            assertTrue(layout.base().isEmpty(), "both edits can be undone");
            editor.select();
        }
    }

    /** Its feature was switched off in the settings, or by the kernel, while the editor was open. */
    @Test
    void everyCardIsReachedWithoutAMouse() {
        Set<Id> reached = new java.util.HashSet<>();
        for (int i = 0; i < editor.rects().size(); i++) {
            assertTrue(editor.key(new KeyEvent(Key.PAGE_DOWN, Modifiers.NONE)));
            assertEquals(1, editor.selection().size());
            reached.addAll(editor.selection());
        }
        assertEquals(editor.rects().keySet(), reached);
        Id last = editor.selection().iterator().next();
        editor.key(new KeyEvent(Key.PAGE_DOWN, Modifiers.NONE));
        editor.key(new KeyEvent(Key.PAGE_UP, Modifiers.NONE));
        assertEquals(Set.of(last), editor.selection());
    }

    @Test
    void aSelectedCardThatIsGoneIsLetGo() {
        editor.rects();
        editor.select(purse, bits);
        catalog.forget(purse);
        assertEquals(Set.of(bits), editor.selection());
        assertEquals(Set.of(bits, timer), editor.rects().keySet());
        editor.align(HudEditor.Edge.LEFT);
        editor.toggleHidden();
        assertTrue(editor.off(bits));
    }

    /** Round 12: the canvas has one card for the place; the list keeps a switch for each part. */
    @Test
    void cardsThatTakeTurnsAreOneCardOnTheCanvas() {
        catalog.places.put(bits, purse);
        assertTrue(editor.onCanvas(purse));
        assertFalse(editor.onCanvas(bits));
        editor.select(bits);
        assertEquals(Set.of(purse), editor.selection());
        assertEquals(bits, editor.face(purse));
        assertTrue(editor.picked(bits) && !editor.picked(purse));
        assertEquals(40, editor.rects().get(purse).width(), "the picked part's own size");
        editor.toggleCard(bits);
        assertTrue(editor.entry(bits).hidden() && !editor.entry(purse).hidden());
        editor.toggleHidden();
        assertTrue(editor.off(purse));
        editor.toggleHidden();
        assertFalse(editor.entry(bits).hidden() || editor.entry(purse).hidden());
    }

    @Test
    void dragMovesAndAutoAnchorsAndUndoRestoresExactly() {
        drag(20, 15, 320, 215, Modifiers.ALT);
        assertEquals(new Rect(310, 210, 60, 10), editor.rects().get(purse));
        Placement p = layout.at(null, purse).orElseThrow().placement();
        assertEquals(Anchor.BOTTOM_RIGHT, p.at());

        // The same layout on a wider screen keeps the widget at the right side.
        editor.setScreen(800, 300, 2, Map.of());
        assertEquals(710, editor.rects().get(purse).x());
        editor.setScreen(400, 300, 2, Map.of());

        assertTrue(editor.undo());
        assertTrue(layout.at(null, purse).isEmpty(), "undo removes the entry it created");
        assertEquals(new Rect(10, 10, 60, 10), editor.rects().get(purse));
        assertTrue(editor.redo());
        assertEquals(new Rect(310, 210, 60, 10), editor.rects().get(purse));
    }

    @Test
    void aDropOnAPlacedCardMovesBesideIt() {
        Rect wall = new Rect(50, 50, 40, 20);
        Rect screen = new Rect(0, 0, 400, 300);
        assertEquals(new Rect(94, 55, 30, 10), io.github.maltenn.skyblockultimate.core.hud.CardFlow.nearestFree(
                new Rect(80, 55, 30, 10), List.of(wall), screen));
        assertEquals(new Rect(55, 36, 30, 10), io.github.maltenn.skyblockultimate.core.hud.CardFlow.nearestFree(
                new Rect(55, 45, 30, 10), List.of(wall), screen));
        Rect free = new Rect(200, 200, 30, 10);
        assertEquals(free, io.github.maltenn.skyblockultimate.core.hud.CardFlow.nearestFree(free, List.of(wall), screen));
    }

    @Test
    void dropSnappedUnderAnotherWidgetAttachesToIt() {
        // Drag bits from (10,100) so it lands just below purse (purse bottom = 20), 1 px off on each axis.
        drag(15, 105, 16, 26, Modifiers.NONE);
        Placement p = layout.at(null, bits).orElseThrow().placement();
        assertEquals(new Placement.Target.Widget(purse), p.target());
        assertEquals(Anchor.BOTTOM_LEFT, p.at());
        assertEquals(Anchor.TOP_LEFT, p.self());
        // Clearly narrower than its stack's widest card: it keeps its own width, as on the HUD (round 11).
        assertEquals(new Rect(10, 20, 40, 10), editor.rects().get(bits));

        // Moving the parent moves the stack.
        drag(15, 12, 115, 62, Modifiers.ALT);
        assertEquals(new Rect(110, 70, 40, 10), editor.rects().get(bits));

        // Dragging the child away on its own detaches it.
        drag(115, 75, 215, 175, Modifiers.ALT);
        assertInstanceOf(Placement.Target.Screen.class, layout.at(null, bits).orElseThrow().placement().target());
        assertEquals(40, editor.rects().get(bits).width(), "alone it has its own width again");
    }

    @Test
    void draggingNextToACardPlacedUnderAMissingCardDoesNotThrow() {
        // Heart of the Forest sits under the Wood card; off its islands Wood is not installed.
        catalog.add("hotf", 40, 10, Placement.below(Id.of("wood"), 4));
        editor = new HudEditor(layout, catalog, opened::add);
        editor.setScreen(400, 300, 2, Map.of(VanillaElement.HOTBAR, new Rect(109, 278, 182, 22)));
        drag(20, 15, 120, 115, Modifiers.NONE);
        assertTrue(layout.at(null, purse).isPresent(), "the drag still lands");
    }

    /** Two defaults on one corner: the second made room. What is dropped under it hangs on where it is drawn. */
    @Test
    void aCardDroppedUnderOneThatMadeRoomStaysThere() {
        Id clock = catalog.add("clock", 60, 10, Placement.screen(Anchor.TOP_LEFT, 10, 10));
        Rect parent = editor.rects().get(clock);
        assertEquals(new Rect(10, 24, 60, 10), parent);
        drag(15, 105, 16, 40, Modifiers.NONE);
        assertEquals(new Placement.Target.Widget(clock), layout.at(null, bits).orElseThrow().placement().target());
        assertEquals(parent, editor.rects().get(clock), "nobody else moves");
        assertEquals(new Rect(10, 34, 40, 10), editor.rects().get(bits));
        editor.key(new KeyEvent(Key.DOWN, Modifiers.NONE));
        assertEquals(new Rect(10, 35, 40, 10), editor.rects().get(bits));
    }

    @Test
    void theCanvasPutsACardWhoseUpperNeighbourIsAwayWhereTheHudDoes() {
        Id gone = Id.of("gone");
        catalog.away.put(gone, new WidgetCatalog.Away(gone, Placement.screen(Anchor.TOP_LEFT, 200, 60)));
        Id under = catalog.add("under", 40, 10, Placement.below(gone, 4));
        assertEquals(new Rect(200, 64, 40, 10), editor.rects().get(under));
        assertFalse(editor.onCanvas(gone));
        editor.select(under);
        editor.key(new KeyEvent(Key.RIGHT, Modifiers.NONE));
        assertEquals(new Rect(201, 64, 40, 10), editor.rects().get(under));
        // Under a card that takes turns: under the place it shares.
        catalog.places.put(bits, purse);
        Id last = catalog.add("last", 40, 10, Placement.below(bits, 4));
        assertEquals(new Rect(10, 24, 40, 10), editor.rects().get(last));
    }

    @Test
    void aCardThatTakesTurnsHasItsOwnShowAndAResetBringsAllBack() {
        catalog.places.put(bits, purse);
        editor.select(bits);
        editor.toggleShow(bits);
        assertEquals(io.github.maltenn.skyblockultimate.api.hud.Show.WHEN_ACTIVE, editor.show(bits));
        assertEquals(io.github.maltenn.skyblockultimate.api.hud.Show.ALWAYS, editor.show(purse));
        editor.toggleHidden();
        assertTrue(editor.off(purse));
        editor.resetSelected();
        assertFalse(editor.entry(bits).hidden() || editor.entry(purse).hidden());
        editor.undo();
        assertTrue(editor.off(purse));
    }

    @Test
    void attachingRefusesCycles() {
        assertTrue(editor.attachBelow(bits, purse));
        assertFalse(editor.attachBelow(purse, bits));
        assertFalse(editor.attachBelow(purse, purse));
    }

    @Test
    void escapeCancelsADragWithoutAnUndoStep() {
        editor.pointerDown(at(20, 15));
        editor.pointerMove(at(200, 200));
        editor.key(new KeyEvent(Key.ESCAPE, 0));
        editor.pointerUp(at(200, 200));
        assertEquals(new Rect(10, 10, 60, 10), editor.rects().get(purse));
        assertFalse(editor.history().canUndo());
    }

    @Test
    void multiSelectMovesAlignsAndDistributesAsOneUndoStep() {
        editor.pointerDown(at(5, 5));
        editor.pointerMove(at(80, 120));
        editor.pointerUp(at(80, 120));
        assertEquals(Set.of(purse, bits), editor.selection());

        editor.key(new KeyEvent(Key.RIGHT, Modifiers.SHIFT));
        assertEquals(20, editor.rects().get(purse).x());
        assertEquals(20, editor.rects().get(bits).x());
        editor.undo();
        assertEquals(10, editor.rects().get(purse).x());
        assertEquals(10, editor.rects().get(bits).x());

        editor.select(purse, bits, timer);
        editor.align(HudEditor.Edge.TOP);
        assertEquals(10, editor.rects().get(bits).y());
        editor.distribute(true);
        Rect a = editor.rects().get(purse);
        Rect b = editor.rects().get(bits);
        Rect c = editor.rects().get(timer);
        assertEquals(b.x() - a.right(), c.x() - b.right(), 0.01);
        editor.undo();
        editor.undo();
        assertEquals(new Rect(10, 100, 40, 10), editor.rects().get(bits));
    }

    @Test
    void ctrlClickTogglesSelectionAndLockedWidgetsStayPut() {
        editor.pointerDown(at(20, 15));
        editor.pointerUp(at(20, 15));
        editor.pointerDown(at(20, 105, Modifiers.CTRL));
        editor.pointerUp(at(20, 105, Modifiers.CTRL));
        assertEquals(Set.of(purse, bits), editor.selection());
        editor.select(bits);
        editor.toggleLocked();
        editor.nudge(5, 5);
        assertEquals(new Rect(10, 100, 40, 10), editor.rects().get(bits));
        drag(20, 105, 200, 200, Modifiers.ALT);
        assertEquals(new Rect(10, 100, 40, 10), editor.rects().get(bits));
    }

    @Test
    void cornerHandleScalesAroundTheOppositeCorner() {
        editor.select(purse);
        // Bottom-right corner of purse is at (70, 20); drag it to (130, 30): twice as wide.
        drag(70, 20, 130, 30, Modifiers.ALT);
        Rect r = editor.rects().get(purse);
        assertEquals(new Rect(10, 10, 120, 20), r);
        assertEquals(2f, layout.at(null, purse).orElseThrow().placement().scale(), 1e-4);
    }

    @Test
    void contextEditsAreSparseOverridesOfTheBase() {
        Id garden = Id.of("island.garden");
        editor.setScope(garden);
        editor.setCurrentContext(Id.of("island.hub"));
        assertTrue(editor.editingElsewhere());
        editor.select(purse);
        editor.nudge(0, 50);
        assertEquals(60, editor.rects().get(purse).y());
        assertTrue(layout.at(null, purse).isEmpty());
        assertEquals(Set.of(purse), layout.overrides().get(garden).keySet());

        editor.setScope(null);
        assertEquals(10, editor.rects().get(purse).y());
        editor.select(timer);
        editor.nudge(-5, 0);
        // The base change shows in the garden too, where timer has no override.
        editor.setScope(garden);
        assertEquals(335, editor.rects().get(timer).x());
        editor.select(purse);
        editor.resetSelected();
        assertTrue(layout.overrides().isEmpty());
    }

    @Test
    void resolutionPreviewMapsInputIntoThePreviewedScreen() {
        editor.setPreview(ScreenProfile.PRESETS.get(2)); // 1080p at GUI 4: 480 x 270
        assertEquals(480, editor.screen().width());
        float s = editor.viewScale();
        float ox = editor.viewOffsetX();
        float oy = editor.viewOffsetY();
        assertEquals(420, editor.rects().get(timer).x());
        // Click where the previewed timer is drawn on the real screen, and drag it.
        float gx = ox + 430 * s;
        float gy = oy + 15 * s;
        editor.pointerDown(at(gx, gy, Modifiers.ALT));
        editor.pointerMove(at(gx - 100 * s, gy + 50 * s, Modifiers.ALT));
        editor.pointerUp(at(gx - 100 * s, gy + 50 * s, Modifiers.ALT));
        assertEquals(320, editor.rects().get(timer).x(), 0.01);
        assertEquals(60, editor.rects().get(timer).y(), 0.01);
    }

    @Test
    void hudScaleIsConvertedInOnePlace() {
        layout.setHudScale(2);
        editor.setScreen(400, 300, 2, Map.of());
        assertEquals(200, editor.screen().width());
        // Purse sits at layout (10,10), so at GUI (20,20).
        editor.pointerDown(at(25, 25, Modifiers.ALT));
        editor.pointerMove(at(45, 45, Modifiers.ALT));
        editor.pointerUp(at(45, 45, Modifiers.ALT));
        assertEquals(new Rect(20, 20, 60, 10), editor.rects().get(purse));
    }

    @Test
    void keysHideUndoAndSelectAll() {
        editor.key(new KeyEvent(Key.A, Modifiers.CTRL));
        assertEquals(3, editor.selection().size());
        editor.select(timer);
        editor.key(new KeyEvent(Key.DELETE, 0));
        assertTrue(editor.entry(timer).hidden());
        editor.key(new KeyEvent(Key.Z, Modifiers.CTRL));
        assertFalse(editor.entry(timer).hidden());
        editor.key(new KeyEvent(Key.Z, Modifiers.CTRL | Modifiers.SHIFT));
        assertTrue(editor.entry(timer).hidden());
        editor.key(new KeyEvent(Key.A, Modifiers.CTRL));
        assertEquals(Set.of(purse, bits), editor.selection());
    }

    @Test
    void rightClickOpensSettingsAndOverlapsAreReported() {
        editor.pointerDown(new PointerEvent(20, 15, PointerEvent.RIGHT, 0));
        assertEquals(List.of(purse), opened);
        assertTrue(editor.overlaps().isEmpty());
        editor.select(bits);
        editor.nudge(0, -88);
        // The purse is still at its default spot, so it makes room (round 8).
        assertTrue(editor.overlaps().isEmpty());
        assertEquals(new Rect(10, 26, 60, 10), editor.rects().get(purse));
        // Placed by the player it stays, also on top of another card; it starts from where it was drawn.
        editor.select(purse);
        editor.nudge(0, -10);
        assertEquals(new Rect(10, 16, 60, 10), editor.rects().get(purse));
        assertEquals(1, editor.overlaps().size());
    }

    @Test
    void otherCardsHoldStillDuringADragAndMakeRoomOnTheDrop() {
        editor.pointerDown(at(20, 105, Modifiers.ALT));
        editor.pointerMove(at(20, 20, Modifiers.ALT));
        assertEquals(new Rect(10, 10, 60, 10), editor.rects().get(purse));
        editor.pointerUp(at(20, 20, Modifiers.ALT));
        assertEquals(new Rect(10, 15, 40, 10), editor.rects().get(bits));
        assertEquals(new Rect(10, 29, 60, 10), editor.rects().get(purse));
        assertTrue(editor.undo());
        assertEquals(new Rect(10, 10, 60, 10), editor.rects().get(purse));
    }

    @Test
    void viewDrawsWithoutErrors() {
        editor.select(purse);
        editor.setPreview(ScreenProfile.PRESETS.get(0));
        DrawList out = new DrawList();
        HudEditorView.paint(editor, Themes.MODERN, out);
        assertTrue(out.size() > 10);
    }

    @Test
    void viewAndChromeDrawEveryStateWithoutErrors() {
        // Overlapping widgets, one hidden, one locked, with and without a hover or selection.
        editor.select(bits);
        editor.nudge(0, -88);
        editor.select(timer);
        editor.toggleHidden();
        editor.select(purse);
        editor.toggleLocked();
        EditorChrome chrome = new EditorChrome(new io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer());
        for (int round = 0; round < 3; round++) {
            if (round == 1) {
                editor.select();
                editor.pointerMove(at(15, 12));
                assertTrue(Set.of(purse, bits).contains(editor.hovered()), "overlapping widgets under the pointer");
            }
            if (round == 2) {
                editor.clearHover();
            }
            DrawList out = new DrawList();
            HudEditorView.paint(editor, Themes.MODERN, out, new io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer());
            chrome.paint(editor, Themes.MODERN, out, 400, 300, 0, 0, round == 2, round == 0 ? "Copied" : "", 1);
            assertTrue(out.size() > 10);
        }
        // The strip: Undo, Redo | (scope, coordinates) | ?, Done; then the selection bar under the
        // selected card: scale (typed or stepped), only while active, hide (design-language.md 9.13); then the drawer's tab.
        editor.select(purse);
        DrawList out = new DrawList();
        chrome.paint(editor, Themes.MODERN, out, 800, 300, 0, 0, false, "", 0);
        List<EditorChrome.Action> actions = chrome.buttons().stream().map(EditorChrome.Button::action).toList();
        assertEquals(List.of(EditorChrome.Action.UNDO, EditorChrome.Action.REDO,
                EditorChrome.Action.SHORTCUTS, EditorChrome.Action.DONE, EditorChrome.Action.SCALE_DOWN,
                EditorChrome.Action.SCALE, EditorChrome.Action.SCALE_UP, EditorChrome.Action.LOCK, EditorChrome.Action.HIDE,
                EditorChrome.Action.WIDGETS), actions);
        EditorChrome.Button done = chrome.buttons().get(3);
        assertEquals(EditorChrome.Action.DONE, chrome.hit(done.rect().centerX(), done.rect().centerY()));
        assertTrue(chrome.covers(done.rect().centerX(), done.rect().centerY()));
        assertEquals(20, chrome.bar().height());
        assertEquals(chrome.bar().right() - 2, done.rect().right(), "Done sits flush at the strip's right end");
        for (EditorChrome.Button b : chrome.buttons()) {
            if (b.action() != EditorChrome.Action.WIDGETS) {
                assertTrue(b.rect().height() >= 16 && b.rect().width() >= 16, b + " keeps a 16 x 16 target");
            }
        }
        // The drawer's tab waits at the left edge while the drawer is away, clear of the top-left cards.
        EditorChrome.Button tab = chrome.buttons().getLast();
        assertEquals(0, tab.rect().x());
        assertTrue(tab.rect().y() > 100, "the tab sits mid-height, under the top-left cards");
        // Purse is locked: it cannot be scaled.
        assertFalse(chrome.buttons().get(4).enabled());
        assertFalse(chrome.buttons().get(5).enabled(), "nor typed");
        Rect purseRect = editor.rects().get(purse);
        assertTrue(chrome.selectionBar().y() >= purseRect.bottom() + 4, "the selection bar sits under the card");
        assertEquals(null, chrome.hit(200, 200));
        assertFalse(chrome.atBottom(), "purse is at the left, clear of the centred bar");
        // The drawer slides in at the left with one row per card; its tab rides on its right edge.
        chrome.setWidgetListOpen(true);
        chrome.paint(editor, Themes.MODERN, new DrawList(), 800, 300, 0, 0, false, "", 0);
        long rows = chrome.buttons().stream().filter(b -> b.action() == EditorChrome.Action.WIDGET).count();
        assertEquals(catalog.widgets().size(), rows);
        EditorChrome.Button riding = chrome.buttons().stream()
                .filter(b -> b.action() == EditorChrome.Action.WIDGETS).findFirst().orElseThrow();
        assertTrue(riding.rect().x() > 100, "the tab moved out with the drawer");
        // Half-way in, the drawer is drawn and blocks the canvas, but its rows are not clickable yet.
        chrome.setSlide(0.5f);
        chrome.paint(editor, Themes.MODERN, new DrawList(), 800, 300, 0, 0, false, "", 0);
        assertEquals(0, chrome.buttons().stream().filter(b -> b.action() == EditorChrome.Action.WIDGET).count());
        assertTrue(chrome.covers(20, 150));
        chrome.setWidgetListOpen(false);
        // A card at the top centre: the strip goes beside it, selected or not (round 8).
        Id top = catalog.add("top", 120, 20, Placement.screen(Anchor.TOP_CENTER, 0, 4));
        editor = new HudEditor(layout, catalog, opened::add);
        editor.setScreen(400, 300, 2, java.util.Map.of());
        editor.select(top);
        chrome.paint(editor, Themes.MODERN, new DrawList(), 400, 300, 0, 0, false, "", 0);
        Rect topCard = editor.rects().get(top);
        assertFalse(chrome.bar().intersects(topCard));
        assertFalse(chrome.selectionBar().intersects(chrome.bar()));
        editor.select();
        chrome.paint(editor, Themes.MODERN, new DrawList(), 400, 300, 0, 0, false, "", 0);
        assertFalse(chrome.bar().intersects(topCard), "the strip covers no card while there is room");
        // The whole top taken: the strip goes above the hotbar.
        Id wide = catalog.add("wide", 400, 110, Placement.screen(Anchor.TOP_LEFT, 0, 0));
        for (Id other : List.copyOf(catalog.widgets())) {
            if (!other.equals(wide)) layout.put(null, other, catalog.defaultLayout(other).withHidden(true));
        }
        editor = new HudEditor(layout, catalog, opened::add);
        editor.setScreen(400, 300, 2, java.util.Map.of());
        editor.select(Id.of("wide"));
        chrome.paint(editor, Themes.MODERN, new DrawList(), 400, 300, 0, 0, false, "", 0);
        assertTrue(chrome.atBottom(), "the strip goes where it covers fewer cards");
        // The widget list scrolls with the wheel only while the pointer is over it.
        chrome.setWidgetListOpen(true);
        chrome.paint(editor, Themes.MODERN, new DrawList(), 400, 120, 0, 0, false, "", 0);
        int total = chrome.listRowCount(editor);
        EditorChrome.Button first = chrome.buttons().stream()
                .filter(b -> b.action() == EditorChrome.Action.WIDGET).findFirst().orElseThrow();
        assertFalse(chrome.scrollList(300, 100, 1, total));
        assertTrue(chrome.scrollList(first.rect().centerX(), first.rect().centerY(), 1, total));
        chrome.paint(editor, Themes.MODERN, new DrawList(), 400, 120, 0, 0, false, "", 0);
        EditorChrome.Button now = chrome.buttons().stream()
                .filter(b -> b.action() == EditorChrome.Action.WIDGET).findFirst().orElseThrow();
        assertEquals(first.target(), now.target(), "the header scrolled away");
        assertEquals(first.rect().y() - 16, now.rect().y(), "the list moved one row");
        chrome.setWidgetListOpen(false);
        assertEquals("Garden", EditorChrome.shortContext(Id.of("island.garden")));
    }
    @Test
    void theCanvasShowsWhatTheHudShows() {
        // Round 5: the canvas shows only real cards: the ones on the HUD now. A hidden card and an
        // idle one (nothing to show here) are in the widget list only, until picked there.
        catalog.idle.add(bits);
        editor.select(timer);
        editor.toggleHidden();
        editor.select();
        assertFalse(editor.onCanvas(timer), "a hidden card lives in the widget list only");
        Rect t = editor.rects().get(timer);
        assertNull(editor.widgetAt(t.x() + 1, t.y() + 1), "a hidden card cannot be clicked on the canvas");
        assertFalse(editor.onCanvas(bits), "an idle card is not drawn as a stub");
        assertNull(editor.widgetAt(11, 101));
        assertTrue(editor.onCanvas(purse), "a live card is drawn in full");
        editor.key(new KeyEvent(Key.A, Modifiers.CTRL));
        assertEquals(Set.of(purse), editor.selection(), "Ctrl+A takes only the cards on the canvas");
        editor.select(bits);
        assertTrue(editor.onCanvas(bits), "picking an idle card in the list shows its preview to place");
        assertEquals(10, editor.rects().get(bits).height());
        editor.select(timer);
        assertTrue(editor.onCanvas(timer), "a hidden card picked in the list shows so it can be placed");
        assertEquals(20, editor.rects().get(timer).height());
    }

    @Test
    void theModsOwnPanelsAreNeverInTheEditor() {
        // Round 5, Marc: the editor "definitely shouldn't say Mod notices".
        Id notices = catalog.add("sbu.data_notices", 120, 14, Placement.screen(Anchor.TOP_CENTER, 0, 4));
        catalog.system.add(notices);
        editor = new HudEditor(layout, catalog, opened::add);
        editor.setScreen(400, 300, 2, Map.of());
        assertFalse(editor.widgets().contains(notices));
        assertFalse(editor.rects().containsKey(notices));
        assertNull(editor.widgetAt(200, 8), "nothing to click where the panel sits");
        EditorChrome chrome = new EditorChrome(new io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer());
        chrome.setWidgetListOpen(true);
        chrome.paint(editor, Themes.MODERN, new DrawList(), 800, 300, 0, 0, false, "", 0);
        assertTrue(chrome.buttons().stream().noneMatch(b -> notices.equals(b.target())));
        editor.key(new KeyEvent(Key.A, Modifiers.CTRL));
        assertFalse(editor.selection().contains(notices));
        editor.resetAll();
    }

    /** A later version of the mod gives the card another place: what the player switched must not hold it at the old one. */
    @Test
    void hidingAndShowingACardDoesNotPinItsPlace() {
        editor.select(purse);
        editor.toggleHidden();
        editor.toggleHidden();
        Placement moved = Placement.screen(Anchor.TOP_RIGHT, -20, 40);
        catalog.moveDefault(purse, moved);
        assertEquals(moved, editor.entry(purse).placement());
        // The same card once the player moved it.
        layout.put(null, purse, editor.entry(purse).withPlacement(Placement.screen(Anchor.TOP_LEFT, 30, 30)));
        catalog.moveDefault(purse, Placement.screen(Anchor.TOP_RIGHT, -8, 8));
        assertEquals(Placement.screen(Anchor.TOP_LEFT, 30, 30), editor.entry(purse).placement());
    }

    @Test
    void aligningPutsCardsOnTheSharedEdgeOrMiddle() {
        editor.select(purse, bits, timer); // the selection reaches from 10 to 390 and from 10 to 110
        editor.align(HudEditor.Edge.RIGHT);
        for (Id id : List.of(purse, bits, timer)) assertEquals(390, editor.rects().get(id).right(), 0.01, id.value());
        editor.undo();
        editor.align(HudEditor.Edge.CENTER_X);
        for (Id id : List.of(purse, bits, timer)) assertEquals(200, editor.rects().get(id).centerX(), 0.01, id.value());
        editor.undo();
        editor.select(purse, timer);
        editor.align(HudEditor.Edge.BOTTOM);
        for (Id id : List.of(purse, timer)) assertEquals(30, editor.rects().get(id).bottom(), 0.01, id.value());
        editor.undo();
        assertEquals(new Rect(10, 10, 60, 10), editor.rects().get(purse), "one undo step");
        editor.select(purse);
        editor.align(HudEditor.Edge.CENTER_Y);
        assertEquals(new Rect(10, 145, 60, 10), editor.rects().get(purse), "a card alone goes to the screen's middle");
    }

    @Test
    void cardsAreSpacedEvenlyFromTopToBottom() {
        editor.select(purse);
        editor.nudge(100, 0);
        editor.select(timer);
        editor.nudge(0, 25);
        editor.select(purse, bits);
        editor.distribute(false);
        assertEquals(new Rect(10, 100, 40, 10), editor.rects().get(bits), "two cards have nothing to space");
        editor.select(purse, bits, timer); // 10 to 20, 35 to 55, 100 to 110
        editor.distribute(false);
        Rect t = editor.rects().get(timer);
        assertEquals(20 + 30, t.y(), 0.01);
        assertEquals(340, t.x(), 0.01, "sideways nothing moves");
        assertEquals(10, editor.rects().get(purse).y(), 0.01);
        assertEquals(100, editor.rects().get(bits).y(), 0.01);
    }

    @Test
    void theKeysMoveScaleAndRedo() {
        editor.select(bits);
        editor.key(new KeyEvent(Key.UP, Modifiers.NONE));
        editor.key(new KeyEvent(Key.DOWN, Modifiers.SHIFT));
        assertEquals(109, editor.rects().get(bits).y());
        editor.key(new KeyEvent(Key.PLUS, Modifiers.NONE));
        assertEquals(40 * (1 + HudEditor.SCALE_STEP), editor.rects().get(bits).width(), 0.01);
        editor.key(new KeyEvent(Key.MINUS, Modifiers.NONE));
        assertEquals(40, editor.rects().get(bits).width(), 0.01);
        editor.key(new KeyEvent(Key.Z, Modifiers.CTRL));
        editor.key(new KeyEvent(Key.Z, Modifiers.CTRL));
        assertEquals(40, editor.rects().get(bits).width(), 0.01);
        editor.key(new KeyEvent(Key.Y, Modifiers.CTRL));
        assertEquals(40 * (1 + HudEditor.SCALE_STEP), editor.rects().get(bits).width(), 0.01);
        for (Key letter : List.of(Key.A, Key.Y, Key.Z)) {
            assertFalse(editor.key(new KeyEvent(letter, Modifiers.NONE)), letter + " alone is not the editor's");
        }
        assertEquals(Set.of(bits), editor.selection());
        editor.key(new KeyEvent(Key.ESCAPE, Modifiers.NONE));
        assertTrue(editor.selection().isEmpty());
        editor.key(new KeyEvent(Key.LEFT, Modifiers.NONE));
        assertEquals(10, editor.rects().get(bits).x(), "nothing is selected, nothing moves");
    }

    @Test
    void aSecondCtrlClickLetsACardGo() {
        editor.select(purse, bits);
        editor.pointerDown(at(20, 15, Modifiers.CTRL));
        editor.pointerMove(at(120, 115, Modifiers.CTRL));
        editor.pointerUp(at(120, 115, Modifiers.CTRL));
        assertEquals(Set.of(bits), editor.selection());
        assertEquals(new Rect(10, 10, 60, 10), editor.rects().get(purse), "that press drags nothing");
        // A ctrl box adds to what is selected; a plain one starts over.
        editor.pointerDown(at(330, 5, Modifiers.CTRL));
        editor.pointerMove(at(395, 40, Modifiers.CTRL));
        editor.pointerUp(at(395, 40, Modifiers.CTRL));
        assertEquals(Set.of(bits, timer), editor.selection());
        editor.pointerDown(at(200, 200));
        editor.pointerUp(at(200, 200));
        assertTrue(editor.selection().isEmpty());
    }

    @Test
    void everyCornerKeepsTheOppositeOneInPlace() {
        editor.select(timer); // 340,10 50 x 20
        drag(340, 30, 290, 50, Modifiers.ALT);
        assertEquals(new Rect(290, 10, 100, 40), editor.rects().get(timer));
        editor.undo();
        drag(340, 10, 315, 0, Modifiers.ALT);
        assertEquals(new Rect(315, 0, 75, 30), editor.rects().get(timer));
        editor.undo();
        editor.toggleLocked();
        drag(340, 30, 290, 50, Modifiers.ALT);
        assertEquals(new Rect(340, 10, 50, 20), editor.rects().get(timer), "a locked card keeps its size");
    }

    @Test
    void movesLandOnTheGridWhereNothingSnaps() {
        editor.setGrid(25);
        drag(20, 105, 133, 171, Modifiers.ALT); // 10,100 to 123,166
        assertEquals(new Rect(125, 175, 40, 10), editor.rects().get(bits));
    }

    @Test
    void withoutSnappingACardStaysWhereItIsDropped() {
        editor.setSnapping(false);
        drag(15, 105, 16, 26, Modifiers.NONE); // a pixel off the edge of the purse
        assertInstanceOf(Placement.Target.Screen.class, layout.at(null, bits).orElseThrow().placement().target());
        assertEquals(11, editor.rects().get(bits).x());
    }

    @Test
    void onlyWhileActiveIsSwitchedForAllAndBackToWhatEachStartsWith() {
        editor.select(purse, bits);
        editor.toggleShow();
        assertEquals(io.github.maltenn.skyblockultimate.api.hud.Show.WHEN_ACTIVE, editor.show(purse));
        assertEquals(io.github.maltenn.skyblockultimate.api.hud.Show.WHEN_ACTIVE, editor.show(bits));
        editor.select(bits);
        editor.toggleShow();
        assertNull(editor.entry(bits).show(), "what it starts with is no choice of the player");
        editor.select(purse, bits);
        editor.toggleShow();
        assertEquals(io.github.maltenn.skyblockultimate.api.hud.Show.ALWAYS, editor.show(purse), "a mixed selection first gets one state");
    }

    /** Its page and its row show the picked card, so the switch there is that card's. */
    @Test
    void onlyWhileActiveBelongsToThePickedCardOfASharedPlace() {
        catalog.places.put(bits, purse);
        editor.select(bits);
        editor.toggleShow();
        assertEquals(io.github.maltenn.skyblockultimate.api.hud.Show.WHEN_ACTIVE, editor.show(bits));
        assertEquals(io.github.maltenn.skyblockultimate.api.hud.Show.ALWAYS, editor.show(purse), "the card beside it is left alone");
        editor.toggleShow();
        assertEquals(io.github.maltenn.skyblockultimate.api.hud.Show.ALWAYS, editor.show(bits));
    }

    @Test
    void resettingASharedPlaceBringsBackAllItsCards() {
        catalog.places.put(bits, purse);
        editor.select(purse);
        editor.toggleHidden();
        editor.resetSelected();
        assertFalse(editor.entry(purse).hidden() || editor.entry(bits).hidden());
        assertTrue(layout.base().isEmpty());
        editor.undo();
        assertTrue(editor.off(purse));
    }

    private List<String> canvas() {
        DrawList out = new DrawList();
        HudEditorView.paint(editor, Themes.MODERN, out, new io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer());
        var painter = new io.github.maltenn.skyblockultimate.core.ui.RecordingPainter();
        out.replay(painter);
        return painter.calls;
    }

    private long guides() {
        String colour = String.format(java.util.Locale.ROOT, "#%08X",
                Themes.MODERN.color(io.github.maltenn.skyblockultimate.api.ui.ThemeTokens.GUIDE));
        return canvas().stream().filter(c -> c.startsWith("fill ") && c.endsWith(colour)).count();
    }

    @Test
    void theCanvasSaysWhereADraggedCardIsAndWhatItLinesUpWith() {
        editor.select(bits);
        assertTrue(canvas().stream().noneMatch(c -> c.startsWith("text ")), "no numbers at rest");
        editor.pointerDown(at(20, 105, Modifiers.ALT));
        editor.pointerMove(at(120, 155, Modifiers.ALT));
        assertTrue(canvas().stream().anyMatch(c -> c.startsWith("text 110, 150 ")), canvas().toString());
        assertEquals(0, guides(), "Alt moves freely");
        editor.pointerMove(at(21, 26));
        assertTrue(guides() > 0, "a line where it meets the other card");
        editor.pointerMove(at(120, 2, Modifiers.ALT));
        String tag = canvas().stream().filter(c -> c.startsWith("text 110, 0 ")).findFirst().orElseThrow();
        assertTrue(Float.parseFloat(tag.split(" ")[3].split(",")[1]) > 0, "at the top edge the numbers go below: " + tag);
        editor.pointerUp(at(120, 2, Modifiers.ALT));
        assertEquals(0, guides());
        assertTrue(canvas().stream().noneMatch(c -> c.startsWith("text ")));
    }

    @Test
    void theCanvasMarksWhereTheCardInHandCoversAnother() {
        editor.select(bits);
        editor.setSnapping(false);
        editor.nudge(0, -50);
        editor.select(purse);
        editor.nudge(20, 45); // purse 30,55 60 x 10 over bits 10,50 40 x 10
        String tint = String.format(java.util.Locale.ROOT, "#%08X", Themes.MODERN.color(
                io.github.maltenn.skyblockultimate.api.ui.ThemeTokens.WARNING) & 0xFFFFFF | 0x40000000);
        assertTrue(canvas().contains("fill 30,55 20x5 " + tint), canvas().toString());
        editor.select(timer);
        editor.clearHover();
        assertTrue(canvas().stream().noneMatch(c -> c.endsWith(tint)), "quiet unless one of the two is in hand");
    }

    @Test
    void resettingEverythingIsOneStepAndLeavesOtherPlacesAlone() {
        Id garden = Id.of("island.garden");
        Id addon = Id.of("addon.card");
        layout.put(null, addon, WidgetLayout.of(Placement.screen(Anchor.CENTER, 0, 0)));
        editor.select(purse, bits);
        editor.nudge(5, 5);
        editor.setScope(garden);
        editor.select(timer);
        editor.nudge(-5, 5);
        editor.setScope(null);
        editor.resetAll();
        assertEquals(Set.of(addon), layout.base().keySet(), "a card that is not installed now keeps its place");
        assertTrue(layout.at(garden, timer).isPresent());
        editor.undo();
        assertEquals(Set.of(purse, bits, addon), layout.base().keySet());
    }
}
