package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.MagicFind;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.Tier;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What a tier would bring, beside Maddox's menu, for a player who has not slain ten of it. */
class SlayerTierEstimateTest {
    /** What the drops sold for at the end of December 2026, rounded. */
    static final Map<String, Double> PRICES = Map.ofEntries(Map.entry("FOUL_FLESH", 9_000d),
            Map.entry("ZOMBIE_SLAYER_RUNE;1", 20_000d), Map.entry("UNDEAD_CATALYST", 1_000d), Map.entry("REVENANT_CATALYST", 8_400d),
            Map.entry("SHARD_REVENANT", 10_400d), Map.entry("ENCHANTMENT_SMITE_6", 4_000d), Map.entry("BEHEADED_HORROR", 110_000d),
            Map.entry("SHARD_PARAGON", 760_000d), Map.entry("SNAKE_RUNE;1", 69_000d), Map.entry("FESTERING_MAGGOT", 357_000d),
            Map.entry("SCYTHE_BLADE", 6_200_000d), Map.entry("REVENANT_VISCERA", 37_900d), Map.entry("SEVERED_HAND", 5_970_000d),
            Map.entry("SHARD_OF_THE_SHREDDED", 6_530_000d), Map.entry("WARDEN_HEART", 50_000_000d));
    private static final String TITLE = "Revenant Horror";
    private ReplayHarness game;
    private Tracker levels;

    @BeforeEach
    void start(@TempDir Path folder) {
        var now = Instant.parse("2026-12-31T12:00:00Z");
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1A", "hub", "Apple", "11111111-1111-1111-1111-111111111111");
        levels = game.services().trackers().tracker(SlayerLevel.TRACKER);
        PRICES.forEach((item, price) -> game.prices().bazaar(item, price, price));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void level(SlayerLevels line, int level) {
        levels.setLabel(line.type, new SlayerLevelState(level, -1, -1, false, "chat").format());
    }

    private List<String> panel(String title) {
        game.accept(new Facts.MenuClosed(1));
        PanelText.of(game);
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of()));
        return PanelText.of(game);
    }

    private void magicFind(double value) {
        game.kernel().settings().set(MagicFind.YOURS, value);
    }

    @Test
    void revenantFiveLosesAtOneHundredMagicFindAndPaysAtTwoHundred() {
        level(SlayerLevels.ZOMBIE, 7);
        magicFind(100);
        var poor = panel(TITLE);
        assertTrue(poor.containsAll(List.of("Coins per boss", "Estimate", "III", "IV", "V", "−17k", "−30k", "−14k",
                "At 100 Magic Find, rare drops in, RNG meter not")), poor.toString());
        magicFind(200);
        assertTrue(panel(TITLE).contains("+28k"), panel(TITLE).toString());
    }

    @Test
    void theOwnTenBossesReplaceTheEstimate() {
        level(SlayerLevels.ZOMBIE, 7);
        magicFind(100);
        var ledger = game.services().trackers().tracker(SlayerTracker.TRACKER);
        ledger.add("bosses_revenant_5", 10);
        ledger.add("profit_revenant_5", 125_000);
        game.services().trackers().tracker(SlayerKills.TRACKER).replace("zombie_5", 10);
        var panel = panel(TITLE);
        assertTrue(panel.containsAll(List.of("Kills and best times", "+12.5k", "Estimate", "−30k")), panel.toString());
        assertFalse(panel.contains("−14k"), panel.toString());
    }

    @Test
    void aLockedTierAndItsDropsStayOut() {
        level(SlayerLevels.ZOMBIE, 5);
        var panel = panel(TITLE);
        assertFalse(panel.contains("V"), panel.toString());
        assertTrue(panel.contains("Without Magic Find, rare drops in, RNG meter not"), panel.toString());
    }

    @Test
    void silentWithoutALevelOnIronmanInTheRiftAndWithoutPrices() {
        assertFalse(panel(TITLE).contains("Estimate"));
        level(SlayerLevels.ZOMBIE, 7);
        level(SlayerLevels.SPIDER, 7);
        level(SlayerLevels.VAMPIRE, 4);
        assertFalse(panel("Tarantula Broodfather").contains("Estimate"));
        assertFalse(panel("Bloodfiend").contains("Estimate"));
        game.prices().valuation(Valuation.NPC);
        assertFalse(panel(TITLE).contains("Estimate"));
    }

    @Test
    void theTableIsWholeAndGrowsWithTheTier() {
        var seen = new HashSet<String>();
        for (var drop : SlayerDrops.all()) {
            assertTrue(seen.add(drop.line() + drop.item()), drop.toString());
            for (int n = 1; n <= 5; n++) {
                boolean drops = n >= drop.from() && n <= drop.line().maxTier();
                assertEquals(drops, drop.amount(n) > 0, drop.toString());
                if (drops) assertTrue(drop.chance(n) > 0 && drop.chance(n) <= 1, drop.toString());
            }
        }
        assertEquals(16, SlayerDrops.from(new Tier(SlayerLevels.ZOMBIE, 5), 9).size());
        assertEquals(8, SlayerDrops.from(new Tier(SlayerLevels.ZOMBIE, 3), 9).size());
        assertEquals(2, SlayerDrops.from(new Tier(SlayerLevels.ZOMBIE, 5), 1).size());
    }
}
