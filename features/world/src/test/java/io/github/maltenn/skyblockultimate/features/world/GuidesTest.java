package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.ItemPages;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Following a guide: the card, the way, what ticks a step off, and what is left after a warp or a restart. */
class GuidesTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private long now = 1_000_000;
    private int server;
    private Vec3 feet = new Vec3(-2.5, 70, -40.5);
    private ClientMenus.Model screen;
    private final List<Map<String, Object>> began = new ArrayList<>(), finished = new ArrayList<>();

    @BeforeEach
    void start() { boot("hub", 1); }

    private void boot(String mode, int profile) {
        screen = null;
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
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
        var triggers = game.kernel().services().get(Triggers.class);
        triggers.listen(Guides.STEP_BEGAN, began::add);
        triggers.listen(Guides.FINISHED, finished::add);
        warp(mode, profile);
    }

    @AfterEach
    void clean() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void warp(String mode, int profile) {
        game.warp("mini" + ++server + "B", mode, profile == 1 ? "Apple" : "Pear", "00000000-0000-0000-0000-00000000000" + profile);
        game.ticks(10);
    }

    private String type(String text) { return game.services().modCommands().run(("guides " + text).strip()).text(); }
    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }
    private void tab(String... lines) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, Arrays.stream(lines).map(GameText::of).toList()));
    }
    private void menu(String title, String... names) {
        var items = new ArrayList<SlotItem>();
        for (String name : names) items.add(new SlotItem(items.size(), "minecraft:paper", null, 1, GameText.of(name), List.of()));
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, items));
        game.accept(new Facts.MenuClosed(1));
    }
    private Optional<GuideCard> card() { return values.get(GuideCard.CARD); }
    private String step() { return values.get(Guides.STEP).orElse(""); }
    private int marks() { return game.services().waypoints().on("hub").size(); }
    private void next(int times) { for (int i = 0; i < times; i++) type("next"); }

    @Test
    void nothingShowsUntilAGuideIsStarted() {
        game.ticks(100);
        chat("[NPC] Lazy Miner: Hello!");
        assertTrue(card().isEmpty());
        assertEquals("", step());
        assertEquals(0, marks());
        assertEquals(List.of(), game.said());
        assertTrue(type("next").contains("No guide started"));
        assertTrue(type("flying").contains("No guide"));
    }

    private static final String HINT = "New to SkyBlock? The guide First days leads you step by step";

    private void level(int level) { tab("Info", "Area: Hub", "SB Level: [" + level + "] 10/100 XP"); }

    private void walk(int seconds) {
        for (int i = 0; i < seconds; i++) {
            feet = new Vec3(feet.x() + (i % 2 == 0 ? 1 : -1), feet.y(), feet.z());
            game.ticks(20);
        }
    }

    private long hints() { return game.said().stream().filter(said -> said.contains(HINT)).count(); }

    @Test
    void aNewPlayerHearsOfTheGuidesOnce() {
        level(1);
        game.ticks(20 * 300);
        assertEquals(0, hints(), "nobody walks while the setup is open");
        walk(GuideHint.SECONDS / 2);
        assertEquals(0, hints());
        warp("dynamic", 1);
        level(1);
        walk(GuideHint.SECONDS / 2 + 3);
        assertEquals(1, hints(), "a warp keeps the minute");
        assertTrue(game.alerts().contains("button [SBU] " + HINT + " [Open guides]"), game.alerts().toString());
        assertTrue(card().isEmpty());
        walk(GuideHint.SECONDS + 5);
        warp("hub", 1);
        level(2);
        walk(GuideHint.SECONDS + 5);
        assertEquals(1, hints());
        warp("hub", 2);
        level(1);
        walk(GuideHint.SECONDS + 5);
        assertEquals(1, hints(), "nor on a second profile");
    }

    @Test
    void nobodyElseHearsOfTheGuides() {
        walk(GuideHint.SECONDS + 5);
        assertEquals(0, hints(), "the level is not known");
        level(5);
        walk(GuideHint.SECONDS + 5);
        assertEquals(0, hints());
        warp("combat_1", 1);
        level(1);
        walk(GuideHint.SECONDS + 5);
        assertEquals(0, hints(), "not among mobs");
        warp("hub", 1);
        level(1);
        sidebar("☀ Stranded");
        walk(GuideHint.SECONDS + 5);
        assertEquals(0, hints(), "a Stranded profile never sees the Hub");
    }

    @Test
    void whoBeganAGuideKnowsThem() {
        level(1);
        type("first days");
        type("stop");
        walk(GuideHint.SECONDS + 5);
        assertEquals(0, hints(), "began one");
        warp("hub", 2);
        level(1);
        walk(GuideHint.SECONDS + 5);
        assertEquals(0, hints(), "on another profile too");
    }

    @Test
    void whoFoundTheListKnowsThem() {
        level(1);
        open();
        screen.closed();
        walk(GuideHint.SECONDS + 5);
        assertEquals(0, hints(), "found the list");
    }

    @Test
    void anNpcStepLeadsThereAndEndsWhenTheNpcSpeaks() {
        type("first days");
        assertEquals("Do Jerry's first task", step());
        assertEquals("Private Island", card().orElseThrow().place());
        next(2);
        assertEquals("Talk to the Lazy Miner", step(), "already in the Hub, so that step is done");
        assertEquals(4, card().orElseThrow().number());
        assertTrue(card().orElseThrow().metres() > 50);
        assertEquals(1, marks());
        chat("[NPC] Farmer Rigby: Hello!");
        chat("Bob: [NPC] Lazy Miner: Hello!");
        assertEquals("Talk to the Lazy Miner", step());
        chat("[NPC] Lazy Miner: Hello!");
        assertEquals("Talk to Farmer Rigby", step());
        assertEquals(1, marks());
        assertEquals("rigby", began.getLast().get("step"));
        assertEquals("Guide stopped, your place is kept", type("stop"));
        assertTrue(card().isEmpty());
        assertEquals(0, marks());
        type("first days");
        assertEquals("Talk to Farmer Rigby", step());
    }

    /** Sienna and the Lumber Jack speak before the work is done, and no line we know says when it is: the player ticks. */
    @Test
    void aQuestThatBeginsWithATalkIsNotTickedByIt() {
        type("first days");
        next(2);
        chat("[NPC] Lazy Miner: Hello!");
        chat("[NPC] Farmer Rigby: Hello!");
        assertEquals("Visit Smelter Sienna", step());
        chat("[NPC] Smelter Sienna: Hello!");
        assertEquals("Visit Smelter Sienna", step());
        next(1);
        tab("Info", "Area: Hub", "Skills:", " Combat 1: 50%");
        assertEquals("Talk to the Librarian", step());
        chat("[NPC] Master Librarian: Hello!");
        assertEquals("Help the Lumber Jack", step());
        chat("[NPC] Lumber Jack: Hello!");
        assertEquals("Help the Lumber Jack", step());
    }

    /** The wiki: Ike asks about Michael first, and sends away who has not talked to him. */
    @Test
    void ikeCountsOnlyOnceHeTakesThePlayerOn() {
        type("first days");
        var guide = GuideCatalog.bundled().stream().filter(g -> g.id().equals("first_days")).findFirst().orElseThrow();
        while (!step().equals("Talk to Ike")) next(1);
        chat("[NPC] Ike: You heard what Michael said about Mob Types?");
        chat("[NPC] Ike: Then go talk to him, bro.");
        assertEquals("Talk to Ike", step());
        chat("[NPC] Ike: You heard what Michael said about Mob Types?");
        chat("[NPC] Ike: Not to flex, but I've seen enough films to know about every mob type in existence.");
        assertEquals("Kill five mob types", step());
        assertEquals(17, guide.steps().size());
    }

    /** Progress is the id of the step to do: the steps of the older guide keep their order, so nobody skips one. */
    @Test
    void whoWasHalfwayThroughTheOlderGuideSkipsNothingOfIt() {
        var steps = GuideCatalog.bundled().stream().filter(guide -> guide.id().equals("first_days")).findFirst()
                .orElseThrow().steps().stream().map(GuideCatalog.Step::id).toList();
        var older = List.of("getting_started", "minions", "hub", "lazy_miner", "rigby", "librarian", "bank", "level_3",
                "elizabeth", "unique", "storage", "level_7");
        assertEquals(older, steps.stream().filter(older::contains).toList());
    }

    @Test
    void theWayIsNotShownTwice() {
        type("first days");
        next(2);
        feet = new Vec3(3.5, 62, -118.5);
        game.ticks(10);
        assertEquals(0, marks());
        feet = new Vec3(60, 70, 0);
        game.ticks(20);
        assertEquals(0, marks(), "off to do what the NPC asked for");
        assertEquals("Lazy Miner", card().orElseThrow().place());
        warp("hub", 1);
        assertEquals(0, marks());
    }

    @Test
    void levelsTickStepsOff() {
        type("your first dungeon");
        assertEquals("Reach Combat XV", step());
        tab("Info", "Area: Hub", "Skills:", " Combat 14: 50%");
        assertEquals("Reach Combat XV", step());
        menu("Your Skills", "Mining LIV", "Combat XV");
        assertEquals("Go to the Dungeon Hub", step());
        warp("dungeon_hub", 1);
        assertEquals("Talk to Mort", step());
        menu("Catacombs Gate");
        assertEquals("Find a party", step());
        assertEquals(List.of(), game.said());
    }

    @Test
    void whatIsDoneAlreadyIsSkippedAtOnce() {
        tab("Info", "Area: Hub", "SB Level: [6] 10/100 XP");
        type("unlock the garden");
        assertEquals("Go to the Garden", step());
        assertEquals("Garden", card().orElseThrow().place());
    }

    @Test
    void aStepPickedByHandStays() {
        tab("Info", "Area: Hub", "SB Level: [6] 10/100 XP");
        type("unlock the garden");
        type("back");
        assertEquals("Reach SkyBlock Level 5", step());
        game.ticks(40);
        warp("hub", 1);
        tab("Info", "Area: Hub", "SB Level: [6] 11/100 XP");
        assertEquals("Reach SkyBlock Level 5", step());
        type("next");
        assertEquals("Go to the Garden", step());
        type("back");
        assertEquals("This is the first step", type("back"));
    }

    @Test
    void theLastStepEndsItOnce() {
        type("hub fairy souls");
        next(6);
        assertTrue(card().isEmpty());
        assertEquals(List.of(Map.of("guide", "fairy_souls")), finished);
        assertEquals(1, game.said().size(), game.said().toString());
        warp("hub", 1);
        assertEquals(1, game.said().size());
        type("hub fairy souls");
        assertEquals("Open the souls guide", step(), "from the beginning again");
    }

    @Test
    void aWarpKeepsTheStepAndSaysNothing() {
        type("first days");
        next(2);
        int before = began.size();
        warp("garden", 1);
        assertEquals("Talk to the Lazy Miner", step());
        assertEquals("Hub", card().orElseThrow().place());
        assertNull(card().orElseThrow().metres());
        assertEquals(0, game.services().waypoints().on("garden").size());
        warp("hub", 1);
        assertEquals(1, marks());
        assertEquals(before, began.size());
        assertEquals(List.of(), game.said());
    }

    @Test
    void theWarpThatEndsAStepBeginsTheNext() {
        warp("dynamic", 1);
        type("first days");
        next(2);
        assertEquals("Go to the Hub", step());
        warp("hub", 1);
        assertEquals("Talk to the Lazy Miner", step());
        assertEquals("lazy_miner", began.getLast().get("step"));
        int before = began.size();
        warp("hub", 1);
        assertEquals(before, began.size());
    }

    @Test
    void eachProfileHasItsOwn() {
        type("first days");
        warp("hub", 2);
        assertTrue(card().isEmpty());
        warp("hub", 1);
        assertEquals("Do Jerry's first task", step());
    }

    @Test
    void aDamagedSaveBeginsAgain() {
        type("first days");
        next(2);
        var tracker = game.kernel().services().get(Trackers.class).tracker(Guides.TRACKER);
        tracker.setLabel("at.first_days", "no such step");
        warp("hub", 1);
        assertEquals("Do Jerry's first task", step());
        tracker.setLabel("on", "???");
        warp("hub", 1);
        assertTrue(card().isEmpty());
        type("first days");
        assertEquals("Do Jerry's first task", step());
    }

    @Test
    void withoutTickingOffTheStepWaits() {
        game.kernel().settings().set(Guides.AUTO, false);
        type("first days");
        next(2);
        assertEquals("Go to the Hub", step());
        next(1);
        chat("[NPC] Lazy Miner: Hello!");
        assertEquals("Talk to the Lazy Miner", step());
        game.kernel().settings().set(Guides.WAY, false);
        assertEquals(0, marks());
    }

    private void sidebar(String... lines) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Arrays.stream(lines).map(GameText::of).toList()));
    }

    @Test
    void aSlayerQuestTicksItsStepsOff() {
        type("first slayer");
        assertEquals("Get the Undead Sword", step());
        chat("[NPC] Bartender: Hello!");
        assertEquals("Talk to Maddox", step());
        assertEquals(1, marks());
        menu("Slayer");
        assertEquals("Start Revenant Horror I", step());
        chat("Bob:   SLAYER QUEST STARTED!");
        assertEquals("Start Revenant Horror I", step());
        chat("  SLAYER QUEST STARTED!");
        assertEquals("Kill zombies", step());
        sidebar("Slayer Quest", "Revenant Horror I", "50/100 Combat XP");
        assertEquals("Kill zombies", step());
        sidebar("Slayer Quest", "Revenant Horror I", "Slay the boss!");
        assertEquals("Kill the boss", step());
        warp("hub", 1);
        assertEquals("Kill the boss", step());
        chat("  SLAYER QUEST COMPLETE!");
        assertEquals("Reach Combat V", step());
        chat("  SLAYER QUEST COMPLETE!");
        assertEquals("Reach Combat V", step());
    }

    @Test
    void aBossThatDiesAtOnceIsNotWaitedFor() {
        type("first slayer");
        chat("[NPC] Bartender: Hello!");
        menu("Slayer");
        chat("  SLAYER QUEST STARTED!");
        assertEquals("Kill zombies", step());
        sidebar("Slayer Quest", "Revenant Horror I", "Boss slain!");
        chat("  NICE! SLAYER BOSS SLAIN!");
        assertEquals("Reach Combat V", step());
        assertEquals("Spiders Den", card().orElseThrow().place(), "Ike is where the levels come from");
    }

    /** Ike is the way to Combat V, so a player who is past it is not sent to him. */
    @Test
    void whoIsPastCombatFiveIsNotSentToIke() {
        tab("Info", "Area: Hub", "Skills:", " Combat 14: 50%");
        type("first slayer");
        chat("[NPC] Bartender: Hello!");
        menu("Slayer");
        chat("  SLAYER QUEST STARTED!");
        sidebar("Slayer Quest", "Revenant Horror I", "Boss slain!");
        chat("  NICE! SLAYER BOSS SLAIN!");
        assertEquals("Do Revenant Horror II", step());
    }

    @Test
    void theZoneACharmOpensEndsItsStep() {
        warp("rift", 1);
        type("the rift's timecharms");
        next(3);
        assertEquals("Place it in the Gallery", step());
        sidebar("ф Wyld Woods");
        assertEquals("Place it in the Gallery", step());
        sidebar("ф West Village");
        assertEquals("Buy Mirrored", step());
        next(1);
        sidebar("ф Village Plaza");
        assertEquals("Buy SkyBlock Citizen", step());
    }

    @Test
    void kuudraEndsWithTheGamesOwnLine() {
        type("your first kuudra run");
        next(3);
        assertEquals("Enter the arena", step());
        warp("kuudra", 1);
        assertEquals("Become a Specialist", step());
        chat("KUUDRA DOWN!");
        assertEquals("Become a Specialist", step());
        next(3);
        chat("Bob: KUUDRA DOWN!");
        assertEquals("Beat Kuudra", step());
        chat("  KUUDRA DOWN!");
        assertEquals("Open your free chest", step());
    }

    @Test
    void dianaWaitsForTheRitualAndCountsBurrows() {
        type("your first diana event");
        assertEquals("Wait for the ritual", step());
        var perk = values.publish(io.github.maltenn.skyblockultimate.api.value.ValueKey.of(
                "mayor.perk." + Guides.RITUAL + ".active", Boolean.class));
        perk.set(false);
        assertEquals("Wait for the ritual", step());
        perk.set(true);
        assertEquals("Go to Diana", step());
        next(3);
        assertEquals("Dig your first burrow", step());
        chat("You dug out a Griffin Burrow! (1/4)");
        assertEquals("Follow the arrow", step());
        chat("You dug out a Griffin Burrow! (2/4)");
        assertEquals("Follow the arrow", step());
        chat("Oi! You dug out a Minos Hunter!");
        assertEquals("Finish the chain", step());
        chat("You finished the Griffin Burrow chain! (4/4)");
        assertEquals("Sell Griffin Feathers", step());
        perk.close();
    }

    @Test
    void aSpotOfOurOwnNotesIsLedTo() {
        tab("Info", "Area: Hub", "Skills:", " Combat 20: 50%");
        type("your first dungeon");
        assertEquals("Go to the Dungeon Hub", step());
        assertEquals("Dungeon Hub portal", card().orElseThrow().place());
        assertNotNull(card().orElseThrow().metres());
        assertEquals(1, marks());
    }

    // The list.

    private ItemPages pages() { return screen.pages().orElseThrow(); }
    private ItemPages.Row row(String page, String name) {
        return pages().pages().stream().filter(p -> p.title().equals(page)).findFirst().orElseThrow().rows().stream()
                .filter(r -> r.name().equals(name)).findFirst().orElseThrow();
    }
    private void open() {
        game.kernel().events().post(new FeatureKeyPressed(Id.of("world.guides")));
        assertNotNull(screen);
    }

    @Test
    void theListStartsPicksTicksAndStops() {
        type("");
        game.ticks(2);
        assertNotNull(screen, "once the chat is gone");
        assertEquals(List.of("Guides"), pages().pages().stream().map(ItemPages.Page::title).toList());
        screen.click(row("Guides", "First days").slot(), 0);
        assertEquals("All guides", pages().other().orElseThrow().label());
        assertEquals(18, pages().pages().getFirst().rows().size());
        screen.click(row("First days", "Start").slot(), 0);
        assertNull(screen);
        assertEquals("Do Jerry's first task", step());
        open();
        screen.click(row("Now: First days", "Do Jerry's first task").slot(), 0);
        assertNotNull(screen, "several can be ticked off");
        assertEquals("Craft more minions", step());
        assertEquals("1/17", row("Guides", "First days").count());
        screen.click(row("Guides", "First days").slot(), 0);
        assertEquals("Done", row("First days", "1. Do Jerry's first task").count());
        assertEquals("Now", row("First days", "2. Craft more minions").count());
        screen.click(row("First days", "10. Bank your coins").slot(), 0);
        assertNull(screen);
        assertEquals("Bank your coins", step());
        open();
        screen.click(row("Now: First days", "Stop this guide").slot(), 0);
        assertNull(screen);
        assertTrue(card().isEmpty());
    }

    @Test
    void wordsFindGuidesAndSteps() {
        open();
        screen.search("catacombs");
        assertEquals("Your first Dungeon", row("Guides", "Your first Dungeon").name());
        screen.search("backpack");
        var found = row("Steps", "Get a Small Backpack");
        assertEquals("Skills and collections", found.where());
        int page = pages().pages().stream().filter(p -> p.title().equals("Steps")).findFirst().orElseThrow().slot();
        assertFalse(screen.tip(page, 0).orElseThrow().lore().isEmpty());
        screen.click(found.slot(), 0);
        assertEquals("Get a Small Backpack", step());
        open();
        screen.search("zzz");
        assertTrue(pages().pages().isEmpty());
    }

    @Test
    void aWarpClosesTheOpenList() {
        open();
        warp("garden", 1);
        assertNull(screen);
    }
}
