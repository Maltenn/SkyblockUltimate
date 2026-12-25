package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.stream.Collectors;

final class RabbitPatterns {
    private RabbitPatterns() {}

    private static final String NUMBER = "(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)";
    private static final String CHOC = "(?:\\p{Co} *)?Chocolate";
    private static final String AMOUNT = "(?<amount>" + NUMBER + ") +" + CHOC;
    private static final String SHORT = "(?<amount>" + NUMBER + "(?:\\.\\d+)?[kMB]?) +" + CHOC;
    private static final String GOLD = "You caught a stray Golden Rabbit! ";
    private static final String TIME = "(?<time>\\d+[dhms](?: *\\d+[dhms])*)";

    /** Source: recording 2026-12-14_09-51-05 slot 13 and SkyHanni CFDataLoader.kt chocolate.alltime; VERIFIED */
    static final TextPattern ALL_TIME = TextPattern.of("menu.chocolate_factory.all_time",
            "All-time " + CHOC + ": (?<amount>" + NUMBER + ")",
            "All-time Chocolate: 379,343,228,937",
            "All-time Chocolate: 7,645,879,859");
    /** Source: SkyHanni CFDataLoader.kt rabbit.clickme and Skyblocker ChocolateFactorySolver.java getStrayRabbitHighlight; OBSERVED */
    static final TextPattern STRAY = TextPattern.of("menu.chocolate_factory.stray",
            "CLICK ME!",
            "CLICK ME!");
    /** Source: SkyHanni CFDataLoader.kt rabbit.clickme.golden, SkyHanni HoppityApi.kt rabbit.sidedish and Skyblocker ChocolateFactorySolver.java getStrayRabbitHighlight; OBSERVED */
    static final TextPattern STRAY_GOLDEN = TextPattern.of("menu.chocolate_factory.stray_golden",
            "Golden Rabbit - (?<kind>.+)",
            "Golden Rabbit - Stampede",
            "Golden Rabbit - Side Dish");
    /** Source: SkyHanni CFStrayTracker.kt stray.caught; OBSERVED */
    static final TextPattern STRAY_CAUGHT = TextPattern.of("menu.chocolate_factory.stray_caught",
            "(?<rabbit>.+) CAUGHT!",
            "Zero CAUGHT!",
            "Golden Rabbit CAUGHT!",
            "Audi CAUGHT!");
    /** Source: SkyHanni CFStrayTracker.kt stray.loreinfo; OBSERVED */
    static final TextPattern STRAY_REWARD = TextPattern.of("menu.chocolate_factory.stray_reward",
            "You caught a stray (?<rabbit>[^!]+) and gained \\+" + AMOUNT + "!",
            "You caught a stray Mandy and gained +283,574 Chocolate!",
            "You caught a stray Sven and gained +397,004 Chocolate!");
    /** Source: SkyHanni CFStrayTracker.kt stray.goldenrawchoc; OBSERVED */
    static final TextPattern STRAY_GOLDEN_REWARD = TextPattern.of("menu.chocolate_factory.stray_golden_reward",
            GOLD + "You gained \\+" + AMOUNT + "!",
            "You caught a stray Golden Rabbit! You gained +13,566,571 Chocolate!");
    /** Source: SkyHanni CFStrayTracker.kt stray.dorado; OBSERVED */
    static final TextPattern STRAY_DORADO = TextPattern.of("menu.chocolate_factory.stray_dorado",
            GOLD + "You caught (?:a glimpse of )?El Dorado"
                    + "(?: - quite the elusive rabbit!|(?:, but he escaped and left behind"
                    + "|! Since you already have captured him before, you gained) \\+?" + AMOUNT + "[!.])",
            "You caught a stray Golden Rabbit! You caught a glimpse of El Dorado, but he escaped and left behind 313,780 Chocolate!",
            "You caught a stray Golden Rabbit! You caught El Dorado - quite the elusive rabbit!",
            "You caught a stray Golden Rabbit! You caught El Dorado! Since you already have captured him before, you gained +324,364,585 Chocolate.");
    /** Source: SkyHanni CFStrayTracker.kt stray.hoard; OBSERVED */
    static final TextPattern STRAY_HOARD = TextPattern.of("menu.chocolate_factory.stray_hoard",
            GOLD + "A hoard of Stray Rabbits has appeared!",
            "You caught a stray Golden Rabbit! A hoard of Stray Rabbits has appeared!");
    /** Source: SkyHanni CFStrayTracker.kt stray.goldenclick; OBSERVED */
    static final TextPattern STRAY_GOLDEN_CLICK = TextPattern.of("menu.chocolate_factory.stray_golden_click",
            GOLD + "You gained \\+5 +" + CHOC + " until the end of the SkyBlock year!",
            "You caught a stray Golden Rabbit! You gained +5 Chocolate until the end of the SkyBlock year!");
    /** Source: SkyHanni CFStrayTracker.kt stray.fish; OBSERVED */
    static final TextPattern STRAY_FISH = TextPattern.of("menu.chocolate_factory.stray_fish",
            "You caught a stray Fish the Rabbit!(?: You have already found Fish the Rabbit,"
                    + " so you received " + AMOUNT + "!|.*)",
            "You caught a stray Fish the Rabbit! You have already found Fish the Rabbit, so you received 55,935,257 Chocolate!",
            "You caught a stray Fish the Rabbit!");
    /** Source: recording 2026-12-14_09-51-05 slot 51 and SkyHanni CFDataLoader.kt hitman.availableeggs and Skyblocker ChocolateFactorySolver.java AVAILABLE_EGGS_PATTERN; VERIFIED */
    static final TextPattern HITMAN_EGGS = TextPattern.of("menu.chocolate_factory.hitman_eggs",
            "Available eggs: (?<eggs>\\d+)",
            "Available eggs: 15",
            "Available eggs: 0");
    /** Source: recording 2026-12-14_09-51-05 slot 51 and SkyHanni CFDataLoader.kt hitman.purchasedslots and Skyblocker ChocolateFactorySolver.java PURCHASED_SLOTS_PATTERN; VERIFIED */
    static final TextPattern HITMAN_SLOTS = TextPattern.of("menu.chocolate_factory.hitman_slots",
            "Purchased slots: (?<bought>\\d+)/(?<max>\\d+)",
            "Purchased slots: 15/28",
            "Purchased slots: 28/28",
            "Purchased slots: 0/22");
    /** Source: SkyHanni CFDataLoader.kt hitman.slotcooldown; OBSERVED */
    static final TextPattern HITMAN_SLOT_COOLDOWN = TextPattern.of("menu.chocolate_factory.hitman_slot_cooldown",
            "Slot cooldown: " + TIME,
            "Slot cooldown: 8m 6s");
    /** Source: SkyHanni CFDataLoader.kt hitman.allslotscooldown; OBSERVED */
    static final TextPattern HITMAN_ALL_SLOTS = TextPattern.of("menu.chocolate_factory.hitman_all_slots",
            "All slots in: " + TIME,
            "All slots in: 8h 8m 6s");
    /** The menu's title and its button in the factory. Source: SkyHanni HoppityApi.kt hitman.inventory; OBSERVED, the button VERIFIED in SBU 2026-12-14-menus */
    static final TextPattern HITMAN_TITLE = TextPattern.of("menu.rabbit_hitman.title",
            "Rabbit Hitman",
            "Rabbit Hitman");
    /** Source: SkyHanni HitmanSlots.kt hitman.slotcost; OBSERVED */
    static final TextPattern SLOT_COST = TextPattern.of("menu.rabbit_hitman.slot_cost",
            ".*Cost (?<coins>" + NUMBER + ") Coins.*",
            "Hitman can store more eggs you miss! Cost 20,000,000 Coins Click to purchase!");
    /** Source: SkyHanni HoppityEggsManager.kt egg.found.hitman; OBSERVED */
    static final TextPattern HITMAN_EGG = TextPattern.anchored("chat.hoppity.hitman_egg", "Hitman Egg",
            "HOPPITY'S HUNT You found a Hitman Egg!",
            "HOPPITY'S HUNT You found a Hitman Egg!");
    /** Source: SkyHanni HoppityApi.kt inventory.misc and CFApi.kt inventory.name; OBSERVED */
    static final TextPattern MILESTONE_TITLE = TextPattern.of("menu.chocolate_milestones.title",
            "Chocolate (?<kind>Factory|Shop) Milestones",
            "Chocolate Factory Milestones",
            "Chocolate Shop Milestones");
    /** Source: SkyHanni HoppityApi.kt rabbit.milestone; OBSERVED */
    static final TextPattern MILESTONE_NAME = TextPattern.of("menu.chocolate_milestones.name",
            "(?<number>\\d{1,2})(?:st|nd|rd|th) Chocolate Milestone",
            "1st Chocolate Milestone",
            "15th Chocolate Milestone",
            "22nd Chocolate Milestone");
    /** Source: SkyHanni HoppityApi.kt milestone.alltime; OBSERVED */
    static final TextPattern MILESTONE_ALL_TIME = TextPattern.of("menu.chocolate_milestones.all_time",
            "Reach " + SHORT + " all-time to.*",
            "Reach 300B Chocolate all-time to",
            "Reach 1k Chocolate all-time to unlock");
    /** Source: SkyHanni HoppityApi.kt milestone.shop; OBSERVED */
    static final TextPattern MILESTONE_SHOP = TextPattern.of("menu.chocolate_milestones.shop",
            "Spend " + SHORT + " in.*",
            "Spend 150B Chocolate in the",
            "Spend 2M Chocolate in the Chocolate");
    /** Source: SkyHanni HoppityApi.kt milestone.claimable; OBSERVED */
    static final TextPattern MILESTONE_CLAIMABLE = TextPattern.of("menu.chocolate_milestones.claimable",
            "Click to claim!",
            "Click to claim!");

    static String joined(List<String> lore) {
        return lore.stream().map(String::strip).filter(s -> !s.isEmpty()).collect(Collectors.joining(" "));
    }
}
