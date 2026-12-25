package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.domain.chat.ChatPatterns;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SackChangesTest {
    private static final String COAL = "[Sacks] +4 items. (Last 30s.)";
    private static final String DETAIL = "Added items:\n +4 Coal (Mining Sack)";
    private static final String BOTH = "[Sacks] +1,200 items, -3 items. (Last 30s.)";
    private static final String IN = "Added items:\n +1,200 Enchanted Diamond (Mining Sack, Large Mining Sack)";
    private static final String OUT = "Removed items:\n -3 Wolf's Tooth (Slayer Sack)";
    private final List<Map<String, Object>> changes = new ArrayList<>();
    private final List<Map<String, Object>> rows = new ArrayList<>();
    private Instant now = Instant.EPOCH;
    private ReplayHarness harness;
    private Settings settings;
    private Tracker tracker;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.prices().name("COAL", "Coal").bazaar("COAL", 4, 3).npc("COAL", 2)
                .name("DIAMOND", "Enchanted Diamond").lowestBin("DIAMOND", 1900)
                .name("TOOTH", "Wolf's Tooth").npc("TOOTH", 10);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        settings = harness.kernel().services().get(Settings.class);
        tracker = harness.services().trackers().tracker(Id.of("items.sack_changes"));
        harness.services().triggers().listen(Id.of("sacks.changed"), changes::add);
        harness.services().triggers().listen(Id.of("sacks.item_changed"), rows::add);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), harness.errors());
    }

    private void chat(String line, String... hover) {
        harness.accept(new Facts.Chat(GameText.of(line), false, List.of(hover)));
    }

    private <T> T value(ValueKey<T> key) {
        return harness.session().values().get(key).orElseThrow();
    }

    @Test
    void fallbackAndFilterModes() {
        var filter = harness.services().chatFilter();
        chat(COAL);
        assertEquals(4L, changes.getFirst().get("added"));
        assertTrue(harness.alerts().isEmpty());
        assertTrue(filter.decide(COAL).keeps());
        chat(COAL, DETAIL);
        assertTrue(filter.decide(COAL).hide());
        assertTrue(filter.decide(COAL, List.of()).keeps());
        assertTrue(filter.decide(COAL, List.of("new format")).keeps());
        assertTrue(filter.decide(COAL, List.of(DETAIL)).hide());
        assertFalse(SackChanges.decide("Someone: " + COAL, settings, true).hide());
        settings.set(SackChanges.CHAT, "hide");
        assertTrue(filter.decide(COAL).hide());
        chat(COAL, DETAIL);
        settings.set(SackChanges.CHAT, "off");
        assertTrue(filter.decide(COAL).keeps());
        chat(COAL, DETAIL);
        assertEquals(1, harness.alerts().size());
        settings.set(SackChanges.CHAT, "value");
        assertTrue(filter.decide(COAL).keeps());
        chat(COAL, DETAIL);
        assertEquals(2, harness.alerts().size());
        assertEquals(5, changes.size());
    }

    @Test
    void signedRowsAndHoverSurviveDispatch() {
        List<ChatReceived> received = new ArrayList<>();
        harness.kernel().events().subscribe(Id.of("test"), ChatReceived.class, EventPriority.NORMAL, received::add);
        chat(BOTH, IN, OUT);
        assertEquals(List.of(IN, OUT), received.getFirst().hover());
        assertEquals(Map.of("item_id", "DIAMOND", "item", "Enchanted Diamond", "delta", 1200L,
                "value", 2280000.0, "sacks", "Mining Sack, Large Mining Sack"), rows.getFirst());
        assertEquals(-30.0, rows.getLast().get("value"));
        assertEquals(-3L, rows.getLast().get("delta"));
        assertEquals(1200L, changes.getFirst().get("added"));
        assertEquals(3L, changes.getFirst().get("removed"));
        assertEquals(2279970.0, value(SackChanges.LAST_NET));
        assertEquals("+1,200 Enchanted Diamond · −3 Wolf's Tooth", value(SackChanges.LAST_CHANGE));
        assertEquals(List.of("chat [SBU] Sacks +1,200 −3 · +2.28M"), harness.alerts());
        assertEquals("+1,200 Enchanted Diamond  2.28M\n−3 Wolf's Tooth  30\n"
                + "Added 2.28M · Removed 30 · Net +2.28M\nMarket prices", harness.hovers().getFirst());
        assertFalse(ChatPatterns.SACKS.compiled().matcher(harness.alerts().getFirst()).matches());
        assertEquals(2280000, tracker.total("added_value"));
        assertEquals(30, tracker.total("removed_value"));
    }

    /** The shape of a live recording of 2026-12-17: one item in and out again within seven seconds. */
    @Test
    void anItemInAndOutAgainIsNoRow() {
        harness.prices().name("EYE", "L.A.S.R.'s Eye").npc("EYE", 100);
        chat("[Sacks] +1 item, -1 item. (Last 7s.)",
                "Added items:\n  +1 L.A.S.R.'s Eye (Dungeon Sack)\n\nThis message can be disabled in the settings.",
                "Removed items:\n  -1 L.A.S.R.'s Eye (Dungeon Sack)\n\nThis message can be disabled in the settings.");
        assertEquals(2, rows.size());
        assertEquals(List.of(), value(SackChanges.PANEL).items());
        assertEquals("", value(SackChanges.LAST_CHANGE));
        assertEquals(List.of(), harness.alerts());
        chat("[Sacks] +3 items. (Last 7s.)", "Added items:\n  +3 L.A.S.R.'s Eye (Dungeon Sack)");
        assertEquals(3, value(SackChanges.PANEL).items().getFirst().delta());
    }

    @Test
    void compactionNetsOut() {
        harness.prices().name("CLAW", "Ancient Claw").npc("CLAW", 5)
                .name("E_CLAW", "Enchanted Ancient Claw").npc("E_CLAW", 800);
        chat("[Sacks] +1 item, -160 items. (Last 30s.)",
                "+1 Enchanted Ancient Claw (Sack)", "-160 Ancient Claw (Sack)");
        assertEquals(0.0, value(SackChanges.LAST_NET), 0.001);
        assertEquals(0.0, changes.getFirst().get("net_value"));
    }

    @Test
    void partialQuotesAndOmissions() {
        chat(COAL, "Added items:\n +2 Coal (Sack)\n +1 Mystery (Sack)\nand 1 other item");
        assertTrue(harness.alerts().getFirst().endsWith("~+6"));
        assertEquals(1L, changes.getFirst().get("unpriced"));
        assertEquals("", rows.getLast().get("item_id"));
        assertEquals(0.0, rows.getLast().get("value"));
        assertTrue(harness.hovers().getFirst().contains("Mystery  no price"));
        assertTrue(harness.hovers().getFirst().contains("1 other item not listed by Hypixel"));
        var matcher = SackPatterns.SUMMARY.compiled().matcher(BOTH);
        assertTrue(matcher.matches());
        var parsed = SackMessage.parse(new TextMatch(SackPatterns.SUMMARY, BOTH, matcher),
                List.of(IN + "\nand 2 other items", OUT + "\nand 3 other items\nThis message can be disabled"),
                harness.prices(), "market");
        assertEquals(2, parsed.moreAdded());
        assertEquals(3, parsed.moreRemoved());
    }

    @Test
    void unknownOnlyKeepsNamesWithoutInventingAQuote() {
        chat(COAL, "+4 Unlisted (Mining Sack)");
        assertEquals("chat [SBU] Sacks +4", harness.alerts().getFirst());
        assertEquals("Unlisted no price", value(SackChanges.TOP));
        assertTrue(value(SackChanges.PANEL).incomplete());
        settings.set(SackChanges.CHAT, "value");
        chat(COAL, "+4 Unlisted (Mining Sack)");
        assertEquals(1, harness.alerts().size());
    }

    @Test
    void rankedHoverAndHudUseIndependentLimits() {
        settings.set(SackChanges.HUD_ROWS, 1L);
        StringBuilder hover = new StringBuilder();
        for (int i = 1; i <= 13; i++) {
            harness.prices().name("ID" + i, "Item " + i).npc("ID" + i, i);
            hover.append("+1 Item ").append(i).append(" (Sack)\n");
        }
        chat("[Sacks] +13 items. (Last 30s.)", hover.toString());
        assertEquals("Item 13 +13", value(SackChanges.TOP));
        assertEquals("+1 Item 13 · +1 Item 12 · +1 Item 11", value(SackChanges.LAST_CHANGE));
        assertTrue(harness.hovers().getFirst().startsWith("+1 Item 13  13"));
        assertTrue(harness.hovers().getFirst().contains("+1 more"));
        assertFalse(harness.hovers().getFirst().contains("Item 1  "));
    }

    @Test
    void npcAndThresholdStillTrack() {
        settings.set(SackChanges.PRICE, "npc");
        settings.set(SackChanges.MIN_VALUE, 9L);
        chat(COAL, DETAIL);
        assertEquals(8, tracker.total("net_value"));
        assertTrue(harness.alerts().isEmpty());
        settings.set(SackChanges.MIN_VALUE, 8L);
        chat("[Sacks] -4 items. (Last 30s.)", "-4 Coal (Mining Sack)");
        assertEquals("chat [SBU] Sacks −4 · −8", harness.alerts().getFirst());
        assertTrue(harness.hovers().getFirst().endsWith("NPC prices"));
        assertEquals(0, tracker.total("net_value"));
    }

    @Test
    void mergeOnceButKeepRawRowEvents() {
        settings.set(SackChanges.MERGE_SECONDS, 120L);
        chat(COAL, DETAIL);
        chat(COAL, DETAIL);
        harness.ticks(2399);
        assertEquals(2, rows.size());
        assertEquals(2, tracker.total("messages"));
        assertTrue(changes.isEmpty());
        assertTrue(harness.alerts().isEmpty());
        harness.ticks(1);
        assertEquals(1, changes.size());
        assertEquals("+8 Coal", changes.getFirst().get("items"));
        assertEquals(List.of("chat [SBU] Sacks +8 · +24"), harness.alerts());
        assertTrue(harness.hovers().getFirst().startsWith("Last 2m\n+8 Coal  24"));
    }

    @Test
    void windowExpiresIndependentlyOfProfileTotals() {
        chat(COAL, DETAIL);
        now = now.plusSeconds(60);
        chat(COAL, DETAIL);
        assertEquals("Coal +24", value(SackChanges.TOP));
        assertEquals(24.0, value(SackChanges.WINDOW_NET));
        assertEquals(tracker.perHour("net_value"), value(SackChanges.RATE));
        now = now.plusSeconds(540);
        harness.ticks(20);
        assertEquals(12.0, value(SackChanges.WINDOW_NET));
        now = now.plusSeconds(60);
        harness.ticks(20);
        assertEquals(0.0, value(SackChanges.WINDOW_NET));
        assertEquals("", value(SackChanges.TOP));
        assertEquals(24.0, value(SackChanges.SESSION_NET));
    }

    @Test
    void profileSwitchClearsValuesAndPendingBatch() {
        String first = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
        chat(first);
        settings.set(SackChanges.MERGE_SECONDS, 1L);
        chat(COAL, DETAIL);
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17");
        harness.ticks(20);
        assertTrue(changes.isEmpty());
        assertTrue(harness.session().values().get(SackChanges.WINDOW_NET).isEmpty());
        assertEquals(0, tracker.total("net_value"));
        chat(first);
        assertEquals(12, tracker.total("net_value"));
    }

    @Test
    void patternsCoverFoldExamples() {
        for (String example : ChatPatterns.SACKS.examples()) {
            assertTrue(SackPatterns.SUMMARY.compiled().matcher(example).matches());
        }
        for (var pattern : List.of(SackPatterns.SUMMARY, SackPatterns.ROW, SackPatterns.MORE, SackPatterns.HEADER)) {
            for (var example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
    }

    @Test
    void npcValuation() {
        harness.prices().valuation(Valuation.NPC);
        chat(COAL, DETAIL);
        assertEquals(8, tracker.total("net_value"));
        assertTrue(harness.hovers().getFirst().endsWith("NPC prices"));
        assertTrue(SackDisplay.content(harness.session().values()).toString().contains("NPC"));
        chat(BOTH, IN, OUT);
        assertEquals(1L, changes.getLast().get("unpriced"));
        assertEquals(-22, tracker.total("net_value"));
    }
}
