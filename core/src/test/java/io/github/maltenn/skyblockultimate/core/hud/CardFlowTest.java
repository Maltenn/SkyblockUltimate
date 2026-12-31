package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Cards nobody placed make room; cards the player placed never move (round 8). */
class CardFlowTest {
    private static final Rect SCREEN = new Rect(0, 0, 400, 100);
    private static final Id A = Id.of("a");
    private static final Id B = Id.of("b");
    private static final Id C = Id.of("c");
    private static final Id D = Id.of("d");

    private final Map<Id, Placement> placements = new LinkedHashMap<>();
    private final Map<Id, Size> sizes = new LinkedHashMap<>();

    private void card(Id id, float width, float height, Placement placement) {
        placements.put(id, placement);
        sizes.put(id, new Size(width, height));
    }

    private Map<Id, Rect> settle(Set<Id> free, Set<Id> loose) {
        Map<Id, Rect> rects = PlacementResolver.resolve(placements::get, sizes, Set.of(), SCREEN, Map.of());
        CardFlow.settle(rects, List.copyOf(sizes.keySet()), placements::get, free, loose, List.of(), SCREEN);
        return rects;
    }

    @Test
    void aFullScreenStillLeavesTheCrosshairFree() {
        Rect screen = new Rect(0, 0, 480, 270);
        Map<Id, Rect> rects = new java.util.HashMap<>(Map.of(A, new Rect(166, 148, 147, 24), B, new Rect(200, 100, 80, 30)));
        CardFlow.clearSight(rects, Set.of(A, B), screen);
        assertEquals(new Rect(166, 149, 147, 24), rects.get(A));
        assertEquals(new Rect(200, 91, 80, 30), rects.get(B));
        rects.put(A, new Rect(166, 148, 147, 24));
        CardFlow.clearSight(rects, Set.of(), screen);
        assertEquals(148, rects.get(A).y(), "a card the player put there stays");
    }

    @Test
    void aWideBannerStepsAsideForNews() {
        Rect screen = new Rect(0, 0, 455, 256);
        Rect news = new Rect(306, 8, 142, 44);
        Map<Id, Rect> rects = new java.util.HashMap<>(Map.of(A, new Rect(111, 24, 232, 80), B, news, C, new Rect(310, 8, 140, 60)));
        CardFlow.clearNews(rects, Set.of(A, C), Set.of(), B, screen);
        assertEquals(new Rect(70, 24, 232, 80), rects.get(A));
        assertEquals(new Rect(310, 56, 140, 60), rects.get(C), "too far to the side: below the news");
        rects.put(A, new Rect(111, 24, 232, 80));
        CardFlow.clearNews(rects, Set.of(), Set.of(), B, screen);
        assertEquals(111, rects.get(A).x(), "a card the player put there stays");
    }

    @Test
    void defaultsOnTheSameCornerStackAndLineUp() {
        card(A, 60, 20, Placement.screen(Anchor.TOP_LEFT, 4, 4));
        card(B, 50, 20, Placement.screen(Anchor.TOP_LEFT, 8, 8));
        Map<Id, Rect> r = settle(Set.of(A, B), Set.of());
        assertEquals(new Rect(4, 4, 60, 20), r.get(A));
        assertEquals(new Rect(4, 28, 50, 20), r.get(B));
    }

    @Test
    void rightHandCardsKeepTheirRightEdge() {
        card(A, 60, 20, Placement.screen(Anchor.TOP_RIGHT, -4, 4));
        card(B, 50, 20, Placement.screen(Anchor.TOP_RIGHT, -8, 8));
        Map<Id, Rect> r = settle(Set.of(A, B), Set.of());
        assertEquals(396, r.get(B).right());
        assertEquals(28, r.get(B).y());
    }

    @Test
    void aWiderCardUnderAnotherAtTheRightLinesUpOnTheRight() {
        card(A, 60, 20, Placement.screen(Anchor.TOP_RIGHT, -4, 4));
        card(B, 90, 20, Placement.below(A, 4));
        Map<Id, Rect> r = settle(Set.of(A, B), Set.of());
        assertEquals(new Rect(306, 28, 90, 20), r.get(B));
    }

    @Test
    void aHiddenCardInBetweenDoesNotChangeTheSide() {
        card(A, 60, 20, Placement.screen(Anchor.TOP_RIGHT, -4, 4));
        card(B, 0, 0, Placement.below(A, 4));
        card(C, 40, 20, Placement.below(B, 4));
        assertEquals(396, settle(Set.of(A, B, C), Set.of()).get(C).right());
    }

    @Test
    void aStackThatFitsNowhereInOnePieceIsPlacedCardByCard() {
        card(C, 400, 40, Placement.screen(Anchor.TOP_LEFT, 0, 0));
        card(A, 190, 40, Placement.screen(Anchor.TOP_LEFT, 4, 4));
        card(B, 190, 40, Placement.below(A, 4));
        Map<Id, Rect> r = settle(Set.of(A, B), Set.of());
        assertFalse(r.get(A).intersects(r.get(B)));
        assertFalse(r.get(A).intersects(r.get(C)));
        assertFalse(r.get(B).intersects(r.get(C)));
    }

    @Test
    void aPlacedCardStaysAndTheDefaultOneMakesRoomWhateverTheOrder() {
        card(A, 60, 20, Placement.screen(Anchor.TOP_LEFT, 4, 4));
        card(B, 60, 20, Placement.screen(Anchor.TOP_LEFT, 4, 10));
        Map<Id, Rect> r = settle(Set.of(A), Set.of());
        assertEquals(new Rect(4, 10, 60, 20), r.get(B));
        assertEquals(new Rect(4, 34, 60, 20), r.get(A));
        // Two placed cards may overlap: that is the player's choice.
        r = settle(Set.of(), Set.of());
        assertEquals(new Rect(4, 4, 60, 20), r.get(A));
    }

    @Test
    void twoCardsUnderTheSameOneTakeTurnsAndMoveWithIt() {
        card(D, 60, 10, Placement.screen(Anchor.TOP_LEFT, 4, 4));
        card(A, 60, 20, Placement.screen(Anchor.TOP_LEFT, 4, 4));
        card(B, 60, 10, Placement.below(A, 4));
        card(C, 60, 10, Placement.below(A, 4));
        Map<Id, Rect> r = settle(Set.of(A, B, C, D), Set.of());
        assertEquals(18, r.get(A).y());
        assertEquals(42, r.get(B).y());
        assertEquals(56, r.get(C).y());
    }

    @Test
    void aBigCardThatFindsNoGapIsSeatedBeforeTheSmallOnes() {
        card(A, 100, 60, Placement.screen(Anchor.TOP_LEFT, 150, 20));
        card(B, 300, 90, Placement.screen(Anchor.TOP_LEFT, 0, 0));
        Map<Id, Rect> r = settle(Set.of(A, B), Set.of());
        assertFalse(r.get(A).intersects(r.get(B)), r.toString());
        assertEquals(new Rect(0, 0, 300, 90), r.get(B));
    }

    @Test
    void cardsThatCannotAllFitStayWhereTheFirstTryPutThem() {
        card(A, 300, 90, Placement.screen(Anchor.TOP_LEFT, 0, 0));
        card(B, 300, 90, Placement.screen(Anchor.TOP_LEFT, 4, 4));
        Map<Id, Rect> r = settle(Set.of(A, B), Set.of());
        assertEquals(new Rect(0, 0, 300, 90), r.get(A));
        assertEquals(new Rect(4, 4, 300, 90), r.get(B));
    }

    @Test
    void aFullColumnContinuesInTheNextOne() {
        card(A, 60, 60, Placement.screen(Anchor.TOP_LEFT, 4, 4));
        card(B, 50, 50, Placement.screen(Anchor.TOP_LEFT, 4, 4));
        Map<Id, Rect> r = settle(Set.of(A, B), Set.of());
        assertEquals(new Rect(68, 4, 50, 50), r.get(B));
    }

    @Test
    void aCardUnderOneThatIsSwitchedOffStandsOnItsOwn() {
        card(A, 60, 20, Placement.below(Id.of("off"), 4));
        card(B, 60, 20, Placement.below(A, 4));
        Map<Id, Rect> r = settle(Set.of(A, B), Set.of());
        assertEquals(r.get(A).bottom() + 4, r.get(B).y());
    }

    @Test
    void aHiddenCardLeavesNoTraceInItsStack() {
        card(A, 60, 20, Placement.screen(Anchor.TOP_LEFT, 4, 4));
        card(B, 60, 20, Placement.below(A, 4));
        card(C, 80, 20, Placement.below(B, 4));
        Map<Id, Rect> r = PlacementResolver.resolve(placements::get, sizes, Set.of(B), SCREEN, Map.of());
        assertEquals(28, r.get(C).y(), "one gap, not two");
        CardFlow.settle(r, List.of(A, B, C), placements::get, Set.of(A, B, C), Set.of(), List.of(), SCREEN);
        assertEquals(28, r.get(C).y());
        assertEquals(Map.of(A, A, C, A), CardFlow.stackRoots(List.of(A, C), placements::get), "still one stack");
    }

    @Test
    void draggedCardsAndAlertsPushNobody() {
        card(A, 60, 20, Placement.screen(Anchor.TOP_LEFT, 4, 4));
        card(B, 60, 20, Placement.screen(Anchor.TOP_LEFT, 4, 4));
        Map<Id, Rect> r = settle(Set.of(B), Set.of(A));
        assertEquals(new Rect(4, 4, 60, 20), r.get(B));
    }

    @Test
    void onlyADefaultCardThatReachesTheBossBarMovesUnderIt() {
        Rect bar = new Rect(109, 3, 182, 14);
        card(A, 150, 20, Placement.screen(Anchor.TOP_LEFT, 4, 4));
        card(B, 60, 20, Placement.screen(Anchor.TOP_RIGHT, -4, 4));
        Map<Id, Rect> r = PlacementResolver.resolve(placements::get, sizes, Set.of(), SCREEN, Map.of());
        CardFlow.settle(r, List.of(A, B), placements::get, Set.of(A, B), Set.of(), List.of(bar), SCREEN);
        assertEquals(new Rect(4, 21, 150, 20), r.get(A));
        assertEquals(new Rect(336, 4, 60, 20), r.get(B));
        r = PlacementResolver.resolve(placements::get, sizes, Set.of(), SCREEN, Map.of());
        CardFlow.settle(r, List.of(A, B), placements::get, Set.of(B), Set.of(), List.of(bar), SCREEN);
        assertEquals(new Rect(4, 4, 150, 20), r.get(A), "placed by the player");
    }

    @Test
    void cardsLieOnAReservedPlaceBeforeTheyLieOnEachOther() {
        Rect chat = new Rect(0, 50, 250, 50);
        for (Id id : List.of(A, B, C)) {
            card(id, 120, 60, Placement.screen(Anchor.TOP_LEFT, 4, 4));
        }
        Map<Id, Rect> r = PlacementResolver.resolve(placements::get, sizes, Set.of(), SCREEN, Map.of());
        CardFlow.flow(r, List.of(A), placements::get, Set.of(A), Set.of(), Set.of(), List.of(), List.of(chat), id -> 0, SCREEN);
        assertFalse(r.get(A).intersects(chat));
        r = PlacementResolver.resolve(placements::get, sizes, Set.of(), SCREEN, Map.of());
        CardFlow.flow(r, List.of(A, B, C), placements::get, Set.of(A, B, C), Set.of(), Set.of(), List.of(), List.of(chat), id -> 0, SCREEN);
        assertFalse(r.get(A).intersects(r.get(B)) || r.get(B).intersects(r.get(C)) || r.get(A).intersects(r.get(C)), r.toString());
    }

    /** The level bar and the extra stats both start beside the hotbar's right end: reserved places do not freeze them there. */
    @Test
    void cardsDockedToTheBarsStillMakeRoomForEachOtherAndForPlacedOnes() {
        Rect bars = new Rect(60, 70, 80, 30);
        Map<VanillaElement, Rect> vanilla = Map.of(VanillaElement.HOTBAR, new Rect(60, 88, 80, 12),
                VanillaElement.EXPERIENCE_BAR, new Rect(60, 82, 80, 4));
        card(A, 40, 14, new Placement(new Placement.Target.Vanilla(VanillaElement.HOTBAR), Anchor.TOP_RIGHT, Anchor.BOTTOM_LEFT, 4, -4, 1));
        card(B, 40, 10, new Placement(new Placement.Target.Vanilla(VanillaElement.EXPERIENCE_BAR), Anchor.CENTER_RIGHT, Anchor.CENTER_LEFT, 6, 0, 1));
        Map<Id, Rect> r = PlacementResolver.resolve(placements::get, sizes, Set.of(), SCREEN, vanilla);
        Rect home = r.get(A);
        CardFlow.flow(r, List.of(A, B), placements::get, Set.of(A, B), Set.of(A, B), Set.of(), List.of(), List.of(bars), id -> 0, SCREEN);
        assertFalse(r.get(A).intersects(r.get(B)), r.toString());
        assertEquals(home, r.get(A), "the first one stays with the bars");

        // The player put B there: A, still at its default spot, makes room.
        r = PlacementResolver.resolve(placements::get, sizes, Set.of(), SCREEN, vanilla);
        Rect placed = r.get(B);
        CardFlow.flow(r, List.of(A, B), placements::get, Set.of(A), Set.of(A), Set.of(), List.of(), List.of(bars), id -> 0, SCREEN);
        assertFalse(r.get(A).intersects(r.get(B)), r.toString());
        assertEquals(placed, r.get(B));
    }

    @Test
    void aStackThatWouldHangOffTheScreenIsPlacedCardByCard() {
        card(A, 60, 40, Placement.screen(Anchor.TOP_LEFT, 4, 4));
        card(B, 60, 40, Placement.below(A, 4));
        card(C, 60, 40, Placement.below(B, 4));
        Map<Id, Rect> r = settle(Set.of(A, B, C), Set.of());
        var drawn = r.values().stream().map(rect -> PlacementResolver.clamp(rect, SCREEN)).toList();
        for (int i = 0; i < drawn.size(); i++) {
            for (int j = i + 1; j < drawn.size(); j++) {
                org.junit.jupiter.api.Assertions.assertFalse(drawn.get(i).intersects(drawn.get(j)), drawn.toString());
            }
        }
    }

    /** Every card of an activity on one screen, as in the editor: in no order do their columns fit. */
    @Test
    void aFullScreenOfCardsIsPackedWithoutOverlap() {
        for (int seed = 0; seed < 40; seed++) {
            placements.clear();
            sizes.clear();
            var random = new java.util.Random(seed);
            for (int i = 0; i < 20; i++) {
                Id id = Id.of("card" + i);
                boolean under = i > 0 && random.nextInt(3) > 0;
                card(id, 40 + random.nextInt(30), 10 + random.nextInt(15), under ? Placement.below(Id.of("card" + random.nextInt(i)), 4)
                        : Placement.screen(random.nextBoolean() ? Anchor.TOP_LEFT : Anchor.TOP_RIGHT, 0, 4));
            }
            Map<Id, Rect> r = settle(sizes.keySet(), Set.of());
            for (Id a : r.keySet()) {
                for (Id b : r.keySet()) {
                    assertFalse(!a.equals(b) && r.get(a).intersects(r.get(b)), seed + ": " + a + r.get(a) + " " + b + r.get(b));
                }
            }
        }
    }
}
