package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.CorpsePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.MetalPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.NucleusPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.HollowsPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class MiningPatternAuditTest {
    @TestFactory
    Stream<DynamicTest> examplesAndDispatchAnchors() {
        List<TextPattern> patterns = new ArrayList<>(List.of(
                PickobulusPatterns.NONE, PickobulusPatterns.HEADER,
                MiningPatterns.COMMISSION, MiningPatterns.FORGE, MiningPatterns.FREE,
                MiningPatterns.NUMBER, MiningPatterns.DURATION, MiningPatterns.COLOR,
                MiningPatterns.PITY_MENU, MiningPatterns.KEEPER, MiningPatterns.SCENT,
                MiningPatterns.BULLET, MiningPatterns.ABILITY, BreakPatterns.SPEED,
                BreakPatterns.POWER, ChestPatterns.FOUND, ChestPatterns.OPENED,
                ChestPatterns.LOOT, ChestPatterns.REWARD, ChestPatterns.END,
                Cold.LINE, Cold.CAMPFIRE, Cold.FROZEN,
                Gem.GEM_NAME, GemProfit.PROC, Hotm.AVAILABLE,
                Hotm.USED, Hotm.REFUND, Hotm.RANK,
                Hotm.RESET, HotmPerk.LEVEL, HotmPerk.ENABLED,
                HotmPerk.SELECTED, HotmPerk.DISABLED, HotmPerk.LOCKED,
                HotmPerk.COST, HotmPerk.PRICE, MiningEvents.SOON_LINE,
                MiningEvents.STARTED, MiningEvents.ENDED, MiningEvents.MINESHAFT_PORTAL,
                MiningEvents.GOLDEN_GOBLIN, MiningEvents.FALLEN_STAR, MiningEvents.POWDER_GHAST,
                MiningEvents.WORM, PickaxeAbility.USED, PickaxeAbility.READY, PickaxeAbility.EXPIRED,
                PityLine.LINE, SkyMall.HEADER, SkyMall.ROLL,
                SkyMall.CURRENT, WishingCompass.LOST,
                MiningPatterns.GLACITE, MiningPatterns.CAMP, MiningPatterns.POWDER,
                MiningPatterns.COLLECTOR, MiningPatterns.BUFF_KIND, MiningPatterns.COOLDOWN_CUT,
                MetalPatterns.FOUND, SackPatterns.SUMMARY, SackPatterns.ROW, SackPatterns.HEADER, SackPatterns.MORE));
        patterns.addAll(CorpsePatterns.ALL);
        patterns.addAll(ShaftMarkPatterns.ALL);
        patterns.addAll(NucleusPatterns.ALL);
        patterns.addAll(HollowsPatterns.ALL);
        patterns.addAll(NucleusProfitPatterns.ALL);
        patterns.addAll(FossilPatterns.ALL);
        patterns.addAll(FetchurPatterns.ALL);
        patterns.addAll(MuncherPatterns.ALL);
        patterns.addAll(ScrapPatterns.ALL);
        patterns.addAll(ScathaPatterns.ALL);
        patterns.addAll(MiningWeightPatterns.ALL);
        patterns.addAll(PuzzlerPatterns.ALL);
        patterns.addAll(DailyPatterns.ALL);
        patterns.addAll(GoblinPatterns.ALL);
        patterns.addAll(HollowsPassPatterns.ALL);
        return patterns.stream().map(pattern -> DynamicTest.dynamicTest(pattern.key().value(), () -> {
            for (String example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example).matches(), example);
                pattern.anchor().ifPresent(anchor -> assertTrue(example.contains(anchor), example));
            }
        }));
    }

    @Test
    void skyMallRollsAndOtherPerksSharingItsHeader() {
        for (String text : List.of("Gain +5% ∮ Sweep.", "Gain +50 ☘ Mangrove Fortune.", "Gain +50 ☘ Fig Fortune.",
                "Gain +50☘ Fig Fortune.", "Gain +50☘ Mangrove Fortune.")) {
            assertTrue(SkyMall.ROLL.compiled().matcher("New buff: " + text).matches());
            assertTrue(MiningPatterns.BULLET.compiled().matcher("■ " + text).matches());
            assertEquals(SkyMallBuff.Kind.UNKNOWN, SkyMallBuff.classify(text));
        }
        assertEquals(SkyMallBuff.Kind.SPEED, SkyMallBuff.classify("Gain +100⸕ Mining Speed."));
        assertEquals(SkyMallBuff.Kind.FORTUNE, SkyMallBuff.classify("Gain +50☘ Mining Fortune."));
    }

    @Test
    void chestExamplesAfterFormattingRemoval() {
        for (String item : List.of("Green Goblin Egg", "Goblin Egg", "Goblin Egg x2", "Yellow Goblin Egg",
                "Red Goblin Egg", "Blue Goblin Egg", "Diamond Essence", "Gold Essence", "Gold Essence x3",
                "Gemstone Powder x537", "Diamond Essence x2", "Mithril Powder x153", "Treasurite",
                "⸕ Rough Amber Gemstone x24", "❤ Rough Ruby Gemstone x24", "❈ Rough Amethyst Gemstone x24",
                "⸕ Flawed Amber Gemstone", "Wishing Compass x3", "⸕ Flawed Amber Gemstone x2",
                "Ascension Rope", "Wishing Compass", "Oil Barrel", "Prehistoric Egg", "Pickonimbus 2000",
                "Jungle Heart", "Sludge Juice", "Yoggie", "FTX 3070", "Synthetic Heart", "Control Switch",
                "Robotron Reflector", "Electron Transmitter", "Superlite Motor", "❈ Flawed Amethyst Gemstone x4",
                "⸕ Fine Amber Gemstone", "⸕ Flawless Amber Gemstone", "❁ Rough Jasper Gemstone x24",
                "❁ Flawed Jasper Gemstone")) {
            assertTrue(ChestPatterns.REWARD.compiled().matcher("    " + item).matches(), item);
        }
        assertFalse(ChestPatterns.REWARD.compiled().matcher("    REWARDS").matches());
    }

    @Test
    void decoratedEventBannersButNotPlayerChat() {
        for (String event : List.of("GOBLIN RAID", "RAFFLE", "MITHRIL GOURMAND", "BETTER TOGETHER",
                "GONE WITH THE WIND", "2X POWDER")) {
            assertTrue(MiningEvents.STARTED.compiled().matcher("  ⚑ " + event + " STARTED! ⚑").matches());
            assertTrue(MiningEvents.ENDED.compiled().matcher("  ⚑ " + event + " ENDED! ⚑").matches());
            assertFalse(MiningEvents.STARTED.compiled().matcher("Player: " + event + " STARTED!").matches());
        }
    }

    @Test
    void levelWithProgressAndWrappedRequirement() {
        var perk = HotmPerk.read("Mining Speed", List.of("Level 1/50 (0 0%):skull:", "Mountain!"));
        assertEquals(1, perk.level());
        assertEquals(50, perk.max());
        assertEquals(HotmPerk.State.LOCKED, perk.state());
    }
}
