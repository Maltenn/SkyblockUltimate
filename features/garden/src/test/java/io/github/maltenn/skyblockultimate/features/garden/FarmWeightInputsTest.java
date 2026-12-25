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

    @Test void harvestsBeforeTheProfileIdAddToTheSavedCount() {
        var saved = new FarmWeightInputs();
        saved.gain("WHEAT", 5_000_000);
        saved.put("CARROT_ITEM", new FarmWeightInputs.Reading(700, FarmWeightInputs.State.KNOWN, 9, 0));
        var early = new FarmWeightInputs();
        early.gain("WHEAT", 40);
        early.gain("CARROT_ITEM", 5);
        early.put("CACTUS", new FarmWeightInputs.Reading(3, FarmWeightInputs.State.KNOWN, 10, 0));
        saved.merge(early);
        assertEquals(5_000_040, saved.get("WHEAT").value());
        assertEquals(705, saved.get("CARROT_ITEM").value());
        assertEquals(FarmWeightInputs.State.KNOWN, saved.get("CARROT_ITEM").state());
        assertEquals(3, saved.get("CACTUS").value());
    }
}
