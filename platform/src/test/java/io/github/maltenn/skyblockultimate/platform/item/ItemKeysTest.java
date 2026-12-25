package io.github.maltenn.skyblockultimate.platform.item;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.KeyEvent;
import org.junit.jupiter.api.Test;

class ItemKeysTest {
    @Test
    void aHeldLockKeyOverASlotCountsOnce() {
        assertTrue(ItemKeys.newPress(new KeyEvent(InputConstants.KEY_H, 0, 0, false)));
        assertFalse(ItemKeys.newPress(new KeyEvent(InputConstants.KEY_H, 0, 0, true)));
    }
}
