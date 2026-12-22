package io.github.maltenn.skyblockultimate.platform.chat;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

/** Tells a new press of a key from the keyboard repeating one that is still down. */
public final class PressOnce {
    private boolean held;

    /**
     * Once per tick.
     *
     * @param clicked whether the game counted a press since the last tick
     * @param screenOpen whether a screen takes the keyboard: a key held from there is typing, not a press
     * @param down whether the key is down on the keyboard now; asked only when it matters
     */
    public boolean fresh(boolean clicked, boolean screenOpen, BooleanSupplier down) {
        boolean fresh = clicked && !held && !screenOpen;
        held = (held || clicked || screenOpen) && down.getAsBoolean();
        return fresh;
    }

    /** A screen clears the mapping, so ask the keyboard itself: a held key must never count twice. */
    public static boolean down(KeyMapping key) {
        if (key.isUnbound()) return false;
        var binding = KeyMappingHelper.getBoundKeyOf(key);
        return binding.getType() == InputConstants.Type.KEYBOARD
                ? InputConstants.isKeyDown(binding.getValue()) : key.isDown();
    }
}
