package io.github.maltenn.skyblockultimate.platform.capture;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

/** Only storage is read once more while it closes. A button clicked last has left its slot on this side. */
class StorageCloseTest {
    @Test
    void menusOfButtonsAreNotReadAgain() {
        Map.of("Chest", true, "Large Chest", true, "Ender Chest (1/9)", true, "Jumbo Backpack (Slot #2)", true,
                "Paid Chest", false, "Bazaar", false, "Enchanted Time Clock", false, "Wood Chest", false,
                "Storage", false).forEach((title, own) ->
                assertEquals(own, GameCapture.ownItems(Component.literal(title)), title));
    }
}
