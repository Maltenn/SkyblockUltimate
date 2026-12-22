package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.CrateSpot.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class CratePriorityTest {
    @Test
    void everyRouteAndVariant() {
        row(SHOP, "CCPP", "CCPP");
        row(TRIANGLE, "OCCP", "OCSP");
        row(EQUALS, "CCOP", "SCOP");
        row(SLASH, "PCCO", "PCSO");
        row(SQUARE, "SCSC", "SCSC");
        row(X_CANNON, "SPSP", "SPSP");
        row(X, "COCP", "COSP");
        assertTrue(CratePriority.advice(null, SHOP, false).isEmpty());
        assertTrue(CratePriority.advice(SQUARE, SHOP, false).isEmpty());
    }

    private void row(CrateSpot missing, String normal, String advanced) {
        for (boolean mode : List.of(false, true)) {
            int column = 0;
            for (var pre : List.of(TRIANGLE, X, EQUALS, SLASH)) {
                String expected = switch ((mode ? advanced : normal).charAt(column++)) {
                    case 'C' -> "Go X Cannon";
                    case 'S' -> "Go Shop";
                    case 'P' -> "Square → place on " + missing.label;
                    case 'O' -> mode ? "Square and X Cannon, then Shop" : "Square first, then Shop";
                    default -> throw new AssertionError();
                };
                assertEquals(expected, CratePriority.advice(pre, missing, mode).orElseThrow().text(),
                        pre + " missing " + missing);
            }
        }
    }
}
