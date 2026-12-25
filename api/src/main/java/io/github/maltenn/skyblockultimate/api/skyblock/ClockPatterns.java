package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Chat and lore source: SkyHanni EnchantedClockHelper.kt, misc.eclock; OBSERVED. */
@Experimental
public final class ClockPatterns {
    private static final String PREFIX = "TIME WARP! You have successfully warped time for your ";
    public static final TextPattern USED = TextPattern.anchored("chat.enchanted_clock.used", "TIME WARP!",
            "^" + PREFIX + "(?<boost>.+)!$", PREFIX + "Chocolate Factory!", PREFIX + "minions!",
            PREFIX + "forges!", PREFIX + "aging items!", PREFIX + "training pets!",
            PREFIX + "pets being taken care of by Kat!");
    public static final TextPattern STATUS = TextPattern.of("menu.enchanted_clock.status",
            "Status: (?<state>READY|PROBLEM|CHARGING)", "Status: CHARGING", "Status: PROBLEM", "Status: READY");
    public static final TextPattern COOLDOWN = TextPattern.of("menu.enchanted_clock.cooldown",
            "On cooldown: (?<count>[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+) (?<unit>hour|minute)s?",
            "On cooldown: 20 hours", "On cooldown: 41 minutes", "On cooldown: 0 minutes",
            "On cooldown: 1 hour", "On cooldown: 1 minute", "On cooldown: 1,200 minutes");

    /**
     * The six names of SkyHanni's misc/EnchantedClock.json (Minions, Chocolate Factory, Pet Training, Pet Sitter,
     * Aging Items, Forge); OBSERVED. Greenhouse and the other spellings have no reference, so a name is never a
     * condition for finding a status item.
     */
    public static final TextPattern ACTIVITY = TextPattern.of("menu.enchanted_clock.activity",
            "(?i)(?<minions>Minions)|(?<chocolatefactory>Chocolate Factory)|(?<forge>(?:The )?Forges?)"
                    + "|(?<aging>Aging Items)|(?<pettraining>Pet Training|Fann|Training Pets)"
                    + "|(?<petsitter>Pet Sitter|Kat|Pets being taken care of by Kat)|(?<greenhouse>Greenhouse)",
            "Minions", "Chocolate Factory", "Forge", "The Forge", "Aging Items", "Pet Training", "Fann",
            "Pet Sitter", "Kat", "Greenhouse");

    private ClockPatterns() {}
}
