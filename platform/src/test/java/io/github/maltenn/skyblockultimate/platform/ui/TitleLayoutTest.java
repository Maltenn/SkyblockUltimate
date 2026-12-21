package io.github.maltenn.skyblockultimate.platform.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TitleLayoutTest {
    @Test
    void theNameStaysAboveTheColumnAtEveryScale() {
        for (int[] size : new int[][] {{320, 240}, {427, 240}, {480, 270}, {640, 360}, {960, 540}, {1920, 1080}}) {
            int[] word = VanillaMenus.titleWord(size[0], size[1]);
            int top = VanillaMenus.titleTop(size[1]);
            assertTrue(word[1] >= 0 && word[1] + word[3] <= top, size[0] + "x" + size[1]);
            assertTrue(VanillaMenus.titleX(size[0]) + 224 <= size[0], size[0] + "x" + size[1]);
            assertTrue(top + 122 <= size[1], size[0] + "x" + size[1]);
        }
    }

    @Test
    void onlyHypixelsOwnAddressesCount() {
        assertTrue(HypixelJoin.isHypixel("mc.hypixel.net"));
        assertTrue(HypixelJoin.isHypixel("Hypixel.net:25565"));
        assertTrue(HypixelJoin.isHypixel("mc.hypixel.net."));
        assertFalse(HypixelJoin.isHypixel("hypixel.net.example.com"));
        assertFalse(HypixelJoin.isHypixel("nothypixel.net"));
        assertEquals("mc.hypixel.net", HypixelJoin.ADDRESS);
    }
}
