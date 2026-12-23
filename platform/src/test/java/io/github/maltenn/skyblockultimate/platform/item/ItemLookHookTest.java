package io.github.maltenn.skyblockultimate.platform.item;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ItemLookHookTest {
    @Test void onlyPersonalInventoryAndHudEvenDuringContainerTransitions() {
        assertTrue(ItemLookHook.allowed(true, false, false));
        assertTrue(ItemLookHook.allowed(true, true, true));
        // A server menu can arrive before the screen, or linger after it closes.
        assertFalse(ItemLookHook.allowed(false, false, false));
        assertFalse(ItemLookHook.allowed(false, true, true));
        assertFalse(ItemLookHook.allowed(false, true, false));
        assertFalse(ItemLookHook.allowed(true, true, false));
    }
}
