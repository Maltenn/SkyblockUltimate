package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class SpadeAdviceTest {
    private final SpadeAdvice advice = new SpadeAdvice(() -> HubTerrain.NONE);
    private final Vec3 feet = new Vec3(0, 72, 0);
    private final List<HubLandings.Landing> warps = HubLandings.usable("hub,castle,da,wizard_tower",
            LandingBook.decode(""));

    @Test
    void quietUntilACastBringsNothingNew() {
        assertFalse(advice.useful(true));
        advice.cast(feet, new Vec3(60, 72, 0), false, true);
        assertFalse(advice.useful(false));
        assertTrue(advice.useful(true));
        advice.cast(feet, new Vec3(60, 72, 0), true, true);
        assertTrue(advice.useful(false));
        advice.dug(false);
        assertFalse(advice.useful(true), "inside a chain the spade follows it from anywhere");
        advice.dug(true);
        assertFalse(advice.useful(true), "a finished chain starts over");
    }

    @Test
    void anotherCastFromTheSamePlaceIsNeverSuggested() {
        var marked = List.of(new Vec3(80, 72, 0));
        advice.cast(feet, marked.getFirst(), true, true);
        String place = advice.place(feet, marked, warps);
        assertNotNull(place);
        assertNotEquals(SpadeAdvice.HERE, place);
        var warp = warps.stream().filter(w -> w.id().equals(place)).findFirst().orElseThrow();
        assertTrue(warp.point().distanceTo(feet) > 40);
    }

    @Test
    void openGroundAroundYouBeatsAWarp() {
        advice.cast(new Vec3(-100, 72, -100), new Vec3(-60, 72, -100), false, true);
        assertEquals(SpadeAdvice.HERE, advice.place(feet, List.of(), List.of()));
        assertNull(advice.place(feet, List.of(new Vec3(20, 72, 0)), List.of()), "a marked burrow is nearer than anything new");
    }

    @Test
    void groundWithMoreBurrowsIsWorthMore() {
        // Two warps with as much land around them, one of it with hardly any burrows.
        var hub = new SpadeAdvice(HubTerrain::hub);
        assertTrue(HubTerrain.hub().cells().size() > 100);
        Vec3 away = new Vec3(0, 72, 1000);
        assertEquals(SpadeAdvice.HERE, hub.place(away, List.of(), warps), "with nothing known any place finds one");
        String best = hub.place(away, List.of(away), warps);
        double most = 0;
        String expected = null;
        for (var warp : warps) {
            double sum = HubTerrain.hub().cells().stream().filter(c -> c.middle().distanceTo(warp.point()) <= 85)
                    .mapToInt(HubTerrain.Cell::weight).sum();
            if (sum > most) {
                most = sum;
                expected = warp.id();
            }
        }
        assertEquals(expected, best);
        // A cast there that reached far rules that ground out.
        Vec3 at = warps.stream().filter(w -> w.id().equals(best)).findFirst().orElseThrow().point();
        hub.cast(at, at.add(100, 0, 0), false, true);
        assertNotEquals(best, hub.place(away, List.of(away), warps));
    }

    @Test
    void collectsUntilFourCastsInARowBringNothingNew() {
        assertTrue(advice.collects());
        advice.cast(feet, new Vec3(60, 72, 0), false, true);
        for (int i = 0; i < 3; i++) advice.cast(feet, new Vec3(60, 72, 0), true, true);
        // Later points of one cast count once.
        advice.cast(feet, new Vec3(61, 72, 0), true, false);
        assertTrue(advice.collects());
        advice.cast(feet, new Vec3(60, 72, 0), true, true);
        assertFalse(advice.collects());
        advice.dug(true);
        assertTrue(advice.collects(), "a new chain began somewhere");
        advice.dug(false);
        assertFalse(advice.collects(), "the spade follows the chain now");
    }
}
