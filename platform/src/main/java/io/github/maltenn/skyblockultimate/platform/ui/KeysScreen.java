package io.github.maltenn.skyblockultimate.platform.ui;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.core.keys.KeyBook;
import io.github.maltenn.skyblockultimate.core.keys.KeysPage;
import io.github.maltenn.skyblockultimate.platform.ComboHook;
import java.util.function.Supplier;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

/** The command key editor ({@code /sbu key edit}, or Keys in the settings screen). */
public final class KeysScreen extends PageScreen<KeysPage> {
    /** @param back the screen to return to, or null for the game */
    public KeysScreen(HudHost host, KeyBook book, KeysPage.Game game, Supplier<Screen> back) {
        super("Command keys", host, new KeysPage(book, game), back);
    }

    @Override
    io.github.maltenn.skyblockultimate.core.ui.widget.Component first() {
        return page().command();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!page().recording()) return super.keyPressed(event);
        if (!event.repeat()) record(InputConstants.getKey(event), event.hasControlDown(), event.hasShiftDown(), event.hasAltDown());
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        // Left and right still press the buttons on the page, such as Clear.
        if (!page().recording() || event.button() == InputConstants.MOUSE_BUTTON_LEFT
                || event.button() == InputConstants.MOUSE_BUTTON_RIGHT) return super.mouseClicked(event, doubleClick);
        record(InputConstants.Type.MOUSE.getOrCreate(event.button()), event.hasControlDown(), event.hasShiftDown(), event.hasAltDown());
        return true;
    }

    private void record(InputConstants.Key key, boolean ctrl, boolean shift, boolean alt) {
        page().recorded(ctrl || ComboHook.ctrl(), shift || ComboHook.shift(), alt || ComboHook.alt(), ComboHook.name(key));
    }
}
