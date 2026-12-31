package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.DropOdds;
import io.github.maltenn.skyblockultimate.api.skyblock.MagicFind;
import io.github.maltenn.skyblockultimate.api.skyblock.RngMeter;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class DropChancesTest {
    private static final String SORROW = "dwarven/SORROW", BLADE = "revenant/SCYTHE_BLADE";

    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private CollectionOdds odds;

    @BeforeEach void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        settings = game.kernel().settings();
        settings.set(CollectionLog.SOUND, "none");
        odds = new CollectionOdds(values, settings, game.services().trackers());
        go("mining_3");
        profile("Apple", 1);
    }

    @AfterEach void quiet() {
        assertEquals(List.of(), game.errors());
        assertEquals(List.of(), game.alerts());
    }

    private void go(String mode) { game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null)); }

    private void profile(String name, int id) {
        for (String line : List.of("You are playing on profile: " + name, "Profile ID: 00000000-0000-0000-0000-00000000000" + id)) {
            game.accept(new Facts.Chat(GameText.of(line), false));
        }
    }

    private void stats(String find) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Stats & Equipment"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(25, "minecraft:paper", null, 1,
                GameText.of("Miscellaneous Stats"), List.of(GameText.of(" \uE01A Magic Find " + find))))));
        game.accept(new Facts.MenuClosed(1));
    }

    private void kill(String mob, int times) {
        for (int i = 0; i < times; i++) {
            now = now.plusSeconds(2);
            game.kernel().events().post(new KillCredited(new MobDied(i, mob, OptionalLong.empty(), List.of(), true), KillCredited.Proof.HIT));
        }
        game.ticks(20);
    }

    private Tracker tracker(String id) { return game.services().trackers().tracker(Id.of(id)); }

    @Test void theStatsMenuSaysItAndEveryProfileKeepsItsOwn() {
        assertTrue(values.get(MagicFind.TOTAL).isEmpty());
        assertEquals(List.of("Open your stats once for your own chance"), odds.lines(SORROW));
        stats("156.4");
        assertEquals(156.4, values.get(MagicFind.TOTAL).orElseThrow());
        profile("Banana", 2);
        assertTrue(values.get(MagicFind.TOTAL).isEmpty());
        profile("Apple", 1);
        assertEquals(156.4, values.get(MagicFind.TOTAL).orElseThrow());
        go("rift");
        stats("12");
        assertEquals(156.4, values.get(MagicFind.TOTAL).orElseThrow(), "the Rift has a Magic Find of its own");
        go("hub");
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Stats:"), GameText.of(" Magic Find: 204"))));
        assertEquals(204, values.get(MagicFind.TOTAL).orElseThrow());
        settings.set(DropChances.MAGIC_FIND, 300.0);
        assertEquals(300, values.get(MagicFind.TOTAL).orElseThrow(), "what the player typed in wins");
        settings.set(DropChances.MAGIC_FIND, -1.0);
        assertEquals(204, values.get(MagicFind.TOTAL).orElseThrow());
    }

    @Test void damagedSavesSayNothing() {
        tracker("diana_rates").setLabel("menu_magic_find", "oops");
        profile("Banana", 2);
        profile("Apple", 1);
        assertTrue(values.get(MagicFind.TOTAL).isEmpty());
    }

    @Test void theLogSaysWhatTheChanceMeans() {
        stats("150");
        assertEquals(List.of("About 1 in 100 with your 150 Magic Find", "50% after 69 kills, 90% after 230"), odds.lines(SORROW));
        kill("Ghost", 9);
        assertEquals(2, odds.lines(SORROW).size(), "too few to say anything");
        kill("Ghost", 91);
        assertEquals("100 kills · about 63% would have it by now", odds.lines(SORROW).getLast());
        assertEquals(100, tracker("mob_kills").total("ghost"));
        game.services().triggers().fire(Id.of("drop.rare"), Map.of("item", "Sorrow", "count", 1L));
        assertEquals(2, odds.lines(SORROW).size(), "it dropped");
    }

    @Test void onlyTheSelectedDropGetsTheMeter() {
        stats("150");
        var original = odds.lines(BLADE);
        try (var live = values.publish(RngMeter.current("zombie"))) {
            var meter = new RngMeter("Scythe Blade", "SCYTHE_BLADE", 6200, 10000, 280, 1);
            live.set(new RngMeter("Scythe Blade", "", 6200, 10000, 280, 0));
            assertEquals("RNG meter 62%", odds.lines(BLADE).getLast());
            meter.save(tracker("rng.slayer.zombie"));
            live.set(RngMeter.load(tracker("rng.slayer.zombie")));
            assertEquals("RNG meter 62%, full in about 14 bosses like your last", odds.lines(BLADE).getLast());
            assertEquals(original.getFirst(), odds.lines(BLADE).getFirst());
            for (String mob : List.of("Revenant Horror I", "Revenant Horror II", "Sven Packmaster IV")) {
                assertTrue(DropOdds.meter(values, mob, "SCYTHE_BLADE", "Scythe Blade").isEmpty());
            }
            live.set(meter.select("Scythe Blade", "WARDEN_HEART", 100, 100));
            assertEquals(original, odds.lines(BLADE));
            live.set(meter.select("Scythe Blade", "", 100, 100));
            String full = "RNG meter full, guaranteed on the next boss that can drop it";
            assertEquals(full, odds.lines(BLADE).getLast());
            live.set(meter.select("Scythe Blade", "", 101, 100));
            assertEquals(full, odds.lines(BLADE).getLast());
            for (long goal : List.of(-1L, 0L)) {
                live.set(meter.select("Scythe Blade", "", 10, goal));
                assertEquals(original, odds.lines(BLADE));
            }
            live.set(meter.unselected());
            assertEquals(original, odds.lines(BLADE));
            live.set(RngMeter.EMPTY.select("Enchanted Book (Smite VI)", "ENCHANTMENT_SMITE_6", 999, 1000));
            assertEquals("RNG meter 99%", odds.lines("revenant/SMITE;6").getLast());
            live.set(RngMeter.EMPTY.select("Matcha Dye", "DYE_MATCHA", 1, 2));
            assertEquals(List.of("RNG meter 50%"), odds.lines("revenant/DYE_MATCHA"));
        }
        assertEquals(original, odds.lines(BLADE));
    }

    @Test void aMeterOrAnotherLuckPromisesNothing() {
        stats("150");
        tracker("slayer").add("bosses_revenant_5", 500);
        var lines = odds.lines(BLADE);
        assertEquals("The RNG meter is not counted", lines.getLast());
        assertTrue(lines.stream().noneMatch(line -> line.contains("by now")), lines.toString());
        assertEquals(List.of(), odds.lines("f7/NECRON_HANDLE"));
        assertEquals(List.of(), odds.lines("dwarven/NOTHING"));
        assertEquals(List.of(), odds.lines(""));
        for (var tab : CollectionCatalog.bundled().tabs()) {
            for (var source : tab.sources()) {
                for (var item : source.items()) {
                    var all = odds.lines(source.key(item));
                    assertTrue(all.size() <= 3, all.toString());
                    if (source.id().matches("f\\d|kuudra|pests|dragons|corpses|rift|gifts|tree_gifts|shiny_pigs")) assertEquals(List.of(), all, source.key(item));
                }
            }
        }
    }

    private static final String SINEW = "revenant/SHARD_OF_THE_SHREDDED";

    private void slayer(int level) {
        var saved = tracker("skyblock.progress");
        saved.setLabel("slayers", "Zombie\t" + level);
        profile("Banana", 2);
        profile("Apple", 1);
    }

    @Test void aSlayerDropSaysWhichTierAndLevel() {
        assertEquals("From Tier IV, may need a Slayer level", odds.all(BLADE).getFirst());
        assertEquals("From Tier V, needs Zombie Slayer 7", odds.all(SINEW).getFirst());
        assertEquals(odds.lines(SORROW), odds.all(SORROW));
        stats("150");
        // What a pin of it says.
        var slot = CollectionCatalog.bundled().slot(SINEW).orElseThrow();
        assertTrue(odds.rate(slot).startsWith("About 1 in "), "nobody has seen the level: " + odds.rate(slot));
        slayer(3);
        assertEquals("Needs Zombie Slayer 7", odds.rate(slot));
        slayer(7);
        assertTrue(odds.rate(slot).startsWith("About 1 in "), odds.rate(slot));
        assertEquals("From Tier V", odds.all(SINEW).getFirst());
        settings.set(DropOdds.SHOWN, false);
        assertEquals(List.of("From Tier V"), odds.all(SINEW));
    }

    @Test void onlyMobsOfTheLogAreCountedAndNothingWhileItIsOff() {
        kill("Somebody", 3);
        assertEquals(0, tracker("mob_kills").total("somebody"));
        settings.set(DropOdds.SHOWN, false);
        game.kernel().features().refresh();
        kill("Ghost", 20);
        assertEquals(0, tracker("mob_kills").total("ghost"));
        stats("150");
        assertEquals(List.of(), odds.lines(SORROW));
        assertEquals("1 in 250", odds.rate(CollectionCatalog.bundled().slot(SORROW).orElseThrow()));
    }

    @Test void aPinFollowsKillsAndMagicFind() {
        game.services().triggers().fire(CollectionLog.EDIT, Map.of("action", "pin", "slot", SORROW));
        assertEquals("1 in 250", pin().rate());
        assertEquals(-1, pin().byNow());
        stats("150");
        kill("Ghost", 100);
        assertEquals("About 1 in 100", pin().rate());
        assertEquals(63, pin().byNow());
        assertTrue(values.get(CollectionPins.VIEW).orElseThrow().content().toString().contains("about 63% would have it"));
    }

    private CollectionPins.Pin pin() {
        game.ticks(20);
        return values.get(CollectionPins.VIEW).orElseThrow().pins().getFirst();
    }
}
