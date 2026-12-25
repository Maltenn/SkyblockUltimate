package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** The chat lines that say a shard was found, moved or fused, whole and plain. See docs/game-state.md for reference coverage. */
@Experimental
public final class ShardLines {
    private ShardLines() {}

    private static final String NUMBER = "(?:[0-9]{1,9}|[0-9]{1,3}(?:,[0-9]{3}){1,2})";
    private static final String NAME = "(?<name>[A-Za-z][A-Za-z0-9 .’'&-]{0,59}) Shard";
    private static final String TRAILING = "(?: x(?<count>" + NUMBER + "))?";
    private static final String CREATURE = "[A-Za-z0-9 .’'&-]{1,60}";

    private static final String PLAYER = "[A-Za-z0-9_]{1,16}";

    /** Source: SkyHanni AttributeShardsData.kt; OBSERVED */
    public static final TextPattern HUNT = TextPattern.anchored("foraging.shards.hunt", "You caught",
            "(?:LASSO! )?You caught (?:an? )?(?:x(?<count>" + NUMBER + ") )?" + NAME + "s?!",
            "You caught a Cinderbat Shard!", "LASSO! You caught x2 Hideonleaf Shards!",
            "You caught x2 Bal Shards!",
            "You caught a Birries Shard!",
            "You caught an Invisibug Shard!",
            "You caught x2 Hideonleaf Shards!",
            "You caught x2 Voracious Spider Shards!");
    /** Source: SkyHanni AttributeShardsData.kt; OBSERVED */
    public static final TextPattern FISHING = TextPattern.anchored("foraging.shards.fishing", "CATCH!",
            "(?:\\p{Co} )?(?:[A-Z]+ ){1,3}CATCH! You caught (?:an? ){0,2}" + NAME + TRAILING + "!",
            "GOOD CATCH! You caught a Water Snake Shard!", "\uE002 GREAT CATCH! You caught Water Snake Shard x3!",
            "\uE025 GOOD CATCH! You caught Water Snake Shard x3!",
            "\uE025 GREAT CATCH! You caught Giant Water Bug Shard x3!",
            "\uE025 GOOD CATCH! You caught a Water Snake Shard!",
            // The game doubles the article for some names.
            "\uE025 GOOD CATCH! You caught an a Shinyfish Shard!");
    /** Source: SkyHanni AttributeShardsData.kt, SBO Tracker.kt; OBSERVED */
    public static final TextPattern LOOT_SHARE = TextPattern.anchored("foraging.shards.loot_share", "LOOT SHARE",
            "LOOT SHARE!? You received (?:an?|(?<count>" + NUMBER + ")x?) " + NAME
                    + "s? (?:for assisting (?<helped>" + PLAYER + ")|from (?<from>" + PLAYER + ") catching [^!]{1,80}"
                    + "|(?:for assisting|from) [^!]{1,100})!",
            "LOOT SHARE! You received 2x Birries Shards for assisting Finch!",
            "LOOT SHARE You received a Dreadwing Shard from Moss catching a Dreadwing!",
            "LOOT SHARE You received a Glacite Walker Shard for assisting Mealoan!",
            "LOOT SHARE You received 2 Mossybit Shards for assisting FallenYeti!",
            "LOOT SHARE! You received 2x Parakeet Shard from meowgirlemily catching a Parakeet!",
            "LOOT SHARE! You received an Areita Shard from VirulentNyx catching an Areita!");
    /** Source: SkyHanni AttributeShardsData.kt, SBO Tracker.kt; OBSERVED */
    public static final TextPattern CHARM = TextPattern.anchored("foraging.shards.charm", "CHARM!",
            "CHARM! You charmed the " + CREATURE + " and received (?<count>" + NUMBER + ") " + NAME + "s?!",
            "CHARM! You charmed the Haggard and received 1 Haggard Shard!",
            "CHARM! You charmed the Litterbug and received 12 Litterbug Shards!",
            "CHARM! You charmed the Haggard and received 3 Haggard Shards!",
            "CHARM! You charmed the Slug and received 1 Keeled Slug Shard!");
    /** Source: SkyHanni AttributeShardsData.kt; OBSERVED */
    public static final TextPattern CAPTURE = TextPattern.anchored("foraging.shards.capture", "CAPTURE!",
            "CAPTURE! You (?:caught an? " + CREATURE + " and gained|found " + CREATURE
                    + ",? and as a reward (?:he|she|they|it) gave you) (?:an?|(?<count>" + NUMBER + ")x) " + NAME + "s?!",
            "CAPTURE! You caught a Cinderbat and gained a Cinderbat Shard!",
            "CAPTURE! You found the Hideyho, and as a reward they gave you 4x Hideyho Shard!",
            "CAPTURE! You caught a Strongarm and gained a Strongarm Shard!",
            "CAPTURE! You caught a Gimmiegold and gained a Gimmiegold Shard!",
            "CAPTURE! You caught an Areita and gained an Areita Shard!",
            "CAPTURE! You caught a Solsnatcher and gained 2x Solsnatcher Shard!",
            "CAPTURE! You found Hideyho, and as a reward he gave you a Hideyho Shard!",
            "CAPTURE! You found Hideyho, and as a reward he gave you 4x Hideyho Shard!",
            "CAPTURE! You found the Hideyho, and as a reward it gave you 4x Hideyho Shard!");
    /** Source: SkyHanni AttributeShardsData.kt; OBSERVED */
    public static final TextPattern FLOOR = TextPattern.anchored("foraging.shards.floor", "FLOOR DROP!",
            "FLOOR DROP! You found " + NAME + " on the ground!",
            "FLOOR DROP! You found Mossybit Shard on the ground!",
            "FLOOR DROP! You found Litterbug Shard on the ground!",
            "FLOOR DROP! You found Solsnatcher Shard on the ground!");
    /** Source: SkyHanni AttributeShardsData.kt; OBSERVED */
    public static final TextPattern BOSS = TextPattern.anchored("foraging.shards.boss", "SHARD!",
            "SHARD! Your contribution earned you the " + NAME + "!",
            "SHARD! Your contribution earned you the End Stone Protector Shard!",
            "SHARD! Your contribution earned you the Loch Emperor Shard!");
    /** Source: SkyHanni AttributeShardsData.kt, SBO ShardStock.kt; OBSERVED */
    public static final TextPattern SENT = TextPattern.anchored("foraging.shards.sent", "Hunting Box",
            "You sent (?:an?|(?<count>" + NUMBER + ")) " + NAME + "s? to your Hunting Box\\.?",
            "You sent a Haggard Shard to your Hunting Box.", "You sent 1,204 Birries Shards to your Hunting Box.",
            "You sent an Invisibug Shard to your Hunting Box.",
            "You sent 6 Voracious Spider Shards to your Hunting Box.",
            "You sent a Voracious Spider Shard to your Hunting Box.",
            "You sent a Verdant Shard to your Hunting Box.",
            "You sent a Grove Shard to your Hunting Box.");
    /** Source: SkyHanni AttributeShardsData.kt; OBSERVED */
    public static final TextPattern FUSION = TextPattern.anchored("foraging.shards.fusion", "FUSION!",
            "FUSION! You obtained (?:an? )?" + NAME + TRAILING + "!(?: NEW!)?",
            "FUSION! You obtained a Dreadwing Shard!", "FUSION! You obtained Cinderbat Shard x2! NEW!",
            "FUSION! You obtained Bolt Shard x2!",
            "FUSION! You obtained Bolt Shard x2! NEW!",
            "FUSION! You obtained a Tadgang Shard!",
            "FUSION! You obtained a Tadgang Shard! NEW!");

    public static final List<TextPattern> ALL = List.of(HUNT, FISHING, LOOT_SHARE, CHARM, CAPTURE, FLOOR, BOSS, SENT, FUSION);

    /** How a shard came. */
    @Experimental
    public enum Source {
        HUNT(ShardLines.HUNT), FISHING(ShardLines.FISHING), LOOT_SHARE(ShardLines.LOOT_SHARE),
        CHARM(ShardLines.CHARM), CAPTURE(ShardLines.CAPTURE), FLOOR(ShardLines.FLOOR),
        BOSS(ShardLines.BOSS), SENT(ShardLines.SENT), FUSION(ShardLines.FUSION);

        private final TextPattern pattern;

        Source(TextPattern pattern) {
            this.pattern = pattern;
        }

        public TextPattern pattern() {
            return pattern;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public boolean catchEvent() {
            return this == HUNT || this == CAPTURE;
        }
    }

    /** @param by the player whose catch it was, for {@link Source#LOOT_SHARE}. Empty when the line does not say. */
    @Experimental
    public record Gain(String name, int count, Source source, String by) {
        public Gain(String name, int count, Source source) {
            this(name, count, source, "");
        }
    }

    private static String group(TextMatch match, String name) {
        String text = match.result().namedGroups().containsKey(name) ? match.group(name) : null;
        return text == null ? "" : text;
    }

    /** What a matched line says, or empty when its number makes no sense. */
    public static Optional<Gain> read(Source source, TextMatch match) {
        long count = 1;
        if (match.result().namedGroups().containsKey("count") && match.group("count") != null) {
            try {
                count = match.number("count");
            } catch (NumberFormatException invalid) {
                return Optional.empty();
            }
        }
        if (count < 1 || count > 10_000) return Optional.empty();
        String name = match.group("name").strip().replaceAll(" +", " ");
        return Optional.of(new Gain(name, (int) count, source, group(match, "helped") + group(match, "from")));
    }
}
