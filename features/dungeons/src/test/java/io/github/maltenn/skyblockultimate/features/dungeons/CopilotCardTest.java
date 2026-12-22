package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.ui.Element;

class CopilotCardTest {
    @Test void quiet() {
        assertEquals(Element.EMPTY, CopilotCard.render(null));
    }

    @Test void optionalParts() {
        var fixture = new CopilotRulesTest();
        fixture.data.put(DoorKeys.KEY_STEP, "open_blood_door");
        fixture.data.put(DoorKeys.NEAREST_DOOR, "blood");
        assertEquals("Open the Blood door", fixture.line());
        fixture.data.put(DoorKeys.NEAREST_DOOR_DISTANCE, 0.0);
        assertEquals("Open the Blood door", fixture.line());
        fixture.data.put(DungeonCard.STAGE, "done");
        fixture.data.put(ChestProfit.BEST, "Gold");
        assertEquals("Open the Gold chest", fixture.line());
        fixture.data.put(ChestProfit.BEST_PROFIT, 0L);
        assertEquals("Open the Gold chest", fixture.line());
    }
}
