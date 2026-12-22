package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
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
        page("Croesus", new SlotItem(22, "minecraft:chest", null, 1, GameText.of("No Treasures!"), List.of()));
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
}
