package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.ShardLines;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.TreePatterns;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class ForagingPatternsTest {
    @Test void lotumCatalogue() {
        var catalog = new io.github.maltenn.skyblockultimate.domain.text.PatternCatalog();
        catalog.observed("SkyHanni ShulkerFinder.kt, SkyHanni BirriesHighlighter.kt, Skysoft LotumHelper.kt",
                ForagingPatterns.CRITTER);
        catalog.observed("Skysoft LotumHelper.kt", ForagingPatterns.LOTUM_TAG);
        var name = catalog.compiled(ForagingPatterns.CRITTER);
        var tag = catalog.compiled(ForagingPatterns.LOTUM_TAG);
        assertTrue(name.matcher("Lotum").matches());
        assertTrue(name.matcher("Lotum Shard").matches());
        assertTrue(tag.matcher("Lotum").matches());
        assertFalse(tag.matcher("Lotum Shard").matches());
        // Our guess from the wiki's level and health. Skysoft confirms only the word.
        String guessed = "[Lv1] Lotum 4/4\u2764";
        assertTrue(tag.matcher(guessed).matches());
        assertFalse(name.matcher(guessed).matches());
        for (String other : List.of("Lotus Guardian", "Lotusfish", "Lotus", "Silver Lotus",
                "Atoll Croaker", "Frog Prince", "Lotums")) {
            assertFalse(name.matcher(other).matches(), other);
            assertFalse(tag.matcher(other).matches(), other);
        }
    }

    @TestFactory
    Stream<DynamicTest> plainServerExamples() {
        return Stream.of(
                CouponPatterns.SHOP, CouponPatterns.COST, CouponPatterns.MATERIAL, CouponPatterns.COINS,
                CouponPatterns.CLICK, CouponPatterns.BOUND,
                AttributePatterns.TITLE, AttributePatterns.NAME, AttributePatterns.CATEGORY, AttributePatterns.SOURCE, AttributePatterns.LEVEL, AttributePatterns.TO_MAX, AttributePatterns.ENABLED, AttributePatterns.NO_SYPHON, AttributePatterns.SUMMARY, AttributePatterns.FILTER, AttributePatterns.ADVANCED, AttributePatterns.ADVANCED_LOCKED, AttributePatterns.BAZAAR, AttributePatterns.SYPHONED, AttributePatterns.SYPHONED_MAXED, AttributePatterns.MORE, AttributePatterns.CHAT_ENABLED, AttributePatterns.CHAT_DISABLED,
                FusionPatterns.BOX, FusionPatterns.PICK, FusionPatterns.CONFIRM, FusionPatterns.REQUIRED, FusionPatterns.RESULT, FusionPatterns.PURE,
                AntPatterns.ANTHILL, AntPatterns.QUEEN,
                TreePatterns.PROGRESS, TreePatterns.CUTTERS,
                TreeProgress.GIFT, TreeProgress.HELPED, TreeProgress.TIMBER, TreePatterns.PROTECTED,
                SackPatterns.SUMMARY, SackPatterns.ROW,
                SweepBlock.HEADER, SweepBlock.TREE, SweepBlock.PENALTY,
                AxePatterns.ABILITY,
                ParkQuestPatterns.GATE_CHAT, ParkQuestPatterns.GATE_TAG, ParkQuestPatterns.TASK_DONE,
                ParkQuestPatterns.TASK_OPEN, ParkQuestPatterns.PROGRESS,
                SweepStats.TAB,
                SweepPerk.LEVEL,
                Hotf.AVAILABLE, Hotf.USED, Hotf.REFUND_LINE, Hotf.BALANCE, Hotf.TAB,
                Hotf.RANK, Hotf.RESET,
                HotfPerk.LEVEL, HotfPerk.ENABLED, HotfPerk.SELECTED, HotfPerk.DISABLED,
                HotfPerk.LOCKED, HotfPerk.COST, HotfPerk.PRICE,
                BeaconBoard.TITLE, BeaconBoard.COLOR, BeaconBoard.SPEED, BeaconBoard.PITCH,
                BeaconBoard.PAUSE, BeaconTuner.WIDGET,
                BeaconCooldown.LINE,
                HivePatterns.LOOT, HivePatterns.QUEEN, HivePatterns.BUFF, HivePatterns.REFILL, HivePatterns.DAY,
                LassoHunt.REEL, LassoHunt.CAUGHT,
                CapsulePatterns.THROWN, CapsulePatterns.ESCAPED, CapsulePatterns.CAUGHT, CapsulePatterns.TAG,
                ShardLines.HUNT, ShardLines.FISHING, ShardLines.LOOT_SHARE, ShardLines.CHARM,
                ShardLines.CAPTURE, ShardLines.FLOOR, ShardLines.BOSS, ShardLines.SENT, ShardLines.FUSION,
                BoxPatterns.TITLE, BoxPatterns.OWNED, BoxPatterns.SYPHON, BoxPatterns.ATTRIBUTE,
                BoxPatterns.REQUIRES, BoxPatterns.MAXED, BoxPatterns.CODE, BoxPatterns.RARITY,
                BoxPatterns.SEARCH, BoxPatterns.NAME, BoxPatterns.OWNED_PREFIX,
                ForagingPatterns.SWEEP, ForagingPatterns.HEART, ForagingPatterns.RESET, ForagingPatterns.FILLER,
                ForagingPatterns.TOOLKIT_TITLE, ForagingPatterns.TRAP_EMPTY,
                ForagingPatterns.TOOLKIT, ForagingPatterns.CRITTER, ForagingPatterns.WOOD, ForagingPatterns.STAMINA)
                .map(pattern -> DynamicTest.dynamicTest(pattern.key().value(), () -> {
                    for (String line : pattern.examples()) {
                        assertTrue(pattern.compiled().matcher(line).matches(), line);
                        pattern.anchor().ifPresent(anchor -> assertTrue(line.contains(anchor), line));
                    }
                }));
    }

    @Test
    void hotfLockAtEndExcludesCoreAndDescription() {
        for (String line : List.of("Forest!", "Token of the Forest!", "Requires Strength Boost",
                "Requires Damage Boost", "Requires Tier 5", "Click to unlock!")) {
            assertEquals(HotfPerk.State.LOCKED, HotfPerk.read("Sweep", List.of(line)).state());
        }
        assertEquals(HotfPerk.State.UNKNOWN, HotfPerk.read(HotfCosts.CENTER, List.of("Forest!")).state());
        assertEquals(HotfPerk.State.UNKNOWN, HotfPerk.read("Sweep", List.of("Forest!", "Level 21/50")).state());
    }

    @Test
    void shortSyphonAndLastLineRequirementWhileSearching() {
        var menu = new Menu("unknown", "(10/13) Hunting Box", Optional.empty(), 54, List.of(
                BeaconBoardTest.item(2, "paper", "Search", false, "Query: all"),
                BeaconBoardTest.item(3, "player_head", "Sylvan Shard", false,
                        "Owned: 1,729 Shards", "Syphon 2 more to level up!", "Requires Combat Level 10")));
        var box = BoxReading.read(menu, TextPattern::compiled).orElseThrow();
        assertTrue(box.searching());
        assertEquals(10, box.page());
        var shard = box.shards().getFirst();
        assertEquals(1729, shard.owned());
        assertEquals(2, shard.need().orElseThrow());
        assertTrue(shard.locked());
    }

    @Test
    void beaconUsesCanonicalColorAndPitch() {
        var items = new java.util.ArrayList<>(BeaconBoardTest.layout(0, false, "light blue"));
        items.set(6, BeaconBoardTest.item(20, "paper", "", false, "Current pitch: LOW"));
        var menu = new Menu("unknown", "Tune Frequency", Optional.empty(), 54, items);
        var beat = BeaconBoard.read(menu).orElseThrow().beats().getFirst();
        assertEquals("Light Blue", beat.color());
        assertEquals("Low", beat.pitch());
    }

    @Test
    void privateSweepIconAndTwoExclamationMarks() {
        var block = new SweepBlock();
        block.accept("Sweep Details: 34,442.2\uE023 Sweep", 0);
        block.accept("  Fig Tree Toughness: 3.5 18.19 Logs", 1);
        block.accept("  Wrong Style: -50% Sweep 2.38 Logs Cut branches and trunk first!!", 2);
        var swing = block.expire(1010).orElseThrow();
        assertEquals(34442.2, swing.sweep());
        assertEquals("Cut branches and trunk first!!", swing.tip());
    }
}
