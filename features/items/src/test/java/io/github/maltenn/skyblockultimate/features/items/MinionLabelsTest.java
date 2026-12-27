package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.EntityAttacked;
import io.github.maltenn.skyblockultimate.api.world.EntityUsed;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MinionLabelsTest {
    private static final long HOUR = 3_600_000;
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001", OTHER = PROFILE.replace('1', '2');
    private static final Vec3 A = new Vec3(10.5, 70, 10.5), B = new Vec3(14.5, 70, 10.5);
    private ReplayHarness game;
    private long now = 1_000_000;
    private Vec3 feet = new Vec3(10.5, 70, 6.5);

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        home(PROFILE);
        game.kernel().settings().set(MinionStorage.LABELS, true);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void home(String profile) {
        game.warp("mini1", "dynamic", "Apple", profile);
        title("SKYBLOCK");
    }

    private void title(String title) {
        game.accept(new Facts.Scoreboard(GameText.of(title), List.of()));
    }

    private void click(Vec3 at, String beside) {
        game.kernel().events().post(new EntityUsed(7, at, List.of(beside, "minecraft:air", "minecraft:air", "minecraft:air"), now));
    }

    /** 14 s between actions and room for 256: 64 are half an hour. */
    private void menu(String title, int stacks, String... hopper) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        contents(stacks, hopper);
    }

    private void contents(int stacks, String... hopper) {
        var slots = new ArrayList<SlotItem>();
        slots.add(new SlotItem(1, "minecraft:player_head", null, 1, GameText.of("Info"),
                List.of(GameText.of("Time Between Actions: 14s"), GameText.of("Max Storage: 256"))));
        for (int i = 0; i < stacks; i++) slots.add(cobble(21 + i));
        if (hopper.length > 0) slots.add(new SlotItem(28, "minecraft:hopper", "ENCHANTED_HOPPER", 1,
                GameText.of("Enchanted Hopper"), List.of(GameText.of(hopper[0]))));
        game.accept(new Facts.MenuContents(1, slots));
    }

    private static SlotItem cobble(int slot) {
        return new SlotItem(slot, "minecraft:cobblestone", "COBBLESTONE", 64, GameText.of("Cobblestone"), List.of());
    }

    private void close() { game.accept(new Facts.MenuClosed(1)); }

    private void visit(Vec3 at, int stacks, String... hopper) {
        click(at, "minecraft:air");
        menu("Cobblestone Minion V", stacks, hopper);
        close();
    }

    private void chest(int stacks) {
        game.kernel().events().post(new BlockUsed("minecraft:chest", new Vec3(10, 70, 9), now));
        game.accept(new Facts.MenuOpened(1, GameText.of("Minion Chest"), 27));
        var slots = new ArrayList<SlotItem>();
        for (int i = 0; i < 27; i++) slots.add(i < stacks ? cobble(i) : i < 9 ? null
                : new SlotItem(i, "minecraft:black_stained_glass_pane", null, 1, GameText.of(" "), List.of()));
        slots.removeIf(java.util.Objects::isNull);
        game.accept(new Facts.MenuContents(1, slots));
        close();
    }

    private List<Shape.Label> labels() {
        game.ticks(10);
        return game.services().worldShapes().shapes().stream().filter(Shape.Label.class::isInstance)
                .map(Shape.Label.class::cast).toList();
    }

    private List<String> texts() { return labels().stream().map(Shape.Label::text).toList(); }

    @Test
    void countsDownOverTheMinionAndSurvivesAWarp() {
        assertTrue(labels().isEmpty());
        visit(A, 0);
        visit(B, 3);
        assertEquals(List.of("V · full in 2h", "V · full in 30m"), texts());
        assertFalse(labels().getFirst().throughWalls());
        assertEquals(A.x(), labels().getFirst().position().x());
        now += HOUR;
        assertEquals(List.of("V · full in 1h", "V · full"), texts());
        game.kernel().settings().set(MinionStorage.LABEL_NAME, true);
        assertEquals("Cobblestone V · full", texts().getLast());
        home(PROFILE);
        assertEquals(2, labels().size());
        game.kernel().settings().set(MinionStorage.LABEL_RANGE, 4L);
        assertEquals(1, labels().size());
        game.kernel().settings().set(MinionStorage.LABELS, false);
        assertTrue(labels().isEmpty());
        game.kernel().settings().set(MinionStorage.LABELS, true);
        home(OTHER);
        assertTrue(labels().isEmpty(), "another profile, another island");
        home(PROFILE);
        assertEquals(1, labels().size());
    }

    @Test
    void howManyAreFullIsKnownEverywhere() {
        assertEquals(List.of(), fullness());
        visit(A, 0);
        visit(B, 3);
        assertEquals(List.of(2L, 0L, 1_800L), fullness());
        now += HOUR;
        game.warp("mini2", "hub", "Apple", PROFILE);
        assertEquals(List.of(2L, 1L, 3_600L), fullness());
        game.warp("mini3", "hub", "Pear", OTHER);
        assertEquals(List.of(), fullness());
        game.warp("mini4", "hub", "Apple", PROFILE);
        now += 31 * 24 * HOUR;
        assertEquals(List.of(), fullness(), "not opened for a month");
    }

    @Test
    void inACoopSomebodyElseMayHaveEmptiedThem() {
        visit(A, 4);
        assertEquals(List.of(1L, 1L), fullness());
        game.warp("mini2", "hub", "Apple (Co-op)", PROFILE);
        assertEquals(List.of(1L, 1L), fullness());
        now += 25 * HOUR;
        assertEquals(List.of(), fullness());
        game.warp("mini3", "hub", "Apple", PROFILE);
        assertEquals(List.of(1L, 1L), fullness());
    }

    @Test
    void aHopperNeverStopsAndAnUnreadChestMayHaveRoom() {
        visit(A, 0, "Held Coins: 0");
        click(B, "minecraft:chest");
        menu("Cobblestone Minion V", 4);
        close();
        assertEquals(List.of(), fullness());
    }

    private List<Long> fullness() {
        game.ticks(20);
        return java.util.stream.Stream.of("known", "full", "next_full_seconds")
                .map(key -> game.session().values().get(io.github.maltenn.skyblockultimate.api.Id.of("items.minions_" + key)))
                .flatMap(java.util.Optional::stream).map(Long.class::cast).toList();
    }

    @Test
    void onlyOnYourOwnIsland() {
        title("SKYBLOCK GUEST");
        visit(A, 0);
        assertTrue(labels().isEmpty());
        title("SKYBLOCK");
        assertTrue(labels().isEmpty(), "a friend's minion is not remembered");
        visit(A, 0);
        assertEquals(1, labels().size());
        title("SKYBLOCK GUEST");
        assertTrue(labels().isEmpty());
        game.warp("mini1", "hub", "Apple", PROFILE);
        title("SKYBLOCK");
        assertTrue(labels().isEmpty());
    }

    @Test
    void emptyingUpgradingAndPickingUp() {
        click(A, "minecraft:air");
        menu("Cobblestone Minion V", 4);
        assertEquals(List.of("V · full"), texts());
        contents(0);
        assertEquals(List.of("V · full in 2h"), texts());
        menu("Cobblestone Minion VI", 0);
        assertEquals(List.of("VI · full in 2h"), texts());
        close();
        game.accept(new Facts.Chat(GameText.of("You picked up a minion!"), false));
        assertTrue(labels().isEmpty());
        home(PROFILE);
        assertTrue(labels().isEmpty());
        visit(B, 0);
        now += 60_000;
        game.accept(new Facts.Chat(GameText.of("You picked up a minion!"), false));
        assertEquals(1, labels().size(), "that was another minion");
    }

    @Test
    void aMenuWithoutARightClickIsNobodys() {
        click(A, "minecraft:air");
        game.kernel().events().post(new EntityAttacked(8, B, now));
        menu("Cobblestone Minion V", 0);
        close();
        assertTrue(labels().isEmpty());
        visit(A, 0);
        menu("Snow Minion XI", 0);
        close();
        assertEquals(List.of("V · full in 2h"), texts());
    }

    @Test
    void theChestBesideItCounts() {
        click(A, "minecraft:chest");
        menu("Cobblestone Minion V", 4);
        close();
        assertEquals(List.of("V · maybe full"), texts());
        // Nine slots, one free: 64 more at 128.6 an hour.
        chest(8);
        assertEquals(List.of("V · full in 30m"), texts());
        click(A, "minecraft:chest");
        menu("Cobblestone Minion V", 4);
        contents(0);
        close();
        // Collect All took both: 256 and nine stacks.
        assertEquals(List.of("V · full in 6h"), texts());
    }

    @Test
    void theLastStackTakenByHandLeavesTheChest() {
        click(A, "minecraft:chest");
        menu("Cobblestone Minion V", 1);
        close();
        chest(8);
        click(A, "minecraft:chest");
        menu("Cobblestone Minion V", 1);
        contents(0);
        close();
        assertEquals(List.of("V · full in 2h+"), texts());
    }

    @Test
    void anotherMenuThatLooksLikeAMinionIsNotTheLastOne() {
        visit(A, 0);
        game.accept(new Facts.MenuOpened(1, GameText.of("Crafted Minions"), 54));
        menu("Snow Minion XI", 0);
        close();
        assertEquals(List.of("V · full in 2h"), texts());
    }

    @Test
    void anEmptyMinionWithoutReadableNumbersStillCounts() {
        click(A, "minecraft:air");
        game.accept(new Facts.MenuOpened(1, GameText.of("Cobblestone Minion V"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(1, "minecraft:player_head", null, 1,
                GameText.of("Info"), List.of()))));
        close();
        assertEquals(1, labels().size());
    }

    @Test
    void hopperCoins() {
        visit(A, 4, "Held Coins: 0");
        assertEquals(List.of("V"), texts());
        now += 10 * HOUR;
        click(A, "minecraft:air");
        menu("Cobblestone Minion V", 4, "Held Coins: 151,000");
        assertEquals(List.of("V · 151k coins"), texts());
        contents(4, "Held Coins: 0");
        close();
        now += 5 * HOUR;
        assertEquals(List.of("V · ~75.5k coins"), texts());
    }

    private void stands(Vec3... at) {
        var seen = new ArrayList<Facts.SeenEntity>();
        for (Vec3 p : at) seen.add(new Facts.SeenEntity(seen.size() + 1, Facts.SeenEntity.HEAD, "texture:abc",
                p.x(), p.y(), p.z(), .5, 1, "abc", 100L));
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), seen));
    }

    @Test
    void aMinionSomeoneElseTookIsDropped() {
        visit(A, 0);
        visit(B, 0);
        stands(A, B);
        stands(B);
        assertEquals(2, labels().size());
        now += 6_000;
        stands(B);
        assertEquals(1, labels().size());
        assertEquals(B.x(), labels().getFirst().position().x());
        now += 60_000;
        stands();
        now += 60_000;
        stands();
        assertEquals(1, labels().size(), "no heads at all may mean that none can be read");
        feet = feet.add(0, 0, 100);
        assertTrue(labels().isEmpty());
        feet = null;
        assertTrue(labels().isEmpty());
    }
}
