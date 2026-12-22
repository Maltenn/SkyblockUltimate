package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
class FarmWeightInputsTest {
    @Test void independentSnapshots() {
        var a = new FarmWeightInputs();
        a.put("WHEAT", new FarmWeightInputs.Reading(30, FarmWeightInputs.State.APPROX, 2, 0));
        a.gain("WHEAT", 10);
        var b = FarmWeightInputs.decode(a.encode());
        assertEquals(a.encode(), b.encode());
        b.put("WHEAT", new FarmWeightInputs.Reading(41, FarmWeightInputs.State.KNOWN, 3, 0));
        assertEquals(0, b.get("WHEAT").pending());
        assertEquals(40, a.get("WHEAT").value());
        assertFalse(b.put("WHEAT", a.get("WHEAT")));
    }
}
