package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.hud.SidebarLines.Gap;
import io.github.maltenn.skyblockultimate.api.hud.SidebarLines.Kept;
import io.github.maltenn.skyblockultimate.api.hud.SidebarLines.Own;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScoreboardLinesTest {
    private static final String PROFILE = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee";
    /** Lines as in our recordings of 2026-12-14. */
    private static final String[] GARDEN = {"12/14/26 m70CE", "", " Late Winter 9th", " 8:50am ☀", " \ue067 The Garden \ue07f x9",
            "   Plot - 12", "", "Purse: 1,234", "Bits: 250", "Brass: 260", "Sowdust: 9,000", "", "Objective ⬈",
            "Claim the Stone Pickaxe", "www.hypixel.net"};

    @TempDir Path folder;
    private ReplayHarness game;
    private EditList list;

    @BeforeEach void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini70CE", "garden", "Lime", PROFILE);
        show(GARDEN);
        list = new ScoreboardList(game.kernel().settings(), state(), game.services().sidebarLines(),
                game.kernel().services().get(DisplayMasks.class),
                game.kernel().services().get(io.github.maltenn.skyblockultimate.api.value.Values.class));
    }

    private SkyblockState state() { return game.kernel().services().get(SkyblockState.class); }

    private void show(String... lines) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), Stream.of(lines).map(GameText::of).toList()));
    }

    private String run(String command) {
        var answer = game.services().modCommands().run("scoreboard " + command);
        assertTrue(answer.done(), command + ": " + answer.text());
        return answer.text();
    }

    /** What the scoreboard now says, "-" for a blank line. */
    private String shown() {
        Sidebar board = state().sidebar();
        return game.services().sidebarLines().rows(board).orElseThrow().stream().map(row -> switch (row) {
            case Kept(int line) -> board.lines().get(line);
            case Own(String text) -> text;
            case Gap() -> "-";
        }).collect(Collectors.joining("|"));
    }

    private List<String> ids() { return list.entries().stream().map(EditList.Entry::id).toList(); }

    @Test void nothingChangesUntilThePlayerChangesSomething() {
        assertTrue(game.services().sidebarLines().isEmpty());
        assertEquals(List.of("server", "date", "time", "area", "area_detail", "purse", "bits", "brass", "sowdust", "objective"),
                ids().subList(0, 10));
        run("hide bits");
        assertFalse(game.services().sidebarLines().isEmpty());
        run("show bits");
        assertTrue(game.services().sidebarLines().isEmpty());
    }

    @Test void hidesALineAndAWholeHeading() {
        run("hide brass");
        run("hide objective");
        run("hide server");
        String text = shown();
        assertFalse(text.contains("Brass") || text.contains("Objective") || text.contains("Pickaxe"), text);
        assertTrue(text.startsWith("Late Winter 9th|8:50am"), text);
        assertTrue(text.contains("Purse: 1,234|Bits: 250|Sowdust: 9,000"), text);
        // Its numbers change and the choice holds; on another island too, and a new line shows by itself.
        game.warp("mini71CE", "hub", "Lime", PROFILE);
        show("Late Winter 9th", "8:55am", "⏣ Village", "", "Purse: 9", "Brass: 3", "Glitter: 4");
        assertEquals("Late Winter 9th|8:55am|⏣ Village|-|Purse: 9|Glitter: 4", shown());
        assertTrue(ids().contains("objective"), "a hidden line can be brought back anywhere");
        run("show brass");
        assertTrue(shown().contains("Brass: 3"));
    }

    @Test void movesLinesAndKeepsThemWhenOneIsAway() {
        String id = list.move("sowdust", -1);
        assertEquals("sowdust", id);
        assertTrue(shown().contains("Bits: 250|Sowdust: 9,000|Brass: 260"), shown());
        list.move("objective", -1);
        assertTrue(shown().contains("Sowdust: 9,000|Objective ⬈|Claim the Stone Pickaxe|-|Brass: 260"), shown());
        show("Late Winter 9th", "", "Brass: 1", "Sowdust: 2", "", "Slayer Quest", "Revenant Horror V", "(1,000/12k) Combat");
        assertEquals("Late Winter 9th|-|Sowdust: 2|Brass: 1|-|Slayer Quest|Revenant Horror V|(1,000/12k) Combat", shown());
        list.move("brass", 1);
        show(GARDEN);
        assertTrue(shown().contains("Sowdust: 9,000|Objective ⬈|Claim the Stone Pickaxe|-|Brass: 260"), shown());
        var refused = assertThrows(IllegalArgumentException.class, () -> list.move("sowdust", -1));
        assertTrue(refused.getMessage().contains("keep their place"));
    }

    @Test void anIslandCanHaveLinesOfItsOwn() {
        run("hide bits");
        assertEquals("Scoreboard lines", list.title());
        assertTrue(run("here").startsWith("Garden has its own lines now"));
        assertEquals("Scoreboard lines: Garden only", list.title());
        assertFalse(shown().contains("Bits"), "it starts as the list for everywhere: " + shown());
        run("show bits");
        run("hide brass");
        run("add On the Garden");
        assertTrue(shown().contains("Bits: 250|On the Garden|Sowdust: 9,000"), shown());
        // Elsewhere the list for everywhere still counts, straight after the warp.
        game.warp("mini71CE", "hub", "Lime", PROFILE);
        show("Late Winter 9th", "8:55am", "⏣ Village", "", "Purse: 9", "Bits: 250", "Brass: 3");
        assertEquals("Late Winter 9th|8:55am|⏣ Village|-|Purse: 9|Brass: 3", shown());
        assertEquals("Scoreboard lines", list.title());
        run("hide purse");
        game.warp("mini70CE", "garden", "Lime", PROFILE);
        show(GARDEN);
        assertTrue(shown().contains("Purse: 1,234|Bits: 250|On the Garden|Sowdust: 9,000"), shown());
        // An own list that changes nothing still counts: the Garden shows everything.
        run("show brass");
        run("remove 1");
        assertTrue(game.services().sidebarLines().isEmpty(), "the Garden's list is empty, so the server's lines stand");
        assertTrue(run("everywhere").startsWith("Garden follows"));
        assertFalse(shown().contains("Bits") || shown().contains("Purse"), shown());
        assertEquals("This island already follows the lines for everywhere", run("everywhere"));
        run("reset");
        assertTrue(game.services().sidebarLines().isEmpty());
    }

    @Test void addsLinesOfTheirOwn() {
        assertEquals("Added line 1", run("add &aHello"));
        assertTrue(run("add Bank: {skyblock.bank:short}").contains("once it has a value"));
        assertTrue(shown().contains("Bits: 250|§aHello|Brass: 260"), "a line without a value stays away: " + shown());
        run("add Now {skyblock.purse:comma}");
        assertTrue(shown().contains("§aHello|Now 1,234|Brass"), shown());
        list.move("#3", -1);
        list.move("#3", -1);
        assertTrue(shown().contains("Now 1,234|§aHello|Brass"), shown());
        list.move("#1", 1);
        list.move("#1", 1);
        assertTrue(shown().contains("Now 1,234|Brass: 260|§aHello|Sowdust"), shown());
        list.set("#1", "on", "false");
        assertFalse(shown().contains("Hello"));
        list.set("#1", "text", "Bye");
        list.set("#1", "on", "true");
        assertTrue(shown().contains("Brass: 260|Bye|Sowdust"), shown());
        run("remove 1");
        assertFalse(shown().contains("Bye"));
        assertThrows(IllegalArgumentException.class, () -> list.add(Map.of("text", "Bank {skyblock.bank")));
        assertThrows(IllegalArgumentException.class, () -> list.add(Map.of("text", " ")));
        run("reset");
        assertFalse(game.services().sidebarLines().isEmpty(), "asks first");
        run("reset confirm");
        assertTrue(game.services().sidebarLines().isEmpty());
    }

    @Test void readyMadeLinesArePickedByName() {
        assertEquals("pick", list.blank().getFirst().id());
        assertEquals("Bank: {skyblock.bank:short}", text(list.add(Map.of("pick", "Bank", "text", ""))));
        assertThrows(IllegalArgumentException.class, () -> list.add(Map.of("pick", "Bank", "text", "")), "it is there already");
        assertEquals("Vault {skyblock.bank}", text(list.add(Map.of("pick", "Bank", "text", "Vault {skyblock.bank}"))), "your own words win");
        assertThrows(IllegalArgumentException.class, () -> list.add(Map.of("pick", "", "text", "")));
        run("add ping");
        assertEquals("Ping: {connection.ping} ms", text("#3"));
        assertTrue(game.services().modCommands().suggest("scoreboard add m").contains("scoreboard add Mayor"));
        for (String line : ScoreboardList.READY.values()) game.services().sidebarLines().fill(line);
    }

    private String text(String id) {
        return list.entries().stream().filter(e -> e.id().equals(id)).findFirst().orElseThrow().fields().getFirst().value();
    }

    @Test void ownLinesStayAwayWithNothingToSay() {
        var purse = "{skyblock.purse:comma}";
        run("add Coins " + purse);
        run("add Purse: " + purse);
        assertTrue(shown().contains("Bits: 250|Coins 1,234|Brass"), "the server says Purse itself: " + shown());
        run("hide purse");
        assertTrue(shown().contains("Purse: 1,234"), "hidden there, so yours counts: " + shown());
        show("12/14/26 m70CE", "", "Purse: 0", "Bits: 250");
        assertFalse(shown().contains("Coins") || shown().contains("Purse"), "nothing to say at zero: " + shown());
        assertThrows(IllegalArgumentException.class, () -> list.add(Map.of("text", "{My Bank}")));
    }

    @Test void aFullScoreboardKeepsTheServersLines() {
        for (int i = 0; i < ScoreboardBook.OWN_LIMIT; i++) run("add Line " + i);
        assertFalse(game.services().modCommands().run("scoreboard add One more").done());
        var rows = game.services().sidebarLines().rows(state().sidebar()).orElseThrow();
        assertEquals(15, rows.size());
        assertEquals(GARDEN.length - 3, rows.stream().filter(Kept.class::isInstance).count(), "all but the blank lines");
    }

    @Test void aDamagedRowCostsOnlyItself() {
        var book = new ScoreboardBook("hide bits\nhide B!\nown x on a\nown 2 on\nown 3 off Fine {a.b}\norder #9 brass brass\nfoo bar");
        assertEquals("hide bits\norder brass\nown 3 off Fine {a.b}", book.save());
        assertEquals(book.save(), new ScoreboardBook(book.save()).save());
    }

    @Test void aDamagedTextCostsOnlyItsLine() {
        game.kernel().settings().set(ScoreboardLines.LINES, "hide bits\nown 1 on Bank: {skyblock.bank\nown 2 on Hello");
        String text = shown();
        assertTrue(text.contains("Hello") && !text.contains("Bits"), text);
        assertTrue(run("list").contains("Bank: {skyblock.bank"));
        run("remove 1");
        assertEquals(List.of(), game.errors());
    }

    @Test void theEditorHidesWhatStreamerModeHides() {
        var masks = game.kernel().services().get(DisplayMasks.class);
        masks.add(io.github.maltenn.skyblockultimate.api.Id.of("test.mask"), (surface, line) ->
                line.contains("m70CE") ? List.of(new DisplayMasks.Mask(9, 14, "xxxxx")) : List.of());
        assertEquals("12/14/26 xxxxx", list.entries().getFirst().detail());
    }
}
