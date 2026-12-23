package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.core.ui.page.ListPage;
import java.util.function.Supplier;
import net.minecraft.client.gui.screens.Screen;

/** A list the player keeps, such as the to-do list ({@code /sbu todo edit}) or a room's marks ({@code /sbu room edit}). */
public final class ListScreen extends PageScreen<ListPage> {
    /** @param back the screen to return to, or null for the game */
    public ListScreen(HudHost host, EditList list, Supplier<Screen> back) {
        super(list.title(), host, new ListPage(list), back);
    }

    @Override
    io.github.maltenn.skyblockultimate.core.ui.widget.Component first() {
        return page().first();
    }

    @Override
    public void removed() {
        page().finish();
        super.removed();
    }
}
