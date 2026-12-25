package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The filter kinds that depend on the place, on an earlier line or on who waits on the Garden. */
class QuietAreasTest {
    private static final String BAR = "▬".repeat(64);
    @TempDir Path folder;
    private long now = 1_000_000;
    private ReplayHarness game;
    private Settings settings;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        on("hub");
    }

    private void on(String mode) {
        game.warp("mini" + mode, mode, "Apple", "00000000-0000-0000-0000-000000000001");
    }

    private boolean hidden(String line) {
        return game.services().chatFilter().decide(line).hide();
    }

    private void hides(boolean expected, String... lines) {
        for (String line : lines) assertEquals(expected, hidden(line), line);
    }

    @Test
    void aTreeSaysOnceWhyItTakesNoDamage() {
        settings.set(ChatFilters.TREES_ON, true);
        String tough = "The toughness of this tree is way too high!";
        String growing = "You cannot damage a tree while it is regenerating!";
        hides(false, tough, growing);
        on("foraging_2");
        hides(false, tough, growing);
        hides(true, tough, growing);
        now += 59_000;
        hides(true, tough);
        now += 59_000;
        hides(true, tough);
        now += 61_000;
        hides(false, tough);
        on("foraging_3");
        hides(false, tough);
        hides(true, tough);
        assertEquals(List.of(), game.errors());
    }

    /** Sky Mall was hidden on every island before keep_useful came. */
    @Test
    void whoHidSkyMallKeepsItHiddenOnMiningIslands() {
        settings.set(ChatFilters.SKY_MALL_ON, true);
        for (String mode : List.of("hub", "mining_1", "mining_2", "mining_3", "crystal_hollows", "mineshaft")) {
            on(mode);
            hides(true, "New day! Your Sky Mall buff changed!", "New buff: Gain +100 \uE015 Mining Speed.",
                    "You can disable this messaging by toggling Sky Mall in your /hotm!");
        }
    }

    @Test
    void dailyBuffsCanStayWhereTheyHelp() {
        settings.set(ChatFilters.LOTTERY_ON, true);
        settings.set(ChatFilters.SKY_MALL_ON, true);
        settings.set(ChatFilters.KEEP_USEFUL, true);
        String lottery = "New day! Your Lottery buff changed!";
        String mall = "New day! Your Sky Mall buff changed!";
        hides(true, lottery, "New buff: Gain +50 Helix Fortune.", mall, "New buff: Gain +100 \uE015 Mining Speed.");
        for (String mode : List.of("foraging_1", "foraging_2", "foraging_3")) {
            on(mode);
            hides(false, lottery, "New day! Your Beekeeper buff changed!");
            hides(true, mall);
        }
        for (String mode : List.of("mining_1", "mining_3", "crystal_hollows", "mineshaft")) {
            on(mode);
            hides(false, mall);
            hides(true, lottery);
        }
        settings.set(ChatFilters.KEEP_USEFUL, false);
        hides(true, mall, lottery);
    }

    @Test
    void aReminderShowsOncePerGameAlsoAfterAWarp() {
        settings.set(ChatFilters.REMINDERS_ON, true);
        String rewards = "You haven't claimed your Summer Rewards yet!";
        String npc = "Talk to the Summer Sloth in the Hub!";
        hides(false, rewards, npc);
        on("dynamic");
        hides(true, rewards, npc);
        // The same words without the reminder before them are a quest's.
        hides(false, npc);
        hides(true, rewards);
        now += 1_001;
        hides(false, npc);
        hides(false, "You haven't claimed your Winter Rewards yet!");
    }

    @Test
    void anEventLevelTakesItsFrameAlong() {
        settings.set(ChatFilters.EVENT_LEVEL_ON, true);
        settings.set(ChatFilters.EVENT_LEVEL.route(), "toast");
        // Order and spacing of the live recording of 2026-12-17.
        hides(false, BAR);
        hides(true, "                                # LEVEL UP! #", "",
                "                       You are now Event Level 63!", "                       You earned 26 Event Silver!",
                "", BAR);
        hides(false, "", BAR, "SKYBLOCK LEVEL UP Level 5 ➜ Level 6");
        hides(true, "                                # LEVEL UP! #");
        hides(false, "Someone: hello", "", BAR);
        game.ticks(20);
        assertEquals(4L, game.session().values().get(ChatFilters.ROUTED).orElseThrow());
    }

    @Test
    void onlyWaitingVisitorsAreSilenced() {
        settings.set(ChatFilters.VISITORS_ON, true);
        String refuse = "[NPC] Queen Mismyla: Oh, you refuse to work as well? I should have known.";
        hides(false, refuse);
        on("garden");
        hides(false, refuse);
        var names = game.session().values().publish(ValueKey.of("garden.visitor_names", String.class));
        names.set("Queen Mismyla, Beth");
        hides(true, refuse);
        hides(false, "[NPC] Jacob: My contest has started!", "[NPC] Beth: Something to read.",
                "Someone: [NPC] Queen Mismyla: hi", "Queen Mismyla: hi");
        // Answered: the tab list drops the name before or after the last words.
        names.set("Beth");
        hides(true, refuse);
        now += 60_001;
        hides(false, refuse);
        // New ones talk before the tab list names them.
        String snooty = "[NPC] Resident Snooty: I don't really converse with your kind, but today I'll make an exception.";
        hides(false, snooty);
        hides(true, "Resident Snooty has arrived on your Garden!", snooty);
        on("hub");
        hides(false, snooty);
        names.close();
    }

    @Test
    void capturesOnlyOnTheSafariAndYourOwnSacrificeStays() {
        settings.set(ChatFilters.CAPTURES_ON, true);
        settings.set(ChatFilters.SACRIFICES_ON, true);
        settings.set(ChatFilters.PARKOUR_ON, true);
        settings.set(ChatFilters.LOOT_SHARE_ON, true);
        String capture = "CAPTURE! You caught a Strongarm and gained a Strongarm Shard!";
        hides(false, capture, "SACRIFICE! You turned Ender Boots into 3 Dragon Essence!",
                "BONUS LOOT! You also received Ritual Residue from your sacrifice!",
                "Finished parkour cocoa in 12:34.567!", "Wrong checkpoint for parkour cocoa!",
                "Someone: LOOT SHARE You received loot for assisting Finch!");
        hides(true, "SACRIFICE! Mikecraft1224 turned Young Dragon Boots into 40 Dragon Essence!",
                "Reached checkpoint #4 for parkour cocoa!");
        on("safari");
        hides(true, capture, "\uE012 " + capture, "LOOT SHARE! You received 3 Torrid Shards for assisting oorryyyxx!",
                "LOOT SHARE! You received an Areita Shard from Finch catching an Areita!");
        assertTrue(game.errors().isEmpty());
    }

    @Test
    void offMeansEveryLineStays() {
        settings.set(Setting.toggle(Id.of("everyday.chat_filter") + ".enabled", true), true);
        on("garden");
        for (var pattern : FilterPatterns.ALL) for (String line : pattern.examples()) hides(false, line);
        for (var pattern : FilterPatterns.FOLLOWING) for (String line : pattern.examples()) hides(false, line);
    }
}
