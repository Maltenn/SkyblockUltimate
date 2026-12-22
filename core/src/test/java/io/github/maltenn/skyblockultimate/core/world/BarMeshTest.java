package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class BarMeshTest {
    private record Rect(double l, double b, double r, double t, int argb) {}

    private static List<Rect> build(double fill, boolean marked, Theme theme) {
        var out = new ArrayList<Rect>();
        BarMesh.build(fill, 0xFF55FF55, marked, theme, (l, b, r, t, c) -> out.add(new Rect(l, b, r, t, c)));
        return out;
    }

    @Test
    void theRectanglesFillTheBarExactlyOnce() {
        for (Theme theme : List.of(Themes.MODERN, Themes.LITE)) {
            for (double fill : new double[]{0, 0.001, 0.4, 1}) {
                double area = 0;
                for (var r : build(fill, false, theme)) {
                    assertTrue(r.r > r.l && r.t > r.b, r.toString());
                    area += (r.r - r.l) * (r.t - r.b);
                }
                assertEquals(BarMesh.WIDTH * BarMesh.HEIGHT, area, 1e-9);
            }
        }
    }

    @Test
    void aLittleHealthStaysVisibleAndTheTargetIsOutlined() {
        assertEquals(5, build(0, false, Themes.MODERN).size());
        assertEquals(8, build(0.001, false, Themes.MODERN).size());
        assertTrue(build(0.5, true, Themes.MODERN).getFirst().argb != build(0.5, false, Themes.MODERN).getFirst().argb);
    }

    @Test
    void farBarsKeepTheirSizeOnScreenUpToALimit() {
        assertEquals(1, BarMesh.scale(false, 3));
        assertEquals(2, BarMesh.scale(false, 18));
        assertEquals(3, BarMesh.scale(false, 90));
        assertTrue(BarMesh.scale(true, 3) > 1);
    }
}
