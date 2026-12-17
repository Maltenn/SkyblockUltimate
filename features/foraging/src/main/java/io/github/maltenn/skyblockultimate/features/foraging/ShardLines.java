package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Whole-line guesses until live captures confirm the wording. */
public final class ShardLines {
    private ShardLines() {}

    private static final String NUMBER = "(?:[0-9]{1,9}|[0-9]{1,3}(?:,[0-9]{3}){1,2})";
    private static final String NAME = "(?<name>[A-Za-z][A-Za-z '’-]{0,39}) Shard";
    private static final String TRAILING = "(?: x(?<count>" + NUMBER + "))?";
    private static final String CREATURE = "[A-Za-z '’-]{1,60}";

    public static final TextPattern HUNT = TextPattern.anchored("foraging.shards.hunt", "You caught",
            "(?:LASSO! )?You caught (?:an?|x(?<count>" + NUMBER + ")) " + NAME + "s?!",
            "You caught a Cinderbat Shard!", "LASSO! You caught x2 Hideonleaf Shards!");
    public static final TextPattern FISHING = TextPattern.anchored("foraging.shards.fishing", "CATCH!",
            "(?:\\p{Co} )?(?:GOOD|GREAT) CATCH! You caught (?:an? )?" + NAME + TRAILING + "!",
            "GOOD CATCH! You caught a Water Snake Shard!", "\uE002 GREAT CATCH! You caught Water Snake Shard x3!");
    public static final TextPattern LOOT_SHARE = TextPattern.anchored("foraging.shards.loot_share", "LOOT SHARE",
            "LOOT SHARE!? You received (?:an?|(?<count>" + NUMBER + ")x?) " + NAME
                    + "s? (?:for assisting [^!]{1,40}|from [^!]{1,40} catching " + CREATURE + ")!",
            "LOOT SHARE! You received 2x Birries Shards for assisting Finch!",
            "LOOT SHARE You received a Dreadwing Shard from Moss catching a Dreadwing!");
    public static final TextPattern CHARM = TextPattern.anchored("foraging.shards.charm", "CHARM!",
            "CHARM! You charmed the " + CREATURE + " and received (?<count>" + NUMBER + ") " + NAME + "s?!",
            "CHARM! You charmed the Haggard and received 1 Haggard Shard!",
            "CHARM! You charmed the Litterbug and received 12 Litterbug Shards!");
    public static final TextPattern CAPTURE = TextPattern.anchored("foraging.shards.capture", "CAPTURE!",
            "CAPTURE! You (?:caught an? " + CREATURE + " and gained|found " + CREATURE
                    + ", and as a reward (?:he|she|they|it) gave you) (?:an?|(?<count>" + NUMBER + ")x) " + NAME + "s?!",
            "CAPTURE! You caught a Cinderbat and gained a Cinderbat Shard!",
            "CAPTURE! You found the Hideyho, and as a reward they gave you 4x Hideyho Shard!");
    public static final TextPattern FLOOR = TextPattern.anchored("foraging.shards.floor", "FLOOR DROP!",
            "FLOOR DROP! You found " + NAME + " on the ground!",
            "FLOOR DROP! You found Mossybit Shard on the ground!",
            "FLOOR DROP! You found Litterbug Shard on the ground!");
    public static final TextPattern BOSS = TextPattern.anchored("foraging.shards.boss", "SHARD!",
            "SHARD! Your contribution earned you the " + NAME + "!",
            "SHARD! Your contribution earned you the End Stone Protector Shard!",
            "SHARD! Your contribution earned you the Loch Emperor Shard!");
    public static final TextPattern SENT = TextPattern.anchored("foraging.shards.sent", "Hunting Box",
            "You sent (?:an?|(?<count>" + NUMBER + ")) " + NAME + "s? to your Hunting Box\\.",
            "You sent a Haggard Shard to your Hunting Box.", "You sent 1,204 Birries Shards to your Hunting Box.");
    public static final TextPattern FUSION = TextPattern.anchored("foraging.shards.fusion", "FUSION!",
            "FUSION! You obtained (?:an? )?" + NAME + TRAILING + "!(?: NEW!)?",
            "FUSION! You obtained a Dreadwing Shard!", "FUSION! You obtained Cinderbat Shard x2! NEW!");

    public static final List<TextPattern> ALL = List.of(HUNT, FISHING, LOOT_SHARE, CHARM, CAPTURE, FLOOR, BOSS, SENT, FUSION);

    enum Source {
        HUNT(ShardLines.HUNT), FISHING(ShardLines.FISHING), LOOT_SHARE(ShardLines.LOOT_SHARE),
        CHARM(ShardLines.CHARM), CAPTURE(ShardLines.CAPTURE), FLOOR(ShardLines.FLOOR),
        BOSS(ShardLines.BOSS), SENT(ShardLines.SENT), FUSION(ShardLines.FUSION);

        private final TextPattern pattern;

        Source(TextPattern pattern) {
            this.pattern = pattern;
        }

        TextPattern pattern() {
            return pattern;
        }

        String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        boolean catchEvent() {
            return this == HUNT || this == CAPTURE;
        }
    }

    record Gain(String name, int count, Source source) {}

    static Optional<Gain> read(Source source, TextMatch match) {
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
        return Optional.of(new Gain(name, (int) count, source));
    }
}
