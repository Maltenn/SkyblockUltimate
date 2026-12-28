package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** What a contest medal opens, and what a contest still needs. */
class TurboCropTest {
    private static final String PROFILE = "12345678-1234-1234-1234-123456789ab1";
    private static final String OTHER = "12345678-1234-1234-1234-123456789ab2";
    /** The list of the recording of 2026-12-14. */
    private static final List<String> LIST = List.of("\u25CF\u25CF\u25CF\u25CC\u25CC Wheat", "\u25CF\u25CF\u25CF\u25CF\u25CC Carrot",
            "\u25CF\u25CF\u25CF\u25CF\u25CC Potato", "\u25CC\u25CC\u25CC\u25CC\u25CC Pumpkin", "\u25CF\u25CF\u25CC\u25CC\u25CC Melon Slice",
            "\u25CF\u25CC\u25CC\u25CC\u25CC Mushroom", "\u25CF\u25CC\u25CC\u25CC\u25CC Cactus", "\u25CC\u25CC\u25CC\u25CC\u25CC Sugar Cane",
            "\u25CF\u25CF\u25CC\u25CC\u25CC Nether Wart", "\u25CF\u25CC\u25CC\u25CC\u25CC Cocoa Beans", "\u25CF\u25CC\u25CC\u25CC\u25CC Sunflower",
            "\u25CF\u25CF\u25CC\u25CC\u25CC Moonflower", "\u25CF\u25CF\u25CF\u25CF\u25CC Wild Rose");
    private Instant now = Instant.parse("2026-12-14T17:00:00Z");
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        settings = game.kernel().settings();
        settings.set(ContestWatch.REMIND, true);
        game.warp("mini1", "garden", "Apple", PROFILE);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private static SkyblockItem tool(String id, String enchant, int level) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\",\"enchantments\":{\"" + enchant + "\":" + level + "}}"),
                id, List.of("LEGENDARY HOE"), 1).orElseThrow();
    }

    private void anita(List<String> lore) {
        game.kernel().events().post(new MenuChanged(Optional.of(new Menu("shop", "Anita", Optional.empty(), 54,
                List.of(new MenuItem(51, "paper", Optional.empty(), 1, "Unique Brackets Reached", lore)))), Optional.empty()));
        game.kernel().events().post(new MenuChanged(Optional.empty(), Optional.empty()));
    }

    private List<String> tooltip(SkyblockItem item) {
        return game.services().tooltips().lines(item).stream().map(line -> line.text())
                .filter(text -> text.startsWith("Turbo-")).toList();
    }

    @Test void theMedalDecidesTheLevel() {
        assertEquals(3, TurboCrop.cap(0));
        assertEquals(4, TurboCrop.cap(1));
        for (int medal = 2; medal <= 5; medal++) assertEquals(7, TurboCrop.cap(medal));
        assertEquals(13, FortuneRead.brackets(LIST).size());
        assertEquals(3, FortuneRead.brackets(LIST).get("Wheat"));
        assertEquals(0, FortuneRead.brackets(LIST).get("Sugar Cane"));
        assertEquals(Map.of(), FortuneRead.brackets(List.of("Wheat", "\u25CF\u25CF Wheat")));
        var medals = CropMedals.of(FortuneRead.brackets(LIST), Map.of("Sugar Cane", 1, "Melon", 5, "Wheat", 1));
        assertEquals(1, medals.of("Sugar Cane").orElseThrow());
        assertEquals(5, medals.of("Melon Slice").orElseThrow());
        assertEquals(3, medals.of("Wheat").orElseThrow(), "a later Bronze takes nothing away");
        assertEquals(Map.of(), CropMedals.of(Map.of(), Map.of("Wheat", 1)).best(), "contests alone are not all medals");
    }

    @Test void theToolSaysWhichMedalItNeeds() {
        var cane = tool("THEORETICAL_HOE_CANE_3", "turbo_cane", 7);
        assertEquals(List.of(), tooltip(cane), "medals not read yet");
        anita(LIST);
        assertEquals(List.of("Turbo-Cane VII works as III \u00B7 needs a Silver medal"), tooltip(cane));
        assertEquals(List.of("Turbo-Cane IV works as III \u00B7 needs a Bronze medal"),
                tooltip(tool("THEORETICAL_HOE_CANE_3", "turbo_cane", 4)));
        assertEquals(List.of(), tooltip(tool("THEORETICAL_HOE_CANE_3", "turbo_cane", 3)));
        assertEquals(List.of("Turbo-Cacti V works as IV \u00B7 needs a Silver medal"),
                tooltip(tool("CACTUS_KNIFE", "turbo_cactus", 5)));
        assertEquals(List.of(), tooltip(tool("THEORETICAL_HOE_WHEAT_3", "turbo_wheat", 7)));
        settings.set(Fortune.TURBO, false);
        assertEquals(List.of(), tooltip(cane));
        settings.set(Fortune.TURBO, true);
        game.warp("mini2", "hub", "Apple", PROFILE);
        assertEquals(1, tooltip(cane).size(), "kept over a warp");
        game.warp("mini3", "garden", "Banana", OTHER);
        assertEquals(List.of(), tooltip(cane), "another profile has its own medals");
    }

    @Test void cropsWithoutTheMedalCountAsYours() {
        assertEquals(Set.of(), ContestWatch.mine(settings, values));
        settings.set(ContestWatch.MEDAL, "silver");
        assertEquals(Set.of(), ContestWatch.mine(settings, values), "nothing known yet: as before");
        anita(LIST);
        assertEquals(Set.of("pumpkin", "mushroom", "cactus", "sugar cane", "cocoa beans", "sunflower"),
                ContestWatch.mine(settings, values));
        settings.set(ContestWatch.WANTED, "Wheat");
        settings.set(ContestWatch.MEDAL, "bronze");
        assertEquals(Set.of("wheat", "pumpkin", "sugar cane"), ContestWatch.mine(settings, values));
        settings.set(ContestWatch.WANTED, "");
        anita(LIST.stream().map(line -> "\u25CF\u25CF\u25CF\u25CF\u25CF" + line.substring(5)).toList());
        assertFalse(ContestWatch.mine(settings, values).isEmpty(), "all won is not the same as every crop");
        assertTrue(Collections.disjoint(ContestWatch.mine(settings, values), Set.of("wheat", "pumpkin", "sugar cane")));
    }

    private void tab(String starts, String bonus, String spray) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, java.util.stream.Stream.of("               Info",
                "Area: Garden", " Server: mini1", "Pests:", " Alive: 0", " Bonus: " + bonus, " Spray: " + spray,
                "Jacob's Contest:", " Starts In: " + starts, " \u25CB Wheat", " \u25CB Potato", " \u25CB Pumpkin")
                .map(GameText::of).toList()));
    }

    private String missing() {
        game.ticks(21);
        return values.get(ContestPrep.MISSING).orElse("");
    }

    private void ready() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 mini1"), GameText.of("\u23E3 Plot - 6"))));
        game.kernel().events().post(new InventorySnapshot(Map.of(3, VacuumReadTest.bag("a", 44),
                4, tool("SPRAYONATOR", "none", 1))));
    }

    private void saveWheat() {
        var tracker = game.services().trackers().tracker(Id.of("garden.farm_start"));
        tracker.setLabel("pin_wheat_7", "-96,68,96,100");
        tracker.setLabel("start_wheat_3", "96,68,0,200");
    }

    @Test void firstChosenFarmPrefersAPinOverANewerRun() {
        saveWheat();
        game.services().trackers().tracker(Id.of("garden.farm_start")).setLabel("pin_potato_2", "-96,68,0,300");
        settings.set(ContestWatch.WANTED, "Potato, Wheat");
        tab("2m", "INACTIVE", "None");
        assertTrue(game.alerts().contains("title Jacob's contest in 2m · Wheat, Potato, Pumpkin · Wheat on Plot 7"),
                game.alerts().toString());
    }

    @Test void skipAnUnknownFarmAndUseTheFirstLearnedOne() {
        game.services().trackers().tracker(Id.of("garden.farm_start")).setLabel("start_potato_2", "-96,68,0,300");
        settings.set(ContestWatch.WANTED, "Wheat, Potato");
        tab("2m", "INACTIVE", "None");
        assertTrue(game.alerts().contains("title Jacob's contest in 2m · Wheat, Potato, Pumpkin · Potato on Plot 2"));
    }

    @Test void noCropChosenGivesNoDirections() {
        saveWheat();
        tab("2m", "INACTIVE", "None");
        assertTrue(game.alerts().contains("title Jacob's contest in 2m · Wheat, Potato, Pumpkin"));
    }

    @Test void noDirectionsWithTheFarmMarksSwitchedOff() {
        saveWheat();
        settings.set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("garden.farm_start.enabled", true), false);
        settings.set(ContestWatch.WANTED, "Wheat");
        tab("2m", "INACTIVE", "None");
        assertTrue(game.alerts().contains("title Jacob's contest in 2m · Wheat, Potato, Pumpkin"), game.alerts().toString());
    }

    @Test void aFarmOnAnotherProfileDoesNotCount() {
        saveWheat();
        game.warp("mini2", "garden", "Pear", OTHER);
        settings.set(ContestWatch.WANTED, "Wheat");
        tab("2m", "INACTIVE", "None");
        assertTrue(game.alerts().contains("title Jacob's contest in 2m · Wheat, Potato, Pumpkin"));
    }

    @Test void theReminderNamesOnlyWhatIsMissing() {
        saveWheat();
        var soon = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("garden.contest_soon"), soon::add);
        settings.set(ContestWatch.WANTED, "Wheat");
        ready();
        tab("20m", "INACTIVE", "None");
        assertEquals("", missing(), "too early");
        tab("2m", "INACTIVE", "None");
        assertEquals("Hand in 40 pests, spray Dung", missing());
        assertEquals(1, soon.size());
        assertTrue(game.alerts().contains("title Jacob's contest in 2m \u00B7 Wheat, Potato, Pumpkin \u00B7 Hand in 40 pests, spray Dung"),
                game.alerts().toString());
        tab("2m", "+200\uE051 30m", "None");
        assertEquals("Spray Dung", missing());
        tab("2m", "+200\uE051 30m", "Dung (30m)");
        assertEquals("", missing(), "all set");
        tab("2m", "INACTIVE", "Dung (30m)");
        assertEquals("Hand in 40 pests", missing());
        now = now.plusSeconds(121);
        assertEquals("", missing(), "it has begun");
        assertEquals(1, soon.size());
    }

    @Test void nothingIsGuessed() {
        ready();
        tab("2m", "INACTIVE", "None");
        assertEquals("", missing(), "no crop chosen");
        settings.set(ContestWatch.WANTED, "Cactus");
        tab("1m", "INACTIVE", "None");
        assertEquals("", missing(), "not the player's contest");
        settings.set(ContestWatch.WANTED, "Pumpkin");
        tab("2m", "+200\uE051 30m", "Something new");
        assertEquals("", missing(), "a word we do not know");
        tab("2m", "+200\uE051 30m", "Compost (9m)");
        assertEquals("Spray Tasty Cheese", missing());
        game.kernel().events().post(new InventorySnapshot(Map.of()));
        assertEquals("", missing(), "no Sprayonator with them");
    }

    /** After a warp the tab list is read seconds before the profile id, and the medals come with the id. */
    @Test void aWarpDoesNotMakeEveryContestYours() {
        var soon = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("garden.contest_soon"), soon::add);
        settings.set(ContestWatch.MEDAL, "bronze");
        anita(LIST.stream().map(line -> "\u25CF\u25CF\u25CF\u25CF\u25CF" + line.substring(5)).toList());
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        tab("2m", "INACTIVE", "None");
        game.ticks(40);
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + PROFILE), false));
        game.ticks(40);
        assertEquals(List.of(), soon, "every medal is won");
        anita(LIST);
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini3", "SKYBLOCK", null, "garden", null));
        tab("2m", "INACTIVE", "None");
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + PROFILE), false));
        game.ticks(40);
        assertEquals(1, soon.size(), "Pumpkin has none yet");
    }
}
