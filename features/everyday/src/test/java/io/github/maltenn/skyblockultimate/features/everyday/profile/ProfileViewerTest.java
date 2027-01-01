package io.github.maltenn.skyblockultimate.features.everyday.profile;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.features.everyday.GeneratedModule;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import java.nio.file.Path;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock;
import java.time.Instant;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ProfileViewerTest {
    private ReplayHarness game;
    private Values values;
    private ClientMenus.Model model;
    private long now = 2000;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("everyday.profile"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        values = game.session().values();
        game.kernel().services().register(ClientMenus.class, (owner, opened) -> {
            model = opened;
            return Optional.of(() -> { opened.closed(); model = null; });
        });
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        join("Apple");
    }

    private void join(String name) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + name), false));
    }

    private static final String OTHER = "00000000-0000-0000-0000-000000000002";

    private void identify(String id) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + id), false));
    }

    private void show(String name) {
        game.services().triggers().fire(ProfileViewer.OPEN, Map.of("profile", name));
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void inventory(int n) {
        var items = new HashMap<Integer, io.github.maltenn.skyblockultimate.api.item.SkyblockItem>();
        for (int i = 0; i < n; i++) items.put(i, NetWorthTest.item("A", null, List.of(), Map.of()));
        game.kernel().events().post(new InventorySnapshot(items));
    }

    @Test void twoAccountsInOneCoopCanBothBeOpened() {
        UUID first = UUID.fromString("11111111-1111-4111-8111-111111111111"), second = UUID.fromString("22222222-2222-4222-8222-222222222222");
        var level = values.publish(ValueKey.of("slayer.level.zombie", Long.class));
        for (var account : List.of(first, second)) {
            game.accept(new Facts.Connection(false));
            game.services().account(account);
            game.accept(new Facts.HypixelHello("PRODUCTION"));
            game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
            join("Apple");
            identify(ID);
            level.set(account.equals(first) ? 77L : 33L);
            now += 1000;
            game.ticks(601);
        }
        assertEquals(Set.of("Apple", "Apple-other"), Set.copyOf(ProfileViewer.names(game.kernel().settings())));
        show("Apple");
        assertTrue(combat().contains("33"), combat());
        assertTrue(model.title().startsWith("Apple · "), model.title());
        show("");
        model.closed();
        show("apple-other");
        assertTrue(model.title().startsWith("Apple-other · "), model.title());
        assertTrue(combat().contains("77"), combat());
        assertTrue(model.items().stream().noneMatch(i -> i.toString().contains("2222")), "no uuid");
        model.closed();
        join("Pear");
        identify(OTHER);
        show("list");
        var names = model.items().stream().map(i -> i.name()).toList();
        assertTrue(names.contains("Apple · Normal") && names.contains("Apple-other · Normal"), names.toString());
        model.closed();
        show("Apple");
        assertTrue(combat().contains("33"), "still that of the account that plays: " + combat());
        level.close();
    }

    private String combat() {
        model.items().stream().filter(i -> i.name().equals("Combat")).findFirst().ifPresent(tab -> model.click(tab.slot(), 0));
        return model.items().stream().map(i -> i.name()).toList().toString();
    }

    @Test void netWorthTabsAndProfileIsolation() {
        identify(ID);
        var level = values.publish(ValueKey.of("slayer.level.zombie", Long.class));
        level.set(7L);
        show("");
        assertFalse(model.items().stream().anyMatch(i -> i.slot() == 8));
        game.prices().lowestBin("A", 100);
        inventory(1);
        assertTrue(model.items().stream().anyMatch(i -> i.slot() == 8 && i.name().equals("Net worth")));
        assertTrue(model.items().stream().anyMatch(i -> i.slot() == 7 && i.name().equals("Profiles")));
        model.click(8, 0);
        assertTrue(model.items().stream().anyMatch(i -> i.lore().contains("Seen 0s ago · Inventory")));
        join("Pear");
        identify(OTHER);
        assertTrue(values.get(NetWorthTracker.TOTAL).isEmpty());
        inventory(2);
        assertEquals(200, values.get(NetWorthTracker.TOTAL).orElseThrow());
        join("Apple");
        identify(ID);
        assertEquals(100, values.get(NetWorthTracker.TOTAL).orElseThrow());
        game.kernel().settings().set(ProfileViewer.NETWORTH, false);
        assertTrue(values.get(NetWorthTracker.TOTAL).isEmpty());
        level.close();
    }

    @Test void firstUpgradeOnAnOldPageIsSilentEvenAfterAnotherReading() {
        identify(ID);
        var tracker = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class)
                .tracker(Id.of("everyday.profile"));
        String key = "nw:" + values.get(SkyblockValues.PROFILE_ID).orElseThrow();
        game.prices().lowestBin("A", 100).bazaar("HOT_POTATO_BOOK", 100, 50);
        tracker.setLabel(key, """
                {"readings":[{"page":{"category":"INVENTORY","index":0},"data":{"seen":1,
                  "items":[{"key":"A","count":1,"soulbound":false}]}}]}""");
        game.warp("mini2", "garden", "Apple", ID);
        assertEquals(100L, values.get(NetWorthTracker.TOTAL).orElseThrow());
        game.kernel().settings().set(ProfileViewer.STEP, 100L);
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(NetWorthTracker.CROSSED, events::add);
        var bank = values.publish(ValueKey.of("skyblock.bank", String.class));
        bank.set("1");
        var gear = NetWorthUpgradesTest.gear("one", 2, 1, false, "SWORD");
        game.kernel().events().post(new InventorySnapshot(Map.of(0, gear)));
        assertEquals(221L, values.get(NetWorthTracker.TOTAL).orElseThrow());
        assertTrue(events.isEmpty());
        bank.set("101");
        assertEquals(List.of(Map.of("threshold", 300L, "total", 321L)), events);
        bank.close();
    }

    @Test void upgradesWithoutItemsFeaturesAndQuietPriceArrival() {
        identify(ID);
        game.kernel().settings().set(ProfileViewer.STEP, 100L);
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(NetWorthTracker.CROSSED, events::add);
        game.prices().lowestBin("A", 100);
        var gear = NetWorthUpgradesTest.gear("one", 2, 1, false, "SWORD");
        game.kernel().events().post(new InventorySnapshot(Map.of(0, gear)));
        assertEquals(100L, values.get(NetWorthTracker.TOTAL).orElseThrow());
        game.prices().bazaar("HOT_POTATO_BOOK", 100, 50);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertEquals(220L, values.get(NetWorthTracker.TOTAL).orElseThrow());
        show("");
        model.click(8, 0);
        assertTrue(model.items().stream().anyMatch(i -> i.lore().contains("Upgrades 120")));
        model.closed();
        game.kernel().settings().set(ProfileViewer.UPGRADES, false);
        assertEquals(100L, values.get(NetWorthTracker.TOTAL).orElseThrow());
        game.kernel().settings().set(ProfileViewer.UPGRADES, true);
        assertTrue(events.isEmpty());
        game.kernel().events().post(new InventorySnapshot(Map.of(0, gear, 1, NetWorthUpgradesTest.gear("two", 0, 1, false, "SWORD"))));
        assertEquals(List.of(Map.of("threshold", 300L, "total", 320L)), events);
        game.ticks(700);
        game.warp("mini2", "garden", "Apple", ID);
        assertEquals(320L, values.get(NetWorthTracker.TOTAL).orElseThrow());
        assertEquals(1, events.size());
    }

    @Test void lateIslandStockRebasesEvenAfterWeeks() {
        identify(ID);
        game.kernel().settings().set(ProfileViewer.STEP, 100L);
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(NetWorthTracker.CROSSED, events::add);
        game.prices().lowestBin("A", 100);
        var bank = values.publish(ValueKey.of("skyblock.bank", String.class));
        bank.set("1");
        bank.set("2");
        now += 21L * 86400000;
        var stock = values.publish(IslandChestStock.STOCK);
        stock.set(NetWorthUpgradesTest.stock(now));
        assertEquals(222L, values.get(NetWorthTracker.TOTAL).orElseThrow());
        show("");
        model.click(8, 0);
        assertTrue(model.items().stream().anyMatch(i -> i.lore().contains("Shared with your co-op, like the bank.")));
        model.closed();
        game.kernel().settings().set(ProfileViewer.CHESTS, false);
        assertEquals(2L, values.get(NetWorthTracker.TOTAL).orElseThrow());
        game.kernel().settings().set(ProfileViewer.CHESTS, true);
        assertTrue(events.isEmpty());
        bank.set("102");
        assertEquals(List.of(Map.of("threshold", 300L, "total", 322L)), events);
        game.kernel().settings().set(ProfileViewer.NETWORTH, false);
        assertTrue(values.get(NetWorthTracker.TOTAL).isEmpty());
        stock.set(NetWorthUpgradesTest.stock(++now));
        game.kernel().settings().set(ProfileViewer.NETWORTH, true);
        assertEquals(322L, values.get(NetWorthTracker.TOTAL).orElseThrow());
        stock.close();
        assertEquals(102L, values.get(NetWorthTracker.TOTAL).orElseThrow());
        bank.close();
    }

    @Test void silentBaselineAndPriceUpdates() {
        game.kernel().settings().set(ProfileViewer.STEP, 100L);
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(NetWorthTracker.CROSSED, events::add);
        game.prices().lowestBin("A", 100);
        inventory(1);
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        join("Apple");
        inventory(1);
        assertTrue(events.isEmpty());
        join("Pear");
        inventory(2);
        game.prices().lowestBin("A", 200);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertEquals(400, values.get(NetWorthTracker.TOTAL).orElseThrow());
        assertTrue(events.isEmpty());
        inventory(3);
        assertEquals(List.of(Map.of("threshold", 600L, "total", 600L)), events);
    }

    @Test void menuEstimatesStayOutOfLegacyTabsAndSettingsAreSilent() {
        var storage = values.publish(ValueKey.of("items.storage_base_value", Double.class));
        var museum = values.publish(ValueKey.of("items.museum_value", Double.class));
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(NetWorthTracker.CROSSED, events::add);
        game.kernel().settings().set(ProfileViewer.STEP, 100L);
        storage.set(100.0);
        museum.set(200.0);
        show("");
        assertEquals("Apple · Net worth", model.title());
        assertFalse(model.items().stream().anyMatch(i -> i.name().equals("Combat")));
        assertEquals(100L, values.get(NetWorthTracker.TOTAL).orElseThrow());
        assertTrue(values.get(ProfileViewer.WORTH).isEmpty());
        game.kernel().settings().set(ProfileViewer.MUSEUM, true);
        assertEquals(300L, values.get(NetWorthTracker.TOTAL).orElseThrow());
        game.kernel().settings().set(ProfileViewer.SOULBOUND, false);
        assertEquals(100L, values.get(NetWorthTracker.TOTAL).orElseThrow());
        assertEquals(200L, values.get(NetWorthTracker.BOUND).orElseThrow());
        assertTrue(events.isEmpty());
        storage.close();
        museum.close();
    }

    /** The Hunting Box is a sum at today's prices: another price is no gain. */
    @Test void aNewShardPriceCrossesNothing() {
        game.kernel().settings().set(ProfileViewer.STEP, 100L);
        game.prices().lowestBin("A", 10);
        inventory(1);
        var box = values.publish(ValueKey.of("foraging.box_value", Long.class));
        box.set(50L);
        inventory(2);
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(NetWorthTracker.CROSSED, events::add);
        box.set(500L);
        assertEquals(520L, values.get(NetWorthTracker.TOTAL).orElseThrow());
        assertTrue(events.isEmpty(), events.toString());
        show("");
        model.click(8, 0);
        var row = model.items().stream().filter(i -> i.name().startsWith("Hunting Box")).findFirst().orElseThrow();
        assertTrue(row.lore().contains("Priced as in the Hunting Box"), row.toString());
        box.close();
    }

    @Test void openedStorageCountsItemByItem() {
        var storage = values.publish(StorageStock.STOCK);
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(NetWorthTracker.CROSSED, events::add);
        game.kernel().settings().set(ProfileViewer.STEP, 100L);
        game.prices().lowestBin("GEM", 100);
        storage.set(new StorageStock(List.of(new StorageStock.Page("backpack", 3, 1,
                List.of(new StorageStock.Entry("GEM", Optional.empty(), "Gem", 4, false))))));
        show("");
        assertEquals(400L, values.get(NetWorthTracker.TOTAL).orElseThrow());
        var row = model.items().stream().filter(i -> i.name().startsWith("Storage")).findFirst().orElseThrow();
        assertTrue(row.lore().stream().anyMatch(line -> line.startsWith("Gem")), row.toString());
        assertFalse(row.lore().stream().anyMatch(line -> line.contains("Estimate from")), row.toString());
        assertTrue(events.isEmpty(), "opening a backpack earns nothing");
        storage.close();
    }

    @Test void alphaDoesNotInheritProduction() {
        game.prices().lowestBin("A", 100);
        inventory(1);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("alpha.hypixel.net"))));
        assertTrue(values.get(NetWorthTracker.TOTAL).isEmpty());
        inventory(2);
        assertEquals(200, values.get(NetWorthTracker.TOTAL).orElseThrow());
    }

    @Test void riftInventoryIsSeparate() {
        game.prices().lowestBin("A", 100);
        inventory(1);
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "rift", null));
        join("Apple");
        inventory(3);
        assertEquals(100, values.get(NetWorthTracker.TOTAL).orElseThrow());
    }

    @Test void nothingAndUnknownStayInChat() {
        show("");
        assertNull(model);
        assertTrue(game.alerts().getFirst().contains("/skills"));
        show("Pear");
        assertNull(model);
        assertTrue(game.alerts().getLast().contains("No profile"));
    }

    @Test void lateIdKeepsEarlyReadingsAndSeparatesTwoIds() {
        var widget = new TabWidget("Skills", "Skills", List.of(" Farming 60: MAX"), true);
        game.kernel().events().post(new TabWidgetChanged("Skills", Optional.of(widget)));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        assertEquals(1L, values.get(ProfileViewer.PROFILES).orElseThrow());
        assertEquals(2L, values.get(ProfileViewer.SECTIONS).orElseThrow());
        join("Pear");
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000002"), false));
        assertEquals(2L, values.get(ProfileViewer.PROFILES).orElseThrow());
        assertEquals(0L, values.get(ProfileViewer.SECTIONS).orElseThrow());
        join("Apple");
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        assertEquals(2L, values.get(ProfileViewer.PROFILES).orElseThrow());
        assertEquals(2L, values.get(ProfileViewer.SECTIONS).orElseThrow());
    }

    private static final String ID = "00000000-0000-0000-0000-000000000001";

    private void skills(String line) {
        var widget = new TabWidget("Skills", "Skills", List.of(line), true);
        game.kernel().events().post(new TabWidgetChanged("Skills", Optional.of(widget)));
    }

    private boolean shows(int tab, String name) {
        show("");
        model.click(tab, 0);
        boolean found = model.items().stream().anyMatch(i -> i.name().equals(name));
        model.click(49, 0);
        return found;
    }

    /** The tab list and worn items can come before the profile name, and nothing repeats them. */
    @Test void readsWhatCameBeforeTheProfileName() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        var level = values.publish(ValueKey.of("skyblock.gems", Long.class));
        level.set(30L);
        var bank = values.publish(ValueKey.of("skyblock.bank", String.class));
        bank.set("5M");
        join("Apple");
        assertTrue(shows(0, "Gems 30"));
        assertEquals(5_000_000L, values.get(NetWorthTracker.COINS).orElseThrow());
        level.close();
        bank.close();
    }

    /** Readings kept under the bare name from an earlier join must not replace newer ones at each warp. */
    @Test void anOldNameOnlySheetDoesNotReturn() {
        game.forgetProfiles(true); // between the name and the id
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + ID), false));
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        join("Apple");
        skills(" Farming 40: 10%");
        game.ticks(700); // saved under the name, the ID line came late
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + ID), false));
        skills(" Farming 45: 10%");
        game.ticks(700);
        game.warp("mini2", "garden", "Apple", ID);
        assertTrue(shows(1, "Farming 45"));
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.Location("mini3", "SKYBLOCK", null, "hub", null));
        join("Apple");
        assertFalse(values.get(ProfileViewer.SECTIONS).orElseThrow() > 1, "name-only sheet starts empty");
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + ID), false));
        assertTrue(shows(1, "Farming 45"));
    }

    @Test void aWarpDoesNotPushOutASavedProfile() {
        game.kernel().settings().set(ProfileViewer.KEPT, 2L);
        game.warp("mini2", "hub", "Pear", "00000000-0000-0000-0000-000000000002");
        game.warp("mini3", "hub", "Apple", ID);
        assertEquals(2L, values.get(ProfileViewer.PROFILES).orElseThrow());
        game.warp("mini4", "hub", "Apple", ID);
        assertEquals(2L, values.get(ProfileViewer.PROFILES).orElseThrow());
    }

    private static final ValueKey<Long> STALE = ValueKey.of("profile.networth_stale", Long.class);

    /** The bank shows the same balance for days. Seen again now, it is not old. */
    @Test void anUnchangedBankIsNotStaleAfterAWarp() {
        game.kernel().settings().set(ProfileViewer.CARD, true);
        game.warp("mini2", "hub", "Apple", ID);
        var bank = values.publish(ValueKey.of("skyblock.bank", String.class));
        bank.set("5M");
        bank.clear();
        now += 100 * 3_600_000L;
        game.warp("mini3", "hub", "Apple", ID);
        assertEquals(100L, values.get(STALE).orElseThrow());
        bank.set("5M");
        assertEquals(5_000_000L, values.get(NetWorthTracker.TOTAL).orElseThrow());
        assertTrue(values.get(STALE).isEmpty());
        bank.close();
    }

    /** The same step is not reached again by taking armor off and putting it back on. */
    @Test void armorOffAndOnCrossesNothing() {
        game.kernel().settings().set(ProfileViewer.STEP, 1000L);
        game.warp("mini2", "hub", "Apple", ID);
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(NetWorthTracker.CROSSED, events::add);
        game.prices().lowestBin("A", 900).lowestBin("B", 2000);
        inventory(1);
        var boots = values.publish(SkyblockValues.ARMOR_BOOTS);
        var item = NetWorthTest.item("B", "2", List.of(), Map.of());
        boots.set(item);
        assertEquals(List.of(Map.of("threshold", 2000L, "total", 2900L)), events);
        boots.clear();
        boots.set(item);
        assertEquals(1, events.size());
        inventory(3);
        assertEquals(4000L, events.getLast().get("threshold"));
        boots.close();
    }

    /** Two accounts, or a deleted profile, can share a fruit name. Only the ID tells them apart. */
    @Test void aNameOnlyNetWorthDoesNotReachAnotherProfile() {
        game.warp("mini2", "hub", "Apple", ID);
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini3", "SKYBLOCK", null, "hub", null));
        join("Apple");
        game.prices().lowestBin("A", 100);
        inventory(3);
        game.ticks(700); // the ID line came late
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + ID), false));
        assertEquals(300L, values.get(NetWorthTracker.TOTAL).orElseThrow());
        game.warp("mini4", "hub", "Apple", OTHER);
        assertTrue(values.get(NetWorthTracker.TOTAL).isEmpty());
        game.warp("mini5", "hub", "Apple", ID);
        assertEquals(300L, values.get(NetWorthTracker.TOTAL).orElseThrow());
    }

    @Test void capturesPersistsAndSwitches() {
        var widget = new TabWidget("Skills", "Skills", List.of(" Mining 14: 22,922/75k"), true);
        game.kernel().events().post(new TabWidgetChanged("Skills", Optional.of(widget)));
        var level = values.publish(ValueKey.of("slayer.level.zombie", Long.class));
        level.set(7L);
        show("");
        assertTrue(values.get(ProfileViewer.ACTIVE).orElseThrow());
        assertEquals(3L, values.get(ProfileViewer.SECTIONS).orElseThrow());
        assertEquals("Apple · Overview", model.title());
        var skills = model.items().stream().filter(i -> i.name().equals("Skills")).findFirst().orElseThrow();
        model.click(skills.slot(), 0);
        assertEquals("Apple · Skills", model.title());
        assertTrue(model.items().stream().anyMatch(i -> i.name().equals("Mining 14")));
        game.ticks(601);
        var saved = game.kernel().settings().get(ProfileViewer.SHEETS);
        assertTrue(saved.contains("Mining"));
        join("Pear");
        assertNull(model);
        assertEquals(0L, values.get(ProfileViewer.SECTIONS).orElseThrow());
        assertEquals(2L, values.get(ProfileViewer.PROFILES).orElseThrow());
        show("apple");
        model.click(2, 0);
        assertTrue(model.items().stream().anyMatch(i -> i.name().equals("Zombie Slayer 7")));
        level.close();
    }

    /** Rows of unchanged stacks are kept, so new prices have to reach them with the next change. */
    @Test void newPricesReachStacksThatDidNotChange() {
        game.prices().lowestBin("A", 100);
        inventory(2);
        assertEquals(200L, values.get(ProfileViewer.WORTH).orElseThrow());
        game.prices().lowestBin("A", 300);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        inventory(3);
        assertEquals(900L, values.get(ProfileViewer.WORTH).orElseThrow());
        inventory(1);
        assertEquals(300L, values.get(ProfileViewer.WORTH).orElseThrow());
        game.warp("mini2", "hub", "Pear", OTHER);
        inventory(1);
        assertEquals(300L, values.get(ProfileViewer.WORTH).orElseThrow());
    }

    @Test void pagesFromWhatOtherFeaturesSaved() {
        identify(ID);
        var trackers = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class);
        trackers.tracker(Id.of("items.museum")).setLabel("museum", """
                {"seen":{"A":{"status":"DONATED","seenAt":1000,"category":"Weapons","wasMissing":false},
                "B":{"status":"MISSING","seenAt":1000,"category":"Weapons","wasMissing":false}},"done":120,"total":400,"milestone":7}""");
        var bestiary = trackers.tracker(Id.of("bestiary"));
        bestiary.setLabel("index", "crypt_ghoul;wolf;broken");
        bestiary.setLabel("family.crypt_ghoul", "1;1000;8;1500;true;2000;4000;15;-1;false;false;Hub;Crypt Ghoul");
        bestiary.setLabel("family.wolf", "1;1000;15;9000;true;-1;4000;15;-1;true;false;Hub;Wolf");
        bestiary.setLabel("family.broken", "rubbish");
        trackers.tracker(Id.of("garden_level")).setLabel("total", "v1:12340");
        trackers.tracker(Id.of("garden_level")).setLabel("level", "11");
        trackers.tracker(Id.of("garden.milestones")).add("Wheat", 1_000_001);
        trackers.tracker(Id.of("garden.milestones")).add("Wheat.tier", 21);
        var minions = trackers.tracker(Id.of("items.minion_helper"));
        minions.setLabel("crafted", "wheat_minion,clay_minion");
        minions.setLabel("crafted.wheat_minion", "Wheat Minion\t1023\t2047");
        minions.setLabel("crafted.clay_minion", "Clay Minion\t2047\t2047");
        show("");
        assertEquals(List.of("Donated 120/400", "Milestone 7", "Weapons 1/2"), page(46));
        assertEquals(List.of("Maxed 1/2", "Hub 1/2"), page(47));
        assertTrue(model.items().stream().anyMatch(i -> i.lore().contains("Crypt Ghoul 8 · 2,500 kills to max")));
        assertEquals(List.of("Garden level 11", "Wheat milestone 20"), page(51));
        assertEquals(List.of("Unique crafts 21", "All tiers crafted 1/2", "Wheat Minion 10"), page(52));
        assertTrue(model.items().stream().anyMatch(i -> i.lore().contains("Not crafted: tier 11")));
        join("Pear");
        identify(OTHER);
        show("");
        assertFalse(model.items().stream().anyMatch(i -> i.slot() == 46));
        model.click(49, 0);
        show("Apple");
        assertEquals(List.of("Donated 120/400", "Milestone 7", "Weapons 1/2"), page(46), "the other profile keeps its page");
    }

    private List<String> page(int tab) {
        model.click(tab, 0);
        return model.items().stream().filter(i -> i.slot() >= 9 && i.slot() < 45).map(MenuItem::name).toList();
    }

    @Test void disabledCollectionTrackerStillShowsItsLastSaveOnlyOnItsProfile() {
        identify(ID);
        var trackers = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class);
        trackers.tracker(Id.of("garden_level")).setLabel("level", "11");
        var tiers = trackers.tracker(Id.of("everyday.collections"));
        show("");
        assertTrue(model.items().stream().noneMatch(i -> i.slot() == 53));
        model.click(49, 0);
        tiers.setLabel("tiers", "broken\nSAND\tSand\t7\tNaN\t0\t25000\t\t0\tfalse");
        show("");
        assertEquals(List.of("Garden level 11"), page(51));
        assertTrue(model.items().stream().noneMatch(i -> i.slot() == 53));
        model.click(49, 0);
        String sand = "SAND\tSand\t7\t14375\t0\t25000\t+25,000 Mining Experience\t0\tfalse";
        tiers.setLabel("tiers", sand);
        show("");
        assertEquals(List.of("Maxed 0/1 · 1 open", "Sand · Tier 7"), page(53));
        assertTrue(model.items().stream().filter(i -> i.slot() == 10).noneMatch(i -> i.lore().toString().contains("Seen")));
        model.click(49, 0);
        tiers.setLabel("tiers", sand.replace("\t0\tfalse", "\t1500\tfalse"));
        show("");
        page(53);
        assertTrue(model.items().stream().filter(i -> i.slot() == 10).anyMatch(i -> i.lore().getLast().startsWith("Seen ")));
        join("Pear");
        identify(OTHER);
        show("");
        assertTrue(model.items().stream().noneMatch(i -> i.slot() == 53));
        model.click(49, 0);
        show("Apple");
        assertEquals(List.of("Maxed 0/1 · 1 open", "Sand · Tier 7"), page(53));
        var item = model.items().stream().filter(i -> i.slot() == 10).findFirst().orElseThrow();
        assertEquals(2, item.lore().size(), "one line plus age");
        assertEquals("10,625 left to tier 8", item.lore().getFirst());
    }

    @Test void eightySavedTiersFitBetweenTheTabs() {
        identify(ID);
        var trackers = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class);
        var text = new StringBuilder();
        for (int i = 0; i < 80; i++) {
            text.append("ID").append(i).append("\tItem ").append(i).append("\t0\t").append(i)
                    .append("\t0\t100\t\t1000\tfalse\ncategory\tID").append(i).append("\tMining\n");
        }
        trackers.tracker(Id.of("everyday.collections")).setLabel("tiers", text.toString());
        show("");
        var names = page(53);
        assertEquals(36, names.size());
        assertEquals("Maxed 0/80 · 80 open", names.getFirst());
        assertEquals("Item 79 · Tier 0", names.get(2));
        assertEquals("Item 46 · Tier 0", names.getLast());
        assertEquals(model.items().size(), model.items().stream().map(MenuItem::slot).distinct().count());
        game.ticks(601);
        assertTrue(game.kernel().settings().get(ProfileViewer.SHEETS).length() < 10_000);
    }

    @Test void savedPagesWaitForTheProfileId() {
        // Counted before the ID came, so it belongs to no profile yet.
        var visitors = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class).tracker(Id.of("garden_visitors"));
        visitors.add("accepted", 3);
        show("");
        if (model != null) model.click(49, 0);
        identify(ID);
        values.publish(ValueKey.of("slayer.level.zombie", Long.class)).set(7L);
        join("Pear");
        identify(OTHER);
        show("Apple");
        assertFalse(model.items().stream().anyMatch(i -> i.slot() == 51), "another profile's visitors");
    }
}
