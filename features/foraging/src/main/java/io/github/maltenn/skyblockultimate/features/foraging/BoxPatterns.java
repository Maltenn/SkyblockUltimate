package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Provisional whole-line menu patterns. See docs/game-state.md for capture status. */
public final class BoxPatterns {
    private BoxPatterns() {}

    private static final String PREFIX = "menu.hunting_box.";
    private static final String NUMBER = "(?:[0-9]{1,10}|[0-9]{1,3}(?:,[0-9]{3}){1,3})";
    private static final String COUNTER = "[\\[(](?<page>[1-9]\\d{0,2})\\s*/\\s*(?<pages>[1-9]\\d{0,2})[\\])]";

    public static final TextPattern TITLE = TextPattern.of(PREFIX + "title",
            "Hunting Box|(?=Hunting Box |.* Hunting Box$)(?:Hunting Box )?" + COUNTER + "(?: Hunting Box)?",
            "Hunting Box", "(2/5) Hunting Box", "Hunting Box [1/3]");
    public static final TextPattern OWNED = TextPattern.of(PREFIX + "owned",
            "(?i)Owned: *(?<count>" + NUMBER + ")(?: Shards?)?", "Owned: 1 Shard", "Owned: 2,041 Shards");
    public static final TextPattern SYPHON = TextPattern.of(PREFIX + "syphon",
            "(?i)Syphon (?<need>" + NUMBER + ")(?: more)? shards? to (?<goal>level up|unlock)(?: [^.!]{1,60})?[.!]?",
            "Syphon 2 more shards to level up!", "Syphon 1 Shard to unlock this attribute.");
    public static final TextPattern ATTRIBUTE = TextPattern.of(PREFIX + "attribute",
            "(?<attribute>[\\p{L}][\\p{L} '’&-]{0,59}?)(?: (?<level>VIII|VII|VI|IV|IX|III|II|I|V|X))?"
                    + " [\\[(](?<skill>[\\p{L} ]{1,30})[\\])]",
            "Forest Wisdom VII (Foraging)", "Deep Waters [Fishing]");
    public static final TextPattern REQUIRES = TextPattern.of(PREFIX + "requires",
            "(?i)(?:[✖❌⚠] )?(?:Requires? |You need )(?:a )?Hunting(?: (?:Skill )?Level)?"
                    + "(?: (?:of )?(?<level>[0-9]{1,2}|[IVX]{1,5}))?(?: [^.!]{1,64})?[.!]?",
            "Requires Hunting Level 15!", "✖ Requires Hunting X to syphon!");
    public static final TextPattern MAXED = TextPattern.of(PREFIX + "maxed",
            "(?i)(?:Attribute )?Max(?:imum|ed)?(?: out)?(?: level)?(?: reached)?[.!]?",
            "MAX LEVEL", "Attribute maxed out!");
    public static final TextPattern CODE = TextPattern.of(PREFIX + "code",
            "(?i)(?:Shard (?:ID|Code): )?#?(?<letter>[CUREL])\\d{1,4}", "C12", "Shard ID: L4");
    public static final TextPattern RARITY = TextPattern.of(PREFIX + "rarity",
            "(?i)(?:Rarity: )?(?<rarity>common|uncommon|rare|epic|legendary)(?: (?:attribute )?shard)?",
            "UNCOMMON SHARD", "LEGENDARY");
    public static final TextPattern SEARCH = TextPattern.of(PREFIX + "search",
            "(?i)(?:Current (?:search|query|filter)|Search(?:ing for)?|Query): +(?!(?:none|off|all|empty|\"\"|''|\\(none\\))$).{1,80}",
            "Current Search: snake", "Searching for: 'bat'");
    public static final TextPattern NAME = TextPattern.of(PREFIX + "name",
            "(?i)(?<name>[\\p{L}\\d][\\p{L}\\d '’.-]{0,79}?)(?: shards?)?(?: [x×]" + NUMBER + ")?",
            "Water Snake Shard x12", "Cinderbat");

    public static final List<TextPattern> ALL = List.of(TITLE, OWNED, SYPHON, ATTRIBUTE, REQUIRES,
            MAXED, CODE, RARITY, SEARCH, NAME);
}
