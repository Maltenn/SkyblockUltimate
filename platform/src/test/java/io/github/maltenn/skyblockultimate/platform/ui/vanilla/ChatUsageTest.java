package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ChatUsageTest {
    @Test
    void theArgumentsStandBesideTheChat() {
        assertArrayEquals(new int[] {331, 0}, ChatSheet.usageShift(4, 90, 640, 330));
    }

    @Test
    void withoutRoomBesideItTheyStandOverTheTabs() {
        int[] shift = ChatSheet.usageShift(4, 200, 427, 330);
        int bottom = -27 + 12 + shift[1];
        assertTrue(shift[0] == 0 && bottom < -ChatSheet.TABS_FROM_BOTTOM, "ends " + bottom);
    }

    @Test
    void whatIsAlreadyBesideTheChatStays() {
        assertArrayEquals(new int[2], ChatSheet.usageShift(400, 90, 960, 330));
    }
}
