package io.github.maltenn.skyblockultimate.platform.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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
    void theNameStaysAboveTheWordsAndTheRowToo() {
        for (int[] size : new int[][] {{320, 240}, {427, 240}, {480, 270}, {640, 360}, {960, 540}, {1920, 1080}}) {
            String at = size[0] + "x" + size[1];
            int words = VanillaMenus.wordsTop(size[1], 6);
            int[] above = VanillaMenus.titleWord(size[0], size[1], words);
            assertTrue(above[1] >= 0 && above[1] + above[3] <= words, at);
            assertTrue(words + 6 * 24 + 8 + 20 + 18 <= size[1], at + ": six words and the small buttons");
            int[] name = VanillaMenus.titleWord(size[0], size[1], VanillaMenus.rowWordTop(size[1]));
            assertTrue(name[1] >= 0 && name[1] + name[3] < size[1] - 22 - 40 - 6 - 20, at + ": over the small buttons");
        }
    }

    @Test
    void theBottomRowFillsItsRoomAndKeepsEveryWord() {
        float[] words = {58, 54, 54, 36, 19};
        for (int room : new int[] {272, 363, 408, 544, 816, 1632}) {
            int[] widths = VanillaMenus.barWidths(room, words, 2);
            int all = 4 * 6;
            for (int i = 0; i < widths.length; i++) {
                assertTrue(widths[i] >= words[i] + 5, room + ": " + widths[i] + " for " + words[i]);
                all += widths[i];
            }
            assertEquals(room, all);
        }
        int[] wide = VanillaMenus.barWidths(816, words, 2);
        assertTrue(wide[2] > 1.6f * wide[0], "the first choice stands out");
        assertNull(VanillaMenus.barWidths(272, new float[] {90, 90, 54, 60, 60}, 2), "long words go into the column");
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
