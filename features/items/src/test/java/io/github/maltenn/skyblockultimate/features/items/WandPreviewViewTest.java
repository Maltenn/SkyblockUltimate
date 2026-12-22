package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class WandPreviewViewTest {
    private static final Vec3 CELL = new Vec3(1, 2, 3);
    private static final Vec3 TARGET = CELL.add(0, -1, 0);
    private static final FacePlane TWO = new FacePlane("stone", TARGET, "up",
            List.of(CELL, CELL.add(1, 0, 0)), false);

    private static Shape.Label label(String text) {
        return new Shape.Label(CELL.add(.5, .5, .5), text, 0xFFFFFFFF, false, false);
    }

    @Test
    void filledInsetDepthTestedBoxesAndLabel() {
        var shapes = WandPreviewView.draw(TWO, true, true, 35);
        assertEquals(3, shapes.size());
        for (int i = 0; i < 2; i++) {
            var p = TWO.cells().get(i);
            assertEquals(new Shape.Outline(new Box(p, p.add(1, 1, 1)).grow(-.04),
                    0x59739DFF, true, false), shapes.get(i));
        }
        assertEquals(label("2 blocks"), shapes.getLast());
    }

    @Test
    void independentSwitchesAndOpacity() {
        var one = new FacePlane("stone", TARGET, "up", List.of(CELL), false);
        assertEquals(List.of(label("1 block")), WandPreviewView.draw(one, false, true, 35));
        var boxes = WandPreviewView.draw(one, true, false, 80);
        assertEquals(1, boxes.size());
        assertEquals(0xCC739DFF, assertInstanceOf(Shape.Outline.class, boxes.getFirst()).argb());
        assertTrue(WandPreviewView.draw(one, false, false, 35).isEmpty());
    }

    @Test
    void partialOnlyShowsLimit() {
        var partial = new FacePlane("stone", TARGET, "up", TWO.cells(), true);
        assertEquals(List.of(label("241+ blocks")), WandPreviewView.draw(partial, true, true, 35));
        assertTrue(WandPreviewView.draw(partial, true, false, 35).isEmpty());
    }
}
