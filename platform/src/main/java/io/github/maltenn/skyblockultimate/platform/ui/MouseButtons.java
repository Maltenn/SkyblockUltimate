package io.github.maltenn.skyblockultimate.platform.ui;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * Game mouse buttons to toolkit buttons. Minecraft 26.4 reads the mouse through SDL, which numbers
 * the left button 1, the middle 2 and the right 3; the toolkit ({@link PointerEvent}) uses 0 left,
 * 1 right, 2 middle. Every screen of ours converts here, so a real left click is a left click.
 */
public final class MouseButtons {
    private MouseButtons() {
    }

    /** The toolkit button for a game mouse event. */
    public static int toolkit(MouseButtonEvent event) {
        return toolkit(event.button());
    }

    /** The toolkit button for a game button number; an unknown button maps past the known ones. */
    public static int toolkit(int gameButton) {
        return switch (gameButton) {
            case InputConstants.MOUSE_BUTTON_LEFT -> PointerEvent.LEFT;
            case InputConstants.MOUSE_BUTTON_RIGHT -> PointerEvent.RIGHT;
            case InputConstants.MOUSE_BUTTON_MIDDLE -> 2;
            default -> gameButton < 0 ? -1 : 3 + gameButton;
        };
    }

    /** Whether a game mouse event is the right button. */
    public static boolean right(MouseButtonEvent event) {
        return event.button() == InputConstants.MOUSE_BUTTON_RIGHT;
    }
}
