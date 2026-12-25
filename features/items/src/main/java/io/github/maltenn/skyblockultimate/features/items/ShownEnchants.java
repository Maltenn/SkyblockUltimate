package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** The enchantments of an item that somebody shows in chat, from its lore: the hover carries no custom data. */
final class ShownEnchants {
    private ShownEnchants() {}

    /** The same item with its enchantments, or as it was when the lore names none that we know. */
    static SkyblockItem read(SkyblockItem item) {
        Map<String, Integer> found = new HashMap<>();
        for (String line : item.lore()) {
            if (line.isBlank() || !EnchantBlock.LINE.compiled().matcher(line).matches()) continue;
            var here = new HashMap<String, Integer>();
            boolean known = true;
            for (String part : (line.endsWith(",") ? line.substring(0, line.length() - 1) : line).split(", ")) {
                var entry = EnchantBlock.ENTRY.compiled().matcher(part);
                String id = entry.matches() ? id(entry.group(1)) : "";
                if (id.isEmpty()) known = false;
                else here.put(id, EnchantBlock.level(entry.group(2)));
            }
            // A line of an ability or a set bonus can look like an enchantment. A new enchantment beside known ones stays plain.
            if (known || here.size() > 1) found.putAll(here);
        }
        if (found.isEmpty()) return item;
        String id = item.name().equals("Enchanted Book") ? "ENCHANTED_BOOK" : item.id();
        return new SkyblockItem(id, item.uuid(), item.name(), item.lore(), item.count(), item.rarity(), item.type(),
                item.recombobulated(), item.reforge(), item.stars(), item.hotPotatoBooks(), item.artOfWar(), found,
                item.gems(), item.unlockedGemSlots(), item.pet(), item.attributes());
    }

    private static String id(String name) {
        String key = ProductNames.enchantment(name);
        for (String id : List.of(key, "ultimate_" + key)) {
            var book = EnchantBooks.load().find(id);
            if (book.isPresent()) return book.get().id();
        }
        return EnchantTable.MILESTONES.containsKey(key) ? key.toLowerCase(Locale.ROOT) : "";
    }
}
