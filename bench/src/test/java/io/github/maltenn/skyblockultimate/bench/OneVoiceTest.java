package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.features.everyday.ChatAlerts;
import io.github.maltenn.skyblockultimate.features.everyday.CollectionLog;
import io.github.maltenn.skyblockultimate.features.garden.ContestWatch;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** One event, one alert, with the features of several modules on (docs/settings-search.md, "One voice"). */
class OneVoiceTest {
    private static final String DROP = "CRAZY RARE DROP! (Scythe Blade) (+250% ✯ Magic Find)";
    private static final String PET = "Your Blue Whale leveled up to level 100!";

    private ReplayHarness game;
    private Settings settings;
    private Instant now = Instant.parse("2026-12-14T12:00:00Z");
    private final List<String> lines = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        var modules = Stream.of(new io.github.maltenn.skyblockultimate.features.everyday.GeneratedModule().modules(),
                new io.github.maltenn.skyblockultimate.features.combat.GeneratedModule().modules(),
                new io.github.maltenn.skyblockultimate.features.dungeons.GeneratedModule().modules(),
                new io.github.maltenn.skyblockultimate.features.garden.GeneratedModule().modules(),
                new io.github.maltenn.skyblockultimate.features.items.GeneratedModule().modules())
                .flatMap(List::stream).toArray(ModuleDescriptor[]::new);
        game = ReplayHarness.withServices(folder, () -> now, modules);
        settings = game.kernel().settings();
        game.services().alerts().log().listen(entry -> {
            if (entry.kind().equals("line")) lines.add(entry.text());
        });
        game.prices().name("SCYTHE_BLADE", "Scythe Blade").averageBin("SCYTHE_BLADE", 5e6, 5).lowestBin("SCYTHE_BLADE", 5e6)
                .lowestBin("BLUE_WHALE;4", 1e6).lowestBin("BLUE_WHALE;4+100", 46e6).averageBin("BLUE_WHALE;4+100", 45e6, 0);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.warp("mini1A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private void frame() {
        game.hud().frame(new TextCanvas(400, 300), new HudSpace(1200, 900, 1, 1), Map.of(), null);
    }

    private void ticks(int count) {
        for (int i = 0; i < count; i++) {
            game.ticks(1);
            now = now.plusMillis(50);
        }
    }

    private long said(String part) {
        return Stream.concat(game.alerts().stream().filter(a -> !a.startsWith("sound ")), lines.stream())
                .filter(a -> a.contains(part)).count();
    }

    private void tab(String... rows) {
        var all = new ArrayList<GameText>();
        for (String row : rows) all.add(GameText.of(row));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, all));
    }

    /** From the sidebar and chat to the log, through both modules: the quest is named with its tier. */
    @Test
    void aSlainBossCountsInTheCollectionLog() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Stream.of("12/14/26 m1A", "Slayer Quest", "Revenant Horror V",
                "Slay the boss!", "www.hypixel.net").map(GameText::of).toList()));
        ticks(2);
        var fields = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(CollectionLog.LOGGED, fields::add);
        chat("  SLAYER QUEST COMPLETE!");
        chat("VERY RARE DROP! (3x Revenant Shard) (+146\uE01A Magic Find)");
        assertEquals(1, fields.size(), fields.toString());
        assertEquals("Revenant Horror", fields.getFirst().get("source"));
        assertEquals(1L, fields.getFirst().get("kc"));
    }

    @Test
    void theCollectionBannerStandsAlone() {
        frame();
        chat(DROP);
        frame();
        ticks(20);
        assertTrue(game.hud().onScreen(Id.of("everyday.collection_banner")));
        assertEquals(0, said("Scythe Blade"), () -> game.alerts() + " " + lines);
        assertTrue(game.alerts().contains("sound RARE"), "the sound of a rare drop stays");
    }

    @Test
    void aBannerThatIsNotOnScreenSilencesNobody() {
        chat(DROP);
        ticks(20);
        assertEquals(1, said("Scythe Blade"), () -> game.alerts() + " " + lines);
    }

    @Test
    void aDropTheLogKnowsIsAnnouncedAtOnceAndOnce() {
        settings.set(CollectionLog.BANNER, "off");
        chat(DROP);
        assertEquals(1, said("Scythe Blade"), () -> game.alerts() + " " + lines);
        ticks(20);
        assertEquals(1, said("Scythe Blade"), () -> game.alerts() + " " + lines);
    }

    @Test
    void whatThePlayerAskedForStays() {
        settings.set(ChatAlerts.ALWAYS, "Scythe Blade");
        frame();
        chat(DROP);
        frame();
        assertEquals(1, said("Scythe Blade"), () -> game.alerts() + " " + lines);
    }

    /** The chat line of a reward chest comes first, then the item in the inventory. */
    private void claim() {
        game.warp("mini3A", "dungeon", "Apple", "00000000-0000-0000-0000-000000000001");
        game.accept(new Facts.MenuOpened(1, GameText.of("Obsidian Chest"), 54));
        frame();
        chat("   RARE REWARD! Necron's Handle");
        game.kernel().events().post(new ItemGained("NECRON_HANDLE", "NECRON_HANDLE", "Necron's Handle", 1));
        frame();
        ticks(40);
    }

    @Test
    void aRewardOfADungeonChestIsSaidOnce() {
        claim();
        assertTrue(game.hud().onScreen(Id.of("everyday.collection_banner")));
        assertEquals(0, said("Necron's Handle"), () -> game.alerts() + " " + lines);
    }

    @Test
    void aRewardWithoutABannerGetsItsNotice() {
        settings.set(CollectionLog.BANNER, "off");
        claim();
        assertEquals(1, said("Necron's Handle"), () -> game.alerts() + " " + lines);
    }

    private void maxPet() {
        SkyblockItem whale = ItemReader.read(ItemReader.parseJson(
                "{\"id\":\"PET\",\"petInfo\":{\"type\":\"BLUE_WHALE\",\"tier\":\"LEGENDARY\",\"exp\":0}}"),
                "Unrelated", List.of(), 1).orElseThrow();
        game.kernel().events().post(new InventorySnapshot(Map.of(0, whale)));
        tab("Info", "Pet:", " [Lvl 99] Blue Whale", " 1,600,000/1.9M XP (84.8%)");
        ticks(1);
        tab("Info", "Pet:", " [Lvl 100] Blue Whale", " MAX LEVEL");
        ticks(1);
        chat(PET);
        ticks(40);
    }

    @Test
    void aPetAtItsLastLevelIsSaidOnce() {
        maxPet();
        assertEquals(1, said("Blue Whale maxed: sells for"), game.alerts()::toString);
        assertEquals(0, said("reached max level"), game.alerts()::toString);
    }

    @Test
    void withoutItsPriceTheOtherLineComes() {
        settings.set(Setting.toggle("items.pet_leveling.enabled", true), false);
        game.kernel().features().refresh();
        maxPet();
        assertEquals(1, said("Blue Whale reached max level"), game.alerts()::toString);
    }

    @Test
    void theGardenWarnsOfAContestAndTheClockDoesNot() {
        contest(true);
        assertEquals(1, said("contest in 2m"), game.alerts()::toString);
        assertEquals(1, said("ontest"), game.alerts()::toString);
    }

    @Test
    void elsewhereTheClockWarns() {
        contest(false);
        assertEquals(1, said("ontest"), game.alerts()::toString);
    }

    @Test
    void aContestThePlayerSilencedStaysSilent() {
        settings.set(ContestWatch.WARN_MINUTES, 0L);
        contest(true);
        assertEquals(0, said("ontest"), game.alerts()::toString);
    }

    @Test
    void aContestWithoutThePlayersCropsStaysSilent() {
        settings.set(ContestWatch.WANTED, "Wheat");
        contest(true);
        assertEquals(0, said("ontest"), game.alerts()::toString);
    }

    @Test
    void anUnknownContestIsNotLostElsewhere() {
        settings.set(ContestWatch.WANTED, "Wheat");
        contest(false);
        assertEquals(1, said("ontest"), "the crops are not known there, so the clock speaks");
    }

    @Test
    void aNewPlayerHearsOfNoContest() {
        contest(true, false);
        contest(false, false);
        assertEquals(0, said("ontest"), game.alerts()::toString);
    }

    private void contest(boolean garden) { contest(garden, true); }

    private void contest(boolean garden, boolean asked) {
        if (asked) {
            settings.set(ContestWatch.REMIND, true);
            settings.set(Setting.toggle("everyday.event_timers.remind.jacobs_contest", false), true);
        }
        var next = SkyblockEvent.JACOBS_CONTEST.current(now);
        while (!next.start().isAfter(now.plusSeconds(180))) {
            now = now.plusSeconds(600);
            next = SkyblockEvent.JACOBS_CONTEST.current(now);
        }
        now = next.start().minus(Duration.ofSeconds(150));
        game.warp("mini2A", garden ? "garden" : "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        ticks(40);
        now = next.start().minus(Duration.ofSeconds(120));
        if (garden) tab("Info", "Area: Garden", "Jacob's Contest:", " Starts in: 2m", " ○ Mushroom");
        ticks(20);
        now = next.start().minus(Duration.ofSeconds(59));
        ticks(40);
    }
}
