package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.GuideLineInput.Target;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class GuideLineInputTest {
    private GuideLineInput.Request parse(String text) {
        return GuideLineInput.parse(text, Optional.of(new Vec3(10.9, 71.2, -5.1)),
                List.of(new Waypoint("Blue Vein", 1, 70, 2, -1)));
    }

    @Test
    void typed() {
        assertEquals(new Target(120, OptionalInt.empty(), -30, ""), parse("120 -30"));
        for (String text : List.of("120 70 -30", "120, 70, -30", "120,70,-30", "[120 70 -30]")) {
            assertEquals(new Target(120, OptionalInt.of(70), -30, ""), parse(text));
        }
        assertEquals(new Target(120, OptionalInt.of(70), -31, ""), parse("120.9 70 -30.2"));
        assertEquals(new Target(-1, OptionalInt.empty(), 0, "a long name"), parse("-0.5 0 a long name  "));
        assertEquals(new Target(1, OptionalInt.of(2), 3, "vein"), parse("1 2 3 vein"));
        assertEquals(new Target(1, OptionalInt.of(2), 3, ""), parse("1 2 3"));
        assertEquals(new Target(0, OptionalInt.of(0), 0, ""), parse("0 0 0"));
        assertEquals("abcdefghijklmnopqrstuvwx", ((Target) parse("1 2 3 abcdefghijklmnopqrstuvwxyz")).name());
    }

    @Test
    void relative() {
        assertEquals(new Target(10, OptionalInt.of(71), 4, ""), parse("~ ~ ~10"));
        assertEquals(new Target(15, OptionalInt.empty(), -9, ""), parse("~5 ~-3"));
        assertEquals(new Target(12, OptionalInt.of(70), -6, ""), parse("~+2 70 ~"));
        assertEquals(new GuideLineInput.Problem("Position unknown, try again"),
                GuideLineInput.parse("~ 5", Optional.empty(), List.of()));
    }

    @Test
    void sharesAndWaypoints() {
        assertEquals(new Target(-262, OptionalInt.of(58), 117, ""), parse("x: -262, y: 58, z: 117"));
        assertEquals(new Target(12, OptionalInt.of(70), -30, "Party > [MVP+] Alice: boss here"),
                parse("§9Party > §b[MVP+] Alice: §rboss here 12 70 -30"));
        assertEquals(new Target(1, OptionalInt.of(70), 2, "Blue Vein"), parse("BLUE vein"));
    }

    @Test
    void controlsAndLimits() {
        for (String text : List.of("off", "STOP", "clear")) assertEquals(new GuideLineInput.Off(), parse(text));
        assertEquals(new GuideLineInput.Status(), parse("  "));
        for (String text : List.of("abc", "120", "1e9 5", "NaN 5")) {
            assertInstanceOf(GuideLineInput.Problem.class, parse(text));
        }
        for (String text : List.of("120 400 5", "0 -65 0", "20000 5", "1 -10001", "-999999999999999 5",
                "9".repeat(500) + " 0")) assertEquals(new GuideLineInput.Problem("Those coordinates are outside the world"), parse(text));
        assertInstanceOf(Target.class, parse("-10000 -64 10000"));
        assertInstanceOf(Target.class, parse("0 319 0"));
    }
}
