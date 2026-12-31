package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The drops worth choosing, beside the page of a slayer's RNG meter. */
class MeterChoiceTest {
    private static final String TITLE = "Revenant Horror RNG Meter";
    private ReplayHarness game;

    @BeforeEach
    void start(@TempDir Path folder) {
        var now = Instant.parse("2026-12-31T12:00:00Z");
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1A", "hub", "Apple", "11111111-1111-1111-1111-111111111111");
        SlayerTierEstimateTest.PRICES.forEach((item, price) -> game.prices().bazaar(item, price, price));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void quest(String boss) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Stream.of("12/31/26 m1A", "Slayer Quest", boss,
                "(0/2,400) Combat XP").map(GameText::of).toList()));
    }

    private static SlotItem item(int slot, String id, String name, String... lore) {
        return new SlotItem(slot, "minecraft:stone", id, 1, GameText.of(name), Stream.of(lore).map(GameText::of).toList());
    }

    private static SlotItem drop(int slot, String id, String name, String goal) {
        return item(slot, id, name, "Slayer XP: 10,000/" + goal, "", "Click to select!");
    }

    /** The words of the card, row by row. */
    private String page(String title, SlotItem... items) {
        game.accept(new Facts.MenuClosed(1));
        PanelText.of(game);
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
        return String.join(" ", PanelText.of(game));
    }

    private static final SlotItem[] DROPS = {
            drop(10, "FOUL_FLESH", "Foul Flesh", "5,000"),
            drop(11, "SCYTHE_BLADE", "Scythe Blade", "250,000"),
            drop(12, "WARDEN_HEART", "Warden Heart", "2.5M"),
            drop(13, "ENCHANTED_BOOK", "Enchanted Book (Smite VI)", "200,000"),
            drop(14, "SEVERED_HAND", "Severed Hand", "666,667"),
            drop(15, "SHARD_PARAGON", "Paragon Shard", "250,000"),
            drop(16, "REVENANT_CATALYST", "Revenant Catalyst", "100,000"),
            drop(17, "NEW_THING", "New Thing", "100,000"),
            item(18, "DYE_MATCHA", "Matcha Dye", "Progress: 0.1%", "        10,000/25M", "", "SELECTED")};

    @Test
    void ranksByCoinsForTheMeterXpOfOneBoss() {
        quest("Revenant Horror V");
        String card = page(TITLE, DROPS);
        // 250,000 XP less the 10,000 stored are 160 bosses, and the one after them drops it. 6.2M after 1.25% tax,
        // times 1,500 of 250,000 XP, are 36.7k a boss.
        assertTrue(card.contains("Worth choosing Tier V Bosses Per boss Scythe Blade 161 +36.7k Warden Heart 1,661 +29.6k"
                + " Severed Hand 439 +13.3k Foul Flesh 1 +8,000 Paragon Shard 161 +4,500 ▶ Matcha Dye 16,661 – No price: 2"), card);
    }

    @Test
    void aLowerTierGivesLessXpAndNeverTheDropsOfTheFifth() {
        quest("Revenant Horror IV");
        String card = page(TITLE, DROPS);
        assertTrue(card.contains("Tier IV Bosses Per boss Scythe Blade 481 +12.2k Foul Flesh 1 +1,800"), card);
        assertFalse(card.contains("Warden Heart"), card);
        assertTrue(card.contains("Only from higher tiers: 2"), card);
    }

    @Test
    void ironmanGetsBossesOnly() {
        quest("Revenant Horror V");
        game.prices().valuation(Valuation.NPC);
        String card = page(TITLE, DROPS);
        assertTrue(card.contains("Bosses to a sure drop Tier V Bosses"), card);
        assertFalse(card.contains("+"), card);
        assertFalse(card.contains("No price"), card);
        assertFalse(card.contains("Foul Flesh"), "the easiest of nine is left out: " + card);
        assertTrue(card.indexOf("Smite VI 128") < card.indexOf("Warden Heart 1,661"), card);
    }

    @Test
    void theTierComesFromTheLastBossOrTheKillsWithoutAQuest() {
        assertTrue(page(TITLE, DROPS).contains("Slay a Tier III or higher first"));
        game.services().trackers().tracker(SlayerKills.TRACKER).replace("zombie_3", 4);
        assertTrue(page(TITLE, DROPS).contains("Tier III"));
        quest("Revenant Horror V");
        game.accept(new Facts.Chat(GameText.of("   RNG Meter - 11,875 Stored XP"), false));
        // Aatrox: 1,875 a boss instead of 1,500.
        String card = page(TITLE, DROPS);
        assertTrue(card.contains("Scythe Blade 129 +45.9k"), card);
    }

    @Test
    void otherPagesAndTheSwitchLeaveItOut() {
        quest("Revenant Horror V");
        assertFalse(page("Catacombs RNG Meter", DROPS).contains("Worth choosing"));
        assertFalse(page("Slayer", DROPS).contains("Worth choosing"));
        assertTrue(page(TITLE, DROPS).contains("Worth choosing"));
        game.kernel().settings().set(SlayerTracker.RNG_PANEL, false);
        assertFalse(page(TITLE, DROPS).contains("Worth choosing"));
    }

    @Test
    void aBossGivesOneSureDropAtMost() {
        quest("Revenant Horror V");
        String full = page(TITLE, drop(10, "FOUL_FLESH", "Foul Flesh", "1,500"), DROPS[1]);
        assertEquals(full.replace("1,500", ""), page(TITLE, drop(10, "FOUL_FLESH", "Foul Flesh", "150"), DROPS[1]).replace("150", ""));
    }

    @Test
    void longNamesFit() {
        assertEquals("Smite VI", MeterChoice.shortName("Enchanted Book (Smite VI)"));
        assertEquals("Exceedingly Rare Ende…", MeterChoice.shortName("Exceedingly Rare Ender Artifact Upgrade"));
    }
}
