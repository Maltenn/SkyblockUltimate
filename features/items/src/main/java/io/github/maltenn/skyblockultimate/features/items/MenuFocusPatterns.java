package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class MenuFocusPatterns {
    /** Source: SkyHanni HideNotClickableItemsFeature.kt and SackApi.kt, SBO DianaState.kt (menu.sack); VERIFIED 2026-12-14_09-51-05.jsonl */
    static final TextPattern SACK_OF_SACKS = TextPattern.of("menu.items.sack_of_sacks",
            "Sack of Sacks", "Sack of Sacks");
    /** Source: SkyHanni HideNotClickableItemsFeature.kt (titles that start with it); VERIFIED 2026-12-14_09-51-05.jsonl */
    static final TextPattern POTION_BAG = TextPattern.of("menu.items.focus_potion_bag",
            "Potion Bag(?: .*)?", "Potion Bag");
    /** Source: SkyHanni HideNotClickableItemsFeature.kt (titles that start with it); OBSERVED */
    static final TextPattern SEED_BASKET = TextPattern.of("menu.items.focus_basket_of_seeds",
            "Basket of Seeds(?: .*)?", "Basket of Seeds");
    /** Source: SkyHanni HideNotClickableItemsFeature.kt (titles that start with it); OBSERVED */
    static final TextPattern WART_POUCH = TextPattern.of("menu.items.focus_nether_wart_pouch",
            "Nether Wart Pouch(?: .*)?", "Nether Wart Pouch");
    /** Source: SkyHanni HideNotClickableItemsFeature.kt (titles that start with it); OBSERVED */
    static final TextPattern CANDY_BAG = TextPattern.of("menu.items.focus_trick_or_treat_bag",
            "Trick or Treat Bag(?: .*)?", "Trick or Treat Bag");
    /** Source: SkyHanni HideNotClickableItemsFeature.kt (titles that start with it); OBSERVED */
    static final TextPattern FUSION = TextPattern.of("menu.items.focus_attribute_fusion",
            "Attribute Fusion(?: .*)?", "Attribute Fusion");
    /** Source: SkyHanni HideNotClickableItemsFeature.kt, Skyblocker McGrubberUpdater.java; OBSERVED */
    static final TextPattern MOTES = TextPattern.of("menu.items.focus_motes_grubber",
            "Motes Grubber", "Motes Grubber");
    /** Source: SkyHanni HideNotClickableItemsFeature.kt; OBSERVED */
    static final TextPattern RIFT_CHEST = TextPattern.of("menu.items.focus_rift_transfer",
            "Rift Transfer Chest", "Rift Transfer Chest");
    /** Source: SkyHanni FossilExcavatorApi.kt; OBSERVED */
    static final TextPattern EXCAVATOR = TextPattern.of("menu.items.focus_fossil_excavator",
            "Fossil Excavator", "Fossil Excavator");
    /** Source: SkyHanni HideNotClickableItemsFeature.kt; OBSERVED */
    static final TextPattern RESEARCH = TextPattern.of("menu.items.focus_research_center",
            "Research Center", "Research Center");
    /** Source: SkyHanni HideNotClickableItemsFeature.kt; OBSERVED */
    static final TextPattern BIRDFEEDER = TextPattern.of("menu.items.focus_birdfeeder",
            "Birdfeeder", "Birdfeeder");
    /** A placed chest keeps the game's own title. Source: SkyHanni InventoryUtils.kt (isInNormalChest); OBSERVED */
    static final TextPattern CHEST = TextPattern.of("menu.items.focus_chest",
            "(?:Large )?Chest", "Chest", "Large Chest");

    /** Bound to one player, unlike co-op soulbound. Source: SkyHanni ItemUtils.kt (isSoulbound); VERIFIED 2026-12-14_09-51-05.jsonl */
    static final TextPattern OWN_SOULBOUND = TextPattern.of("items.focus_soulbound",
            "\\* Soulbound \\*", "* Soulbound *");
    /** Source: SkyHanni UtilsPatterns.kt (item.rift.transferable, item.rift.exportable); VERIFIED
     * Transferable in 2026-12-14_09-51-05.jsonl, OBSERVED the other two */
    static final TextPattern RIFT_ITEM = TextPattern.of("items.focus_rift_item",
            "(?:\\S )?Rift-(?:Transferable|Exportable|Exported)(?: \\S)?",
            "X Rift-Transferable X", "X Rift-Exportable X", "X Rift-Exported X");
    /** The line an NPC shop adds to what it buys. Source: SkyHanni HideNotClickableItemsFeature.kt; OBSERVED */
    static final TextPattern SELLABLE = TextPattern.of("items.focus_click_to_sell",
            "Click to sell!", "Click to sell!");
    /** Source: SkyHanni HideNotClickableItemsFeature.kt; OBSERVED */
    static final TextPattern POTION = TextPattern.of("items.focus_potion_name",
            ".* Potion|Water Bottle", "Speed VIII Potion", "Water Bottle");
    /** Source: SkyHanni HideNotClickableItemsFeature.kt; VERIFIED Green in
     * 2026-12-14_09-51-05.jsonl, OBSERVED the other two */
    static final TextPattern CANDY = TextPattern.of("items.focus_candy_name",
            "(?:Green|Purple|Dark) Candy", "Green Candy", "Purple Candy", "Dark Candy");

    static final List<TextPattern> ALL = List.of(SACK_OF_SACKS, POTION_BAG, SEED_BASKET, WART_POUCH, CANDY_BAG, FUSION,
            MOTES, RIFT_CHEST, EXCAVATOR, RESEARCH, BIRDFEEDER, CHEST, OWN_SOULBOUND, RIFT_ITEM, SELLABLE, POTION, CANDY);

    private MenuFocusPatterns() {}

    static boolean is(TextPattern pattern, String text) {
        return pattern.compiled().matcher(text.strip()).matches();
    }

    static boolean any(TextPattern pattern, List<String> lines) {
        if (lines.isEmpty()) return false;
        var matcher = pattern.compiled().matcher("");
        for (String line : lines) {
            if (matcher.reset(line.strip()).matches()) return true;
        }
        return false;
    }
}
