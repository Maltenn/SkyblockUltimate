package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;

/**
 * Key presses for the command keys' combinations, straight from the game's keyboard and mouse handlers.
 * If those mixins do not apply, {@link CommandKeys} looks at the keyboard once per tick instead.
 */
public final class ComboHook {
    private static CommandKeys keys;
    private static boolean applied;

    private ComboHook() {
    }

    static void install(CommandKeys value) {
        keys = value;
    }

    /** Whether the keyboard hook has run at least once. */
    static boolean applied() {
        return applied;
    }

    /** True when the press completed a combination, so the game's own use of that key is left out. */
    public static boolean key(KeyEvent event) {
        applied = true;
        return !event.repeat() && keys != null && press(InputConstants.getKey(event), event);
    }

    public static boolean mouse(MouseButtonInfo button) {
        return keys != null && !button.isLeftMouse() && !button.isRightMouse()
                && press(InputConstants.Type.MOUSE.getOrCreate(button.button()), button);
    }

    private static boolean press(InputConstants.Key key, InputWithModifiers held) {
        return keys.combo(name(key), held.hasControlDown() || ctrl(), held.hasShiftDown() || shift(), held.hasAltDown() || alt());
    }

    public static boolean ctrl() {
        return Minecraft.getInstance().hasControlDown();
    }

    public static boolean shift() {
        return Minecraft.getInstance().hasShiftDown();
    }

    public static boolean alt() {
        return Minecraft.getInstance().hasAltDown();
    }

    /** The game's name of a key without its prefix, as {@code KeyCombo} keeps it. */
    public static String name(InputConstants.Key key) {
        String name = key.getName();
        return name.startsWith("key.keyboard.") ? name.substring("key.keyboard.".length())
                : name.startsWith("key.") ? name.substring("key.".length()) : name;
    }

    /** The key behind such a name, or the unknown key. */
    static InputConstants.Key byName(String name) {
        try {
            return InputConstants.getKey((name.startsWith("mouse.") ? "key." : "key.keyboard.") + name);
        } catch (IllegalArgumentException unknown) {
            return InputConstants.UNKNOWN;
        }
    }
}
