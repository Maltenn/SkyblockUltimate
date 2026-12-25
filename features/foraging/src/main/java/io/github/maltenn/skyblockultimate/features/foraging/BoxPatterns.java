package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Whole-line menu patterns. See docs/game-state.md for capture status. */
public final class BoxPatterns {
    private BoxPatterns() {}

    private static final String PREFIX = "menu.hunting_box.";
    private static final String NUMBER = "(?:[0-9]{1,10}|[0-9]{1,3}(?:,[0-9]{3}){1,3})";
    private static final String COUNTER = "[\\[(](?<page>[1-9]\\d{0,2})\\s*/\\s*(?<pages>[1-9]\\d{0,2})[\\])]";

    /** Source: live recording 2026-12-14; SkyHanni AttributeShardsData.kt; VERIFIED */
    public static final TextPattern TITLE = TextPattern.of(PREFIX + "title",
            "Hunting Box|(?=Hunting Box |.* Hunting Box$)(?:Hunting Box )?" + COUNTER + "(?: Hunting Box)?",
            "Hunting Box", "(2/5) Hunting Box", "Hunting Box [1/3]",
            "(1/3) Hunting Box",
            "(10/13) Hunting Box");
    /** Source: live recording 2026-12-14; SkyHanni AttributeShardsData.kt, SBO ShardStock.kt; VERIFIED */
    public static final TextPattern OWNED = TextPattern.of(PREFIX + "owned",
            "(?i)Owned: *(?<count>" + NUMBER + ")(?: Shards?)?", "Owned: 1 Shard", "Owned: 2,041 Shards",
            "Owned: 3 Shards",
            "Owned: 71 Shards",
            "Owned: 1,729 Shards");
    /** Source: live recording 2026-12-14; SBO ShardStock.kt; VERIFIED */
    static final TextPattern OWNED_PREFIX = TextPattern.of(PREFIX + "owned_prefix",
            "(?i)Owned:.*", "Owned: 1 Shard", "Owned: 1,729 Shards");
    /** Source: SkyHanni AttributeShardsData.kt, Skyblocker HuntingBoxHelper.java; OBSERVED */
    public static final TextPattern SYPHON = TextPattern.of(PREFIX + "syphon",
            "(?i)Syphon (?<need>" + NUMBER + ")(?: more(?: shards?)?| shards?) to (?<goal>level up|unlock)(?: [^.!]{1,60})?[.!]?",
            "Syphon 2 more shards to level up!", "Syphon 1 Shard to unlock this attribute.",
            "Syphon 1 shard to unlock!",
            "Syphon 1 shard to level up!",
            "Syphon 3 shards to level up!",
            "Syphon 2 more to level up!");
    /** Source: live recording 2026-12-14; SkyHanni AttributeShardsData.kt; VERIFIED */
    public static final TextPattern ATTRIBUTE = TextPattern.of(PREFIX + "attribute",
            "(?<attribute>[\\p{L}0-9][\\p{L}0-9 .'’&-]{0,59}?)(?: (?<level>VIII|VII|VI|IV|IX|III|II|I|V|X))?"
                    + " [\\[(](?<skill>[\\p{L} ]{1,30})[\\])]",
            "Forest Wisdom VII (Foraging)", "Deep Waters [Fishing]",
            "Veil (Combat)",
            "Yummy X (Foraging)",
            "Nocturnal Animal X (Foraging)");
    /**
     * Source: Skyblocker HuntingBoxHelper.java, which only proves that the last line starts with "Requires"; OBSERVED.
     * The Hunting level wordings: no reference; UNVERIFIED
     */
    public static final TextPattern REQUIRES = TextPattern.of(PREFIX + "requires",
            "(?i)(?:[✖❌⚠] )?(?:(?:Requires? |You need )(?:a )?Hunting(?: (?:Skill )?Level)?"
                    + "(?: (?:of )?(?<level>[0-9]{1,2}|[IVX]{1,5}))?(?: [^.!]{1,64})?[.!]?|(?<other>Requires .+))",
            "Requires Hunting Level 15!", "✖ Requires Hunting X to syphon!");
    /** Source: live recording 2026-12-14 ("Attribute Maxed!"); the other wordings: no reference; VERIFIED */
    public static final TextPattern MAXED = TextPattern.of(PREFIX + "maxed",
            "(?i)(?:Attribute )?Max(?:imum|ed)?(?: out)?(?: level)?(?: reached)?[.!]?",
            "Attribute Maxed!", "MAX LEVEL", "Attribute maxed out!");
    /** Source: no reference (Skyblocker reads the code inside the RARITY line instead); UNVERIFIED */
    public static final TextPattern CODE = TextPattern.of(PREFIX + "code",
            "(?i)(?:Shard (?:ID|Code): )?#?(?<letter>[CUREL])\\d{1,4}", "C12", "Shard ID: L4");
    /**
     * Source: live recording 2026-12-14 ("COMMON FOREST SHARD (ID C4)"); Skyblocker AttributesDebug.java, also for
     * the Attribute Menu line "Rarity: word"; VERIFIED
     */
    public static final TextPattern RARITY = TextPattern.of(PREFIX + "rarity",
            "(?i)(?:Rarity: )?(?<rarity>common|uncommon|rare|epic|legendary)"
                    + "(?: (?:[\\p{L} ]{1,30} )?(?:attribute )?shard(?: \\(ID [A-Z0-9]{1,6}\\))?)?",
            "UNCOMMON SHARD", "LEGENDARY", "Rarity: Legendary", "RARE WATER SHARD (ID R4)",
            "UNCOMMON FOREST SHARD (ID U12)", "COMMON FOREST SHARD (ID C4)");
    /** Source: SkyHanni AttributeShardsData.kt ("Query: ..."); OBSERVED. The other wordings: no reference; UNVERIFIED */
    public static final TextPattern SEARCH = TextPattern.of(PREFIX + "search",
            "(?i)Query: .+|(?:Current (?:search|query|filter)|Search(?:ing for)?): +(?!(?:none|off|all|empty|\"\"|''|\\(none\\))$).{1,80}",
            "Current Search: snake", "Searching for: 'bat'",
            "Query: hey",
            "Query: Voracious Spider");
    /** Source: live recording 2026-12-14; SBO ShardStock.kt; VERIFIED */
    public static final TextPattern NAME = TextPattern.of(PREFIX + "name",
            "(?i)(?<name>[\\p{L}\\d][\\p{L}\\d '’.-]{0,79}?)(?: shards?)?(?: [x×]" + NUMBER + ")?",
            "Water Snake Shard x12", "Cinderbat",
            "Sylvan Shard");

    public static final List<TextPattern> ALL = List.of(TITLE, OWNED, OWNED_PREFIX, SYPHON, ATTRIBUTE, REQUIRES,
            MAXED, CODE, RARITY, SEARCH, NAME);
}
