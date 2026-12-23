package io.github.maltenn.skyblockultimate.core.ui.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class SegmentedTest {
    private final UiContext ctx = new UiContext(new FixedWidthMeasurer(5, 9), Themes.MODERN, new AnimationClock(),
            new Clipboard.Memory());

    /** "None | Rare | Very rare | Crazy rare" beside a long label: the long names ran into each other. */
    @Test
    void whenItIsTightEachSegmentGetsWhatItsLabelNeeds() {
        List<String> chosen = new ArrayList<>();
        var strip = new Segmented("From", List.of("None", "Rare", "Very rare", "Crazy rare"), v -> v, "None", chosen::add);
        float wide = strip.measure(ctx, Constraints.UNBOUNDED).width();
        strip.setBounds(new Rect(10, 0, wide - 40, 16), ctx);
        assertTrue(strip.segment(0).width() < strip.segment(3).width());
        assertTrue(strip.segment(3).width() >= 50);
        assertEquals(wide - 30, strip.segment(3).right(), .01);
        strip.onPointerDown(new PointerEvent(strip.segment(2).x() + 1, 5, PointerEvent.LEFT, 0));
        assertEquals(List.of("Very rare"), chosen);

        strip.setBounds(new Rect(0, 0, wide, 16), ctx);
        assertEquals(wide / 4, strip.segment(1).x());
    }
}
