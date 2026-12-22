package io.github.maltenn.skyblockultimate.platform.chat;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import org.slf4j.LoggerFactory;

/** A key that is not bound by default, where only a new physical press counts, never a held key. */
final class SinglePress {
    private KeyMapping key;
    private boolean held;

    SinglePress(String name, KeyMapping.Category category) {
        try {
            key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate." + name,
                    InputConstants.UNKNOWN.getValue(), category));
        } catch (RuntimeException | LinkageError e) {
            LoggerFactory.getLogger(SinglePress.class).warn("Key {} unavailable", name, e);
        }
    }

    boolean registered() {
        return key != null;
    }

    /** The bound key as the player reads it, or null while it is not bound. */
    String name() {
        return key == null || key.isUnbound() ? null : key.getTranslatedKeyMessage().getString();
    }

    /** Whether the key went down since the last tick. Call it every tick. */
    boolean fresh() {
        if (key == null) return false;
        boolean pressed = false;
        while (key.consumeClick()) pressed = true;
        boolean fresh = pressed && !held;
        if (held || pressed) {
            // A screen clears the mapping, so ask the keyboard itself: a held key must never count twice.
            var binding = KeyMappingHelper.getBoundKeyOf(key);
            held = binding.getType() == InputConstants.Type.KEYBOARD
                    ? InputConstants.isKeyDown(binding.getValue()) : key.isDown();
        }
        return fresh;
    }
}
