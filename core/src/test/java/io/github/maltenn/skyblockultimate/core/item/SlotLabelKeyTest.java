package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotLabelKey;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SlotLabelKeyTest {
    private static final Id OWNER = Id.of("items.slot_text");
    private final SkyblockItem item = new SkyblockItem("X", Optional.empty(), "X", List.of(), 1, Optional.empty(), "",
            false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    private final SlotOverlayRegistry overlays;

    SlotLabelKeyTest() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        overlays = new SlotOverlayRegistry(thread, (owner, during, e) -> { throw new AssertionError(during, e); });
        overlays.add(OWNER, (stack, menu) -> Optional.of(SlotDecoration.text("7", 0xFFFFFF)));
    }

    private void labels(boolean shown, String why) {
        assertEquals(shown, overlays.decoration(item, Optional.empty()).isPresent(), why);
    }

    @Test
    void aKeyHeldFromOneMenuToTheNextSwitchesOnce() {
        overlays.followLabelKey(OWNER, SlotLabelKey.PRESS_TO_SWITCH);
        overlays.labelKey(true, true, true);
        labels(false, "pressed in a menu");
        overlays.labelKey(true, true, false);
        overlays.labelKey(true, true, true);
        labels(false, "still held in the next menu");
        overlays.labelKey(true, false, true);
        overlays.labelKey(true, true, true);
        labels(true, "pressed again");
    }

    @Test
    void aKeyThatWasTypedOrHeldFromTheGameIsNoPress() {
        overlays.followLabelKey(OWNER, SlotLabelKey.PRESS_TO_SWITCH);
        overlays.labelKey(true, true, false);
        labels(true, "typed");
        overlays.labelKey(true, true, true);
        labels(true, "the field lost the keyboard while the letter was down");
    }

    @Test
    void holdingToHideLeavesNoSwitchBehind() {
        var hold = overlays.followLabelKey(OWNER, SlotLabelKey.HOLD_TO_HIDE);
        overlays.labelKey(true, true, true);
        labels(false, "held");
        overlays.labelKey(true, false, true);
        hold.close();
        overlays.followLabelKey(OWNER, SlotLabelKey.PRESS_TO_SWITCH);
        labels(true, "nothing was pressed in this mode yet");
    }
}
