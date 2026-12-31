package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.BazaarMenusTest.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

class DailyChecksTest {
    private static final String APPLE = "00000000-0000-0000-0000-000000000001";
    private static final Menu TABLE = menu("Experimentation Table");
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-21T18:48:00Z");
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> hints = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> crossings = new ArrayList<>();

    @BeforeEach
    void start() {
        var module = new GeneratedModule().modules().iterator().next();
        var features = module.features().stream().filter(f -> List.of("items.guardian_check",
                "items.npc_limit").contains(f.id().value())).toList();
        game = ReplayHarness.withServices(folder, () -> now,
                new ModuleDescriptor(module.id(), module.dependsOn(), features)).showNotices();
        values = game.session().values();
        game.services().triggers().listen(Id.of("items.guardian_needed"), hints::add);
        game.services().triggers().listen(Id.of("items.npc_limit_near"), crossings::add);
        values.observe(ValueKey.of("sbu.alert.line", String.class), text -> text.ifPresent(lines::add));
        game.warp("mini1", "dynamic", "Apple", APPLE);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private boolean panel(Menu menu) {
        return game.services().menuPanels().update(new MenuContents(Optional.of(menu), List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer())).width() > 0;
    }

    private void open(Menu menu) {
        game.kernel().events().post(new MenuChanged(Optional.ofNullable(menu), Optional.empty()));
    }

    @Test
    void unknownSwitchAndReopen() {
        var pet = values.publish(GuardianCheck.PET);
        open(TABLE);
        assertFalse(panel(TABLE));
        pet.set("Rabbit");
        assertTrue(panel(TABLE));
        assertEquals("Rabbit", values.get(GuardianCheck.WRONG).orElseThrow());
        pet.set("Guardian");
        assertFalse(panel(TABLE));
        assertTrue(values.get(GuardianCheck.WRONG).isEmpty());
        pet.set("Bee");
        assertTrue(panel(TABLE));
        pet.clear();
        assertFalse(panel(TABLE));
        assertEquals(1, hints.size());
        open(menu("Experimentation Table Rewards"));
        pet.set("Bee");
        assertFalse(panel(TABLE));
        open(TABLE);
        assertTrue(panel(TABLE));
        assertEquals(Map.of("pet", "Bee"), hints.getLast());
        assertEquals(2, hints.size());
        open(null);
        assertFalse(panel(TABLE));
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void unseenGuardianOnlyOnceEvenAcrossWarps() {
        var pet = values.publish(GuardianCheck.PET);
        pet.set("Rabbit");
        open(TABLE);
        assertTrue(panel(TABLE));
        open(null);
        open(TABLE);
        assertFalse(panel(TABLE));
        game.warp("mini2", "dynamic", "Apple", APPLE);
        open(TABLE);
        assertFalse(panel(TABLE));
        assertEquals(1, hints.size());
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void sell(String coins) {
        chat("You sold Evergreen Chip x64 for " + coins + " Coins!");
    }

    @Test
    void onlyServerSalesAndBuybacksInShops() {
        var shop = menu("Farm Merchant", button("Sell Item"));
        assertFalse(panel(shop));
        chat("[Bazaar] Sold 1x Coal for 4.2 coins!");
        chat("[Bazaar] Sell Offer Setup! 447,199x Spider Essence for 486,999,711 coins.");
        chat("[Auction] EuropaPlus bought Atmospheric Filter for 2,650,000 coins CLICK");
        chat("You collected 5 coins from selling Hyperion to Alex in an auction!");
        chat("Party > Alex: You sold Evergreen Chip x64 for 9,600,000 Coins!");
        chat("You sold Evergreen Chip x64 for 9,60,000 Coins!");
        chat("You sold Coal x1 for 9999999999999999999999999 Coins!");
        assertTrue(values.get(NpcLimit.USED).isEmpty());
        sell("9,600,000");
        chat("You sold Cicada Symphony Vinyl x1 for 50,000 Coins!");
        assertEquals(9_650_000L, values.get(NpcLimit.USED).orElseThrow());
        assertEquals(490_350_000L, values.get(NpcLimit.LEFT).orElseThrow());
        assertEquals("18:48", values.get(NpcLimit.SINCE).orElseThrow());
        assertTrue(panel(shop), "over 1% of the limit");
        assertTrue(panel(menu("Farm Merchant", button("Coal", "Click to buyback!"))));
        assertFalse(panel(menu("Bazaar")));
        assertFalse(panel(menu("Farming ➜ Wheat", button("Sell Inventory"))));
        assertFalse(panel(menu("Visitor", button("Sell Item"), button("Accept Offer"))));
        assertFalse(panel(menu("Auction House")));
        chat("You bought back Lucky Hoof x1 for 50,000 Coins!");
        chat("You bought back Lily Pad x64 for 640 Coins!");
        assertEquals(9_599_360L, values.get(NpcLimit.USED).orElseThrow());
        chat("You bought back Evergreen Chip x64 for 9,600,000 Coins!");
        assertFalse(panel(shop));
        assertTrue(values.get(NpcLimit.USED).isEmpty());
    }

    @Test
    void riftShopsDoNotShowCoinSales() {
        sell("100");
        game.warp("mini2", "rift", "Apple", APPLE);
        assertFalse(panel(menu("Merchant", button("Sell Item"))));
    }

    @Test
    void oneCrossingEvenAfterUndoWarpAndRestart() {
        sell("449,999,999");
        assertTrue(lines.isEmpty());
        sell("1");
        assertEquals(List.of("90% of the daily NPC sale limit used since 18:48 UTC"), lines);
        assertEquals(90.0, crossings.getFirst().get("percent"));
        game.warp("mini2", "hub", "Apple", APPLE);
        assertEquals(450_000_000L, values.get(NpcLimit.USED).orElseThrow());
        chat("You bought back Lily Pad x64 for 640 Coins!");
        sell("640");
        game.services().flush();
        healthy();
        start();
        sell("1");
        assertEquals(450_000_001L, values.get(NpcLimit.USED).orElseThrow());
        assertEquals(1, crossings.size());
        assertEquals(1, lines.size());
    }

    @Test
    void midnightWhilePlayingAndOffline() {
        sell("450000000");
        now = Instant.parse("2026-12-22T00:00:00Z");
        game.ticks(20);
        assertTrue(values.get(NpcLimit.USED).isEmpty());
        now = now.plusSeconds(600);
        sell("500,000,000");
        assertTrue(values.get(NpcLimit.SINCE).isEmpty());
        assertEquals(2, crossings.size());
        game.services().flush();
        healthy();
        now = Instant.parse("2026-12-23T12:30:00Z");
        start();
        assertTrue(values.get(NpcLimit.USED).isEmpty());
        sell("450000000");
        assertEquals("12:30", values.get(NpcLimit.SINCE).orElseThrow());
        assertEquals(3, crossings.size());
    }

    @Test
    void pendingBuybackAndSaleMergeOnceWithoutAlertingOnOldState() {
        sell("100000000");
        game.kernel().settings().set(NpcLimit.WARN, 10L);
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        chat("You bought back Lily Pad x64 for 640 Coins!");
        sell("100");
        chat("You are playing on profile: Apple");
        chat("Profile ID: " + APPLE);
        assertEquals(99_999_460L, values.get(NpcLimit.USED).orElseThrow());
        assertTrue(lines.isEmpty());
        assertTrue(crossings.isEmpty());
    }

    @Test
    void profilesAndDamagedSave() {
        game.kernel().settings().set(NpcLimit.WARN, 10L);
        sell("50000000");
        assertEquals(1, lines.size());
        chat("You are playing on profile: Banana");
        chat("Profile ID: 00000000-0000-0000-0000-000000000002");
        assertTrue(values.get(NpcLimit.USED).isEmpty());
        sell("25");
        chat("You are playing on profile: Apple");
        chat("Profile ID: " + APPLE);
        assertEquals(50_000_000L, values.get(NpcLimit.USED).orElseThrow());
        game.services().trackers().tracker(Id.of("items.npc_limit")).setLabel("day", now.getEpochSecond() + "|bad|1");
        game.warp("mini3", "hub", "Apple", APPLE);
        assertTrue(values.get(NpcLimit.USED).isEmpty());
        sell("20");
        assertEquals(20L, values.get(NpcLimit.USED).orElseThrow());
    }
}
