package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class CakePatterns {
    /** Source: SkyHanni CakeTracker.kt cake.name, Skyblocker NewYearCakesHelper.java; OBSERVED */
    static final TextPattern NAME = TextPattern.of("item.everyday.cake_name",
            "^ *New +Year +Cake +\\(Year +(?<year>[\\d,]+)\\) *$",
            "New Year Cake (Year 360)", "New Year Cake (Year 1,000)", "New Year Cake (Year 330)", "New Year Cake (Year 49)");

    /** Source: SkyHanni CakeTracker.kt cake.purchased, Skyblocker NewYearCakesHelper.java; OBSERVED */
    static final TextPattern PURCHASED = TextPattern.anchored("chat.everyday.cake_purchased", "New Year Cake",
            "^ *You purchased New Year Cake \\(Year (?<year>[\\d,]+)\\) for .+? coins! *$",
            "You purchased New Year Cake (Year 143) for 2,000,000 coins!");

    /** Source: SkyHanni CakeTracker.kt cake.baker.claimed, NewYearCakeReminder.kt; OBSERVED */
    static final TextPattern CLAIMED = TextPattern.anchored("chat.everyday.cake_claimed", "New Year Cake",
            "^ *You claimed a New Year Cake! *$",
            "You claimed a New Year Cake!");

    /** Source: Skyblocker NewYearCakeBagHelper.java, SkyHanni CakeTracker.kt cake.container; OBSERVED */
    static final TextPattern BAG = TextPattern.of("menu.everyday.cake_bag_title",
            "^ *New +Year +Cake +Bag *$",
            "New Year Cake Bag");

    /** Source: SBU 2026-12-14-menus, SkyHanni StorageApi.kt, CakeTracker.kt cake.container; VERIFIED (same wording as items menu.storage.ender_page) */
    static final TextPattern ENDER = TextPattern.of("menu.everyday.cake_ender_page",
            "^ *Ender +Chest(?: +\\((?<page>[1-9]\\d?)/(?<pages>[1-9]\\d?)\\))? *$",
            "Ender Chest (5/5)", "Ender Chest (1/5)", "Ender Chest (2/9)", "Ender Chest (1/9)", "Ender Chest");

    /** Source: SBU 2026-12-14-menus, SkyHanni StorageApi.kt, CakeTracker.kt cake.container; VERIFIED (same wording as items menu.storage.backpack_page) */
    static final TextPattern PACK = TextPattern.of("menu.everyday.cake_backpack",
            "^ *\\S.* Backpack(?: +✦)? +\\(Slot +#(?<slot>[1-9]\\d?)\\) *$",
            "Jumbo Backpack (Slot #3)", "Jumbo Backpack (Slot #1)", "Jumbo Backpack (Slot #6)", "Jumbo Backpack (Slot #2)",
            "Small Backpack ✦ (Slot #9)");

    /** Source: SkyHanni CakeTracker.kt cake.container; OBSERVED */
    static final TextPattern CHEST = TextPattern.of("menu.everyday.cake_chest",
            "^ *(?:Large +)?Chest *$",
            "Chest", "Large Chest");

    /** Source: SkyHanni NewYearCakeReminder.kt; OBSERVED */
    static final TextPattern BAKER = TextPattern.of("menu.everyday.baker_title",
            "^ *Baker *$",
            "Baker");

    /** Source: SBU 2026-12-14-menus tick 12019 NEW_YEAR_CAKE_BAG; VERIFIED */
    static final TextPattern BONUS = TextPattern.of("lore.everyday.cake_bag_bonus",
            "^ *Current +Bonus: *\\+(?<health>[\\d,]+)\uE010? *Health *$",
            "Current Bonus: +51 Health", "Current Bonus: +51  Health");

    static final List<TextPattern> ALL = List.of(NAME, PURCHASED, CLAIMED, BAG, ENDER, PACK, CHEST, BAKER, BONUS);

    private CakePatterns() {}
}
