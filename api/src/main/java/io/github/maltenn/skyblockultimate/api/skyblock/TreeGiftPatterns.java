package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Plain game text from SkyHanni ForagingTrackerLegacy.kt, plus separately catalogued variants. */
@Experimental
public final class TreeGiftPatterns {
    private TreeGiftPatterns() {}

    private static final String KEY = "foraging.tree_gift.";
    private static final String NUMBER = "[0-9][0-9,]{0,12}(?:\\.\\d{1,3})?[kKmM]?";
    private static final String PERCENT = "\\d{1,3}(?:\\.\\d+)?%";
    private static final String ITEM = "(?<item>[^:\\[\\]\\r\\n>]{1,100}?)";
    private static final String AMOUNT = "\\s*x?(?:(?<min>" + NUMBER + ")-)?(?<count>" + NUMBER + ")";

    public static final TextPattern BORDER = TextPattern.of(KEY + "border", "\\s*▬{64}\\s*", "▬".repeat(64));
    public static final TextPattern REWARDS = TextPattern.of(KEY + "rewards",
            "\\+(?<count>" + NUMBER + ") rewards? gained!(?: \\(hover\\))?",
            "+5 rewards gained! (hover)", "+0 rewards gained!");
    public static final TextPattern LOOT = TextPattern.of(KEY + "loot",
            "(?!Desert Whispers)" + ITEM + AMOUNT,
            "Forest Essence x4", "Forest Essence x12", "Forest Whispers x40", "Forest Whispers x100",
            "Foraging Experience x1,000", "HOTF Experience x10", "Tender Wood x0-2", "Vinesap x0-3");
    public static final TextPattern CHANCE = TextPattern.of(KEY + "chance", ITEM + " \\(" + PERCENT + "\\)",
            "Signal Enhancer (0.4%)");
    public static final TextPattern BONUS = TextPattern.of(KEY + "bonus", "BONUS GIFT", "BONUS GIFT");
    public static final TextPattern DROP = TextPattern.of(KEY + "drop", ITEM + " \\(" + PERCENT + "\\)",
            "Stretching Sticks (20%)", "Enchanted Book (First Impression I) (0.4%)", "Sweep Booster (1%)",
            "Foraging Wisdom Booster (0.5%)", "Enchanted Book (Missile I) (0.2%)", "Tree the Fish (0.05%)",
            "Chameleon (0.08%)", "Enchanted Book (Karma I) (0.02%)");
    public static final TextPattern BOOK = TextPattern.of(KEY + "book",
            "Enchanted Book \\((?<title>.+ [IVXLCDM]+)\\)", "Enchanted Book (First Impression I)",
            "Enchanted Book (Missile I)", "Enchanted Book (Karma I)");
    public static final TextPattern PHANTOM = TextPattern.of(KEY + "phantom",
            "A [a-zA-Z ]+ fell from the Tree!", "A Phanpyre fell from the Tree!",
            "A Phanflare fell from the Tree!", "A Dreadwing fell from the Tree!");

    // Skysoft ProfitDropMessages.kt accepts these forms but supplies no captured examples.
    public static final TextPattern MULTIPLE = TextPattern.of(KEY + "multiple",
            "BONUS GIFT \\(\\d+\\)", "BONUS GIFT (2)");
    public static final TextPattern VARIANT = TextPattern.of(KEY + "variant",
            ITEM + " \\(" + PERCENT + "(?: - " + PERCENT + ")?\\)(?: \\(\\d+\\))?",
            "Tree the Fish (0.1% - 0.4%)", "Chameleon (0.08%) (2)");
    public static final TextPattern DESERT = TextPattern.of(KEY + "desert",
            "(?<item>Desert Whispers)" + AMOUNT, "Desert Whispers x75");
    public static final TextPattern HELIX = TextPattern.of(KEY + "helix",
            "You helped cut [\\d.]+% of the Helix Tree\\.", "You helped cut 100% of the Helix Tree.");
    public static final TextPattern RUNE = TextPattern.of(KEY + "rune", "◆ (?<name>.+)", "◆ Fading White Rune I");
}
