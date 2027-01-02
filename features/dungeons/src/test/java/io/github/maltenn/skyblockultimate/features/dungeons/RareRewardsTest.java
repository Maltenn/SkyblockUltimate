package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.RareRewards.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RareRewardsTest {
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
    private static final String FLAG = "   RARE REWARD! Recombobulator 3000";
    private static final String PARTY_LINE = "RARE REWARD! Leebys found a Recombobulator 3000 in their Obsidian Chest!";
    private final List<Map<String, Object>> rewards = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Instant now = Instant.EPOCH;

    @BeforeEach
    void start(@TempDir Path directory) {
        game = ReplayHarness.withServices(directory, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(Id.of("dungeon.rare_reward"), rewards::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("dungeon");
        game.prices().name("RECOMBOBULATOR_3000", "Recombobulator 3000")
                .lowestBin("RECOMBOBULATOR_3000", 6_100_000);
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void open() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Obsidian Chest"), 54));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    /** Marc's chat in the Dungeon Hub was full of these. */
    @Test
    void chestsOfOthersOnlyWhenTheyAreReallyRare() {
        var filter = game.services().chatFilter();
        assertFalse(filter.decide(PARTY_LINE).keeps());
        String handle = "RARE REWARD! [MVP+] Leebys found a Necron's Handle in their Bedrock Chest!";
        assertTrue(filter.decide(handle).keeps(), "known without a price");
        game.prices().name("NECRON_HANDLE", "Necron's Handle").lowestBin("NECRON_HANDLE", 400_000_000);
        assertTrue(filter.decide(handle).keeps());
        assertTrue(filter.decide(FLAG).keeps(), "your own");
        chat(PARTY_LINE);
        assertTrue(game.alerts().isEmpty(), "and no line of ours in its place");
        assertEquals(1, rewards.size(), "rules still hear of it");
        settings.set(OTHERS_VALUE, 5_000_000L);
        assertTrue(filter.decide(PARTY_LINE).keeps());
        settings.set(OTHERS, "none");
        assertFalse(filter.decide(handle).keeps());
        settings.set(OTHERS, "all");
        assertTrue(filter.decide(PARTY_LINE).keeps());
    }

    /** Without a market the price is what a shop pays, which says nothing about how rare a drop is. */
    @Test
    void greatDropsOfOthersStayNewsOnIronman() {
        var filter = game.services().chatFilter();
        game.prices().valuation(Valuation.NPC).name("NECRON_HANDLE", "Necron's Handle").npc("NECRON_HANDLE", 50_000);
        assertTrue(filter.decide("RARE REWARD! [MVP+] Leebys found a Necron's Handle in their Bedrock Chest!").keeps());
        assertFalse(filter.decide(PARTY_LINE).keeps());
    }

    @Test
    void preservedIndentOneNoticeAndOneTriggerAcrossEchoes() {
        List<String> received = new ArrayList<>();
        game.chat().on(Id.of("test.indent"), RareRewardPatterns.OWN, m -> received.add(m.text()));
        game.services().triggers().fire(Id.of("dungeon.run_finished"), Map.of("floor", "F7"));
        open();
        assertTrue(values.get(SESSION).isEmpty());
        assertTrue(game.alerts().isEmpty());
        chat(FLAG);
        chat("   Recombobulator 3000");
        chat(PARTY_LINE);
        assertEquals(List.of(FLAG), received);
        game.ticks(ARRIVES);
        assertEquals(List.of("title Recombobulator 3000 · Obsidian · 6.1M", "sound RARE"), game.alerts());
        assertEquals(List.of(Map.of("item", "Recombobulator 3000", "item_id", "RECOMBOBULATOR_3000",
                "tier", "Obsidian", "floor", "F7", "player", "", "own", true, "flagged", true,
                "value", 6_100_000L, "count_session", 1L)), rewards);
        assertTrue(values.get(LINE).isEmpty());
        assertEquals(1L, values.get(SESSION).orElseThrow());
        assertEquals(6_100_000L, values.get(VALUE).orElseThrow());
        assertEquals("Recombobulator 3000", values.get(LAST).orElseThrow());
        location("hub");
        assertTrue(values.get(SESSION).isEmpty());
        assertTrue(values.get(LAST).isEmpty());
        assertTrue(values.get(VALUE).isEmpty());
    }

    @Test
    void windowGraceAndLiveSettings() {
        chat("   Necron's Handle");
        open();
        game.prices().name("APPLE", "Apple").lowestBin("APPLE", 12);
        chat("   Apple");
        assertTrue(rewards.isEmpty());
        settings.set(SOUND, false);
        chat("   Necron's Handle");
        game.ticks(ARRIVES);
        assertEquals(List.of("title Necron's Handle · Obsidian"), game.alerts());
        assertEquals(false, rewards.getFirst().get("flagged"));
        game.accept(new Facts.MenuClosed(1));
        now = now.plusMillis(2500);
        settings.set(OWN, "line");
        chat("Necron's Handle");
        game.ticks(ARRIVES);
        assertEquals("Necron's Handle · Obsidian · 2nd this session", values.get(LINE).orElseThrow());
        now = now.plusMillis(501);
        chat("   Shadow Fury");
        assertEquals(2, rewards.size());
    }

    @Test
    void priceThresholdBookAndNpcValuation() {
        open();
        game.prices().name("NEW", "New Item").lowestBin("NEW", 5_000_000)
                .bazaar("ENCHANTMENT_GIANT_KILLER_7", 10, 9);
        chat("   New Item");
        settings.set(MIN_VALUE, 0L);
        now = now.plusSeconds(4);
        chat("   New Item");
        chat("   Enchanted Book (Giant Killer VII)");
        assertEquals(2, rewards.size());
        assertEquals("ENCHANTMENT_GIANT_KILLER_7", rewards.getLast().get("item_id"));
        assertEquals(5_000_009L, values.get(VALUE).orElseThrow());
        game.prices().valuation(Valuation.NPC).npc("NEW", 7);
        settings.set(ITEMS, "New Item");
        settings.set(SHOW_VALUE, false);
        chat("   Shadow Fury");
        chat("   New Item");
        assertEquals(3, rewards.size());
        assertEquals(7L, rewards.getLast().get("value"));
        game.ticks(ARRIVES);
        assertTrue(game.alerts().contains("title New Item · Obsidian · 2nd this session"));
    }

    @Test
    void partyIsOneQuietLine() {
        settings.set(OTHERS, "all");
        open();
        chat(PARTY_LINE);
        assertEquals("Leebys · Recombobulator 3000 · Obsidian · 6.1M", values.get(LINE).orElseThrow());
        assertTrue(game.alerts().isEmpty());
        assertTrue(values.get(SESSION).isEmpty());
        assertEquals(1, rewards.size());
        assertEquals("Leebys", rewards.getFirst().get("player"));
        assertEquals(false, rewards.getFirst().get("own"));
    }

    @Test
    void silentModesStillFireAndFlagNeedsNoMenuOrPrice() {
        settings.set(OWN, "off");
        settings.set(PARTY, "off");
        chat("RARE REWARD! New Item");
        chat(PARTY_LINE);
        game.ticks(ARRIVES);
        assertEquals(2, rewards.size());
        assertEquals("", rewards.getFirst().get("tier"));
        assertEquals("", rewards.getFirst().get("item_id"));
        assertEquals(0L, rewards.getFirst().get("value"));
        assertTrue(game.alerts().isEmpty());
        assertTrue(values.get(LINE).isEmpty());
    }

    @Test
    void hubNeedsFreshChestAndForgetsFloorAndEchoes() {
        game.services().triggers().fire(Id.of("dungeon.run_finished"), Map.of("floor", "M7"));
        open();
        chat(FLAG);
        location("dungeon_hub");
        chat("   Shadow Fury");
        assertEquals(1, rewards.size());
        open();
        chat("   Recombobulator 3000");
        assertEquals(2, rewards.size());
        assertEquals("", rewards.getLast().get("floor"));
        assertEquals(2L, values.get(SESSION).orElseThrow());
    }

    @Test
    void theAnnouncementOfYourOwnRewardIsYours() {
        game.services().setParty(new Party() {
            @Override public Optional<String> localName() { return Optional.of("Leebys"); }
            @Override public boolean available() { return false; }
            @Override public boolean refresh() { throw new AssertionError("Unexpected request"); }
            @Override public Optional<String> name(String uuid) { return Optional.empty(); }
            @Override public Optional<String> uuid(String name) { return Optional.empty(); }
            @Override public Optional<Vec3> position(String uuid) { return Optional.empty(); }
        });
        chat(PARTY_LINE);
        chat(FLAG);
        game.ticks(ARRIVES);
        assertEquals(List.of("title Recombobulator 3000 · Obsidian · 6.1M", "sound RARE"), game.alerts());
        assertTrue(values.get(LINE).isEmpty());
        assertEquals(1, rewards.size());
        assertEquals("", rewards.getFirst().get("player"));
        assertEquals(1L, values.get(SESSION).orElseThrow());
        now = now.plusSeconds(4);
        chat(FLAG);
        now = now.plusMillis(2500);
        chat(PARTY_LINE);
        assertEquals(2L, values.get(SESSION).orElseThrow());
    }
}
