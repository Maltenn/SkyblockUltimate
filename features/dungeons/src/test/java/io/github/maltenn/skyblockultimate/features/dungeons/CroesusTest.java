package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CroesusTest {
    private static final String NEW = "No chests opened yet!";
    private static final String OPEN = "Opened Chest: Wood";
    private static final String DONE = "No more chests to open!";
    private Instant time = Instant.parse("2026-12-14T12:00:00Z");
    private ReplayHarness harness;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> time,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = harness.kernel().services().get(Values.class);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        travel("dungeon");
        profile(1);
    }

    private void travel(String island) {
        harness.accept(new Facts.Location("m77CK", "SKYBLOCK", null, island, null));
    }

    private void profile(int number) {
        harness.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b1" + number), false));
    }

    private static SlotItem icon(int slot, String... lines) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of("Run"),
                Arrays.stream(lines).map(GameText::of).toList());
    }

    private void page(String title, SlotItem... items) {
        harness.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        harness.accept(new Facts.MenuContents(1, List.of(items)));
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    @Test
    void onlyTheCrossedOutKeyFinishesAnOpenedRun() {
        harness.services().setInventory(match -> match.test(PuzzleStatusTest.item(DungeonStock.KEY)));
        page("Croesus", styled(10, OPEN, "§7Cost: §r§5§mDungeon Chest Key§r x1"),
                styled(11, OPEN, "§mKismet Feather§r Dungeon Chest Key"),
                styled(12, OPEN, "§m  §5Dungeon Chest Key"),
                styled(13, NEW, "§mDungeon Chest Key"));
        assertEquals(1L, values.get(Croesus.FINISHED_COUNT).orElseThrow());
        assertTrue(mark(10).orElseThrow().highlight().isPresent());
        assertTrue(mark(10).orElseThrow().corner().isEmpty());
        for (int slot : List.of(11, 12)) assertEquals("+1", mark(slot).orElseThrow().corner().orElseThrow());
        assertTrue(mark(13).orElseThrow().corner().isEmpty());
        harness.accept(new Facts.MenuClosed(1));
        assertTrue(values.get(Croesus.FINISHED_COUNT).isEmpty());
    }

    private static SlotItem styled(int slot, String status, String text) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of("The Catacombs"),
                List.of(GameText.of(status), new GameText("Dungeon Chest Key", text)));
    }

    @Test
    void aProfileIdAfterTheMenuKeepsAndSavesThePage() {
        harness.accept(new Facts.Connection(true));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        travel("dungeon_hub");
        page("Croesus", run(10, "The Catacombs", NEW), run(11, "The Catacombs", DONE));
        profile(1);
        assertEquals(1L, values.get(Croesus.FINISHED_COUNT).orElseThrow());
        assertTrue(mark(11).orElseThrow().highlight().isPresent());
        assertEquals(1L, values.get(Croesus.UNCLAIMED).orElseThrow());
        assertEquals(58L, values.get(Croesus.LEFT).orElseThrow());
    }

    @Test
    void carriedKeyCannotOverrideExhaustion() {
        harness.services().setInventory(match -> match.test(PuzzleStatusTest.item(DungeonStock.KEY)));
        page("Croesus", run(10, "The Catacombs", OPEN), run(11, "The Catacombs", DONE, OPEN));
        assertEquals("+1", mark(10).orElseThrow().corner().orElseThrow());
        assertTrue(mark(11).orElseThrow().corner().isEmpty());
        assertTrue(mark(11).orElseThrow().highlight().isPresent());
        profile(2);
        assertTrue(values.get(Croesus.FINISHED_COUNT).isEmpty());
    }

    @Test
    void finishedPageAndKeyCorner() {
        travel("dungeon_hub");
        var sacks = values.publish(SackStock.STOCK);
        sacks.set(new SackStock(List.of(new SackStock.Entry("Dungeon Chest Key",
                Optional.of(DungeonStock.KEY), 1, true, time.toEpochMilli()))));
        var opened = run(11, "The Catacombs", OPEN, "Dungeon Chest Key");
        var done = run(12, "Master Mode The Catacombs", "Floor V", OPEN, DONE, "Contents:", "Reward", "", "FREE");
        page("(1/2) Croesus", run(10, "The Catacombs", NEW), opened, done, icon(13, DONE));
        assertEquals(1L, values.get(Croesus.FINISHED_COUNT).orElseThrow());
        assertTrue(mark(10).orElseThrow().corner().isEmpty());
        assertEquals("+1", mark(11).orElseThrow().corner().orElseThrow());
        assertTrue(mark(11).orElseThrow().highlight().isEmpty());
        assertEquals("M5", mark(12).orElseThrow().text().orElseThrow());
        assertEquals(0x90000000, mark(12).orElseThrow().highlight().orElseThrow());
        sacks.clear();
        harness.kernel().services().get(Settings.class).set(Croesus.FINISHED, "keep");
        page("Croesus", opened, done);
        assertTrue(mark(11).orElseThrow().corner().isEmpty());
        assertTrue(mark(12).orElseThrow().highlight().isEmpty());
        assertEquals(1L, values.get(Croesus.FINISHED_COUNT).orElseThrow());
        page("Other", done);
        assertTrue(mark(12).isEmpty());
        assertTrue(values.get(Croesus.FINISHED_COUNT).isEmpty());
    }

    private static SlotItem run(int slot, String name, String... lines) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name),
                Arrays.stream(lines).map(GameText::of).toList());
    }

    private Optional<SlotDecoration> mark(int slot) {
        var menu = harness.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return harness.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu);
    }

    @Test
    void distinguishesOpenedAndExhaustedRuns() {
        var opened = CroesusLore.run("Master Mode The Catacombs", List.of("Floor V", "Opened chest: Wood"))
                .orElseThrow();
        assertEquals("M5", opened.label());
        assertEquals(CroesusLore.Status.OPENED, opened.status());
        var master = CroesusLore.run("Master Catacombs", List.of("Floor VII", NEW)).orElseThrow();
        assertEquals("M7", master.label());
        assertTrue(master.decoration().highlight().isPresent());
        var kuudra = CroesusLore.run("Kuudra", List.of("Infernal Tier", OPEN)).orElseThrow();
        assertEquals("T5", kuudra.label());
        assertEquals(CroesusLore.Status.OPENED, kuudra.status());
        assertFalse(kuudra.decoration().highlight().isPresent());
        // Kuudra has no "No chests opened yet!" line.
        var fresh = CroesusLore.run("Kuudra", List.of("Hot Tier", "")).orElseThrow();
        assertEquals(CroesusLore.Status.UNOPENED, fresh.status());
        assertEquals("T2", fresh.label());
        assertEquals(CroesusLore.Status.DONE, CroesusLore.run("Run", List.of(DONE, OPEN)).orElseThrow().status());
        assertTrue(CroesusLore.run("Next Page", List.of("Floor V")).isEmpty());
    }

    @Test
    void replacesPagesOutOfOrderAndSwitchesProfiles() {
        page("(2/2) Croesus", icon(10, "Hot Tier", NEW), icon(11, OPEN));
        page("(1/2) Croesus", icon(10, NEW), icon(12, DONE), icon(18, NEW), icon(49, NEW));
        assertEquals(2L, values.get(Croesus.UNCLAIMED).orElseThrow());
        assertEquals(56L, values.get(Croesus.LEFT).orElseThrow());
        page("(2/2) Croesus", icon(10, OPEN));
        assertEquals(1L, values.get(Croesus.UNCLAIMED).orElseThrow());
        assertEquals(57L, values.get(Croesus.LEFT).orElseThrow());
        profile(2);
        assertEquals(60L, values.get(Croesus.LEFT).orElseThrow());
        page("Vesuvius", icon(10, "Hot Tier", NEW));
        assertEquals(59L, values.get(Croesus.LEFT).orElseThrow());
        profile(1);
        assertEquals(57L, values.get(Croesus.LEFT).orElseThrow());
        page("Croesus", icon(10, NEW));
        assertEquals(59L, values.get(Croesus.LEFT).orElseThrow());
    }

    @Test
    void respectsLoreAndDoesNotExtendFirstSeenOnRedraw() {
        page("Croesus", icon(10, NEW), icon(11, NEW, "Chests expire in 1d 4h"));
        assertEquals(28 * 3600L, values.get(Croesus.EXPIRY).orElseThrow());
        time = time.plusSeconds(29 * 3600);
        harness.ticks(20);
        assertEquals(1L, values.get(Croesus.UNCLAIMED).orElseThrow());
        page("Croesus", icon(10, NEW));
        assertEquals(43 * 3600L, values.get(Croesus.EXPIRY).orElseThrow());
        time = time.plusSeconds(43 * 3600);
        harness.ticks(20);
        assertTrue(values.get(Croesus.EXPIRY).isEmpty());
        assertEquals(60L, values.get(Croesus.LEFT).orElseThrow());
    }

    @Test
    void warnsOnceOnCompletionOrHubEntryAndRearmsBelowThreshold() {
        harness.kernel().services().get(Settings.class).set(Croesus.THRESHOLD, 2L);
        List<Object> warnings = new ArrayList<>();
        harness.kernel().services().get(Triggers.class).listen(Id.of("dungeon.croesus_near_full"),
                fields -> warnings.add(fields.get("stored")));
        page("Croesus", icon(10, OPEN));
        harness.accept(new Facts.Chat(GameText.of("Team Score: 287 (S)"), false));
        assertEquals(List.of(2L), warnings);
        assertEquals(1L, values.get(Croesus.UNCLAIMED).orElseThrow());
        travel("dungeon_hub");
        assertEquals(1, harness.alerts().size());
        page("Croesus", new SlotItem(22, "minecraft:chest", null, 1, GameText.of("No treasures!"), List.of()));
        assertEquals(60L, values.get(Croesus.LEFT).orElseThrow());
        page("Croesus", icon(10, DONE), icon(11, OPEN));
        travel("hub");
        travel("dungeon_hub");
        assertEquals(List.of(2L, 2L), warnings);
        assertEquals(2, harness.alerts().size());
    }

    @Test
    void comparesNetPricesOnlyWhenComplete() {
        var prices = harness.prices().name("REWARD", "Reward").lowestBin("REWARD", 500)
                .bazaar("ESSENCE_WITHER", 30, 20);
        var good = List.of("Contents:", "Reward x2", "Wither Essence x10", "", "1,000 Coins");
        assertEquals(-51, CroesusLore.profit(List.of("Contents", "Reward", "", "550.75 Coins"), prices)
                .orElseThrow().coins());
        var loss = List.of("Contents", "Reward", "", "550 Coins");
        var partial = List.of("Contents", "Reward", "Unknown", "", "FREE");
        assertEquals(new CroesusLore.Profit(200, true), CroesusLore.profit(good, prices).orElseThrow());
        assertEquals(-50, CroesusLore.profit(loss, prices).orElseThrow().coins());
        assertFalse(CroesusLore.profit(List.of("Contents", "Reward"), prices).orElseThrow().complete());
        var menu = new Menu("dungeon_rewards", "Catacombs - Floor VII", Optional.of("VII"), 54,
                List.of(new MenuItem(10, "chest", Optional.empty(), 1, "Gold", good),
                        new MenuItem(11, "chest", Optional.empty(), 1, "Wood", partial)));
        var options = ChestProfitLedger.Options.DEFAULT;
        var ranking = ChestProfitLedger.rank(menu.items().stream().flatMap(i -> ChestProfitReader.icon(i).stream()).toList(),
                ChestProfitLedger.market(prices, options), options);
        assertTrue(Croesus.decorate(ranking.rows().getFirst(), ranking, true).highlight().isPresent());
        assertTrue(Croesus.decorate("Stone", loss, menu, prices).isEmpty());
        var rewards = new Menu("kuudra_rewards", "Kuudra - Hot", Optional.of("Hot"), 54, List.of());
        assertTrue(Croesus.decorate("Paid Chest", List.of("Contents", "Reward", "", "Cost",
                "Hot Kuudra Key"), rewards, prices).isEmpty());
        var unknown = Croesus.decorate(ranking.rows().getLast(), ranking, true);
        assertEquals(Optional.of("500+"), unknown.text());
        assertFalse(unknown.highlight().isPresent());
    }

    @Test
    void npcValuation() {
        harness.prices().valuation(Valuation.NPC);
        var prices = harness.prices().name("REWARD", "Reward").lowestBin("REWARD", 500);
        var lore = List.of("Contents", "Reward x2", "", "50 Coins");
        assertFalse(CroesusLore.profit(lore, prices).orElseThrow().complete());
        prices.npc("REWARD", 100);
        var profit = CroesusLore.profit(lore, prices).orElseThrow();
        assertEquals(150, profit.coins());
        assertTrue(profit.decoration(false).toString().contains("150 NPC"));
    }

    private boolean covered(int slot) {
        var menu = harness.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return harness.services().slotOverlays().menuPicture(menu.item(slot).orElseThrow(), menu).isPresent();
    }

    @Test
    void hidesFinishedRunsWhenAsked() {
        page("Croesus", run(10, "The Catacombs", NEW), run(11, "The Catacombs", DONE));
        assertFalse(harness.services().slotOverlays().hasMenuPictures());
        harness.kernel().services().get(Settings.class).set(Croesus.FINISHED, "hide");
        page("Croesus", run(10, "The Catacombs", NEW), run(11, "The Catacombs", DONE));
        assertTrue(covered(11));
        assertFalse(covered(10));
        assertTrue(mark(11).orElseThrow().text().isEmpty());
        harness.accept(new Facts.MenuClosed(1));
        assertFalse(harness.services().slotOverlays().hasMenuPictures());
    }

    @Test
    void aUsedFeatherIsMarkedOnARunStillToOpen() {
        page("Croesus", feather(10, NEW), feather(11, DONE), run(12, "The Catacombs", NEW, "Kismet Feather"));
        assertEquals("K", mark(10).orElseThrow().corner().orElseThrow());
        assertTrue(mark(11).orElseThrow().corner().isEmpty());
        assertTrue(mark(12).orElseThrow().corner().isEmpty());
    }

    private static SlotItem feather(int slot, String status) {
        String struck = CroesusLore.KISMET.examples().getFirst();
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of("The Catacombs"),
                List.of(GameText.of(status), new GameText(struck, "§m" + struck)));
    }

    @Test
    void onlyWonRunsAboveTheEntranceAreStored() {
        var triggers = harness.kernel().services().get(Triggers.class);
        triggers.fire(Id.of("dungeon.run_finished"), java.util.Map.of("floor", "F7"));
        triggers.fire(DungeonStats.BOSS_DEFEATED, java.util.Map.of("floor", "E"));
        assertEquals(60L, values.get(Croesus.LEFT).orElseThrow());
        triggers.fire(DungeonStats.BOSS_DEFEATED, java.util.Map.of("floor", "F1"));
        triggers.fire(Id.of("kuudra.run_recorded"), java.util.Map.of());
        assertEquals(58L, values.get(Croesus.LEFT).orElseThrow());
        assertEquals(2L, values.get(Croesus.UNCLAIMED).orElseThrow());
        page("Croesus", new SlotItem(22, "minecraft:chest", null, 1, GameText.of("No treasures!"), List.of()));
        assertEquals(60L, values.get(Croesus.LEFT).orElseThrow());
    }

    @Test
    void saysOnceThatUnopenedRunsAreGoneSoon() {
        List<Object> counts = new ArrayList<>();
        harness.kernel().services().get(Triggers.class).listen(Id.of("dungeon.croesus_expiring"),
                fields -> counts.add(fields.get("count")));
        page("Croesus", run(10, "The Catacombs", NEW), run(11, "The Catacombs", NEW), run(12, "The Catacombs", DONE));
        harness.accept(new Facts.MenuClosed(1));
        travel("hub");
        travel("dungeon_hub");
        assertEquals(List.of(), counts);
        time = time.plusSeconds(67 * 3600);
        travel("hub");
        travel("dungeon_hub");
        travel("hub");
        travel("dungeon_hub");
        assertEquals(List.of(2L), counts);
        assertEquals(List.of("chat [SBU] Croesus: 2 unopened runs are gone within 6h."), harness.alerts());
    }

    @Test
    void anEveningOfRunsBringsOneLineAndNotOneAtEveryVisit() {
        List<Object> counts = new ArrayList<>();
        harness.kernel().services().get(Triggers.class).listen(Id.of("dungeon.croesus_expiring"),
                fields -> counts.add(fields.get("count")));
        for (int i = 0; i < 12; i++) {
            harness.kernel().services().get(Triggers.class).fire(DungeonStats.BOSS_DEFEATED, java.util.Map.of("floor", "F7"));
            time = time.plusSeconds(1800);
        }
        time = time.plusSeconds(62 * 3600);
        for (int i = 0; i < 6; i++) {
            travel("hub");
            travel("dungeon_hub");
            time = time.plusSeconds(1800);
        }
        assertEquals(1, counts.size(), counts.toString());
    }
}
