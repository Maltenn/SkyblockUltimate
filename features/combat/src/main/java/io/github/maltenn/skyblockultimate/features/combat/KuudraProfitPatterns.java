package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class KuudraProfitPatterns {
    private KuudraProfitPatterns() {}

    /** Source: Odin Vesuvius.kt (gold and light purple star runs); OBSERVED */
    static final TextPattern STAR_TOKEN = TextPattern.of("menu.combat.kuudra_profit.star_token",
            "§[0-9A-FK-ORa-fk-or]|✪+", "§6", "§d", "✪", "✪✪✪");

    private static final String COUNT = "(?: x(?<amount>[0-9][0-9,]*))?";
    /** Source: Skyblocker ChestValue.java and SkyHanni InstanceChestAPI.kt; OBSERVED */
    static final TextPattern CHEST_TITLE = TextPattern.anchored("menu.combat.kuudra_profit.chest_title", " Chest",
            "(?<kind>Paid|Free) Chest(?: Chest)?",
            "Paid Chest", "Paid Chest Chest", "Free Chest", "Free Chest Chest");
    /** Source: SkyHanni InstanceChestAPI.kt kuudrachest; OBSERVED */
    static final TextPattern CHEST_ICON = TextPattern.of("menu.combat.kuudra_profit.chest_icon",
            "(?<kind>Paid|Free)(?: Chest)?",
            "Paid Chest", "Paid", "Free Chest", "Free");
    /** Source: SkyHanni InstanceChestAPI.kt runname and CroesusChestTracker.kt; OBSERVED */
    static final TextPattern RUN_TIER = TextPattern.of("menu.combat.kuudra_profit.run_tier",
            "(?<tier>Basic|Hot|Burning|Fiery|Infernal)(?: Tier)?",
            "Infernal Tier", "Infernal", "Basic Tier", "Hot Tier");
    /** Source: Skyblocker CroesusProfit.java; OBSERVED */
    static final TextPattern CONTENTS = TextPattern.anchored("menu.combat.kuudra_profit.contents", "Contents",
            "Contents:?",
            "Contents", "Contents:");
    /** Source: Odin Vesuvius.kt; OBSERVED */
    static final TextPattern COST = TextPattern.anchored("menu.combat.kuudra_profit.cost", "Cost",
            "Cost:?",
            "Cost");
    /** Source: Skyblocker ChestValue.java KUUDRA_KEYS; OBSERVED */
    static final TextPattern KEY = TextPattern.anchored("menu.combat.kuudra_profit.key", "Kuudra Key",
            "(?:(?<tier>Hot|Burning|Fiery|Infernal) )?Kuudra Key",
            "Kuudra Key", "Hot Kuudra Key", "Burning Kuudra Key", "Fiery Kuudra Key", "Infernal Kuudra Key");
    /** Source: SkyHanni InstanceChestProfit.kt croesuscost; OBSERVED */
    static final TextPattern FREE = TextPattern.anchored("menu.combat.kuudra_profit.free", "FREE",
            "FREE",
            "FREE");
    /** Source: SkyHanni InstanceChestProfit.kt alreadyopened; OBSERVED */
    static final TextPattern OPENED = TextPattern.anchored("menu.combat.kuudra_profit.opened", "Already opened!",
            "Already opened!",
            "Already opened!");
    /** Source: Odin Vesuvius.kt; OBSERVED */
    static final TextPattern BLOCKED = TextPattern.anchored("menu.combat.kuudra_profit.blocked", "Can't open another chest!",
            "Can't open another chest!",
            "Can't open another chest!");
    /** Source: Odin Vesuvius.kt; OBSERVED */
    static final TextPattern CLICK = TextPattern.anchored("menu.combat.kuudra_profit.click", "Click to open!",
            "Click to open!",
            "Click to open!");
    /** Source: SkyHanni InstanceChestProfit.kt essence and Skyblocker ChestValue.java; OBSERVED */
    static final TextPattern ESSENCE = TextPattern.anchored("menu.combat.kuudra_profit.essence", " Essence",
            "(?<type>[A-Za-z]+) Essence" + COUNT,
            "Crimson Essence x250", "Crimson Essence x2000", "Crimson Essence", "Wither Essence x8", "Undead Essence x10");
    /** Source: Skyblocker ChestValue.java and Odin Vesuvius.kt (shape only, no literal example); OBSERVED */
    static final TextPattern TEETH = TextPattern.anchored("menu.combat.kuudra_profit.teeth", "Kuudra Teeth",
            "Kuudra Teeth" + COUNT,
            "Kuudra Teeth x2", "Kuudra Teeth");
    /** Source: Skyblocker ChestValue.java and Odin Vesuvius.kt (shape only, no literal example); OBSERVED */
    static final TextPattern PEARL = TextPattern.anchored("menu.combat.kuudra_profit.pearl", "Heavy Pearl",
            "Heavy Pearl" + COUNT,
            "Heavy Pearl x3", "Heavy Pearl");
    /** Source: SkyHanni InstanceChestProfit.kt attributeshard and Odin Vesuvius.kt; OBSERVED */
    static final TextPattern SHARD = TextPattern.anchored("menu.combat.kuudra_profit.shard", " Shard",
            "(?!Reroll Shard)(?<name>[A-Za-z' ]+) Shard" + COUNT,
            "Kraken Shard x1", "Apex Dragon Shard x1", "Hellwisp Shard");
    /** Source: SkyHanni InstanceChestProfit.kt fakeitemname; OBSERVED */
    static final TextPattern REROLL = TextPattern.anchored("menu.combat.kuudra_profit.reroll", "Reroll Shard",
            "Reroll Shard",
            "Reroll Shard");
    /** Source: Skyblocker CroesusProfit.java; OBSERVED */
    static final TextPattern BOOK = TextPattern.anchored("menu.combat.kuudra_profit.book", "Enchanted Book (",
            "Enchanted Book \\((?<name>[A-Za-z' ]+) (?<level>[IVXLCDM]+)\\)",
            "Enchanted Book (Fatal Tempo I)", "Enchanted Book (Inferno I)", "Enchanted Book (Strong Vitality III)");
    /** Source: Skyblocker ChestValue.java and Odin KuudraTracker.kt; OBSERVED */
    static final TextPattern DROP = TextPattern.of("menu.combat.kuudra_profit.drop",
            "(?:([0-9][0-9,]*) *x +)?(.+?)(?: x([0-9][0-9,]*))?",
            "Crimson Chestplate", "Burning Kuudra Core", "Mandraa x2", "2 x Mandraa");
    /** Source: Skyblocker ChestValue.java; OBSERVED */
    static final TextPattern BUTTON = TextPattern.anchored("menu.combat.kuudra_profit.button", " Chest",
            "(?:Open Reward|Reroll) Chest", "Open Reward Chest", "Reroll Chest");
    /** Source: SkyHanni CroesusChestTracker.kt, on the Reroll Chest button; OBSERVED */
    static final TextPattern REROLLED = TextPattern.anchored("menu.combat.kuudra_profit.rerolled", "already rerolled",
            "You already rerolled a chest!",
            "You already rerolled a chest!");
    /** Source: Skyblocker ChestValue.java; OBSERVED */
    static final TextPattern REROLL_BUTTON = TextPattern.of("menu.combat.kuudra_profit.reroll_button",
            "Reroll Chest",
            "Reroll Chest");
    /** Source: Odin KuudraTracker.kt; OBSERVED */
    static final TextPattern CANNOT_AFFORD = TextPattern.of("chat.combat.kuudra_profit.cannot_afford",
            "You cannot afford this!",
            "You cannot afford this!");

    /** Source: Odin Vesuvius.kt; OBSERVED */
    static final TextPattern RUN = TextPattern.of("menu.combat.kuudra_profit.run",
            "Kuudra's Hollow",
            "Kuudra's Hollow");
    /** Source: Odin Vesuvius.kt; OBSERVED */
    static final TextPattern FINISHED = TextPattern.of("menu.combat.kuudra_profit.finished",
            "No more chests to open!",
            "No more chests to open!");

    static final List<TextPattern> ALL = List.of(CHEST_TITLE, CHEST_ICON, RUN_TIER, CONTENTS, COST, KEY,
            FREE, OPENED, BLOCKED, CLICK, ESSENCE, TEETH, PEARL, SHARD, REROLL, BOOK, DROP, BUTTON, CANNOT_AFFORD,
            STAR_TOKEN, RUN, FINISHED, REROLLED, REROLL_BUTTON);
}
