package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.hud.editor.Activities;
import io.github.maltenn.skyblockultimate.core.hud.editor.HudEditor;
import io.github.maltenn.skyblockultimate.core.hud.editor.HudEditorView;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.input.Modifiers;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The game's own HUD parts in the HUD editor (issue #1452): where they go, and that nothing goes anywhere by itself. */
class VanillaMovesTest {
    private static final int W = 480;
    private static final int H = 270;
    private static final Id HOTBAR = VanillaMoves.id(VanillaElement.HOTBAR);
    private static final Id XP = VanillaMoves.id(VanillaElement.EXPERIENCE_BAR);
    private static final Id BOARD = VanillaMoves.id(VanillaElement.SIDEBAR);
    private static final Id MINES = Id.of("island.mining_3");
    private static final Id HUB = Id.of("island.hub");
    /** A scoreboard and an action bar on screen, two rows of hearts under armour. */
    private static final VanillaLayout.State BUSY =
            new VanillaLayout.State(0, 12, 110, 320, 180, 1, 0, 0, 2, true, 240, 0, 0);

    private final FakeCatalog cards = new FakeCatalog();
    private final HudLayout layout = new HudLayout();
    private final List<Subscription> offers = new ArrayList<>();
    private VanillaMoves moves;
    private HudEditor editor;
    private VanillaLayout.State state = VanillaLayout.State.DEFAULT;

    @BeforeEach
    void setUp() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        moves = new VanillaMoves(thread);
        VanillaMoves.PARTS.forEach(part -> offers.add(moves.movable(part)));
        cards.add("purse", 60, 10, Placement.screen(Anchor.TOP_LEFT, 10, 10));
        open(W, H, 2);
    }

    private void open(int w, int h, float guiScale) {
        editor = new HudEditor(layout, moves.catalog(cards, () -> editor.space(), this::parts, () -> Themes.MODERN), id -> { });
        editor.setScreen(w, h, guiScale, VanillaLayout.compute(w, h, state));
    }

    private VanillaMoves.Parts parts(HudSpace space) {
        return VanillaMoves.Parts.of(VanillaLayout.compute(Math.round(space.guiWidth()), Math.round(space.guiHeight()), state));
    }

    private VanillaMoves.Moved at(int w, int h, float guiScale, Id context) {
        HudSpace space = HudSpace.of(w, h, guiScale, layout);
        return moves.resolve(layout, context, space, parts(space));
    }

    private VanillaMoves.Moved now() {
        return at(W, H, 2, null);
    }

    private static PointerEvent alt(float x, float y) {
        return new PointerEvent(x, y, PointerEvent.LEFT, Modifiers.ALT);
    }

    private static PointerEvent plain(float x, float y) {
        return new PointerEvent(x, y, PointerEvent.LEFT, Modifiers.NONE);
    }

    /** Drags without snapping, so the numbers are the pointer's. */
    private void drag(float x0, float y0, float x1, float y1) {
        editor.pointerDown(alt(x0, y0));
        editor.pointerMove(alt((x0 + x1) / 2, (y0 + y1) / 2));
        editor.pointerMove(alt(x1, y1));
        editor.pointerUp(alt(x1, y1));
    }

    /** The whole promise of the default: no row, no move, and the very places and reserved zone there were before. */
    @Test
    void withNoChoiceMadeNothingMoves() {
        for (VanillaLayout.State shown : List.of(VanillaLayout.State.DEFAULT, BUSY)) {
            state = shown;
            for (int[] screen : new int[][] {{320, 240}, {480, 270}, {854, 480}, {1920, 1080}}) {
                for (float guiScale : new float[] {1, 2, 3, 4}) {
                    for (float hudScale : new float[] {0.5f, 1, 1.3f, 2}) {
                        for (boolean constant : new boolean[] {false, true}) {
                            layout.setHudScale(hudScale);
                            layout.setConstantPixelSize(constant);
                            HudSpace space = HudSpace.of(screen[0], screen[1], guiScale, layout);
                            VanillaMoves.Parts parts = parts(space);
                            VanillaMoves.Moved moved = moves.resolve(layout, HUB, space, parts);
                            assertTrue(moved.moves().isEmpty());
                            assertSame(parts.places(), moved.places());
                            assertEquals(List.of(VanillaLayout.bottomZone(screen[0], screen[1])), moved.bottom());
                        }
                    }
                }
            }
        }
    }

    /** Switching a part on is no move yet: it is drawn where the game draws it until it is dragged, on every screen. */
    @Test
    void aPartSwitchedOnStaysWhereTheGameDrawsIt() {
        for (VanillaElement part : VanillaMoves.PARTS) {
            editor.toggleCard(VanillaMoves.id(part));
            assertFalse(editor.entry(VanillaMoves.id(part)).hidden());
        }
        for (VanillaLayout.State shown : List.of(VanillaLayout.State.DEFAULT, BUSY)) {
            state = shown;
            for (int[] screen : new int[][] {{320, 240}, {480, 270}, {854, 480}, {1920, 1080}}) {
                for (float guiScale : new float[] {1, 2, 3, 4}) {
                    for (float hudScale : new float[] {0.5f, 1, 1.3f, 2}) {
                        layout.setHudScale(hudScale);
                        VanillaMoves.Moved moved = at(screen[0], screen[1], guiScale, MINES);
                        assertTrue(moved.moves().isEmpty(), screen[0] + " x " + screen[1] + " at " + hudScale);
                        assertEquals(List.of(VanillaLayout.bottomZone(screen[0], screen[1])), moved.bottom());
                    }
                }
            }
        }
    }

    /** In the editor a part that was switched on lies exactly on the game's part, as large as it. */
    @Test
    void theEditorShowsAPartOnTheGamesOwn() {
        state = BUSY;
        for (float hudScale : new float[] {0.5f, 1, 2}) {
            layout.setHudScale(hudScale);
            open(W, H, 2);
            Map<VanillaElement, Rect> boxes = parts(editor.space()).boxes();
            for (VanillaElement part : VanillaMoves.PARTS) {
                Id id = VanillaMoves.id(part);
                if (editor.entry(id).hidden()) {
                    editor.toggleCard(id);
                }
                Rect shown = editor.rects().get(id);
                Rect box = editor.space().toLayout(boxes.get(part));
                assertEquals(box.x(), shown.x(), 0.01f, part + " at " + hudScale);
                assertEquals(box.y(), shown.y(), 0.01f, part + " at " + hudScale);
                assertEquals(box.width(), shown.width(), 0.01f);
                assertEquals(box.height(), shown.height(), 0.01f);
            }
        }
    }

    @Test
    void aDraggedPartIsDrawnWhereItWasDropped() {
        editor.toggleCard(HOTBAR);
        drag(240, 259, 240, 219);
        VanillaMoves.Move move = now().moves().get(VanillaElement.HOTBAR);
        assertEquals(new Rect(149, 248, 182, 22), move.from());
        assertEquals(new Rect(149, 208, 182, 22), move.to());
        assertEquals(1, move.scale());
        assertEquals(new Rect(149, 208, 182, 22), now().places().get(VanillaElement.HOTBAR));
        // The other parts stay, and cards keep out of what is left at the bottom and of the hotbar's new place.
        assertEquals(1, now().moves().size());
        assertEquals(List.of(new Rect(149, H - 76, 182, 52), new Rect(149, 208, 182, 22)), now().bottom());
        // Stored against the screen by the edge it is near, so it holds on a larger window.
        Placement stored = layout.base().get(HOTBAR).placement();
        assertEquals(Placement.Target.SCREEN, stored.target());
        assertEquals(Anchor.BOTTOM_CENTER, stored.at());
        VanillaMoves.Move wide = at(960, 540, 2, null).moves().get(VanillaElement.HOTBAR);
        assertEquals(480, wide.to().centerX(), 0.01f);
        assertEquals(540 - 40, wide.to().bottom(), 0.01f);
    }

    @Test
    void undoRedoHideAndResetPutItBack() {
        editor.toggleCard(HOTBAR);
        drag(240, 259, 300, 150);
        assertEquals(1, now().moves().size());
        editor.undo();
        assertTrue(now().moves().isEmpty());
        editor.redo();
        assertEquals(new Rect(209, 139, 182, 22), now().moves().get(VanillaElement.HOTBAR).to());
        // Hidden means back at the game's place, with the player's place kept for the next time.
        editor.select(HOTBAR);
        editor.toggleHidden();
        assertTrue(now().moves().isEmpty());
        editor.toggleHidden();
        assertEquals(new Rect(209, 139, 182, 22), now().moves().get(VanillaElement.HOTBAR).to());
        editor.resetSelected();
        assertTrue(now().moves().isEmpty());
        assertTrue(layout.base().isEmpty());
    }

    @Test
    void anIslandHasItsOwnPlace() {
        editor.toggleCard(HOTBAR);
        drag(240, 259, 240, 219);
        editor.setScope(MINES);
        editor.setCurrentContext(MINES);
        editor.select(HOTBAR);
        editor.nudge(0, -100);
        assertEquals(208, at(W, H, 2, HUB).moves().get(VanillaElement.HOTBAR).to().y());
        assertEquals(108, at(W, H, 2, MINES).moves().get(VanillaElement.HOTBAR).to().y());
        // Switched off on one island only.
        editor.toggleHidden();
        assertNull(at(W, H, 2, MINES).moves().get(VanillaElement.HOTBAR));
        assertNotNull(at(W, H, 2, HUB).moves().get(VanillaElement.HOTBAR));
        // Back to everywhere.
        editor.resetSelected();
        assertEquals(208, at(W, H, 2, MINES).moves().get(VanillaElement.HOTBAR).to().y());
    }

    @Test
    void scaledFromItsAnchorAndKeptOnScreen() {
        editor.toggleCard(HOTBAR);
        editor.select(HOTBAR);
        editor.setScale(2);
        // Never dragged, only made larger: it grows from the middle of the bottom edge, where the game anchors it.
        VanillaMoves.Move large = now().moves().get(VanillaElement.HOTBAR);
        assertEquals(2, large.scale());
        assertEquals(new Rect(240 - 182, H - 44, 364, 44), large.to());
        assertEquals(new Rect(240 - 182 + 2 * 20, H - 44, 2 * 20, 2 * 22), large.apply(new Rect(149 + 20, 248, 20, 22)));
        editor.setScale(0.5f);
        assertEquals(new Rect(240 - 45.5f, H - 11, 91, 11), now().moves().get(VanillaElement.HOTBAR).to());
        // A row that would put it off the screen: drawn at the edge, as a card would be.
        layout.put(null, HOTBAR, WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, -500, 9000)));
        assertEquals(new Rect(0, H - 22, 182, 22), now().moves().get(VanillaElement.HOTBAR).to());
    }

    /** A part never hangs on a card or on another part, whatever a file says: that would be a circle. */
    @Test
    void aForeignTargetCountsAsTheScreen() {
        Placement onScreen = new Placement(Placement.Target.SCREEN, Anchor.TOP_LEFT, Anchor.TOP_LEFT, 30, 40, 1);
        layout.put(null, HOTBAR, WidgetLayout.of(onScreen));
        Rect want = now().moves().get(VanillaElement.HOTBAR).to();
        assertEquals(new Rect(30, 40, 182, 22), want);
        for (Placement.Target target : List.of(new Placement.Target.Widget(Id.of("purse")),
                new Placement.Target.Vanilla(VanillaElement.HOTBAR), new Placement.Target.Vanilla(VanillaElement.SIDEBAR))) {
            layout.put(null, HOTBAR, WidgetLayout.of(new Placement(target, Anchor.TOP_LEFT, Anchor.TOP_LEFT, 30, 40, 1)));
            assertEquals(want, now().moves().get(VanillaElement.HOTBAR).to());
        }
    }

    /** The action bar's text comes and goes: it is moved by a box as wide as the hotbar, and its text goes along. */
    @Test
    void theActionBarMovesByASteadyBox() {
        state = BUSY;
        open(W, H, 2);
        Id bar = VanillaMoves.id(VanillaElement.ACTION_BAR);
        Rect text = VanillaLayout.compute(W, H, BUSY).get(VanillaElement.ACTION_BAR);
        assertEquals(240, text.width());
        assertEquals(new Rect(149, H - 72, 182, 9), parts(editor.space()).boxes().get(VanillaElement.ACTION_BAR));
        editor.toggleCard(bar);
        editor.select(bar);
        editor.nudge(50, -100);
        VanillaMoves.Moved moved = now();
        assertEquals(new Rect(199, H - 172, 182, 9), moved.moves().get(VanillaElement.ACTION_BAR).to());
        assertEquals(text.translate(50, -100), moved.places().get(VanillaElement.ACTION_BAR));
        // What is left at the bottom ends under the held item's name now.
        assertEquals(new Rect(149, H - 59, 182, 59), moved.bottom().getFirst());
    }

    /** 240 wide in a box of 182: at the side of the screen the words would be cut. */
    @Test
    void aWideActionBarStaysWholeAtTheSideOfTheScreen() {
        state = BUSY;
        open(W, H, 2);
        Id bar = VanillaMoves.id(VanillaElement.ACTION_BAR);
        for (Anchor side : List.of(Anchor.TOP_LEFT, Anchor.TOP_RIGHT)) {
            layout.put(null, bar, WidgetLayout.of(new Placement(Placement.Target.SCREEN, side, side, 0, 20, 1)));
            Rect text = now().places().get(VanillaElement.ACTION_BAR);
            assertEquals(side == Anchor.TOP_LEFT ? 0 : W - 240, text.x());
            assertEquals(240, text.width());
        }
    }

    /** One pixel more than the screen, and it jumped back to where most of its start is cut. */
    @Test
    void anActionBarWiderThanTheScreenStandsInItsMiddle() {
        state = BUSY;
        open(W, H, 2);
        Id bar = VanillaMoves.id(VanillaElement.ACTION_BAR);
        for (Anchor side : List.of(Anchor.TOP_LEFT, Anchor.TOP_RIGHT)) {
            layout.put(null, bar, WidgetLayout.of(new Placement(Placement.Target.SCREEN, side, side, 0, 20, 2.5f)));
            Rect text = now().places().get(VanillaElement.ACTION_BAR);
            assertEquals(600, text.width());
            assertEquals(W / 2f, text.centerX(), 1);
        }
    }

    @Test
    void partsSelectedTogetherMoveTogether() {
        editor.toggleCard(HOTBAR);
        editor.toggleCard(XP);
        editor.select(HOTBAR, XP);
        editor.nudge(-60, -30);
        Map<VanillaElement, VanillaMoves.Move> moved = now().moves();
        assertEquals(new Rect(89, 218, 182, 22), moved.get(VanillaElement.HOTBAR).to());
        assertEquals(new Rect(89, 211, 182, 5), moved.get(VanillaElement.EXPERIENCE_BAR).to());
    }

    /** With snapping on: the part's own element, which follows it, is nothing to snap to. */
    @Test
    void aDraggedPartNeverSnapsToItself() {
        editor.toggleCard(HOTBAR);
        // To a spot with nothing within reach, then three pixels on: the place it just had is within reach.
        editor.pointerDown(plain(240, 259));
        editor.pointerMove(plain(111, 89));
        editor.pointerMove(plain(114, 89));
        editor.pointerUp(plain(114, 89));
        assertEquals(new Rect(23, 78, 182, 22), now().moves().get(VanillaElement.HOTBAR).to());
        // Dropped on a card, it is still placed against the screen, exactly where it was dropped.
        assertEquals(Placement.Target.SCREEN, layout.base().get(HOTBAR).placement().target());
        drag(114, 89, 101, 24);
        assertEquals(Placement.Target.SCREEN, layout.base().get(HOTBAR).placement().target());
        assertEquals(new Rect(10, 13, 182, 22), now().moves().get(VanillaElement.HOTBAR).to());
        assertTrue(editor.overlaps().isEmpty(), "a part on a card is the player's choice, not a warning");
    }

    @Test
    void aCardSetAgainstAPartFollowsIt() {
        Id tool = cards.add("tool", 50, 10,
                new Placement(new Placement.Target.Vanilla(VanillaElement.HOTBAR), Anchor.TOP_LEFT, Anchor.BOTTOM_LEFT, 0, -30, 1));
        open(W, H, 2);
        assertEquals(new Rect(149, 208, 50, 10), editor.rects().get(tool));
        editor.toggleCard(HOTBAR);
        assertEquals(new Rect(149, 208, 50, 10), editor.rects().get(tool));
        // While the part is dragged, and after the drop.
        editor.pointerDown(alt(240, 259));
        editor.pointerMove(alt(260, 199));
        assertEquals(new Rect(169, 148, 50, 10), editor.rects().get(tool));
        editor.pointerUp(alt(260, 199));
        assertEquals(new Rect(169, 148, 50, 10), editor.rects().get(tool));
        // The HUD gets the same place for the element, so the card stands there in the game too.
        assertEquals(new Rect(169, 188, 182, 22), now().places().get(VanillaElement.HOTBAR));
        // A card is never set against the part's row, only against the game's element.
        assertFalse(editor.attachBelow(tool, HOTBAR));
        assertFalse(editor.attachBelow(HOTBAR, tool));
    }

    /** A card set against a part that is selected with it goes along once, not twice. */
    @Test
    void aCardSelectedWithItsPartMovesAsFarAsThePart() {
        Id tool = cards.add("tool", 50, 10,
                new Placement(new Placement.Target.Vanilla(VanillaElement.HOTBAR), Anchor.TOP_LEFT, Anchor.BOTTOM_LEFT, 0, -30, 1));
        open(W, H, 2);
        editor.toggleCard(HOTBAR);
        editor.select(tool, HOTBAR);
        editor.nudge(-60, -30);
        assertEquals(new Rect(89, 218, 182, 22), now().moves().get(VanillaElement.HOTBAR).to());
        assertEquals(new Rect(89, 178, 50, 10), editor.rects().get(tool));
        editor.pointerDown(alt(180, 229));
        editor.pointerMove(alt(200, 219));
        editor.pointerMove(alt(220, 209));
        editor.pointerUp(alt(220, 209));
        assertEquals(new Rect(129, 198, 182, 22), now().moves().get(VanillaElement.HOTBAR).to());
        assertEquals(new Rect(129, 158, 50, 10), editor.rects().get(tool));
        // With the part switched off again it stays, so the card moves by itself.
        editor.toggleCard(HOTBAR);
        Rect before = editor.rects().get(tool);
        editor.nudge(5, 5);
        assertEquals(before.translate(5, 5), editor.rects().get(tool));
    }

    /** A size alone keeps a part where the game has it: its foot stays, and what stands over it makes room. */
    @Test
    void aLargerHotbarPushesUpWhatStandsOnIt() {
        Map<VanillaElement, Rect> before = parts(HudSpace.of(W, H, 2, layout)).boxes();
        PartSizes.set(layout, HOTBAR, 1.5f);
        VanillaMoves.Moved moved = now();
        Rect hotbar = before.get(VanillaElement.HOTBAR);
        VanillaMoves.Move move = moved.moves().get(VanillaElement.HOTBAR);
        assertTrue(move.inPlace());
        assertEquals(hotbar.bottom(), move.to().bottom());
        assertEquals(hotbar.centerX(), move.to().centerX());
        assertEquals(hotbar.width() * 1.5f, move.to().width());
        for (VanillaElement over : List.of(VanillaElement.EXPERIENCE_BAR, VanillaElement.HEALTH_AND_FOOD)) {
            assertEquals(before.get(over).translate(0, -11), moved.moves().get(over).to(), over.name());
        }
        assertFalse(moved.moves().containsKey(VanillaElement.SIDEBAR));
        assertEquals(1, moved.bottom().size());
        PartSizes.set(layout, HOTBAR, 1);
        assertTrue(now().moves().isEmpty());
    }

    @Test
    void aLargerScoreboardGrowsToTheLeft() {
        state = BUSY;
        HudSpace space = HudSpace.of(W, H, 2, layout);
        PartSizes.set(layout, BOARD, 1.5f);
        Rect board = parts(space).boxes().get(VanillaElement.SIDEBAR);
        Rect to = moves.resolve(layout, null, space, parts(space).withSidebarMargin(8)).moves().get(VanillaElement.SIDEBAR).to();
        assertEquals(board.right() - 8, to.right() - 8 * 1.5f, 0.01f);
        assertEquals(board.height() * 1.5f, to.height(), 0.01f);
        assertTrue(to.y() >= 0 && to.bottom() <= H);
    }

    @Test
    void theScoreboardMovesLikeTheRest() {
        state = BUSY;
        open(W, H, 2);
        Rect board = VanillaLayout.compute(W, H, BUSY).get(VanillaElement.SIDEBAR);
        editor.toggleCard(BOARD);
        assertTrue(now().moves().isEmpty());
        drag(board.centerX(), board.centerY(), board.centerX() - 200, board.centerY() - 20);
        VanillaMoves.Moved moved = now();
        assertEquals(board.translate(-200, -20), moved.places().get(VanillaElement.SIDEBAR));
        // The bars at the bottom are all still there: their zone is what it always was.
        assertEquals(List.of(VanillaLayout.bottomZone(W, H)), moved.bottom());
        // Moved by another box than its place (our board without its step down under news): the place goes along.
        HudSpace space = HudSpace.of(W, H, 2, layout);
        VanillaMoves.Parts stepped = parts(space).withBox(VanillaElement.SIDEBAR, board.translate(0, -12));
        assertEquals(board.translate(-200, -8), moves.resolve(layout, null, space, stepped).places().get(VanillaElement.SIDEBAR));
        // Without a box (our board before it was drawn once) it stays.
        assertTrue(moves.resolve(layout, null, space, stepped.withBox(VanillaElement.SIDEBAR, null)).moves().isEmpty());
    }

    @Test
    void savedAndSharedWithTheLayout() {
        editor.toggleCard(HOTBAR);
        drag(240, 259, 100, 100);
        editor.setScope(MINES);
        editor.select(HOTBAR);
        editor.nudge(5, 5);
        HudLayout read = LayoutCodec.read(LayoutCodec.write(layout)).layout();
        HudSpace space = HudSpace.of(W, H, 2, read);
        assertEquals(now().moves(), moves.resolve(read, null, space, parts(space)).moves());
        assertEquals(at(W, H, 2, MINES).moves(), moves.resolve(read, MINES, space, parts(space)).moves());
    }

    /** A feature offers the parts: without it they are in no list and nothing moves, whatever the layout says. */
    @Test
    void onlyOfferedPartsAreThere() {
        editor.toggleCard(HOTBAR);
        drag(240, 259, 240, 219);
        assertEquals(VanillaMoves.PARTS.stream().map(VanillaMoves::id).toList(), editor.widgets().subList(0, 6));
        assertEquals(7, editor.widgets().size());
        assertEquals(Activities.GAME, Activities.of(HOTBAR));
        assertEquals(VanillaElement.HOTBAR, editor.catalog().moves(HOTBAR));
        assertEquals(VanillaMoves.FEATURE, editor.catalog().settingsLink(HOTBAR));
        // Drawn without an error: a hairline where the part is.
        DrawList out = new DrawList();
        HudEditorView.paint(editor, Themes.MODERN, out);
        assertFalse(out.isEmpty());

        int before = moves.revision();
        offers.forEach(Subscription::close);
        offers.forEach(Subscription::close); // closing twice takes nothing from another offer
        assertTrue(moves.revision() > before);
        assertTrue(moves.offered().isEmpty());
        assertEquals(cards.widgets(), editor.widgets());
        assertTrue(now().moves().isEmpty());
        // The row is kept for when the feature is back.
        assertTrue(layout.base().containsKey(HOTBAR));
        Subscription again = moves.movable(VanillaElement.HOTBAR);
        Subscription twice = moves.movable(VanillaElement.HOTBAR);
        assertEquals(208, now().moves().get(VanillaElement.HOTBAR).to().y());
        again.close();
        assertEquals(List.of(VanillaElement.HOTBAR), moves.offered());
        twice.close();
        assertTrue(moves.offered().isEmpty());
        // An element nobody can move is taken and ignored.
        moves.movable(VanillaElement.CHAT).close();
        assertNull(VanillaMoves.id(VanillaElement.CHAT));
        assertNull(VanillaMoves.part(Id.of("everyday.vanilla_hud.chat")));
        assertNull(VanillaMoves.part(Id.of("purse")));
    }
}
