package io.github.maltenn.skyblockultimate.core.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PlacementTest {
    private static final Rect SCREEN = new Rect(0, 0, 400, 300);
    private static final Id A = Id.of("a");
    private static final Id B = Id.of("b");
    private static final Id C = Id.of("c");

    private static Map<Id, Rect> resolve(Map<Id, Placement> p, Map<Id, Size> sizes, Set<Id> hidden) {
        return PlacementResolver.resolve(p::get, sizes, hidden, SCREEN, Map.of(VanillaElement.HOTBAR, new Rect(109, 278, 182, 22)));
    }

    @Test
    void anchorsAndOffsetsPlaceOnAnyScreen() {
        Placement right = Placement.screen(Anchor.TOP_RIGHT, -4, 4);
        assertEquals(new Rect(346, 4, 50, 10), PlacementResolver.place(right, new Size(50, 10), SCREEN));
        Rect wide = new Rect(0, 0, 800, 300);
        assertEquals(new Rect(746, 4, 50, 10), PlacementResolver.place(right, new Size(50, 10), wide));
        Placement scaled = right.withScale(2);
        assertEquals(new Rect(296, 4, 100, 20), PlacementResolver.place(scaled, new Size(50, 10), SCREEN));
        Placement centred = new Placement(Placement.Target.SCREEN, Anchor.CENTER, Anchor.CENTER, 0, 0, 1);
        assertEquals(new Rect(175, 145, 50, 10), PlacementResolver.place(centred, new Size(50, 10), SCREEN));
    }

    @Test
    void offsetForIsTheInverseOfPlace() {
        Placement p = new Placement(Placement.Target.SCREEN, Anchor.BOTTOM_RIGHT, Anchor.CENTER, 3, 7, 1.5f);
        Rect desired = new Rect(120, 80, 30, 15);
        Placement solved = PlacementResolver.offsetFor(p, desired, SCREEN);
        assertEquals(desired, PlacementResolver.place(solved, new Size(20, 10), SCREEN));
    }

    @Test
    void stacksFollowTheirParentAndCloseTheGapWhenItHides() {
        Map<Id, Placement> p = new HashMap<>();
        p.put(A, Placement.screen(Anchor.TOP_LEFT, 5, 5));
        p.put(B, Placement.below(A, 2));
        p.put(C, Placement.below(B, 2));
        Map<Id, Size> sizes = Map.of(A, new Size(40, 10), B, new Size(30, 10), C, new Size(20, 10));
        Map<Id, Rect> r = resolve(p, sizes, Set.of());
        assertEquals(new Rect(5, 17, 30, 10), r.get(B));
        assertEquals(new Rect(5, 29, 20, 10), r.get(C));

        Map<Id, Rect> hidden = resolve(p, sizes, Set.of(B));
        assertEquals(new Rect(5, 15, 0, 0), hidden.get(B));
        assertEquals(new Rect(5, 17, 20, 10), hidden.get(C), "one even gap, as between shown cards");
    }

    @Test
    void cyclesAndMissingTargetsFallBackToTheScreen() {
        Map<Id, Placement> p = new HashMap<>();
        p.put(A, new Placement(new Placement.Target.Widget(B), Anchor.TOP_LEFT, Anchor.TOP_LEFT, 1, 1, 1));
        p.put(B, new Placement(new Placement.Target.Widget(A), Anchor.TOP_LEFT, Anchor.TOP_LEFT, 1, 1, 1));
        p.put(C, new Placement(new Placement.Target.Widget(Id.of("gone")), Anchor.TOP_LEFT, Anchor.TOP_LEFT, 7, 7, 1));
        Map<Id, Size> sizes = Map.of(A, new Size(10, 10), B, new Size(10, 10), C, new Size(10, 10));
        Map<Id, Rect> r = resolve(p, sizes, Set.of());
        assertEquals(3, r.size());
        assertEquals(new Rect(7, 7, 10, 10), r.get(C));
    }

    @Test
    void widgetsCanSitOnVanillaElements() {
        Placement aboveHotbar = new Placement(new Placement.Target.Vanilla(VanillaElement.HOTBAR),
                Anchor.TOP_CENTER, Anchor.BOTTOM_CENTER, 0, -2, 1);
        Map<Id, Rect> r = resolve(Map.of(A, aboveHotbar), Map.of(A, new Size(60, 9)), Set.of());
        assertEquals(new Rect(170, 267, 60, 9), r.get(A));
    }

    @Test
    void clampKeepsWidgetsOnScreenWithoutChangingThePlacement() {
        assertEquals(new Rect(350, 0, 50, 10), PlacementResolver.clamp(new Rect(380, -5, 50, 10), SCREEN));
        assertEquals(new Rect(0, 0, 500, 10), PlacementResolver.clamp(new Rect(20, 0, 500, 10), SCREEN));
    }

    @Test
    void autoAnchorPicksTheNearestThirdAndKeepsThePosition() {
        Rect atRight = new Rect(350, 140, 40, 10);
        Placement p = AutoAnchor.placementFor(atRight, SCREEN, 1);
        assertEquals(Anchor.CENTER_RIGHT, p.at());
        assertEquals(atRight, PlacementResolver.place(p, new Size(40, 10), SCREEN));
        assertEquals(Anchor.TOP_LEFT, AutoAnchor.nearest(new Rect(10, 10, 5, 5), SCREEN));
        assertEquals(Anchor.BOTTOM_CENTER, AutoAnchor.nearest(new Rect(180, 280, 40, 10), SCREEN));
    }

    @Test
    void snapperMatchesEdgesAndCentresAndOffersAttachment() {
        Snapper.Candidate screen = new Snapper.Candidate(Placement.Target.SCREEN, SCREEN);
        Snapper.Candidate other = new Snapper.Candidate(new Placement.Target.Widget(A), new Rect(100, 100, 50, 20));
        // Just below the other widget, left edges 2 px apart: docks under it.
        Snapper.Result r = Snapper.snap(new Rect(102, 121, 30, 10), List.of(screen, other), 4);
        assertEquals(-2, r.dx());
        assertEquals(-1, r.dy());
        assertEquals(2, r.guides().size());
        Placement attach = r.attachment(1);
        assertNotNull(attach);
        assertEquals(new Placement.Target.Widget(A), attach.target());
        assertEquals(Anchor.BOTTOM_LEFT, attach.at());
        assertEquals(Anchor.TOP_LEFT, attach.self());

        // Near the screen edge only: snaps but does not attach.
        Snapper.Result edge = Snapper.snap(new Rect(2, 200, 30, 10), List.of(screen, other), 4);
        assertEquals(-2, edge.dx());
        assertNull(edge.y());
        assertNull(edge.attachment(1));

        Snapper.Result none = Snapper.snap(new Rect(250, 200, 30, 10), List.of(screen, other), 4);
        assertEquals(0, none.dx());
        assertEquals(0, none.guides().size());
    }
}
