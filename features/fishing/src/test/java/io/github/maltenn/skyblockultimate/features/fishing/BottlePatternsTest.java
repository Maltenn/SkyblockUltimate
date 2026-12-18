package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class BottlePatternsTest {
    @Test
    void captures() {
        check("Charge: 18,500/50,000", "18,500", "50,000", null);
        check("Charge: 18,500 / 50,000", "18,500", "50,000", null);
        check("Charge: 0/50,000", "0", "50,000", null);
        check("Thunder Charge: 12.5k/50k", "12.5k", "50k", null);
        check("Charge: 18,500/50,000 (37%)", "18,500", "50,000", "37");
        check("Storm Charge: 42 (4.2%)", "42", null, "4.2");
        check("Hurricane Charge: 1M", "1M", null, null);
    }

    private void check(String line, String current, String max, String percent) {
        var match = BottlePatterns.CHARGE.compiled().matcher(line);
        assertTrue(match.matches());
        assertEquals(current, match.group("current"));
        assertEquals(max, match.group("max"));
        assertEquals(percent, match.group("percent"));
    }

    @Test
    void unrelatedCharges() {
        for (String line : List.of("Charges: 2/3", "Chisel Charges Remaining: 3",
                "Next Charge: 7h59m58s", "Ability: Thunderstorm")) {
            assertFalse(BottlePatterns.CHARGE.compiled().matcher(line).matches(), line);
        }
    }
}
