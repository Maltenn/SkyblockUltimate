package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.List;
import java.util.Set;

final class NavDefaults {
    static final List<NavButton> ALL = List.of(
            new NavButton("storage", "Storage", "minecraft:chest", "storage", false,
                    Set.of(), Set.of("menu.quicknav.storage", "menu.quicknav.ender_chest", "menu.quicknav.backpack"), "", Set.of(), Set.of()),
            new NavButton("pets", "Pets", "minecraft:bone", "pets", false,
                    Set.of("pets"), Set.of(), "", Set.of(), Set.of()),
            new NavButton("wardrobe", "Wardrobe", "minecraft:leather_chestplate", "wardrobe", false,
                    Set.of("wardrobe"), Set.of(), "", Set.of(), Set.of()),
            new NavButton("equipment", "Equipment", "minecraft:iron_chestplate", "equipment", false,
                    Set.of("equipment_and_stats"), Set.of(), "", Set.of(), Set.of()),
            new NavButton("sacks", "Sacks", "MENU_SACKS", "sacks", false,
                    Set.of("sack"), Set.of(), "", Set.of(), Set.of()),
            new NavButton("accessories", "Accessories", "MENU_ACCESSORY_BAG", "accessories", false,
                    Set.of("accessory_bag", "your_bags"), Set.of(), "", Set.of(), Set.of()),
            new NavButton("skills", "Skills", "minecraft:diamond_sword", "skills", false,
                    Set.of("your_skills", "skill"), Set.of(), "", Set.of(), Set.of()),
            new NavButton("collections", "Collections", "minecraft:painting", "collection", false,
                    Set.of("collections", "collection_category", "collection"), Set.of(), "", Set.of(), Set.of()),
            new NavButton("ah", "Auction House", "minecraft:golden_horse_armor", "ah", false,
                    Set.of("auction_house", "auctions_browser", "your_bids", "manage_auctions", "auction_view"), Set.of("menu.quicknav.auction_search"), "", Set.of(), Set.of()),
            new NavButton("bz", "Bazaar", "minecraft:emerald", "bz", false,
                    Set.of("bazaar_category", "bazaar_item"), Set.of(), "", Set.of(), Set.of()),
            new NavButton("craft", "Craft", "minecraft:crafting_table", "craft", false,
                    Set.of("craft_item"), Set.of(), "", Set.of(), Set.of()),
            new NavButton("home", "Island", "minecraft:grass_block", "is", true,
                    Set.of(), Set.of(), "private_island", Set.of(), Set.of()),
            new NavButton("hub", "Hub", "HUB_PORTAL|minecraft:compass", "hub", true,
                    Set.of(), Set.of(), "hub", Set.of(), Set.of()),
            new NavButton("garden", "Garden", "minecraft:sunflower", "warp garden", true,
                    Set.of(), Set.of(), "garden", Set.of(), Set.of()),
            new NavButton("dhub", "Dungeon Hub", "minecraft:skeleton_skull", "warp dungeon_hub", true,
                    Set.of(), Set.of(), "dungeon_hub", Set.of(), Set.of()));
    /** What the side list shows until the player picks their own buttons (round 11: "doesn't need that many"). */
    static final Set<String> SIDE = Set.of("storage", "pets", "wardrobe", "sacks", "ah", "bz", "home", "hub");
    static final List<NavButton> DEFAULTS = ALL.stream().filter(b -> !b.id().equals("equipment")).toList();
}
