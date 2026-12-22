package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.List;
import org.junit.jupiter.api.Test;

class SpadeAdviceTest {
    private final SpadeAdvice advice = new SpadeAdvice();
    private final Vec3 feet = new Vec3(0, 72, 0);
    private final List<HubLandings.Landing> warps = HubLandings.usable("hub,castle,da,wizard_tower",
            LandingBook.decode(""));

    @Test
    void quietUntilACastBringsNothingNew() {
        assertFalse(advice.useful(true));
        advice.cast(feet, new Vec3(60, 72, 0), false);
        assertFalse(advice.useful(false));
        assertTrue(advice.useful(true));
        advice.cast(feet, new Vec3(60, 72, 0), true);
        assertTrue(advice.useful(false));
        advice.dug(false);
        assertFalse(advice.useful(true), "inside a chain the spade follows it from anywhere");
        advice.dug(true);
        assertFalse(advice.useful(true), "a finished chain starts over");
    }

    @Test
    void anotherCastFromTheSamePlaceIsNeverSuggested() {
        var marked = List.of(new Vec3(80, 72, 0));
        advice.cast(feet, marked.getFirst(), true);
        String place = advice.place(feet, marked, warps);
        assertNotNull(place);
        assertNotEquals(SpadeAdvice.HERE, place);
        var warp = warps.stream().filter(w -> w.id().equals(place)).findFirst().orElseThrow();
        assertTrue(warp.point().distanceTo(feet) > 40);
    }

    @Test
    void openGroundAroundYouBeatsAWarp() {
        advice.cast(new Vec3(-100, 72, -100), new Vec3(-60, 72, -100), false);
        assertEquals(SpadeAdvice.HERE, advice.place(feet, List.of(), List.of()));
        assertNull(advice.place(feet, List.of(new Vec3(20, 72, 0)), List.of()), "a marked burrow is nearer than anything new");
    }
}
