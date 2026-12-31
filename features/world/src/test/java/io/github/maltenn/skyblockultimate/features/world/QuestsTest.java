package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.ItemPages;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.ChapterProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.ChapterProgress.Proof;
import io.github.maltenn.skyblockultimate.api.skyblock.ChapterProgress.State;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.Recording;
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

/** Following chapters and quests: what the game's menus say, what is ticked off live, and what is left after a warp. */
class QuestsTest {
    private static final Recording MENUS =
            Recording.read(Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz"));

    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private int server;
    private Vec3 feet = new Vec3(-2.5, 70, -40.5);
    private ClientMenus.Model screen;
    private final List<Map<String, Object>> began = new ArrayList<>(), finished = new ArrayList<>();

    @BeforeEach
    void start() { boot("backwater_bayou"); }

    private void boot(String mode) {
        screen = null;
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(1_000_000),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        game.kernel().services().register(ClientMenus.class, (owner, opened) -> {
            screen = opened;
            return Optional.of((Subscription) () -> {
                if (screen == null) return;
                var closing = screen;
                screen = null;
                closing.closed();
            });
        });
        var triggers = game.kernel().services().get(Triggers.class);
        triggers.listen(Quests.STEP_BEGAN, began::add);
        triggers.listen(Quests.FINISHED, finished::add);
        warp(mode, 1);
    }

    @AfterEach
    void clean() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void warp(String mode, int profile) {
        game.warp("mini" + ++server + "B", mode, profile == 1 ? "Apple" : "Pear", "00000000-0000-0000-0000-00000000000" + profile);
        game.ticks(10);
    }

    private String type(String text) { return game.services().modCommands().run(("quests " + text).strip()).text(); }
    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }
    private static SlotItem item(int slot, String icon, String name, String... lore) {
        return new SlotItem(slot, icon, null, 1, GameText.of(name), Arrays.stream(lore).map(GameText::of).toList());
    }
    private void menu(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
        game.accept(new Facts.MenuClosed(1));
    }
    /** The menus of Marc's recording that hold one of these titles. */
    private void recorded(String... titles) {
        var wanted = List.of(titles);
        boolean open = false;
        for (var timed : MENUS.facts()) {
            if (timed.fact() instanceof Facts.MenuOpened opened) open = wanted.contains(opened.title().plain().strip());
            if (open && (timed.fact() instanceof Facts.MenuOpened || timed.fact() instanceof Facts.MenuContents)) game.accept(timed.fact());
        }
        game.accept(new Facts.MenuClosed(1));
        game.ticks(2);
    }
    /** The menu of the Bayou's chapters with so many tasks done in each. */
    private void bayou(int... done) {
        var set = set("backwater_bayou");
        var items = new SlotItem[done.length];
        for (int i = 0; i < done.length; i++) items[i] = item(19 + i, "minecraft:yellow_stained_glass_pane",
                "Chapter " + QuestCatalog.roman(i + 1), "Backwater Bayou", "", "   " + done[i] + "/" + set.chapter(i + 1).tasks().size());
        menu("Backwater Bayou", items);
    }
    private static QuestCatalog.Chapters set(String id) {
        return QuestCatalog.sets().stream().filter(set -> set.id().equals(id)).findFirst().orElseThrow();
    }
    private ChapterProgress.Task task(String set, String id) {
        return values.get(SkyblockValues.CHAPTERS).orElseThrow().islands().stream().filter(island -> island.id().equals(set))
                .flatMap(island -> island.chapters().stream()).flatMap(chapter -> chapter.tasks().stream())
                .filter(task -> task.id().equals(id)).findFirst().orElseThrow();
    }
    private ChapterProgress.Quest quest(String name) {
        return values.get(SkyblockValues.CHAPTERS).orElseThrow().quests().stream().filter(quest -> quest.name().equals(name))
                .findFirst().orElseThrow();
    }
    private Optional<GuideCard> card() { return values.get(Quests.CARD); }
    private String step() { return values.get(Quests.STEP).orElse(""); }

    @Test
    void nothingShowsUntilSomethingIsFollowed() {
        recorded("Chapters", "Backwater Bayou", "Quest Log");
        game.ticks(100);
        assertTrue(card().isEmpty());
        assertEquals(List.of(), game.said());
        assertTrue(type("next").contains("Nothing followed"));
        assertTrue(type("flying carpet").contains("No quest"));
    }

    @Test
    void theRecordedMenusSayHowFarHeIs() {
        recorded("Chapters");
        type("golemforge");
        assertEquals("Talk to Golemsmith Gabriel", step(), "not begun yet");
        assertTrue(card().orElseThrow().place().startsWith("Gold Mine"), card().toString());
        type("backwater bayou");
        assertEquals("Open /chapters bayou", step(), "only the sum is known");
        assertEquals(28L, values.get(Quests.DONE).orElseThrow());
        recorded("Backwater Bayou");
        assertEquals("Click Chapter IV in /chapters bayou", step());
        assertEquals("Backwater Bayou IV", card().orElseThrow().guide());
        assertEquals(5, card().orElseThrow().number());
        assertEquals(6, card().orElseThrow().total());
        assertEquals(State.DONE, task("backwater_bayou", set("backwater_bayou").chapter(1).tasks().getFirst().id()).state());
        assertEquals(Optional.of(Proof.FOUND), task("backwater_bayou", set("backwater_bayou").chapter(1).tasks().getFirst().id()).proof());
        assertEquals(State.UNKNOWN, task("backwater_bayou", set("backwater_bayou").chapter(4).tasks().getFirst().id()).state());
    }

    @Test
    void theRecordedQuestLogHasTheStep() {
        recorded("Quest Log");
        var log = values.get(SkyblockValues.CHAPTERS).orElseThrow().quests().stream().filter(quest -> quest.state() == State.OPEN).toList();
        assertTrue(log.size() >= 5, log.toString());
        type(log.getFirst().name());
        assertFalse(step().isEmpty());
        assertNotEquals("Open /quests", step());
        assertFalse(step().endsWith("."), step());
    }

    @Test
    void thePageOfAChapterSaysWhichTasksAreLeft() {
        bayou(1, 0, 0, 0, 0, 0, 0);
        type("bayou");
        assertEquals("Click Chapter I in /chapters bayou", step());
        var tasks = set("backwater_bayou").chapter(1).tasks();
        var items = new SlotItem[tasks.size()];
        for (int i = 0; i < items.length; i++) items[i] = item(i, "minecraft:paper", tasks.get(i).title(), i == 1 ? "CLAIMED" : "Reward");
        menu("Chapter I", items);
        assertEquals(tasks.getFirst().title(), step());
        assertEquals(State.DONE, task("backwater_bayou", tasks.get(1).id()).state());
        assertEquals(State.OPEN, task("backwater_bayou", tasks.getFirst().id()).state());
        type("next");
        assertEquals(Optional.of(Proof.HAND), task("backwater_bayou", tasks.getFirst().id()).proof());
        // The game does not agree with the player.
        menu("Chapter I", items);
        assertEquals(State.OPEN, task("backwater_bayou", tasks.getFirst().id()).state());
        assertEquals(tasks.getFirst().title(), step());
    }

    @Test
    void aPageThatCannotBeReadIsNoDeadEnd() {
        bayou(1, 0, 0, 0, 0, 0, 0);
        type("bayou");
        assertEquals("Click Chapter I in /chapters bayou", step());
        menu("Chapter II", item(3, "minecraft:paper", "Something new"));
        assertEquals("Click Chapter I in /chapters bayou", step(), "another page");
        menu("Backwater Bayou ➜ Chapter I", item(3, "minecraft:paper", "Something new"));
        var tasks = set("backwater_bayou").chapter(1).tasks();
        assertEquals(tasks.getFirst().title(), step());
        type("next");
        assertEquals(tasks.get(1).title(), step(), "one was done, and it is that one");
        assertEquals(State.OPEN, task("backwater_bayou", tasks.get(1).id()).state());
        bayou(6, 1, 0, 0, 0, 0, 0);
        assertEquals("Click Chapter II in /chapters bayou", step());
        assertTrue(type("skip").contains("one by one"));
        assertEquals(set("backwater_bayou").chapter(2).tasks().getFirst().title(), step());
    }

    @Test
    void zeroInTheMenuForgetsOurTicks() {
        bayou(0, 0, 0, 0, 0, 0, 0);
        type("bayou");
        var first = set("backwater_bayou").chapter(1).tasks().getFirst();
        type("next");
        assertEquals(State.DONE, task("backwater_bayou", first.id()).state());
        menu("Chapters", item(13, "minecraft:player_head", "Backwater Bayou", "Total Progress", "0/38"));
        assertEquals(State.OPEN, task("backwater_bayou", first.id()).state());
    }

    @Test
    void aQuestWithoutAStartIsRead() {
        type("find all fairy souls");
        menu("Quest Log", item(10, "minecraft:player_head", "Find all Fairy Souls", "", " ✖ Found: 274/295", "", "Forever ongoing quest..."),
                item(50, "minecraft:book", "Completed Quests"));
        assertEquals("Found: 274/295", step());
    }

    @Test
    void aQuestThatIsNotInTheLogEnds() {
        warp("hub", 1);
        type("library card");
        String person = QuestBook.person(QuestBook.known(values.get(Quests.NAME).orElseThrow()).orElseThrow().at().name());
        chat("[NPC] " + person + ": Hello!");
        assertEquals("Open /quests", step());
        log("Another quest", "Do that.");
        assertTrue(card().isEmpty());
        assertTrue(finished.isEmpty(), "nobody saw it end");
        assertTrue(game.said().toString().contains("not in your Quest Log"), game.said().toString());
    }

    @Test
    void whatCanBeDoneAnywhereSendsNobodyAway() {
        warp("hub", 1);
        bayou(0, 0, 0, 0, 0, 0, 0);
        var orb = set("backwater_bayou").list().stream().flatMap(chapter -> chapter.tasks().stream())
                .filter(task -> task.id().equals("craft_a_bayou_water_orb")).findFirst().orElseThrow();
        assertTrue(orb.anywhere());
        var fish = set("backwater_bayou").list().stream().flatMap(chapter -> chapter.tasks().stream())
                .filter(task -> task.id().equals("catch_a_trash_gobbler"))
                .findFirst().orElseThrow();
        assertFalse(fish.anywhere());
    }

    @Test
    void aTaskIsTickedOffWhenItHappensAndStaysOverAWarp() {
        bayou(0, 0, 0, 0, 0, 0, 0);
        type("bayou");
        for (var creature : List.of("Titanoboa")) {
            var line = QuestCatalog.catches().get(creature).examples().getFirst();
            chat(line);
        }
        var caught = QuestCatalog.sets().stream().flatMap(set -> set.list().stream()).flatMap(chapter -> chapter.tasks().stream())
                .filter(task -> task.done().goal() == QuestCatalog.Goal.CATCH && task.done().names().contains("Titanoboa")).findFirst().orElseThrow();
        assertEquals(Optional.of(Proof.LIVE), task("backwater_bayou", caught.id()).proof());
        String before = step();
        warp("hub", 1);
        assertEquals(before, step());
        assertTrue(card().orElseThrow().place().startsWith("Backwater Bayou"), card().toString());
        assertEquals(State.DONE, task("backwater_bayou", caught.id()).state());
        assertEquals(List.of(), began.stream().filter(fields -> fields.get("step").equals(before)).toList(), "a warp begins nothing");
        warp("hub", 2);
        assertTrue(card().isEmpty(), "another profile follows nothing");
        assertEquals(State.UNKNOWN, task("backwater_bayou", caught.id()).state());
        warp("hub", 1);
        assertEquals(before, step());
        boot("backwater_bayou");
        assertEquals(before, step(), "and after a restart");
    }

    /** Nothing is counted before the game said how far the player is. */
    @Test
    void unknownStaysUnknown() {
        chat(QuestCatalog.catches().get("Titanoboa").examples().getFirst());
        for (var island : values.get(SkyblockValues.CHAPTERS).orElseThrow().islands()) for (var chapter : island.chapters())
            for (var task : chapter.tasks()) assertEquals(State.UNKNOWN, task.state());
    }

    @Test
    void theOpenerOpensTheChapters() {
        recorded("Chapters");
        warp("mining_1", 1);
        type("golemforge");
        assertTrue(card().orElseThrow().metres() != null, card().toString());
        chat("[NPC] Golemsmith Gabriel: Hello!");
        assertEquals(set("golemforge").chapter(1).tasks().getFirst().title(), step());
        assertEquals("Golemforge I", card().orElseThrow().guide());
    }

    @Test
    void aQuestGoesFromItsGiverToTheLog() {
        warp("hub", 1);
        String name = QuestCatalog.quests().stream().filter(quest -> quest.at() != null && quest.at().island().equals("hub"))
                .findFirst().orElseThrow().name();
        type(name);
        String person = QuestBook.person(QuestBook.known(name).orElseThrow().at().name());
        assertEquals("Talk to " + person, step());
        chat("[NPC] " + person + ": Hello!");
        assertEquals("Open /quests", step());
        log(name, "Bring it back.");
        assertEquals("Bring it back", step());
        // Gone from the whole log: done.
        log("Another quest", "Do that.");
        assertTrue(card().isEmpty());
        assertEquals(State.DONE, quest(name).state());
        assertEquals(1, finished.size());
        assertTrue(type(name).contains("is done"));
    }

    @Test
    void theChatSaysThatAStepIsDone() {
        String name = "Smeltin' Time";
        log(name, "Craft a Smelting Talisman.");
        type(name);
        assertEquals("Craft a Smelting Talisman", step());
        objective("Quest: " + name, "", " ✔ Talk.", " ✔ Craft a Smelting Talisman. (0/1)", " ✖ Place the Smelting Talisman in your",
                "    Accessory Bag.", "", "Click to view your Quest Log!");
        assertEquals("Place the Smelting Talisman in your Accessory Bag", step());
        objective("Quest: Another", "", " ✖ Do that.");
        assertEquals("Place the Smelting Talisman in your Accessory Bag", step());
        objective("Quest: " + name, "", " ✔ Craft a Smelting Talisman.", " ✔ Place the Smelting Talisman in your", "    Accessory Bag.",
                " ✔ Travel to the Golemforge.", "", "Click to view your Quest Log!");
        assertEquals("Open /quests", step());
        assertEquals(State.OPEN, quest(name).state(), "only the log says that it is over");
        log("Another", "Do that.");
        assertEquals(State.DONE, quest(name).state());
        assertTrue(card().isEmpty());
    }

    private void objective(String... hover) {
        game.accept(new Facts.Chat(GameText.of("  OBJECTIVE COMPLETE"), false, List.of(String.join("\n", hover))));
        game.ticks(2);
    }

    private void log(String quest, String step) {
        menu("Quest Log", item(11, "minecraft:paper", quest, " ✔ Talk.", " ✖ " + step, "", "Started:", "1 day ago"),
                item(50, "minecraft:book", "Completed Quests"));
    }

    @Test
    void theListLeadsToEveryTask() {
        bayou(0, 0, 0, 0, 0, 0, 0);
        game.kernel().events().post(new FeatureKeyPressed(Id.of("world.quests")));
        assertNotNull(screen);
        assertEquals(QuestCatalog.sets().size(), page("Island chapters").rows().size());
        screen.search("titanoboa");
        assertFalse(screen.pages().orElseThrow().pages().isEmpty());
        screen.search("no such thing");
        assertTrue(screen.pages().orElseThrow().pages().isEmpty());
        screen.closed();
    }

    private ItemPages.Page page(String title) {
        return screen.pages().orElseThrow().pages().stream().filter(page -> page.title().equals(title)).findFirst().orElseThrow();
    }
}
