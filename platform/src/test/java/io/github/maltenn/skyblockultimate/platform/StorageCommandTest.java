package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.core.keys.KeyGate;
import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.platform.ui.MouseButtons;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StorageCommandTest {
    @Test void mouseButtonsUseTheClientMenuContract() {
        assertEquals(0, MouseButtons.toolkit(InputConstants.MOUSE_BUTTON_LEFT));
        assertEquals(1, MouseButtons.toolkit(InputConstants.MOUSE_BUTTON_RIGHT));
        assertTrue(MouseButtons.toolkit(InputConstants.MOUSE_BUTTON_MIDDLE) > 1);
    }

    @Test void browserAndTabShareOneGateAndNeverQueue() {
        var gate = new KeyGate(() -> 300);
        var sent = new ArrayList<String>();
        String command = "enderchest 1";
        assertFalse(CommandSend.deliver(gate, 100, "", sent::add));
        assertTrue(CommandSend.deliver(gate, 100, command, sent::add));
        assertFalse(CommandSend.deliver(gate, 100, command, sent::add));
        assertFalse(CommandSend.deliver(gate, 399, command, sent::add));
        assertEquals(List.of(command), sent);
        assertTrue(CommandSend.deliver(gate, 400, command, sent::add));
        assertEquals(List.of(command, command), sent);
    }
}
