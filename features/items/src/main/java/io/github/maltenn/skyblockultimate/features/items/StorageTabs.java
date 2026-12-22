package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.Kind;
import io.github.maltenn.skyblockultimate.features.items.StorageLayout.PageId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

final class StorageTabs {
    private StorageTabs() {}

    static String command(PageId id) {
        return (id.kind() == Kind.ENDER ? "enderchest " : "backpack ") + id.number();
    }

    static List<MenuButtons.MenuButton> build(Collection<PageId> known, Optional<PageId> open,
                                              StorageIndex index, String mode, boolean rift) {
        if (mode.equals("off")) return List.of();
        var tabs = new ArrayList<MenuButtons.MenuButton>();
        for (var id : known.stream().sorted(StorageIndex.ORDER).toList()) {
            if (id.kind() == Kind.RIFT) continue;
            int hits = index.pages.getOrDefault(id, List.of()).size();
            boolean query = !index.query.isEmpty();
            if (mode.equals("matches") && query && hits == 0) continue;
            boolean ec = id.kind() == Kind.ENDER;
            String label = (ec ? "EC " : "BP ") + id.number() + (query && hits > 0 ? " · " + hits : "");
            var state = rift ? MenuButtons.State.DISABLED : open.filter(id::equals).isPresent()
                    ? MenuButtons.State.CURRENT : MenuButtons.State.NORMAL;
            tabs.add(new MenuButtons.MenuButton("storage_" + id.key().replace('.', '_'), label,
                    ec ? "minecraft:ender_chest" : "minecraft:chest", command(id), state, false));
        }
        return List.copyOf(tabs);
    }
}
