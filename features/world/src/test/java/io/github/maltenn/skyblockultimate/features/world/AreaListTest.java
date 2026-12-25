package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.AreaGuide.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.ItemPages;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The clickable list behind {@code /sbu area} and its key. */
class AreaListTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Instant now = Instant.ofEpochMilli(1_000_000);
    private Vec3 feet = new Vec3(-2.5, 70, -40.5);
    private ClientMenus.Model screen;

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        game.kernel().services().register(ClientMenus.class, (owner, opened) -> {
            assertNull(screen);
            screen = opened;
            return Optional.of((Subscription) () -> {
                if (screen == null) return;
                var closing = screen;
                screen = null;
                closing.closed();
            });
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        warp("hub", "Village");
    }

    @AfterEach
    void clean() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void warp(String mode, String area) {
        game.warp("mini2B", mode, "Apple", "00000000-0000-0000-0000-000000000001");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ " + area))));
        game.ticks(20);
    }

    private void open() {
        game.kernel().events().post(new FeatureKeyPressed(Id.of("world.areas")));
        assertNotNull(screen);
    }

    private ItemPages pages() { return screen.pages().orElseThrow(); }

    private ItemPages.Page page(String title) {
        return pages().pages().stream().filter(p -> p.title().equals(title)).findFirst().orElseThrow(() -> new AssertionError(
                title + " in " + pages().pages().stream().map(ItemPages.Page::title).toList()));
    }

    private ItemPages.Row row(String page, String name) {
        return page(page).rows().stream().filter(r -> r.name().equals(name)).findFirst().orElseThrow(() -> new AssertionError(
                name + " in " + page(page).rows()));
    }

    private static long metres(ItemPages.Row row) { return Long.parseLong(row.count().replaceAll("\\D", "")); }

    private static void nearestFirst(ItemPages.Page page) {
        long last = 0;
        for (var row : page.rows()) {
            if (row.count().isEmpty()) continue;
            assertTrue(metres(row) >= last, page.rows().toString());
            last = metres(row);
        }
    }

    @Test
    void theKeyListsWhatIsNearOnFoot() {
        open();
        assertEquals("Places", pages().title());
        assertEquals(List.of("Areas", "Houses and caves", "NPCs", "Shops and places", "Rounds"),
                pages().pages().stream().map(ItemPages.Page::title).toList());
        for (var page : pages().pages()) nearestFirst(page);
        assertTrue(page("Areas").rows().stream().noneMatch(r -> r.name().equals("Village")), "The player is there");
        assertTrue(pages().other().isEmpty());
        // The mod's list and nothing of it is saved.
        assertEquals("", settings.get(LEARNED));
    }

    @Test
    void oneClickStartsTheLineAndTheButtonEndsIt() {
        open();
        screen.click(row("Areas", page("Areas").rows().getFirst().name()).slot(), 0);
        assertNull(screen);
        String target = values.get(TARGET).orElseThrow();
        open();
        int end = pages().other().orElseThrow().slot();
        screen.click(end, 0);
        assertNull(screen);
        assertTrue(values.get(TARGET).isEmpty(), target);
    }

    @Test
    void aRunningRoundCanBeSkippedAndTakenBackThere() {
        open();
        assertTrue(row("Rounds", "Fishing Hotspots").where().startsWith("8 in turn · "));
        screen.click(row("Rounds", "Fishing Hotspots").slot(), 0);
        var first = game.services().waypoints().on("hub").getFirst();
        open();
        assertEquals(List.of("Skip this one"), page("Fishing Hotspots").rows().stream().map(ItemPages.Row::name).toList());
        screen.click(row("Fishing Hotspots", "Skip this one").slot(), 0);
        assertNull(screen);
        assertNotEquals(first, game.services().waypoints().on("hub").getFirst());
        open();
        screen.click(row("Fishing Hotspots", "Go back").slot(), 0);
        assertEquals(first, game.services().waypoints().on("hub").getFirst());
    }

    @Test
    void theCommandOpensItOnceTheChatIsGone() {
        assertEquals("", game.services().modCommands().run("area").text());
        assertNull(screen);
        game.ticks(2);
        assertNotNull(screen);
        // Again while it is open: nothing.
        game.services().modCommands().run("area");
        game.ticks(2);
        assertNotNull(screen);
    }

    @Test
    void moreShowsTheWholeKindAtOnce() {
        open();
        var npcs = page("NPCs");
        assertEquals(7, npcs.rows().size());
        var more = npcs.rows().getLast();
        assertTrue(more.name().matches("\\+\\d+ more"));
        screen.click(more.slot(), 0);
        assertEquals("Measuring", page("NPCs").rows().getLast().where());
        for (int i = 0; i < 20; i++) screen.tick();
        assertEquals(100, page("NPCs").rows().size());
        nearestFirst(page("NPCs"));
        screen.search("jacob");
        assertEquals("Jacob", row("NPCs", "Jacob").name());
    }

    @Test
    void wordsAlsoFindOtherIslandsAndNameTheWarp() {
        open();
        screen.search("vanessa");
        assertEquals(List.of("The Park"), pages().pages().stream().map(ItemPages.Page::title).toList());
        int alerts = game.alerts().size();
        screen.click(row("The Park", "Vanessa").slot(), 0);
        assertNull(screen);
        assertTrue(values.get(TARGET).isEmpty());
        assertEquals(alerts + 1, game.alerts().size());
        assertTrue(game.alerts().getLast().toString().contains("/warp park"), game.alerts().getLast().toString());
        feet = new Vec3(-370, 80, -30);
        warp("foraging_1", "Birch Park");
        assertEquals("Vanessa", values.get(TARGET).orElseThrow());
        open();
        screen.search("no such place");
        assertTrue(pages().pages().isEmpty());
        assertEquals("No place with that name", pages().empty());
    }

    @Test
    void ownPlacesAreMarkedAndAnUnknownIslandStillSearches() {
        settings.set(LEARNED, "hub|Forest|e 10 70 -40 Village|");
        open();
        assertTrue(row("Areas", "Forest").where().endsWith("visited"));
        screen.click(0, 0);
        screen.click(row("Areas", "Forest").slot(), 1);
        assertNotNull(screen, "Only a left click on a line counts");
        screen.search("");
        // A warp closes the feature's screen with the feature.
        settings.set(Setting.toggle("world.areas.enabled", true), false);
        game.kernel().features().refresh();
        assertNull(screen);
        settings.set(Setting.toggle("world.areas.enabled", true), true);
        game.kernel().features().refresh();
        warp("dynamic", "None");
        open();
        assertTrue(pages().pages().isEmpty());
        screen.search("jacob");
        assertEquals("Jacob", row("Hub", "Jacob").name());
    }

    @Test
    void openedBeforeTheIslandIsKnownItFillsItself() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini9Z", "SKYBLOCK", null, null, null));
        game.ticks(1);
        open();
        assertTrue(pages().pages().isEmpty());
        screen.search("jacob");
        long version = screen.version();
        game.accept(new Facts.Location("mini9Z", "SKYBLOCK", null, "hub", null));
        game.ticks(20);
        assertTrue(screen.version() > version);
        screen.click(row("NPCs", "Jacob").slot(), 0);
        assertEquals("Jacob", values.get(TARGET).orElseThrow());
    }

    /** Three seconds after a line ended at a wrong entrance it is dropped, also under an open list. */
    @Test
    void aPlaceWhoseLastEntranceGoesWhileTheListIsOpen() {
        settings.set(LEARNED, "hub|Nowhere Hill|e 30 70 -40 Village|");
        game.services().modCommands().run("area nowhere");
        assertEquals("Nowhere Hill", values.get(TARGET).orElseThrow());
        feet = new Vec3(30.5, 70, -39.5);
        game.ticks(2);
        assertTrue(values.get(TARGET).isEmpty());
        open();
        int slot = row("Areas", "Nowhere Hill").slot();
        now = now.plusSeconds(4);
        game.ticks(40);
        screen.click(slot, 0);
        assertNull(screen);
        assertTrue(values.get(TARGET).isEmpty());
        assertTrue(game.alerts().getLast().toString().contains("Nowhere Hill"), game.alerts().getLast().toString());
    }

    /** Every island and many words: no list may break on its data. */
    @Test
    void everyIslandOpens() {
        for (String mode : List.of("hub", "farming_1", "foraging_1", "mining_1", "mining_2", "mining_3", "combat_1", "combat_3",
                "crimson_isle", "rift", "dungeon_hub", "fishing_1", "foraging_2", "foraging_3", "winter", "garden", "crystal_hollows")) {
            warp(mode, "None");
            open();
            for (String words : List.of("a", "the", "(", "é", "zzz", "")) {
                screen.search(words);
                var slots = pages().pages().stream().map(ItemPages.Page::slot).toList();
                assertEquals(slots.size(), java.util.Set.copyOf(slots).size(), mode);
            }
            for (var page : pages().pages()) {
                screen.click(page.rows().getLast().slot(), 1);
                if (page.rows().getLast().name().endsWith(" more")) screen.click(page.rows().getLast().slot(), 0);
                for (int i = 0; i < 40; i++) screen.tick();
            }
            for (var page : pages().pages()) nearestFirst(page);
        }
    }

    @Test
    void withoutAPositionThereIsNoList() {
        feet = null;
        game.kernel().events().post(new FeatureKeyPressed(Id.of("world.areas")));
        assertNull(screen);
    }
}
