package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class MuseumPatterns {
    private static final String NUM = "[0-9]{1,9}(?:,[0-9]{3}){0,2}";
    private static final String PERCENT = "(?<percent>[0-9]{1,3}(?:[.][0-9]+)?)%";

    /** Source: SkyHanni EstimatedItemValue.kt, SkyOcean MuseumDonationHelper.kt; OBSERVED prefix. */
    static final TextPattern PAGE = TextPattern.of("menu.items.museum_page_title",
            "(?:[(][0-9]+/[0-9]+[)] )?Museum (?!Donations$)(?:➜ )?(?<category>[^➜ ].*)",
            "Museum ➜ Weapons", "(2/5) Museum ➜ Armor Sets", "Museum Rarities");
    /** Source: Skyblocker MuseumItemCache.java DONATION_CONFIRMATION_SCREEN_TITLE; OBSERVED. */
    static final TextPattern CONFIRM = TextPattern.of("menu.items.museum_confirm_title",
            "Confirm Donation", "Confirm Donation");
    /** Source: SkyHanni MuseumCategoryHighlighter.kt museum.all-items-donated; OBSERVED. Ratio VERIFIED 2026-12-14_09-51-05. */
    static final TextPattern COUNTS = TextPattern.of("menu.items.museum_items_donated",
            "Items Donated: (?:" + PERCENT + "|(?<done>" + NUM + ")/(?<total>" + NUM + "))",
            "Items Donated: 100%", "Items Donated: 37.5%", "Items Donated: 12/647");
    /** Source: 2026-12-14_09-51-05 slot 34 of another player's profile; VERIFIED wording. */
    static final TextPattern SPECIAL = TextPattern.of("menu.items.museum_special_donated",
            "Special Items Donated: (?<count>" + NUM + ")", "Special Items Donated: 1", "Special Items Donated: 14");
    /** Source: SkyHanni BitsApi.kt museumrewardstack; OBSERVED. */
    static final TextPattern REWARDS = TextPattern.of("menu.items.museum_rewards_name", "Museum Rewards", "Museum Rewards");
    /** Source: SkyHanni BitsApi.kt museummilestone; OBSERVED. */
    static final TextPattern MILESTONE = TextPattern.of("menu.items.museum_milestone",
            "Milestone: (?<milestone>" + NUM + ")/(?<next>" + NUM + ")", "Milestone: 11/30", "Milestone: 20/40");
    /** Source: 2026-12-14_09-51-05 slot 21; VERIFIED. Java group names require xpTotal. */
    static final TextPattern XP = TextPattern.of("menu.items.museum_xp_task",
            "Total Progress: " + PERCENT + "| *(?<xp>" + NUM + ")/(?<xpTotal>" + NUM + ") XP",
            "Total Progress: 54.5%", "                          2,016/3,698 XP");
    /** Source: 2026-12-14_09-51-05 slot 21; VERIFIED. */
    static final TextPattern TASK = TextPattern.of("menu.items.museum_task_name", "Museum Donations", "Museum Donations");
    /** Source: 2026-12-14_09-51-05 slot 21; VERIFIED. */
    static final TextPattern CORE = TextPattern.of("menu.items.museum_task_title", "Tasks ➜ Core", "Tasks ➜ Core");
    /** Source: SkyHanni EstimatedItemValue.kt; OBSERVED. */
    static final TextPattern ARMOR = TextPattern.of("menu.items.museum_armor_set",
            ".*Armor Set\\b.*", "Armor Set", "Full Armor Set");
    /** Source: SkyOcean MuseumRepoData.kt prefixRegex; OBSERVED marks, SBU examples. */
    static final TextPattern SLOT = TextPattern.of("menu.items.museum_slot_name",
            "(?:[✖✔] *)?(?<name>.+)", "✖ Necron's Armor", "✔ Aspect of the End", "Aspect of the End");
    /** Source: SkyOcean MuseumRepoData.kt armorNames, Skyblocker MuseumUtils.java formatArmorName; OBSERVED. */
    static final TextPattern SET = TextPattern.of("menu.items.museum_set_name",
            "Armor of (?<of>.+)|(?<stem>.+?)(?:'s Special)? (?:Armor|Equipment|Set|Suit|Outfit|Tuxedo)",
            "Necron's Armor", "Salmon Armor", "Vanquisher Set", "Prospector's Outfit");
    static final List<TextPattern> ALL = List.of(PAGE, CONFIRM, COUNTS, SPECIAL, REWARDS, MILESTONE, XP, TASK, CORE,
            ARMOR, SLOT, SET);
}
