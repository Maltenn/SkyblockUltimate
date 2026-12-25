package io.github.maltenn.skyblockultimate.platform.ui;

import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.core.ui.page.IconSearch;
import io.github.maltenn.skyblockultimate.core.ui.page.ListPage;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;

/** A list the player keeps, such as the to-do list ({@code /sbu todo edit}) or a room's marks ({@code /sbu room edit}). */
public final class ListScreen extends PageScreen<ListPage> {
    /** @param back the screen to return to, or null for the game */
    public ListScreen(HudHost host, EditList list, Supplier<Screen> back) {
        super(list.title(), host, new ListPage(list).icons(new IconSearch(() -> items(host))), back);
    }

    /** The game's own items first, then SkyBlock's. */
    private static Map<String, String> items(HudHost host) {
        var all = new LinkedHashMap<String, String>();
        for (var item : BuiltInRegistries.ITEM) {
            String id = BuiltInRegistries.ITEM.getKey(item).toString();
            if (!id.equals("minecraft:air")) all.put(id, Language.getInstance().getOrDefault(item.getDescriptionId()));
        }
        host.painter().itemNames().forEach(all::putIfAbsent);
        return all;
    }

    @Override
    io.github.maltenn.skyblockultimate.core.ui.widget.Component first() {
        return page().first();
    }

    /** Text that cannot be saved is said once before the screen closes over it, as with Esc. */
    @Override
    void leave() {
        if (page().leaves()) onClose();
    }

    @Override
    void keep() {
        page().finish();
    }
}
