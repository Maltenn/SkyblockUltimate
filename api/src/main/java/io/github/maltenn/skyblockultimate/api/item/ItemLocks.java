package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.LinkedHashSet;
import java.util.Set;

/** Shared by the held-item command and all protection actions. */
@Experimental
public final class ItemLocks {
    public static final Setting<String> LOCKED = Setting.text("items.protection.locked", "");

    private ItemLocks() {
    }

    public static String key(SkyblockItem item) {
        return item.uuid().orElse(item.id());
    }

    public static Set<String> parse(String text) {
        Set<String> keys = new LinkedHashSet<>();
        for (String key : text.split("[,\\s]+")) {
            if (!key.isBlank()) {
                keys.add(key);
            }
        }
        return keys;
    }

    public static boolean toggle(Settings settings, SkyblockItem item) {
        Set<String> keys = parse(settings.get(LOCKED));
        String key = key(item);
        boolean added = keys.add(key);
        if (!added) {
            keys.remove(key);
        }
        settings.set(LOCKED, String.join(",", keys));
        return added;
    }
}
