package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.XpTasks;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

/** The menus that show what a profile did before the mod, from the live tour of 2026-12-14 (issue #96). */
class ProgressMenusTest {
    private static final String APPLE = "11111111-1111-1111-1111-111111111111";
    private static final String BANANA = "22222222-2222-2222-2222-222222222222";

    private static final Recording LIVE = Recording.read(
            Path.of("src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz"));

    private final ReplayHarness game = new ReplayHarness();

    private XpTasks tasks() {
        return game.session().values().get(SkyblockValues.XP_TASKS).orElse(XpTasks.EMPTY);
    }

    private void open(int id, String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(id, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(id, List.of(items)));
        game.accept(new Facts.MenuClosed(id));
    }

    private static SlotItem item(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:paper", null, 1, GameText.of(name),
                java.util.Arrays.stream(lore).map(GameText::of).toList());
    }

    @Test
    void theLiveTourProvesWhatTheProfileDid() {
        // The recording began after the join, so its first server is not in it.
        game.warp("mini1", "hub", "Apple", APPLE);
        game.play(new Recording(LIVE.facts().stream()
                .takeWhile(timed -> !(timed.fact() instanceof Facts.Connection)).toList()));
        assertTrue(game.errors().isEmpty(), game.errors().toString());

        var tasks = tasks();
        // On "Ways to Level Up" only.
        var commissions = tasks.task("Commission Milestones").orElseThrow();
        assertEquals(OptionalLong.of(255), commissions.xp());
        assertTrue(commissions.complete());
        assertEquals(OptionalLong.of(376), tasks.task("Trophy Fish").orElseThrow().xp());
        // No maximum.
        var pets = tasks.task("Pet Score").orElseThrow();
        assertEquals(OptionalLong.of(990), pets.xp());
        assertTrue(pets.max().isEmpty());
        assertFalse(pets.complete());
        // Steps, with and without a count.
        assertEquals(new XpTasks.Step(true, OptionalInt.of(5), OptionalInt.of(5)),
                tasks.task("Defeat Slayers").orElseThrow().steps().get("Defeat Revenant Horror"));
        assertEquals(new XpTasks.Step(false, OptionalInt.of(4), OptionalInt.of(5)),
                tasks.task("Defeat Slayers").orElseThrow().steps().get("Defeat Sven Packmaster"));
        assertEquals(Optional.of(true), tasks.done("Complete Dungeons", "Complete The Catacombs"));
        assertEquals(Optional.of(false), tasks.done("Complete Dungeons", "Complete Master Mode The Catacombs"));
        assertEquals(Optional.of(true), tasks.done("Slay Dragons", "Slay Superior Dragon"));
        assertEquals(Optional.of(false), tasks.done("Defeat Kuudra", "Defeat Kuudra Fiery Tier"));
        var scrolls = tasks.task("Fast Travels Unlocked").orElseThrow();
        assertEquals(OptionalInt.of(27), scrolls.stepCount());
        assertEquals(14, scrolls.steps().size());
        assertEquals(Optional.empty(), tasks.done("Fast Travels Unlocked", "Not on the page"));
        // Category buttons and the sort button are not tasks.
        for (String button : List.of("Core Tasks", "Dungeon Tasks", "Sort", "Unlocked", "Recently Viewed ➜")) {
            assertTrue(tasks.task(button).isEmpty(), button);
        }

        var values = game.session().values();
        var warps = values.get(SkyblockValues.WARP_ACCESS).orElseThrow();
        assertEquals(Optional.of(true), warps.unlocked("dungeon_hub"));
        assertEquals(Optional.of(true), warps.unlocked("home"));
        assertEquals(Optional.of(false), warps.unlocked("rift"));
        // From the page "Hub Warps". The Carnival warp says neither.
        assertEquals(Optional.of(true), warps.unlocked("museum"));
        assertEquals(Optional.of(false), warps.unlocked("da"));
        assertEquals(Optional.empty(), warps.unlocked("carnival"));

        assertEquals(Optional.of(668L), values.get(SkyblockValues.CRAFTED_MINIONS));
        assertEquals(Optional.of(31L), values.get(SkyblockValues.MINION_LIMIT));

        var bosses = values.get(SkyblockValues.BOSS_COLLECTIONS).orElseThrow();
        assertEquals(OptionalLong.of(22), bosses.count("Bonzo"));
        assertEquals(OptionalLong.of(18), bosses.count("The Professor"));
        assertEquals(OptionalLong.of(1), bosses.count("Necron"));
        assertEquals(OptionalLong.of(14), bosses.count("Kuudra"));
        assertEquals(8, bosses.kills().size());
    }

    @Test
    void aWarpKeepsTheReadingsAndAnotherProfileDoesNotSeeThem() {
        game.warp("mini1", "hub", "Apple", APPLE);
        open(1, "Fast Travel", item(10, "Dungeon Hub - Spawn", "/warp dungeon_hub", "", "Click to warp!"));
        game.warp("mini2", "dungeon_hub", "Apple", APPLE);
        var values = game.session().values();
        assertEquals(Optional.of(true), values.get(SkyblockValues.WARP_ACCESS).orElseThrow().unlocked("dungeon_hub"));

        game.warp("mini3", "hub", "Banana", BANANA);
        assertTrue(values.get(SkyblockValues.WARP_ACCESS).isEmpty());
        game.warp("mini4", "hub", "Apple", APPLE);
        assertTrue(values.get(SkyblockValues.WARP_ACCESS).isPresent());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void aReadingBeforeTheProfileIsKnownGoesToIt() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        open(1, "Hub Warps", item(10, "Hub - Castle", "/warp castle", "Warp not unlocked!"));
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + APPLE), false));
        game.warp("mini2", "hub", "Apple", APPLE);
        assertEquals(Optional.of(false),
                game.session().values().get(SkyblockValues.WARP_ACCESS).orElseThrow().unlocked("castle"));
    }

    @Test
    void aTasksOwnPageAddsStepsUnderItsFullName() {
        game.warp("mini1", "hub", "Apple", APPLE);
        open(1, "Tasks ➜ Miscellaneous", item(29, "Abiphone Contacts", "85 Tasks", "", " ✖ Hoppity", " ✔ Walter",
                "And 70 more...", "", "Total Progress: 17.6%", "                          150/850 XP"));
        open(2, "Miscellaneous ➜ Abiphone Contac",
                item(10, "Hoppity", "This task can only be completed once!"),
                item(11, "Suus", "You have completed this task!"));
        var contacts = tasks().task("Abiphone Contacts").orElseThrow();
        assertEquals(OptionalLong.of(150), contacts.xp());
        assertEquals(OptionalInt.of(85), contacts.stepCount());
        assertEquals(Optional.of(false), tasks().done("Abiphone Contacts", "Hoppity"));
        assertEquals(Optional.of(true), tasks().done("Abiphone Contacts", "Walter"));
        assertEquals(Optional.of(true), tasks().done("Abiphone Contacts", "Suus"));
        assertEquals(1, tasks().tasks().size());
    }

    @Test
    void aBossNeverKilledCountsAsZero() {
        game.warp("mini1", "hub", "Apple", APPLE);
        open(1, "Boss Collections", item(16, "Necron", "Kill this boss once to view collection"));
        assertEquals(OptionalLong.of(0),
                game.session().values().get(SkyblockValues.BOSS_COLLECTIONS).orElseThrow().count("Necron"));
    }
}
