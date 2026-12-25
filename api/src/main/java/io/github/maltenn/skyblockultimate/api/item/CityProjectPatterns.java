package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Plain menu lines after the capture layer strips formatting. */
@Experimental
public final class CityProjectPatterns {
    private CityProjectPatterns() {}

    /** Source: SkyHanni CityProjectFeatures.kt; OBSERVED */
    public static final TextPattern PROJECT = TextPattern.of("fame.projects.project", "City Project", "City Project");
    /** Source: SkyHanni CityProjectFeatures.kt; OBSERVED */
    public static final TextPattern OPEN = TextPattern.of("fame.projects.open",
            "Contribute this component!", "Contribute this component!");
    /** Source: SkyHanni CityProjectFeatures.kt; OBSERVED */
    public static final TextPattern READY = TextPattern.of("fame.projects.ready",
            "Click to contribute!", "Click to contribute!");
    /** Source: SkyHanni CityProjectFeatures.kt; OBSERVED */
    public static final TextPattern COMPLETE = TextPattern.of("fame.projects.completed",
            "Project is (?:released|being built)!", "Project is being built!", "Project is released!");
    /** Source: SkyHanni CityProjectFeatures.kt; OBSERVED */
    public static final TextPattern AGAIN = TextPattern.of("fame.projects.contribute",
            "Contribute again: (?<time>.*)", "Contribute again: Soon!", "Contribute again: 1d 3h",
            "Contribute again: 0m", "Contribute again: 1h 30m");
    /** Source: SkyHanni CityProjectFeatures.kt (a duration after "Contribute again:"); OBSERVED */
    public static final TextPattern TIME = TextPattern.of("fame.projects.time",
            "(?i)(?:(?<days>\\d{1,3})d\\s*)?(?:(?<hours>\\d{1,3})h\\s*)?"
            + "(?:(?<minutes>\\d{1,3})m\\s*)?(?:(?<seconds>\\d{1,3})s)?", "1d 3h", "0m", "59m", "2h 3m 4s");
    /** Source: SkyHanni CityProjectFeatures.kt; OBSERVED */
    public static final TextPattern SOON = TextPattern.of("fame.projects.soon", ".*Soon!.*", "Soon!");
    /** Source: SkyHanni SlayerApi.kt, Skyblocker SlayerManager.java, live recording 2026-12-17; OBSERVED */
    public static final TextPattern FIGHT = TextPattern.of("sidebar.city.fight", "Slay the boss!", "Slay the boss!");
    /** Source: SkyHanni LoreCostUtils.kt, live recording 2026-12-17 ("Cost"); OBSERVED */
    public static final TextPattern HEADER = TextPattern.of("fame.projects.cost_header",
            "(?:Donation )?Costs?(?: to unlock)?(?::(?: +(?<inline>.+))?)?",
            "Cost", "Costs", "Cost:", "Cost: 5,000 Bits", "Cost to unlock: 50 Tokens", "Donation Cost:");
    private static final String NUMBER = "\\d[\\d,]*(?:\\.\\d+)?[kKmMbB]?";
    /** Source: SkyHanni LoreCostUtils.kt reads "50 Safari Essence" and "Gold medal x2"; the short, "+8x" and "8x" forms have no reference; UNVERIFIED */
    public static final TextPattern COST = TextPattern.of("fame.projects.material",
            "(?:[+]?(?<before>" + NUMBER + ")[x×]? +)?(?<name>[\\p{L}\\d][\\p{L}\\d '&.()_\\-]*?)"
            + "(?: +[x×] *(?<after>" + NUMBER + "))?",
            "50 Safari Essence", "50,000 Undead Essence", "Gold medal x2", "Enchanted Coal x1,024",
            "1.5k Coal", "5,000 Bits", "Diamond", "8x Enchanted Pork", "10x Glacite Jewel", "+8x Coal");
    /** Source: SkyHanni CityProjectFeatures.kt, live recording 2026-12-17; OBSERVED */
    public static final TextPattern BITS = TextPattern.of("fame.projects.bits", "(?i)bits?", "Bits", "Bit");
}
