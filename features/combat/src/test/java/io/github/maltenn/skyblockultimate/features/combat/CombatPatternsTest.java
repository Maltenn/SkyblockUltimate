package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.DamageSplash;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.DeployablePatterns;
import io.github.maltenn.skyblockultimate.domain.tab.TabPatterns;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.domain.world.MobReader;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class CombatPatternsTest {
    @Test
    void shurikenCatalogueEvidence() {
        var catalog = new PatternCatalog();
        catalog.observed("Feesh EntityUtils.kt, SBO OverlayExamples.kt and DianaMobDetect.kt", ShurikenPatterns.TAG);
        assertEquals(ShurikenPatterns.ALL.size(), catalog.entries().size());
        assertEquals(Confidence.OBSERVED, catalog.entries().iterator().next().confidence());
    }

    @Test
    void summonCatalogueEvidence() {
        var catalog = new PatternCatalog();
        String source = "SkyHanni SummoningMobManager.kt summoning.mobs.";
        catalog.observed(source + "spawn", SummonPatterns.SPAWNED);
        catalog.observed(source + "despawn", SummonPatterns.DESPAWNED);
        catalog.observed(source + "seraphrecall", SummonPatterns.RECALLED);
        catalog.add(SummonPatterns.TAG, Confidence.UNVERIFIED,
                "no reference example; shape follows SkyHanni MobFilter.kt filter.summon");
        assertEquals(SummonPatterns.ALL.size(), catalog.entries().size());
        for (var entry : catalog.entries()) {
            assertEquals(entry.declared() == SummonPatterns.TAG ? Confidence.UNVERIFIED : Confidence.OBSERVED,
                    entry.confidence());
            for (String example : entry.declared().examples()) {
                assertTrue(catalog.compiled(entry.declared()).matcher(example).matches());
            }
        }
    }

    @Test
    void unrelatedTagsAndPetMessages() {
        assertFalse(SummonPatterns.TAG.compiled().matcher("Throwpo's Green Jerry 3 Hits").matches());
        assertFalse(SummonPatterns.TAG.compiled().matcher("Ernor's SLAYER BOSS").matches());
        assertFalse(SummonPatterns.TAG.compiled().matcher("[Lv90] Zombie 2,000/2,000❤").matches());
        assertFalse(SummonPatterns.DESPAWNED.compiled().matcher("You despawned your Rabbit!").matches());
    }

    @Test
    void arachneCatalogueEvidence() {
        var catalog = new PatternCatalog();
        for (var pattern : java.util.List.of(ArachnePatterns.FAMILY, ArachnePatterns.AWAKENING,
                ArachnePatterns.DEFEATED, ArachnePatterns.BAR, ArachnePatterns.FINAL_BLOW)) {
            catalog.add(pattern, Confidence.VERIFIED, "recording 2026-12-17");
        }
        catalog.observed("SkyHanni ArachneKillTimer.kt", ArachnePatterns.START);
        catalog.observed("SkyHanni ArachneChatMessageHider.kt", ArachnePatterns.VENOM);
        catalog.unverified(ArachnePatterns.BORED);
        assertEquals(ArachnePatterns.ALL.size(), catalog.entries().size());
        for (String name : new String[]{"Broodmother", "Tarantula Broodfather", "Conjoined Brood", "Arachne Keeper"}) {
            assertFalse(ArachnePatterns.FAMILY.compiled().matcher(name).matches());
        }
        assertFalse(ArachnePatterns.START.compiled().matcher("[BOSS] Arachne: Stop resisting.").matches());
        assertFalse(ArachnePatterns.VENOM.compiled().matcher("Arachne used Venom Shot on you hitting you for damage").matches());
    }

    @TestFactory
    Stream<DynamicTest> combatText() {
        return Stream.of(
                WrongPatterns.ALL.get(0), WrongPatterns.ALL.get(1), WrongPatterns.ALL.get(2),
                BroodPatterns.ALL.getFirst(),
                AreaBosses.BROOD_TAB,
                AreaBosses.PROTECTOR_TAB,
                ProtectorPatterns.TREMOR,
                ProtectorPatterns.RISING,
                ProtectorPatterns.RISEN,
                ProtectorPatterns.DOWN,
                ProtectorPatterns.ZEALOTS,
                Zealots.SPECIAL,
                EndFightPatterns.YOUR_DAMAGE,
                EndFightPatterns.DAMAGER,
                EndFightPatterns.BOSS_HP,
                EndFightPatterns.DAMAGE,
                AreaBosses.EGG_STATE,
                AreaBosses.EYES_TAB,
                AreaBosses.DRAGON_TAB,
                AreaBosses.EYE,
                AreaBosses.EGG,
                AreaBosses.SPAWN,
                AreaBosses.DOWN,
                DragonPatterns.MINE,
                DragonPatterns.RECOVERED,
                DragonPatterns.OTHER,
                AreaBosses.CALLING,
                ArachnePatterns.FAMILY, ArachnePatterns.START, ArachnePatterns.AWAKENING,
                ArachnePatterns.VENOM, ArachnePatterns.BORED,
                ArachnePatterns.BAR, ArachnePatterns.FINAL_BLOW, ArachnePatterns.DEFEATED,
                AreaBosses.CRYSTAL,
                AreaBosses.BOSS,
                AreaBosses.DEAD,
                BlazeDaggers.SHIELD,
                BlazeDaggers.IMMUNE,
                BlazeDaggers.STRIKE,
                BlazeDaggers.REDUCED,
                BloodfiendPatterns.TWINCLAWS,
                BloodfiendPatterns.MANIA,
                BloodfiendPatterns.STEAK,
                CocoonPatterns.CAUGHT,
                CocoonPatterns.SLAYER,
                TarantulaPatterns.HATCHLINGS,
                TarantulaPatterns.SHOOT,
                TarantulaPatterns.TIMER,
                CrimsonPatterns.SPAWNING,
                CrimsonPatterns.DOWN,
                DaggerAdvice.ATTUNED,
                DamageSplash.PATTERN,
                FightPatterns.TIMER,
                FightPatterns.SLAY,
                FightPatterns.QUEST,
                FightPatterns.BOSS_LINE,
                FightPatterns.HITS,
                FightPatterns.PLAYER,
                FightPatterns.SINGLE_MOB,
                FightPatterns.SKULL,
                FireFreezePatterns.FREEZE,
                FireFreezePatterns.PROFESSOR,
                KuudraBuildPatterns.TOTAL,
                KuudraBuildPatterns.PILE,
                KuudraBuildPatterns.DONE,
                KuudraDangerPatterns.DROPSHIP,
                KuudraMana.USED,
                KuudraPatterns.TIER,
                KuudraPatterns.SUPPLIES,
                KuudraPatterns.READY,
                KuudraPatterns.LAIR,
                KuudraPatterns.END,
                KuudraPatterns.COLLECTED,
                KuudraPatterns.ELLE,
                KuudraPatterns.RECOVERED,
                KuudraPatterns.PICKED,
                KuudraPatterns.SLIPPED,
                KuudraPatterns.OPEN,
                KuudraPatterns.CANNONBALL,
                AbilityHits.HIT,
                IchorPools.CAST,
                IchorPools.PARTY,
                KuudraPatterns.FUEL,
                KuudraPatterns.CELL,
                KuudraPatterns.FIRE,
                KuudraPatterns.DEATH,
                KuudraPatterns.CANNON_COUNT,
                KuudraPatterns.DONE,
                KuudraPatterns.BUILD,
                KuudraPrePatterns.START,
                KuudraPrePatterns.WINDOW,
                KuudraPrePatterns.FELL,
                KuudraPrePatterns.CALL,
                PillarWatch.PILLAR,
                RagnarockPatterns.STAT,
                RagnarockPatterns.HEADER,
                RagnarockPatterns.GAIN,
                RagnarockPatterns.ABILITY,
                RagnarockPatterns.CANCELLED,
                BossRewardPatterns.OVERVIEW,
                BossRewardPatterns.COLLECTION,
                BossRewardPatterns.REWARDS,
                BossRewardPatterns.ICON,
                BossRewardPatterns.UNCLAIMED,
                RewardPatterns.BUTTON,
                RewardPatterns.HINT,
                RewardPatterns.CANCELLED,
                RewardPatterns.PHONE,
                RewardPatterns.NO_ANSWER,
                RewardPatterns.NO_RECEPTION,
                RewardPatterns.REWARDS,
                RewardPatterns.CLAIMABLE,
                SlayerLevel.LEVEL,
                SlayerLevel.UP,
                SlayerLevelMenus.TITLE,
                SlayerLevelMenus.PROGRESS,
                SlayerLevelMenus.BAR,
                SlayerLevelMenus.CURRENT,
                SlayerRng.FILLED,
                SlayerLevelMenus.MAX,
                SlayerLevelMenus.REWARD,
                SlayerLevelMenus.LEVEL,
                SlayerLevelMenus.LOCK,
                SlayerMinibosses.SPAWN,
                SlayerProfit.DROP,
                MobTypePatterns.TAG,
                NewMobTypePatterns.MENU,
                NewMobTypePatterns.ICON,
                NewMobTypePatterns.COLLECTED,
                ShurikenPatterns.TAG,
                SpecialPatterns.CORRUPTED,
                SpecialPatterns.RUNE_DROP,
                SlayerProfit.BANK,
                SlayerRng.UPDATE,
                SlayerRng.TITLE,
                SlayerRng.SELECTED,
                SlayerRng.PROGRESS,
                SlayerRng.SELECTABLE,
                SlayerCleanupPatterns.CHIEF,
                SlayerCleanupPatterns.DEMON,
                SvenPups.PUP,
                SlayerRng.NONE,
                SlayerRng.CHANGED,
                SlayerRng.CHOSEN,
                SlayerRng.NOTHING,
                SlayerTracker.STARTED,
                SlayerTracker.SLAIN,
                SlayerTracker.FAILED,
                SlayerTracker.SLAYER_PROGRESS,
                VanquisherPatterns.SPAWNING,
                VanquisherPatterns.MOB,
                VanquisherPatterns.NOTE,
                Zealots.SPAWN,
                Zealots.DROP,
                Zealots.TITLE,
                Zealots.COUNT,
                Zealots.BRUISER,
                Zealots.NAME,
                GhostPatterns.DROP,
                GhostPatterns.COMBO,
                GhostPatterns.BAG,
                GhostPatterns.BESTIARY,
                GhostPatterns.AREA,
                StackPatterns.FEROCITY,
                StackPatterns.BONUS,
                StackPatterns.SYMBOL,
                StackPatterns.MAX,
                StackPatterns.DECAY,
                SummonPatterns.SPAWNED,
                SummonPatterns.DESPAWNED,
                SummonPatterns.RECALLED,
                SummonPatterns.TAG,
                DeployablePatterns.TIMER,
                DeployablePatterns.OWNER,
                DeployablePatterns.REFUSED,
                SackPatterns.SUMMARY,
                SackPatterns.ROW,
                MobReader.NAME,
                MobReader.SPAWNED_BY,
                TabPatterns.KNOWN_WIDGET)
                .map(pattern -> DynamicTest.dynamicTest(pattern.key().toString(), () -> {
                    for (String example : pattern.examples()) {
                        assertTrue(pattern.compiled().matcher(example).matches(), example);
                        pattern.anchor().ifPresent(anchor -> assertTrue(example.contains(anchor), example));
                    }
                }));
    }

    private static String capture(TextPattern pattern, String example, String group) {
        var match = pattern.compiled().matcher(example);
        assertTrue(match.matches(), example);
        return match.group(group);
    }

    @Test
    void cocoonVariantsAndLookalikes() {
        assertEquals("Zealot's Pet", capture(CocoonPatterns.CAUGHT, "CAUGHT! You cocooned a Zealot's Pet!", "name"));
        assertEquals("Rare X-Y", capture(CocoonPatterns.CAUGHT, "CAUGHT! +1 You cocooned a Rare X-Y!", "name"));
        assertTrue(CocoonPatterns.SLAYER.compiled().matcher("   YOU COCOONED YOUR SLAYER BOSS  ").matches());
        for (var pattern : CocoonPatterns.ALL) {
            for (String line : new String[] {"Cocooned a Minos Inquisitor!", "You cocooned a Zombie!",
                    "YOU COCOONED A SLAYER BOSS", "NICE! SLAYER BOSS SLAIN!"}) {
                assertFalse(pattern.compiled().matcher(line).matches(), line);
            }
        }
    }

    @Test
    void decoratedNamesDoNotAbsorbTiersBarsOrHealth() {
        assertFalse(MobReader.NAME.compiled().matcher("﴾ Livid 7M❤ ﴿").matches());
        assertEquals("Voidgloom Seraph", capture(MobReader.NAME, "[Lv655] ☠ Voidgloom Seraph IV 94 Hits", "name"));
        assertEquals("143.2M", capture(MobReader.NAME, "[Lv655] ☠ Voidgloom Seraph IV 143.2M/210M❤", "health"));
        assertEquals("Mage Outlaw", capture(MobReader.NAME, "﴾ [Lv200] aMage Outlawa 70M/70M ﴿", "name"));
        assertEquals("Barbarian Duke X", capture(MobReader.NAME, "﴾ [Lv200] Barbarian Duke X 70M/70M ﴿", "name"));
        assertEquals("Magma Boss", capture(MobReader.NAME, "﴾ [Lv500] Magma Boss █████████████████████████ ﴿", "name"));
        assertEquals("Bloodfiend", capture(MobReader.NAME, "Bloodfiend III 312/1,800❤ ҉", "name"));
        assertEquals("Ernor", capture(MobReader.SPAWNED_BY, "Ernor's SLAYER BOSS", "player"));
        assertEquals("cutelybarks", capture(MobReader.SPAWNED_BY, "cutelybarks' SLAYER BOSS", "player"));
    }

    @Test
    void slayerCountsAndMalformedLines() {
        assertFalse(SlayerTracker.SLAYER_PROGRESS.compiled().matcher("(1/2 Kills").matches());
        assertFalse(SlayerTracker.SLAYER_PROGRESS.compiled().matcher("1/2) Kills").matches());
        assertEquals("1,200", capture(SlayerProfit.DROP, "RARE DROP! (1,200x Foul Flesh)", "count"));
        assertEquals("12.5k", capture(SlayerRng.UPDATE, "   RNG Meter - 12.5k Stored XP", "xp"));
        assertEquals("Foul Flesh", capture(SlayerProfit.DROP, "RARE DROP! (1,200x Foul Flesh)", "item"));
        assertFalse(AreaBosses.EYE.compiled().matcher("☬ You placed a Summoning Eye! Brace yourselves! (7/8)").matches());
    }

    @Test
    void magicFindIsSeparateFromTheItem() {
        for (String bonus : new String[] {"+208 ✯", "+208% ✯", "+208✯", "+208%✯", "+208%\uE01A", "+208 \uE01A"}) {
            assertEquals("Enchanted Book (Duplex I)", capture(SlayerProfit.DROP,
                    "RARE DROP! Enchanted Book (Duplex I) (" + bonus + " Magic Find)", "item"));
        }
        assertEquals("Enchanted Book (Duplex I)", capture(SackPatterns.ROW,
                "+1 Enchanted Book (Duplex I) (Combat Sack)", "item"));
        assertFalse(SlayerProfit.DROP.compiled().matcher("RARE DROP! Player: Foul Flesh").matches());
        assertFalse(SlayerRng.SELECTED.compiled().matcher("NOT SELECTED").matches());
        assertEquals("Spirit", capture(DaggerAdvice.ATTUNED, "▶ Attuned: Spirit ◀", "attunement"));
        assertEquals("6.5", capture(PillarWatch.PILLAR, "6.5s 8 hits", "seconds"));
    }

    @Test
    void playerTagRows() {
        var catalog = new PatternCatalog();
        var player = PlayerTagPatterns.PLAYER;
        catalog.observed("SkyHanni MarkedPlayerManager.kt and AdvancedPlayerList.kt", player);
        assertEquals(PlayerTagPatterns.ALL.size(), catalog.entries().size());
        assertEquals(Confidence.OBSERVED, catalog.entries().iterator().next().confidence());
        for (String row : player.examples()) assertFalse(capture(player, row, "name").isEmpty());
        assertEquals("Friend", capture(player, "[§a1,000§r] [MVP++] Friend ♲ (Mage XL)", "name"));
        for (String row : new String[]{"Players (24)", "[NPC] Kat", "Info", "", "[1] " + "a".repeat(17)}) {
            assertFalse(player.compiled().matcher(row).matches(), row);
        }
    }
}
