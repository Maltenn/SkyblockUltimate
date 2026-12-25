package io.github.maltenn.skyblockultimate.core.keys;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class WarpHoldTest {
    private static final Optional<String> YETI = Optional.of("Yeti");
    private final WarpHold hold = new WarpHold();

    @Test void asksOnceAndTheSameCommandAgainGoes() {
        assertTrue(hold.stop("warp garden", YETI, 0));
        assertFalse(hold.stop("Warp garden", YETI, 4000));
        assertTrue(hold.stop("warp garden", YETI, 4100), "a new warp is a new question");
        assertTrue(hold.stop("warp garden", YETI, 4100 + WarpHold.CONFIRM_MILLIS + 1), "too late to be an answer");
        assertTrue(hold.stop("hub", YETI, 9200), "another place is another question");
        assertFalse(hold.stop("hub", YETI, 9300));
    }

    @Test void onlyWarpsAndOnlyWhileSomethingIsHeld() {
        assertFalse(hold.stop("warp garden", Optional.empty(), 0));
        for (String free : List.of("pets", "bz yeti", "wardrobe", "plottp 3", "p warp", "warps", "warp", "Travel ", "")) {
            assertFalse(hold.stop(free, YETI, 0), free);
        }
        for (String away : List.of("is", "island", "visit Apple", "l", "lobby", "play sb", "joininstance catacombs_floor_seven",
                "joinkuudra normal", "warpforge", "savethejerrys", "travel garden")) {
            assertTrue(hold.stop(away, YETI, 0), away);
        }
    }
}
