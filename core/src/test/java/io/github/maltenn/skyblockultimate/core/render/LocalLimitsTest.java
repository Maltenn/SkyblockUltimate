package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Local;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Spot;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan.Kind;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan.Seen;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class LocalLimitsTest {
    private static final Box ROOM = new Box(new Vec3(0, 60, 0), new Vec3(10, 70, 10));

    private static Seen player(int id, String name, boolean real, double x, double y) {
        return new Seen(id, Kind.PLAYER, false, name, true, false, real, 3, x, 5, List.of(), y);
    }

    @Test
    void onlyOtherRealPlayersInTheRoomGo() {
        var seen = List.of(player(1, "Stranger", true, 5, 65), player(2, "Friend", true, 5, 65),
                player(3, "Stranger2", true, 11, 65), player(4, "Above", true, 5, 71),
                player(5, "Shopkeeper", false, 5, 65));
        assertEquals(Set.of(1), RenderPlan.hidden(seen, Limits.of(Local.players(ROOM, Set.of("FRIEND")))));
        assertEquals(Set.of(), RenderPlan.hidden(seen, Limits.of(Local.NONE)));
    }

    @Test
    void rulesAddUpAndAKeptPlayerStays() {
        var far = new Box(new Vec3(90, 60, 0), new Vec3(99, 70, 10));
        var a = Limits.of(Local.players(ROOM, Set.of("Friend")));
        var b = Limits.of(Local.players(far, Set.of()));
        assertEquals(a, RenderLimitRegistry.strictest(a, Limits.NONE));
        assertEquals(a, RenderLimitRegistry.strictest(Limits.NONE, a));
        var both = RenderLimitRegistry.strictest(a, b).local();
        assertEquals(Set.of(ROOM, far), both.players());
        assertEquals(Set.of("friend"), both.keepPlayers());
        var spot = new Spot(new Vec3(0, 0, 0), 2, Set.of());
        both = RenderLimitRegistry.strictest(Limits.of(Local.particles(Set.of(spot))),
                Limits.of(Local.titles(Set.of("Move!")))).local();
        assertEquals(Set.of(spot), both.particles());
        assertEquals(Set.of("Move!"), both.titles());
    }

    @Test
    void particlesNearASpot() {
        Spot[] spots = {new Spot(new Vec3(0, 64, 0), 2, Set.of()), new Spot(new Vec3(20, 64, 0), 5, Set.of("a:b"))};
        assertTrue(RenderPlan.nearSpot(spots, "x:y", 1, 65, 0));
        assertFalse(RenderPlan.nearSpot(spots, "x:y", 2, 65, 0));
        assertTrue(RenderPlan.nearSpot(spots, "a:b", 24, 64, 0));
        assertFalse(RenderPlan.nearSpot(spots, "x:y", 20, 64, 0));
        assertThrows(IllegalArgumentException.class, () -> new Spot(new Vec3(0, 0, 0), 33, Set.of()));
        assertThrows(IllegalArgumentException.class, () -> new Spot(new Vec3(0, 0, 0), Double.NaN, Set.of()));
    }

    @Test
    void onlyTheNarrowRimIsCovered() {
        Vec3 centre = new Vec3(10, 64, 0);
        Spot[] spots = {new Spot(centre, .35, Set.of("portal"), 5)};
        assertTrue(RenderPlan.nearSpot(spots, "portal", 13, 64, 4));
        assertFalse(RenderPlan.nearSpot(spots, "portal", 10, 64, 0));
        assertFalse(RenderPlan.nearSpot(spots, "portal", 15.4, 64, 0));
        assertFalse(RenderPlan.nearSpot(spots, "portal", 15, 64.5, 0));
        assertFalse(RenderPlan.nearSpot(spots, "splash", 15, 64, 0));
        assertThrows(IllegalArgumentException.class, () -> new Spot(centre, .35, Set.of(), Double.NaN));
    }

    @Test
    void aTitleGoesOnlyWhenNothingElseIsWithIt() {
        var shown = List.of(Pattern.compile("(Move|Jump)!"), Pattern.compile("Keep it up!"));
        assertTrue(RenderPlan.hidesTitle(shown, "Move!", ""));
        assertTrue(RenderPlan.hidesTitle(shown, " ", "Jump!"));
        assertTrue(RenderPlan.hidesTitle(shown, "Keep it up!", "Jump!"));
        assertFalse(RenderPlan.hidesTitle(shown, "Move!", "Server restarts"));
        assertFalse(RenderPlan.hidesTitle(shown, "Move! now", ""));
        assertFalse(RenderPlan.hidesTitle(shown, "", ""));
        assertFalse(RenderPlan.hidesTitle(List.of(), "Move!", ""));
    }

    @Test
    void aSlideStartsFastAndEndsExactly() {
        var from = Box.block(0, 64, 0);
        var to = Box.block(8, 64, 0);
        var slide = new Shape.Slide(from, to, 1000, 400, -1, false);
        assertEquals(from, slide.at(500));
        assertEquals(from, slide.at(1000));
        assertEquals(7, slide.at(1200).min().x(), 1e-9);
        assertEquals(to, slide.at(1400));
        assertThrows(IllegalArgumentException.class, () -> new Shape.Slide(from, to, 0, 0, -1, false));
    }
}
