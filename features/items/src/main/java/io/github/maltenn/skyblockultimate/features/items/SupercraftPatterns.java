package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class SupercraftPatterns {
    private SupercraftPatterns() {}

    /** Source: SkyHanni SuperCraftingInventory.kt (supercrafting-inventory.inventory.name), Skyblocker SupercraftReminder.java; OBSERVED */
    static final TextPattern TITLE = TextPattern.anchored("menu.items.recipe_title", " Recipe",
            "(?<item>.+) Recipe", "Enchanted Redstone Recipe", "Enchanted Glowstone Recipe");
    /** Source: SkyHanni CraftMaterialCollector.kt (slot 32 name), Skyblocker SupercraftReminder.java (slot 32); OBSERVED */
    static final TextPattern BUTTON = TextPattern.of("menu.items.supercraft_button", "Supercraft", "Supercraft");
    /** Source: SkyHanni CraftMaterialCollector.kt (slot 23 name); OBSERVED */
    static final TextPattern TABLE = TextPattern.of("menu.items.crafting_table_button", "Crafting Table", "Crafting Table");

    private static final String RESOURCE = " (?<have>[0-9,]+)/(?<need>[0-9,]+) (?:\\((?<times>[0-9,]+)x\\) )?(?<item>.+)";
    /** Source: SkyHanni SuperCraftingInventory.kt (supercrafting-inventory.crafting.resource); OBSERVED */
    static final TextPattern HAVE = TextPattern.anchored("lore.items.supercraft_have", "✔", " *✔" + RESOURCE,
            "✔ 177,889/32 (5,559x) Enchanted Glowstone Dust", "✔ 2,067/320 Enchanted Cocoa Beans",
            "✔ 1,747/1,600 Enchanted Cocoa Beans");
    /** Source: SkyHanni SuperCraftingInventory.kt (supercrafting-inventory.crafting.count); OBSERVED */
    static final TextPattern AMOUNT = TextPattern.anchored("lore.items.supercraft_amount", "Crafting ",
            ".*Crafting (?<count>[0-9,]+) items?.*", "Crafting 1,111 items into your sacks!", "Crafting 1 item into your sacks!");
    /** Source: Skyblocker SupercraftReminder.java (literal line check); OBSERVED */
    static final TextPattern LOCKED = TextPattern.of("lore.items.recipe_locked", "Recipe not unlocked!", "Recipe not unlocked!");
    /** Source: no reference (inferred from lore.items.supercraft_have); UNVERIFIED */
    static final TextPattern SHORT = TextPattern.of("lore.items.supercraft_short", " *[✖✘]" + RESOURCE,
            "✖ 12/32 Enchanted Cocoa Beans", "✖ 0/160 Enchanted Glowstone Dust");

    static final List<TextPattern> ALL = List.of(TITLE, BUTTON, TABLE, HAVE, AMOUNT, LOCKED, SHORT);
}
