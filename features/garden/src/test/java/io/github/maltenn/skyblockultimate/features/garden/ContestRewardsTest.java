package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import static io.github.maltenn.skyblockultimate.features.garden.ContestRewards.*;
import static io.github.maltenn.skyblockultimate.features.garden.ContestRewardPatterns.*;
import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ContestRewardsTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Instant now = Instant.parse("2026-12-21T12:00:00Z");
    private final List<Map<String, Object>> waiting = new ArrayList<>();
    private final List<Map<String, Object>> claims = new ArrayList<>();
    private final List<Map<String, Object>> bests = new ArrayList<>();
    private static final SlotItem GOLD = item(10, "Early Spring 17th, Year 473", "Melon Slice Contest",
            "Your score: 1,240,000", "You placed in the GOLD bracket!", "PLATINUM (Top 2%): 1,271,000",
            "Click to claim reward!");
    private static final SlotItem SILVER = item(11, "Autumn 31st, Year 472", "Sunflower Contest",
            "You placed in the SILVER bracket!", "Click to claim reward!");
    private static final SlotItem OLD = item(12, "Spring 1st, Year 471", "Carrot Contest",
            "You placed in the BRONZE bracket!");
    private static final SlotItem BUTTON = item(49, "Claim your rewards!");

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        settings = game.kernel().settings();
        values = game.session().values();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("garden");
        var triggers = game.services().triggers();
        triggers.listen(Id.of("garden.contest_rewards_waiting"), waiting::add);
        triggers.listen(Id.of("garden.contest_claimed"), claims::add);
        triggers.listen(Id.of("garden.contest_personal_best"), bests::add);
    }

    @AfterEach void healthy() {
        assertEquals(List.of(), game.errors());
        assertTrue(game.alerts().isEmpty());
    }

    /** The tab list's contest widget with these crops. */
    private void contest(String... crops) {
        var lines = new ArrayList<>(List.of("Info", "Jacob's Contest:", " Starts in: 1h"));
        lines.addAll(List.of(crops));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines.stream().map(GameText::of).toList()));
    }

    private static SlotItem item(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:paper", null, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private void profile(int id) { chat("Profile ID: 12345678-1234-1234-1234-123456789ab" + id); }

    private void open(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
    }

    @Test void medalsPerContestNeedsFiveContests() {
        profile(1);
        open("Your Contests", GOLD, SILVER, OLD);
        assertTrue(values.get(GOLD_RATE).isEmpty());
        open("Your Contests", GOLD, SILVER, OLD, item(13, "Spring 4th, Year 471", "Wheat Contest"),
                item(14, "Spring 7th, Year 471", "Wheat Contest", "You placed in the DIAMOND bracket!"));
        // 1 Gold, 1 Silver, 1 Bronze, nothing, and 1 Gold with 1 Silver.
        assertEquals((1 + 0.25 + 0.125 + 1.25) / 5, values.get(GOLD_RATE).orElseThrow(), 1e-9);
    }

    @Test void wonOnlyAfterAllPagesAndClaim() {
        profile(1);
        var key = io.github.maltenn.skyblockultimate.api.value.ValueKey.of("garden.contest_won_gold", Long.class);
        open("(1/2) Your Contests", GOLD);
        assertTrue(values.get(key).isEmpty());
        open("(2/2) Your Contests", OLD);
        assertEquals(0L, values.get(key).orElseThrow());
        open("(1/2) Your Contests", item(10, "Early Spring 17th, Year 473", "Melon Slice Contest",
                "Your score: 1,240,000", "You placed in the GOLD bracket!"));
        assertEquals(1L, values.get(key).orElseThrow());
    }

    private Menu menu() {
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private Optional<SlotDecoration> mark(int slot) {
        return game.services().slotOverlays().menuSlotDecoration(menu().item(slot).orElseThrow(), menu());
    }

    private String render(int slot) {
        var panels = game.services().menuPanels();
        var layout = new ElementLayout(new FixedWidthMeasurer());
        var canvas = new TextCanvas(120, 80);
        if (slot < 0) {
            if (panels.update(new MenuContents(Optional.of(menu()), List.of()), Themes.MODERN, layout).height() == 0)
                return "";
            panels.drawList().replay(canvas);
        } else {
            if (panels.hover(menu(), menu().item(slot).orElseThrow(), false, Themes.MODERN, layout).height() == 0)
                return "";
            panels.hoverDrawList().replay(canvas);
        }
        return canvas.toString();
    }

    private void claim(int index) {
        chat(CLAIM_OPEN.examples().getFirst());
        chat(CLAIM_CONTEST.examples().get(index));
        chat("  REWARDS");
        chat("    Jacob's Ticket x271");
        chat("    +1 gold medal");
        chat("    +2,293 Bits");
    }

    @Test void rewardsPersistAfterClosingAndChatClearsThem() {
        profile(1);
        open("Your Contests", GOLD, SILVER);
        assertTrue(render(-1).contains("2 to claim"));
        assertEquals(2L, values.get(UNCLAIMED).orElseThrow());
        assertEquals("1 Gold, 1 Silver", values.get(UNCLAIMED_BRACKETS).orElseThrow());
        assertEquals(1L, values.get(WAITING_GOLD).orElseThrow());
        assertEquals(1L, values.get(WAITING_SILVER).orElseThrow());
        assertEquals("Melon Slice · Gold · 1.24M", values.get(LAST).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
        open("Your Contests", GOLD, SILVER);
        assertEquals(1, waiting.size());
        game.accept(new Facts.MenuClosed(1));
        assertEquals("2 contests", values.get(REWARDS_CARD).orElseThrow().claim());
        assertEquals(2L, values.get(UNCLAIMED).orElseThrow());
        claim(1);
        assertEquals(1, claims.size());
        assertEquals(1L, claims.getFirst().get("contests"));
        assertEquals(1L, values.get(UNCLAIMED).orElseThrow());
        assertEquals(271L, values.get(CLAIMED_TICKETS).orElseThrow());
        assertEquals(1L, values.get(CLAIMED_MEDALS).orElseThrow());
        assertEquals(2293L, values.get(CLAIMED_BITS).orElseThrow());
        claim(0);
        assertTrue(values.get(REWARDS_CARD).isEmpty());
        assertTrue(values.get(UNCLAIMED).isEmpty());
        assertTrue(values.get(UNCLAIMED_BRACKETS).isEmpty());
        assertTrue(values.get(WAITING_SILVER).isEmpty());
        assertEquals(2L, values.get(HISTORY_COUNT).orElseThrow());
    }

    @Test void pagesLoadingAndEmptyContents() {
        profile(1);
        open("(1/2) Your Contests", GOLD);
        assertTrue(render(-1).contains("1/2 pages read"));
        open("(2/2) Your Contests", SILVER);
        assertFalse(render(-1).contains("page"));
        assertEquals(2L, values.get(UNCLAIMED).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
        game.accept(new Facts.MenuOpened(1, GameText.of("(1/2) Your Contests"), 54));
        assertEquals(2L, values.get(UNCLAIMED).orElseThrow());
        game.accept(new Facts.MenuContents(1, List.of(BUTTON)));
        assertTrue(render(-1).contains("1/2 pages read"));
        assertEquals(1L, values.get(UNCLAIMED).orElseThrow());
        open("Your Contests", BUTTON);
        assertTrue(values.get(UNCLAIMED).isEmpty());
        assertEquals(2L, values.get(HISTORY_COUNT).orElseThrow());
    }

    @Test void viewsRespondImmediately() {
        profile(1);
        open("Your Contests", GOLD, SILVER, OLD, BUTTON);
        assertEquals("G", mark(10).orElseThrow().text().orElseThrow());
        assertTrue(mark(10).orElseThrow().highlight().isPresent());
        assertEquals("B", mark(12).orElseThrow().text().orElseThrow());
        assertTrue(mark(12).orElseThrow().highlight().isEmpty());
        assertTrue(render(10).contains("Platinum in 31k crops"), render(10));
        assertTrue(render(10).contains("Ready to claim"));
        assertEquals("", render(49));
        settings.set(TINT, false);
        assertTrue(mark(10).orElseThrow().highlight().isEmpty());
        settings.set(SLOT_TEXT, false);
        assertTrue(mark(10).isEmpty());
        settings.set(TINT, true);
        claim(1);
        assertTrue(mark(10).isEmpty());
        assertFalse(render(10).contains("Ready to claim"));
        settings.set(HOVER, false);
        assertEquals("", render(10));
        assertTrue(render(-1).contains("Carrot"));
        settings.set(ROWS, 1L);
        assertFalse(render(-1).contains("Carrot"));
        assertTrue(render(-1).contains("Melon Slice"));
        settings.set(PANEL, false);
        assertEquals("", render(-1));
        assertEquals(1L, values.get(UNCLAIMED).orElseThrow());
        settings.set(Setting.toggle("garden.contest_rewards.enabled", true), false);
        game.kernel().features().refresh();
        for (var key : List.of(UNCLAIMED, UNCLAIMED_BRACKETS, WAITING_GOLD, WAITING_SILVER, WAITING_BRONZE,
                HISTORY_COUNT, LAST, CLAIMED_TICKETS, CLAIMED_MEDALS, CLAIMED_BITS, LIKELY_NEW, REWARDS_CARD)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
    }

    @Test void personalBestRequiresThreeRelatedLines() {
        profile(1);
        chat(BEST_NEW.examples().getFirst());
        chat(BEST_OLD.examples().getFirst());
        assertTrue(bests.isEmpty());
        chat(BEST_FORTUNE.examples().getLast());
        assertEquals(List.of(Map.of("crop", "Potato", "score", 1400694L, "previous", 1176372L,
                "fortune", 46.69)), bests);
    }

    @Test void lateProfileAndSwitchBack() {
        open("Your Contests", GOLD, SILVER);
        claim(1);
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("garden.contest_rewards"));
        assertEquals(1, tracker.session("claims"));
        profile(1);
        assertEquals(1, tracker.session("claims"));
        assertEquals(1L, values.get(UNCLAIMED).orElseThrow());
        profile(2);
        assertTrue(values.get(HISTORY_COUNT).isEmpty());
        assertTrue(values.get(CLAIMED_BITS).isEmpty());
        assertTrue(values.get(REWARDS_CARD).isEmpty());
        open("Your Contests", OLD);
        profile(1);
        assertEquals(2L, values.get(HISTORY_COUNT).orElseThrow());
        assertEquals(2293L, values.get(CLAIMED_BITS).orElseThrow());
        assertEquals("1 Silver", values.get(UNCLAIMED_BRACKETS).orElseThrow());
    }

    @Test void participationIsSeparateSavedAndClearedByReading() {
        profile(1);
        settings.set(Setting.toggle("garden.contest.enabled", true), false);
        // Everything that reads the crop from the tool, as the test says it here.
        for (String id : List.of("farming", "milestone_alert", "sowdust")) {
            settings.set(Setting.toggle("garden." + id + ".enabled", true), false);
        }
        game.kernel().features().refresh();
        game.ticks(1);
        var likely = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("garden.contest_likely"), likely::add);
        try (var running = values.publish(ContestWatch.RUNNING);
             var crop = values.publish(FarmingRate.CROP)) {
            running.set(true);
            contest(" ○ Wheat", " ○ Potato");
            contest();
            crop.set("Wheat");
            game.ticks(1200);
            running.set(false);
            assertEquals(List.of(Map.of("crop", "Wheat")), likely);
            assertEquals("1 contest likely", values.get(REWARDS_CARD).orElseThrow().claim());
            assertTrue(values.get(UNCLAIMED).isEmpty());
            settings.set(GUESS, false);
            assertTrue(values.get(REWARDS_CARD).isEmpty());
            settings.set(GUESS, true);
            profile(2);
            assertTrue(values.get(LIKELY_NEW).isEmpty());
            profile(1);
            assertEquals(1L, values.get(LIKELY_NEW).orElseThrow());
            open("Your Contests", GOLD);
            assertTrue(values.get(LIKELY_NEW).isEmpty());
            assertEquals("1 contest", values.get(REWARDS_CARD).orElseThrow().claim());
        }
    }

    /** The likely contest needs the crops of the tab list, whichever other contest features are on. */
    @Test void likelyWithEveryOtherContestFeatureOff() {
        profile(1);
        for (var module : new GeneratedModule().modules()) {
            for (var feature : module.features()) {
                String id = feature.id().toString();
                if (!id.equals("garden.contest_rewards")) settings.set(Setting.toggle(id + ".enabled", true), false);
            }
        }
        game.kernel().features().refresh();
        game.ticks(2);
        try (var running = values.publish(ContestWatch.RUNNING);
             var crop = values.publish(FarmingRate.CROP)) {
            running.set(true);
            contest(" ○ Wheat", " ○ Potato");
            crop.set("Wheat");
            game.ticks(1300);
            running.set(false);
            assertEquals("1 contest likely", values.get(REWARDS_CARD).orElseThrow().claim());
        }
    }

    @Test void islandAndTimedClose() {
        profile(1);
        location("hub");
        open("Your Contests", GOLD);
        assertTrue(values.get(REWARDS_CARD).isPresent());
        game.accept(new Facts.MenuClosed(1));
        location("mining_3");
        assertTrue(values.get(REWARDS_CARD).isEmpty());
        location("garden");
        assertTrue(values.get(REWARDS_CARD).isPresent());
        chat(CLAIM_OPEN.examples().getFirst());
        chat("Jacob's Ticket");
        now = now.plusSeconds(2);
        game.ticks(20);
        assertEquals(1, claims.size());
        assertEquals(1L, values.get(CLAIMED_TICKETS).orElseThrow());
    }

    @Test void personalBestSaysWhatItAdded() {
        List<String> lines = new ArrayList<>();
        game.session().values().observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        profile(1);
        chat(BEST_NEW.examples().getFirst());
        chat(BEST_OLD.examples().getFirst());
        chat(BEST_FORTUNE.examples().getLast());
        assertEquals(List.of("Potato best · +7.48 Fortune"), lines);
    }
}
