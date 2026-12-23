package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.TermSounds.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.alert.*;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class TermSoundsTest {
    private static final String PLING = "minecraft:block.note_block.pling";
    private static final String MINE = "Me activated a terminal! (1/7)";
    private final List<String> notes = new ArrayList<>();
    private ReplayHarness game;
    private Settings settings;
    private long now = 10000;
    private int muted;
    private int watches;

    @BeforeEach
    void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().value().equals("dungeons.term_sounds")).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        settings = game.kernel().services().get(Settings.class);
        game.services().setSounds(new Sounds() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) {
                assertEquals(Set.of(PLING), ids);
                watches++;
                return () -> watches--;
            }
            public void quietCurrent(SoundHeard sound) { muted++; }
        });
        game.services().setOutput(new ClientOutput() {
            public void chat(String text) {}
            public void sound(Alerts.Sound cue) { fail(cue.name()); }
            public boolean play(SoundChoice choice, double volume, Path file) {
                notes.add(choice.spec());
                return true;
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
    }

    @AfterEach
    void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private PracticeBoard open(PracticeKind kind) {
        game.kernel().features().refresh();
        assertEquals(settings.get(ENABLED) ? 1 : 0, watches);
        var board = PracticeBoards.create(kind, new Random(12), 10);
        game.accept(new Facts.MenuOpened(1, GameText.of(board.title()), board.rows() * 9));
        game.accept(new Facts.Entities("Me", 0, 0, 0, List.of()));
        update(board.asMenu());
        return board;
    }

    private void update(Menu menu) { contents(1, menu.items()); }

    private void contents(int id, List<io.github.maltenn.skyblockultimate.api.skyblock.MenuItem> items) {
        game.accept(new Facts.MenuContents(id, items.stream().map(i -> new SlotItem(i.slot(),
                i.itemId(), null, i.count(), GameText.of(i.name()), List.of(), i.glint())).toList()));
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }
    private void pling() { heard(PLING, 4.047619f, 8, false); }
    private void heard(String id, float pitch, float volume, boolean relative) {
        game.kernel().events().post(new SoundHeard(id, pitch, volume, new Vec3(0, 64, 0), relative, now));
    }

    private void hit(PracticeBoard board) {
        var move = board.moves().entrySet().iterator().next();
        assertEquals(PracticeBoard.Result.HIT, board.click(move.getKey(), move.getValue() < 0 ? 1 : 0));
    }

    @ParameterizedTest
    @EnumSource(PracticeKind.class)
    void firstToLast(PracticeKind kind) {
        settings.set(ENABLED, true);
        var board = open(kind);
        update(board.asMenu());
        assertTrue(notes.isEmpty());
        int hits = 0;
        while (!board.solved()) {
            assertTrue(hits < 60);
            for (int tick = 0; board.moves().isEmpty() && tick < 200; tick++) board.tick();
            hit(board);
            update(board.asMenu());
            hits++;
            if (kind == PracticeKind.MELODY) assertTrue(notes.isEmpty());
            else {
                assertEquals(hits, notes.size());
                assertEquals(board.solved() ? "level_up" : "ping", notes.getLast());
            }
        }
        game.accept(new Facts.MenuClosed(1));
        chat(MINE);
        chat(MINE);
        assertEquals(1, Collections.frequency(notes, "level_up"));
    }

    /** Hypixel closes and reopens a terminal after each click (Skyblocker ContainerSolverManager.java). */
    @ParameterizedTest
    @EnumSource(value = PracticeKind.class, names = "MELODY", mode = EnumSource.Mode.EXCLUDE)
    void everyClickCountsWhenTheServerReopensTheTerminal(PracticeKind kind) {
        settings.set(ENABLED, true);
        var board = open(kind);
        int hits = 0;
        while (!board.solved()) {
            assertTrue(hits < 60);
            hit(board);
            hits++;
            game.accept(new Facts.MenuClosed(hits));
            now += 60;
            game.accept(new Facts.MenuOpened(hits + 1, GameText.of(board.title()), board.rows() * 9));
            var menu = board.asMenu();
            if (hits == 1) contents(hits + 1, menu.items().subList(0, menu.items().size() - 3));
            contents(hits + 1, menu.items());
            contents(hits + 1, menu.items());
            assertEquals(hits, notes.size());
            assertEquals(board.solved() ? "level_up" : "ping", notes.getLast());
        }
        chat(MINE);
        assertEquals(1, Collections.frequency(notes, "level_up"));
        // Back a while later: a new attempt starts silent, whatever the board says.
        game.accept(new Facts.MenuClosed(hits + 1));
        now += 600;
        game.accept(new Facts.MenuOpened(99, GameText.of(board.title()), board.rows() * 9));
        contents(99, PracticeBoards.create(kind, new Random(12), 10).asMenu().items());
        assertEquals(hits, notes.size());
    }

    @Test
    void wrongWayAndOutOfOrderChangesAreSilent() {
        var board = PracticeBoards.create(PracticeKind.SAME_COLOR, new Random(10), 10);
        var before = board.asMenu();
        var move = board.moves().entrySet().iterator().next();
        assertEquals(PracticeBoard.Result.MISS, board.click(move.getKey(), move.getValue() > 0 ? 1 : 0));
        assertEquals(TermReaction.SILENT, TermReaction.read(TermKind.SAME_COLOR, before, board.asMenu()));

        var order = PracticeBoards.create(PracticeKind.ORDER, new Random(10), 10).asMenu();
        int second = OrderBoard.read(order, 1).orElseThrow().followingSlots().getFirst();
        var slots = new ArrayList<>(order.items());
        slots.set(second, PracticeBoards.pane(second, "lime", 2));
        var skipped = new Menu(order.type(), order.title(), order.titleDetail(), order.slots(), slots);
        assertEquals(TermReaction.SILENT, TermReaction.read(TermKind.ORDER, order, skipped));
    }

    @Test
    void offByDefault() {
        assertFalse(settings.get(ENABLED));
        var board = open(PracticeKind.ORDER);
        hit(board);
        update(board.asMenu());
        pling();
        chat(MINE);
        assertEquals(0, muted);
        assertEquals(0, watches);
        assertTrue(notes.isEmpty());
    }

    @Test
    void solvedBoardReopenedBeforeChatIsOneAttempt() {
        settings.set(ENABLED, true);
        var board = open(PracticeKind.ORDER);
        while (!board.solved()) {
            hit(board);
            update(board.asMenu());
        }
        game.accept(new Facts.MenuClosed(1));
        now += 200;
        game.accept(new Facts.MenuOpened(2, GameText.of(board.title()), board.rows() * 9));
        chat(MINE);
        assertEquals(1, Collections.frequency(notes, "level_up"));
    }

    @Test
    void wrongOrderResyncAndClose() {
        settings.set(ENABLED, true);
        var board = open(PracticeKind.ORDER);
        int second = OrderBoard.read(board.asMenu(), 1).orElseThrow().followingSlots().getFirst();
        assertEquals(PracticeBoard.Result.MISS, board.click(second, 0));
        update(board.asMenu());
        hit(board);
        hit(board);
        update(board.asMenu());
        assertTrue(notes.isEmpty());
        game.accept(new Facts.MenuClosed(1));
        pling();
        now += 1501;
        chat(MINE);
        assertEquals(0, muted);
        assertTrue(notes.isEmpty());
    }

    @Test
    void exactSignatureAndHalfSecondTail() {
        settings.set(ENABLED, true);
        pling();
        var board = open(PracticeKind.ORDER);
        heard(PLING, 4f, 8, false);
        heard(PLING, 4.047619f, 1, false);
        heard(PLING, 4.047619f, 8, true);
        heard("minecraft:block.note_block.harp", 4.047619f, 8, false);
        settings.set(KEEP_SERVER, true);
        pling();
        assertEquals(0, muted);
        settings.set(KEEP_SERVER, false);
        pling();
        assertEquals(1, muted);
        settings.set(CLICK, "game:block.note_block.bell 80% 1.5");
        settings.set(VOLUME, 50L);
        hit(board);
        update(board.asMenu());
        assertEquals(List.of("game:minecraft:block.note_block.bell 0.4 1.5"), notes);
        game.accept(new Facts.MenuClosed(1));
        now += 500;
        pling();
        assertEquals(2, muted);
        now++;
        pling();
        assertEquals(2, muted);
    }

    @Test
    void melodyKeepsTheServerNoteBecauseNothingReplacesIt() {
        settings.set(ENABLED, true);
        open(PracticeKind.MELODY);
        pling();
        assertEquals(0, muted);
        chat(MINE);
        assertEquals(List.of("level_up"), notes);
    }

    @Test
    void teamNotesAndChatFirstFinish() {
        settings.set(ENABLED, true);
        var board = open(PracticeKind.ORDER);
        for (String line : List.of("Bob activated a terminal! (2/7)", "Bob completed a device! (3/7)",
                "The gate has been destroyed!", "The Core entrance is opening!")) {
            chat(line);
            pling();
        }
        assertEquals(0, muted);
        assertTrue(notes.isEmpty());
        chat(MINE);
        hit(board);
        update(board.asMenu());
        assertEquals(List.of("level_up"), notes);
    }

    @Test
    void soundBeforeGateAndWarpDuringTerminal() {
        settings.set(ENABLED, true);
        var board = open(PracticeKind.ORDER);
        hit(board);
        update(board.asMenu());
        pling();
        chat("The gate has been destroyed!");
        assertEquals(List.of("ping", "game:minecraft:block.note_block.pling 1.0 2.0"), notes);
        game.warp("m77CK", "dungeon", "Pear", "12345678-1234-1234-1234-123456789012");
        pling();
        chat(MINE);
        assertEquals(1, muted);
        assertEquals(2, notes.size());
        assertEquals(1, watches);
    }

    @Test
    void practiceWaitsForPingAndDropsQueuedClicksOnClose() {
        var reactions = new ArrayList<TermReaction>();
        var session = new PracticeSession(() -> now, new Random(42), 10, 100, 0, run -> {}, reactions::add);
        session.start("order");
        session.tick();
        var panes = OrderBoard.read(session.board().asMenu(), 0).orElseThrow().panes();
        session.click(panes.get(1).slot(), 0);
        session.tick();
        session.tick();
        assertTrue(reactions.isEmpty());
        for (var pane : panes) session.click(pane.slot(), 0);
        session.tick();
        assertTrue(reactions.isEmpty());
        session.tick();
        assertEquals(13, Collections.frequency(reactions, TermReaction.CLICK));
        assertEquals(TermReaction.DONE, reactions.getLast());
        session.start("order");
        session.tick();
        session.click(session.board().moves().keySet().iterator().next(), 0);
        session.close();
        session.tick();
        session.tick();
        assertEquals(14, reactions.size());
    }
}
