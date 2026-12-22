package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class XpBarHookTest {
    @Test
    void withoutASourceEverythingStaysVanilla() {
        assertEquals(0.4f, XpBarHook.fill(0.4f));
        assertEquals(12, XpBarHook.shows(12));
        assertEquals(12, XpBarHook.draws(12));
        assertEquals(0.4f, XpBarHook.fill(0.4f));
    }
}
