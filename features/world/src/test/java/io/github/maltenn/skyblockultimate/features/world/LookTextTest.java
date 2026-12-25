package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import java.util.List;
import org.junit.jupiter.api.Test;

class LookTextTest {
    @Test
    void everyKeyRoundTripsAndClamps() {
        var expected = new MarkerLook(0, 32, 12, 1024, false, 320, 5, "outline", false, "on", 2, 8, 3, "never");
        String text = "opacity=-2;fade_near=40 fade_far=12 max_distance=2000 beam=OFF beam_height=321 "
                + "beam_hide_near=5 box=OUTLINE labels=off distance_text=on label_size=3 label_far=1 "
                + "label_hide_near=3 through_walls=never";
        assertEquals(expected, LookText.apply(MarkerLook.KEEP, text));
        assertEquals(expected, LookText.apply(MarkerLook.KEEP, LookText.describe(expected)));
        assertEquals("", LookText.describe(MarkerLook.KEEP));
        assertEquals(100, LookText.apply(expected, "opacity=200").opacity());
    }

    @Test
    void skipsInvalidOrTruncatedTokens() {
        String bad = "oops=4 opacity=x beam=yes label_size=NaN box=filled";
        assertEquals(List.of("oops=4 (no such setting)", "opacity=x (it needs a number)",
                "beam=yes (it can be keep, off)", "label_size=NaN (it needs a number)"), LookText.problems(bad));
        assertEquals("filled", LookText.apply(MarkerLook.KEEP, bad).box());
        String text = "beam=off" + " ".repeat(183) + "opacity=10 box=filled";
        assertEquals("beam=off", LookText.describe(LookText.apply(MarkerLook.KEEP, text)));
        assertEquals(10, LookText.apply(MarkerLook.KEEP, text.substring(1)).opacity());
    }

    @Test
    void editsUseTableOrderAndPreserveExplicitDefaults() {
        String text = LookText.set("box=off;fade_near=1 opacity=70", "opacity", "100");
        assertEquals("opacity=100 fade_near=1 box=off", text);
        assertEquals("opacity=100 box=off", LookText.remove(text, "fade_near"));
    }

    @Test
    void labelsAndLinesRoundTrip() {
        var look = LookText.apply(MarkerLook.KEEP, "opacity=30 label_opacity=80 label_shadow=OFF line_width=20");
        assertEquals(new MarkerLook(30, 0, 0, 0, true, 0, 0, "keep", true, "keep", 1, 64, 0, "keep", 80, false, 8), look);
        assertEquals("opacity=30 label_opacity=80 label_shadow=off line_width=8.0", LookText.describe(look));
    }
}
