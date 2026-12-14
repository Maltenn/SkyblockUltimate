package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RoundedRectTest {
    private record Piece(float x, float y, float w, float h, float coverage) {
    }

    private static List<Piece> fill(float x, float y, float w, float h, float r) {
        List<Piece> out = new ArrayList<>();
        RoundedRect.fill(x, y, w, h, r, (px, py, pw, ph, c) -> out.add(new Piece(px, py, pw, ph, c)));
        return out;
    }

    private static List<Piece> stroke(float w, float h, float line, float r) {
        List<Piece> out = new ArrayList<>();
        RoundedRect.stroke(0, 0, w, h, line, r, (px, py, pw, ph, c) -> out.add(new Piece(px, py, pw, ph, c)));
        return out;
    }

    private static double coveredArea(List<Piece> pieces) {
        return pieces.stream().mapToDouble(p -> p.w * p.h * p.coverage).sum();
    }

    private static double roundedArea(double w, double h, double r) {
        return w * h - (4 - Math.PI) * r * r;
    }

    @Test
    void squareWhenRadiusIsTiny() {
        assertEquals(List.of(new Piece(1, 2, 30, 10, 1)), fill(1, 2, 30, 10, 0.2f));
    }

    @Test
    void fillCoversTheRoundedShape() {
        for (float r : new float[] {1, 2, 3, 4.5f, 8}) {
            List<Piece> pieces = fill(0, 0, 60, 20, r);
            assertEquals(roundedArea(60, 20, r), coveredArea(pieces), 0.06 * r * r + 0.5, "radius " + r);
        }
    }

    @Test
    void piecesStayInsideAndNeverOverlap() {
        List<Piece> pieces = fill(10, 5, 40, 16, 4);
        double raw = 0;
        for (Piece p : pieces) {
            assertTrue(p.x >= 10 - 1e-4 && p.y >= 5 - 1e-4, p.toString());
            assertTrue(p.x + p.w <= 50 + 1e-4 && p.y + p.h <= 21 + 1e-4, p.toString());
            assertTrue(p.coverage > 0 && p.coverage <= 1, p.toString());
            raw += p.w * p.h;
        }
        assertTrue(raw <= 40 * 16 + 1e-3, "overlap: " + raw);
    }

    @Test
    void cornersAreCutAndTheMiddleIsSolid() {
        List<Piece> pieces = fill(0, 0, 40, 16, 4);
        Piece firstRow = pieces.stream().filter(p -> p.y == 0 && p.coverage == 1).findFirst().orElseThrow();
        assertTrue(firstRow.x >= 2, "top row starts after the corner: " + firstRow);
        assertTrue(pieces.contains(new Piece(0, 4, 40, 8, 1)), pieces.toString());
    }

    @Test
    void radiusIsClampedToHalfTheShortSide() {
        assertEquals(5, RoundedRect.clampRadius(40, 10, 50));
        assertEquals(roundedArea(40, 10, 5), coveredArea(fill(0, 0, 40, 10, 50)), 2);
    }

    @Test
    void strokeCoversTheRingBetweenTwoRoundedShapes() {
        float r = 5;
        float t = 1;
        double ring = roundedArea(40, 20, r) - roundedArea(40 - 2 * t, 20 - 2 * t, r - t);
        assertEquals(ring, coveredArea(stroke(40, 20, t, r)), 3);
    }

    @Test
    void thickStrokeAndSquareStroke() {
        assertEquals(40 * 20 - 36 * 16, coveredArea(stroke(40, 20, 2, 0)), 1e-3);
        double ring = roundedArea(40, 20, 2) - (36 * 16);
        assertEquals(ring, coveredArea(stroke(40, 20, 2, 2)), 2.5);
    }

    @Test
    void insetFollowsTheCircle() {
        assertEquals(0, RoundedRect.inset(4, 4), 1e-6);
        assertEquals(4 - Math.sqrt(16 - 3.5 * 3.5), RoundedRect.inset(4, 0.5f), 1e-5);
    }
}
