package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.board.BoardCards;
import io.github.maltenn.skyblockultimate.core.ui.board.BoardLook;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** One card under the scoreboard, whatever the player is doing ({@link CardPlaces}), and its look there ({@link BoardCards}). */
class ActivityPlaceTest {
    private static final Id GARDEN = Id.of("garden.hud");
    private static final Id SLAYER = Id.of("combat.slayer");
    private static final Id NOW = Id.of("test.now");
    private static final Rect BOARD = new Rect(280, 60, 112, 80);
    private final HudSpace space = new HudSpace(400, 300, 2, 1);
    private ValueRegistry values;
    private HudLayout layout;
    private HudRuntime hud;

    @BeforeEach
    void setUp() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        values = new ValueRegistry(thread);
        layout = new HudLayout();
        hud = new HudRuntime(values, layout, new FixedWidthMeasurer(), Themes.MODERN, (owner, during, error) -> {
            throw new AssertionError(owner + " " + during, error);
        }, thread);
        hud.setDock(new Dock.Widths(90, 120, 90));
        hud.setBoard(BOARD);
    }

    private void add(Id id, String word) {
        add(id, word, true);
    }

    private void add(Id id, String word, boolean shown) {
        var card = HudWidget.builder(id.value()).show(Show.ALWAYS)
                .placement(id.equals(NOW) ? Placement.below(CardPlaces.ACTIVITY, 4) : CardPlaces.ACTIVITY_START)
                .content(v -> v.get(ValueKey.of(id.value() + ".off", Boolean.class)).orElse(false) ? Element.EMPTY
                        : Ui.card(Ui.row(word, "1")));
        hud.add((shown ? card : card.hiddenByDefault()).build());
    }

    private void frame() {
        frame(new Seen());
    }

    private void frame(Painter out) {
        hud.frame(out, space, Map.of(VanillaElement.SIDEBAR, new Rect(280, 60, 120, 80)), null);
    }

    @Test
    void theMostImportantGroupHasThePlaceAndTheNowLineHangsUnderIt() {
        add(GARDEN, "Pests");
        add(SLAYER, "Boss");
        add(NOW, "Outbid");
        frame();
        var drawn = hud.drawnRects();
        assertEquals(Set.of(SLAYER, NOW), drawn.keySet());
        assertEquals(BOARD.bottom() + Dock.LINE, drawn.get(SLAYER).y());
        assertEquals(drawn.get(SLAYER).bottom() + Dock.LINE, drawn.get(NOW).y());
        assertEquals(1, hud.panels());
    }

    @Test
    void theNowLineStandsUnderTheScoreboardAloneWhenThereIsNothingToDo() {
        add(NOW, "Outbid");
        frame();
        assertEquals(BOARD.bottom() + Dock.LINE, hud.drawnRects().get(NOW).y());
        assertEquals(BOARD.right(), hud.drawnRects().get(NOW).right());
    }

    @Test
    void aMovedGroupAndACardThePlayerAddedKeepTheirOwnPlaces() {
        Id added = Id.of("fishing.tracker");
        add(GARDEN, "Pests");
        add(SLAYER, "Boss");
        add(added, "Bait", false);
        layout.put(null, GARDEN, WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 20, 20)));
        layout.put(null, added, hud.defaultLayout(added).withHidden(false));
        frame();
        var drawn = hud.drawnRects();
        assertEquals(Set.of(GARDEN, SLAYER, added), drawn.keySet());
        assertEquals(20, drawn.get(GARDEN).x());
        assertEquals(GARDEN, hud.place(GARDEN));
        assertEquals(CardPlaces.ACTIVITY, hud.place(SLAYER));
        layout.put(null, GARDEN, null);
        frame();
        assertFalse(hud.drawnRects().containsKey(GARDEN));
    }

    @Test
    void movingThePlaceMovesWhicheverCardIsThere() {
        add(GARDEN, "Pests");
        layout.put(null, CardPlaces.ACTIVITY, WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 30, 40)));
        frame();
        assertEquals(30, hud.drawnRects().get(GARDEN).x());
        add(SLAYER, "Boss");
        frame();
        assertEquals(30, hud.drawnRects().get(SLAYER).x());
        assertEquals(40, hud.drawnRects().get(SLAYER).y());
    }

    @Test
    void theDetailsKeyShowsEveryCardOfThePlace() {
        add(GARDEN, "Pests");
        add(SLAYER, "Boss");
        hud.setExpanded(true);
        frame();
        assertEquals(Set.of(GARDEN, SLAYER), hud.drawnRects().keySet());
        hud.setExpanded(false);
        frame();
        assertEquals(Set.of(SLAYER), hud.drawnRects().keySet());
    }

    @Test
    void cardsUnderTheScoreboardAreDrawnInItsLook() {
        add(GARDEN, "Pests");
        for (BoardLook look : BoardLook.values()) {
            hud.setBoardCards(new BoardCards(look, 0xFF60C060, true));
            frame();
            Seen seen = new Seen();
            frame(seen);
            boolean game = look == BoardLook.HYPIXEL;
            assertEquals(game, seen.texts.contains("Pests: "), look + " " + seen.texts);
            assertTrue(seen.styles.stream().allMatch(style -> style.game() == game), look.toString());
            assertEquals(game ? 0 : 1, seen.items, look + " has the card's picture once");
            assertEquals(look == BoardLook.RECEIPT || look == BoardLook.HEADER_RECEIPT, seen.dots > 3, look + " has dots");
            assertEquals(look == BoardLook.LEDGER, seen.tinted > 0, look + " has the island's edge");
            assertEquals(look != BoardLook.TILES, hud.boardGoesOn(), look + " is one piece with the scoreboard");
            assertEquals(BOARD.width(), hud.drawnRects().get(GARDEN).width(), look + " is as wide as the scoreboard");
        }
        hud.setBoardCards(null);
        frame();
        assertFalse(hud.boardGoesOn());
        Seen own = new Seen();
        frame();
        frame(own);
        assertTrue(own.texts.contains("Pests"));
        assertEquals(0, own.dots);
    }

    /** What a frame draws, in short. */
    private static final class Seen implements Painter {
        final List<String> texts = new ArrayList<>();
        final List<TextStyle> styles = new ArrayList<>();
        int items;
        int dots;
        int tinted;

        @Override
        public void fillRect(float x, float y, float width, float height, float radius, int argb) {
            dots += argb == 0x55FFFFFF ? 1 : 0;
            tinted += argb == 0xFF60C060 ? 1 : 0;
        }

        @Override
        public void strokeRect(float x, float y, float width, float height, float lineWidth, float radius, int argb) {
        }

        @Override
        public void text(String text, float x, float y, TextStyle style, int argb, TextShadow shadow) {
            texts.add(text);
            styles.add(style);
        }

        @Override
        public void item(String itemId, float x, float y, float size) {
            items++;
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
    }
}
