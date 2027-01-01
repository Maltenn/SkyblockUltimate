package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.IslandChestStock;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock.Chest;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.world.BlockArea;
import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.world.AreaFact;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class IslandChestsTest {
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private static final Vec3 A = new Vec3(-1, 64, 0), B = A.add(1, 0, 0);
    private static final String BLOCK = "minecraft:chest";
    private ReplayHarness game;
    private long now = 100_000;
    private Vec3 feet = A;
    private final List<Map<String, Object>> events = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.warp("mini1", "dynamic", "Apple", PROFILE);
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().equals("items.island_chest_saved")) events.add(fields);
        });
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void title(String title) {
        game.accept(new Facts.Scoreboard(GameText.of(title), List.of()));
    }

    private void click(Vec3 pos, Vec3 other) {
        game.kernel().events().post(new BlockUsed(BLOCK, pos, now, Optional.ofNullable(other)));
    }

    private void open(String title, int size) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), size));
    }

    private void contents(SlotItem... slots) {
        game.accept(new Facts.MenuContents(1, List.of(slots)));
    }

    private static SlotItem gem(int slot, int count) {
        return new SlotItem(slot, "minecraft:diamond", "DIAMOND", count, GameText.of("Blue Diamond"), List.of());
    }

    private void close() {
        game.accept(new Facts.MenuClosed(1));
    }

    private void read(Vec3 pos, Vec3 other) {
        click(pos, other);
        open(other == null ? "Chest" : "Large Chest", other == null ? 27 : 54);
        contents(gem(0, 1));
        close();
    }

    private List<Chest> chests() {
        return game.session().values().get(IslandChestStock.STOCK).orElseThrow().chests();
    }

    private String find(String input) {
        return game.services().modCommands().run("find " + input).text();
    }

    private long marks() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Outline.class::isInstance).count();
    }

    @Test void waitsForContentsAndUsesTheLastMove() {
        title("SKYBLOCK");
        click(A, null);
        open("Chest", 27);
        assertTrue(chests().isEmpty());
        contents(gem(1, 2));
        contents(gem(1, 64), gem(26, 12));
        assertTrue(events.isEmpty());
        close();
        assertEquals(76, chests().getFirst().entries().getFirst().count());
        assertEquals(25L, game.session().values().get(IslandChests.FREE).orElseThrow());
        assertEquals(List.of(Map.of("used", 2L, "free", 25L, "double", false)), events);
        click(A, null);
        open("Chest", 27);
        close();
        assertEquals(25, chests().getFirst().free());
        click(A, null);
        open("Chest", 27);
        contents(gem(0, 3));
        contents();
        close();
        assertEquals(27, chests().getFirst().free());
        assertTrue(chests().getFirst().entries().isEmpty());
    }

    @Test void adjacentSinglesMergeAndSplitFromEitherSide() {
        title("SKYBLOCK");
        read(A, null);
        read(B, null);
        assertEquals(2, chests().size());
        read(B, A);
        assertEquals(1, chests().size());
        Chest both = chests().getFirst();
        assertEquals(A, both.min());
        assertEquals(B, both.max());
        assertEquals(54, both.size());
        read(A, B);
        assertEquals(List.of(both), chests());
        read(B, null);
        assertEquals(1, chests().size());
        assertEquals(B, chests().getFirst().min());
        assertEquals(27, chests().getFirst().size());
    }

    @Test void unrelatedMenusLateAndMismatchedClicksAreConsumed() {
        title("SKYBLOCK");
        click(A, null);
        now += 3001;
        open("Chest", 27);
        contents(gem(0, 2));
        close();
        click(A, null);
        open("Storage", 54);
        close();
        open("Chest", 27);
        contents(gem(0, 2));
        close();
        click(A, B);
        open("Chest", 27);
        contents(gem(0, 1));
        close();
        click(A, null);
        open("Large Chest", 54);
        contents(gem(0, 1));
        close();
        click(A, null);
        game.kernel().events().post(new BlockUsed("minecraft:stone", B, now));
        open("Chest", 27);
        contents(gem(0, 1));
        close();
        assertTrue(chests().isEmpty());
        game.kernel().events().post(new BlockUsed("minecraft:trapped_chest", A, now));
        open("Chest", 27);
        contents(gem(0, 1));
        close();
        assertEquals(1, chests().size());
        click(A, null);
        open("Minion Chest", 27);
        close();
        assertTrue(chests().isEmpty());
    }

    @Test void onlyAtHome() {
        read(A, null);
        title("§aSKYBLOCK §eGUEST");
        read(A, null);
        assertTrue(chests().isEmpty());
        title("SKYBLOCK");
        read(B, null);
        find("diamond");
        assertEquals(1, marks());
        title("SKYBLOCK GUEST");
        assertEquals(0, marks());
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        title("SKYBLOCK");
        read(A, null);
        assertEquals(1, chests().size());
        assertTrue(find("diamond").contains("1 found"));
        assertEquals(0, marks());
    }

    @Test void warpRetainsMemoryOnlyAndRechecksLoadedBlocks() {
        title("SKYBLOCK");
        read(A, B);
        find("diamond");
        click(A, null);
        game.warp("mini2", "dynamic", "Apple", PROFILE);
        assertEquals(0, marks());
        assertEquals(1, chests().size());
        title("SKYBLOCK");
        open("Chest", 27);
        contents(gem(0, 2));
        close();
        assertEquals(54, chests().getFirst().size());
        feet = A.add(50, 0, 0);
        game.ticks(20);
        assertTrue(game.session().mobs().areaRequests().isEmpty());
        feet = A;
        game.ticks(20);
        assertEquals(2, game.session().mobs().areaRequests().size());
        sample(A, BLOCK);
        assertEquals(1, chests().size());
        assertEquals(1, game.session().mobs().areaRequests().size());
        sample(B, "minecraft:stone");
        assertTrue(chests().isEmpty());
        assertTrue(game.session().mobs().areaRequests().isEmpty());
    }

    private void sample(Vec3 pos, String id) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                AreaFact.encode(new BlockArea(pos, 1, 1, 1, List.of(id))))));
        game.ticks(20);
    }

    @Test void disablingTheReaderWithdrawsStockAndReenablingRestoresIt() {
        title("SKYBLOCK");
        read(A, null);
        var before = chests();
        assertEquals(1, before.size());
        var enabled = io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("items.island_chests.enabled", true);
        game.kernel().settings().set(enabled, false);
        game.kernel().features().refresh();
        assertTrue(game.session().values().get(IslandChestStock.STOCK).isEmpty());
        read(B, null);
        game.kernel().settings().set(enabled, true);
        game.kernel().features().refresh();
        assertEquals(before, chests());
    }

    @Test void brokenHalfDropsWholeEntryAndMark() {
        title("SKYBLOCK");
        read(B, A);
        find("diamond");
        game.kernel().events().post(new BlockChanged(BLOCK, "minecraft:air", B, now));
        assertTrue(chests().isEmpty());
        assertEquals(0, marks());
    }

    @Test void profileAlphaAndDamagedLabels() {
        title("SKYBLOCK");
        read(A, null);
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Banana"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + PROFILE.replace('1', '2')), false));
        assertTrue(chests().isEmpty());
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("ALPHA"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dynamic", null));
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + PROFILE), false));
        assertTrue(chests().isEmpty());
        title("SKYBLOCK");
        read(B, null);
        game.warp("mini1", "dynamic", "Apple", PROFILE);
        assertEquals(A, chests().getFirst().min());
        game.services().trackers().damageLabels();
        game.warp("mini1", "dynamic", "Apple", PROFILE);
        assertTrue(chests().isEmpty());
    }

    @Test void unifiedSearchLeavesNetWorthStockAlone() {
        title("SKYBLOCK");
        open("Ender Chest (1/9)", 54);
        contents(gem(9, 7));
        close();
        var stock = game.session().values().get(StorageStock.STOCK).orElseThrow();
        read(A, null);
        assertEquals(stock, game.session().values().get(StorageStock.STOCK).orElseThrow());
        assertTrue(find("BLUE dia -enchanted").startsWith("8 found\nChest"));
        assertTrue(find("diamond").contains("Ender Chest 1 · ×7"));
        assertTrue(find("dia -blue").contains("1 chest and 1 storage page"));
        assertEquals(0, marks());
        now += 8 * 86_400_000L;
        assertTrue(find("diamond").contains("§8seen 8d ago"));
        assertEquals(1, marks());
        now += 60_001;
        game.ticks(20);
        assertEquals(0, marks());
        find("diamond");
        find("clear");
        assertEquals(0, marks());
        find("diamond");
        click(A, null);
        open("Chest", 27);
        assertEquals(0, marks());
        close();
        assertTrue(find("forget all").startsWith("Type it again within 10 seconds to forget "));
        assertFalse(chests().isEmpty());
        find("diamond"); // something else in between takes the question back
        find("forget all");
        now += 10_001;
        assertTrue(find("forget all").startsWith("Type it again"));
        assertFalse(chests().isEmpty());
        now += 10_000;
        assertEquals("Forgot this profile’s island chests.", find("forget all"));
        assertTrue(chests().isEmpty());
        assertEquals("No island chests are remembered on this profile.", find("forget all"));
        assertEquals(stock, game.session().values().get(StorageStock.STOCK).orElseThrow());
    }

    @Test void nearestSixteenAndOldestEvictionNoticeOnce() {
        title("SKYBLOCK");
        for (int i = 256; i >= 0; i--) {
            now++;
            read(A.add(i, 0, 0), null);
        }
        assertEquals(256, chests().size());
        assertFalse(chests().stream().anyMatch(c -> c.includes(A.add(256, 0, 0))));
        String answer = find("diamond");
        assertTrue(answer.contains("Too many chests"));
        assertEquals(16, answer.lines().filter(line -> line.startsWith("Chest ") && line.contains(" blocks away")).count());
        assertTrue(answer.startsWith("256 found\n") && answer.contains("\n+240 more chests"), answer);
        assertFalse(find("diamond").contains("Too many chests"));
        assertEquals(16, marks());
        assertTrue(game.services().worldShapes().shapes().stream().filter(Shape.Outline.class::isInstance)
                .map(Shape.Outline.class::cast).allMatch(s -> s.box().min().distanceTo(A) < 16));
    }
}
