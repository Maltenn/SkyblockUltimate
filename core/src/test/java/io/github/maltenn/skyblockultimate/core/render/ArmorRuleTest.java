package io.github.maltenn.skyblockultimate.core.render;

import static io.github.maltenn.skyblockultimate.core.render.ArmorRule.mask;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Armor;
import org.junit.jupiter.api.Test;

class ArmorRuleTest {
    private static final Armor ALL = new Armor(true, true, true, true, true, true, true, true);

    @Test
    void protectsUnknownPlayersAndInvisibleEquipment() {
        assertEquals(0, mask(Armor.NONE, false, true, false, false));
        assertEquals(0, mask(ALL, false, false, false, false));
        assertEquals(0, mask(ALL, false, true, true, false));
        assertEquals(0, mask(ALL, true, true, true, false));
        assertEquals(31, mask(ALL, true, false, false, false));
    }

    @Test
    void previewExemptionOnlyAppliesToSelf() {
        assertEquals(0, mask(ALL, true, true, false, true));
        assertEquals(31, mask(ALL, false, true, false, true));
        var own = new Armor(false, true, true, false, false, false, true, false);
        assertEquals(17, mask(own, true, true, false, true));
        assertEquals(0, mask(own, false, true, false, false));
    }

    @Test
    void otherPlayersKeepBothKindsOfHelmetByDefault() {
        var others = new Armor(true, false, false, true, true, true, false, true);
        assertEquals(0, mask(others, true, true, false, false));
        int bits = mask(others, false, true, false, false);
        assertEquals(14, bits);
        assertTrue(ArmorRule.hides(bits, ArmorRule.CHEST));
        assertTrue(ArmorRule.hides(bits, ArmorRule.LEGS));
        assertTrue(ArmorRule.hides(bits, ArmorRule.FEET));
        assertFalse(ArmorRule.hides(bits, ArmorRule.HEAD));
        assertFalse(ArmorRule.hides(bits, ArmorRule.HEADS));
    }
}
