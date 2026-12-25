package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.api.skyblock.ShardLines.Source.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.ShardLines;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.skyblock.ShardLines.Gain;
import io.github.maltenn.skyblockultimate.api.skyblock.ShardLines.Source;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ShardLinesTest {
    private static Optional<Gain> read(Source source, String text) {
        var pattern = source.pattern();
        var matcher = pattern.compiled().matcher(text);
        assertTrue(matcher.matches(), text);
        return ShardLines.read(source, new TextMatch(pattern, text, matcher.toMatchResult()));
    }

    @Test void examplesMatchExactlyOneSource() {
        for (var source : Source.values()) {
            var pattern = source.pattern();
            assertTrue(pattern.examples().size() >= 2);
            for (String text : pattern.examples()) {
                assertTrue(read(source, text).isPresent());
                assertEquals(List.of(pattern), ShardLines.ALL.stream()
                        .filter(p -> p.compiled().matcher(text).matches()).toList());
            }
        }
    }

    private static void check(Source source, String text, String name, int count) {
        var gain = read(source, text).orElseThrow();
        assertEquals(new Gain(name, count, source), new Gain(gain.name(), gain.count(), gain.source()));
    }

    @Test void quantitiesAndNames() {
        check(HUNT, "You caught an Inkling Shard!", "Inkling", 1);
        check(HUNT, "LASSO! You caught x2 Birries Shards!", "Birries", 2);
        check(FISHING, "\uE004 GOOD CATCH! You caught Water  Snake Shard x3!", "Water Snake", 3);
        check(LOOT_SHARE, "LOOT SHARE! You received 2x Haggard Shards for assisting Blue!", "Haggard", 2);
        check(LOOT_SHARE, "LOOT SHARE You received 2 Birries Shards from Blue catching a Birries!", "Birries", 2);
        check(CHARM, "CHARM! You charmed the Haggard and received 12 Haggard Shards!", "Haggard", 12);
        check(CAPTURE, "CAPTURE! You caught a Birries and gained 2x Birries Shard!", "Birries", 2);
        check(CAPTURE, "CAPTURE! You found Hideyho, and as a reward it gave you a Hideyho Shard!", "Hideyho", 1);
        check(FLOOR, "FLOOR DROP! You found Mossybit Shard on the ground!", "Mossybit", 1);
        check(BOSS, "SHARD! Your contribution earned you the End Stone Protector Shard!", "End Stone Protector", 1);
        check(SENT, "You sent 1,204 Birries Shards to your Hunting Box.", "Birries", 1204);
        check(FUSION, "FUSION! You obtained Water Snake Shard x2! NEW!", "Water Snake", 2);
        assertTrue(read(HUNT, "You caught x0 Birries Shards!").isEmpty());
        assertTrue(read(HUNT, "You caught x10,001 Birries Shards!").isEmpty());
    }

    @Test void lootShareNamesWhoCaughtIt() {
        assertEquals("Finch", read(LOOT_SHARE, "LOOT SHARE! You received 2x Birries Shards for assisting Finch!").orElseThrow().by());
        assertEquals("VirulentNyx", read(LOOT_SHARE,
                "LOOT SHARE! You received an Areita Shard from VirulentNyx catching an Areita!").orElseThrow().by());
        assertEquals("", read(LOOT_SHARE, "LOOT SHARE You received a Birries Shard from a friend of yours!").orElseThrow().by());
        assertEquals("", read(HUNT, "You caught an Inkling Shard!").orElseThrow().by());
    }

    @Test void unrelated() {
        for (String line : List.of("You caught a Raw Fish!", "GOOD CATCH! You caught 4x Enchanted Raw Fish!",
                "Party > [MVP+] Name: You caught a Cinderbat Shard!", "\uE003 You caught a Cinderbat Shard!",
                "[NPC] Hunter: CHARM! You charmed the Haggard and received 1 Haggard Shard!",
                "Prismarine Shard", "Syphon 3 shards to level up!")) {
            for (var pattern : ShardLines.ALL) assertFalse(pattern.compiled().matcher(line).matches(), line);
        }
    }

    @Test void optionalArticlesCatchQualityAndTransferPunctuation() {
        check(HUNT, "You caught x2 Bal Shards!", "Bal", 2);
        check(HUNT, "You caught Birries Shard!", "Birries", 1);
        check(FISHING, "\uE025 OUTSTANDING CATCH! You caught Giant Water Bug Shard x3!", "Giant Water Bug", 3);
        check(CAPTURE, "CAPTURE! You found Hideyho and as a reward she gave you 4x Hideyho Shard!", "Hideyho", 4);
        check(LOOT_SHARE, "LOOT SHARE! You received an Areita Shard from Alex!", "Areita", 1);
        check(SENT, "You sent a Grove Shard to your Hunting Box", "Grove", 1);
        check(CHARM, "CHARM! You charmed the Slug and received 1 Keeled Slug Shard!", "Keeled Slug", 1);
    }

    @Test void aDoubledArticleIsNotPartOfTheName() {
        // Source: SkyHanni AttributeShardsData.kt caught-multiple.shards.
        check(FISHING, "\uE025 GOOD CATCH! You caught an a Shinyfish Shard!", "Shinyfish", 1);
    }
}
