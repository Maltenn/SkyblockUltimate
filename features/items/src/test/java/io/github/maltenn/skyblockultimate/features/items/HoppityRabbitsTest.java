package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.HoppityRabbits.*;
import static io.github.maltenn.skyblockultimate.features.items.StrayWatchTest.head;

class HoppityRabbitsTest {
    @TempDir Path folder;
    private Instant now = SkyblockEvent.HOPPITYS_HUNT.current(Instant.EPOCH).start().plusSeconds(30);
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Menu menu;
    private final List<String> lines = new ArrayList<>();
    private final MenuItem normal = head(2, "CLICK ME!");
    private final MenuItem caught = head(2, "Mandy CAUGHT!", RabbitPatterns.STRAY_REWARD.examples().getFirst());
    private final MenuItem pane = new MenuItem(2, "minecraft:black_stained_glass_pane", Optional.empty(), 1, "", List.of());
    private final MenuItem total = head(13, "800 Chocolate", "100 per second", "All-time Chocolate: 800");
    private final MenuItem goal = head(10, "1st Chocolate Milestone", "Reach 1k Chocolate all-time to unlock");

    @BeforeEach
    void start() {
        var module = new GeneratedModule().modules().iterator().next();
        var features = module.features().stream().filter(f -> List.of("items.chocolate_shop", "items.hoppity_rabbits")
                .contains(f.id().value())).toList();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(), features)).showNotices();
        settings = game.kernel().settings();
        values = game.session().values();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        values.observe(Id.of("sbu.alert.line"), v -> v.ifPresent(text -> lines.add(text.toString())));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), () -> game.errors().toString());
    }

    private List<Map<String, Object>> listen(String name) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("items." + name), events::add);
        return events;
    }

    private void show(String title, MenuItem... items) {
        var previous = Optional.ofNullable(menu);
        menu = title == null ? null : new Menu(title.equals("Chocolate Factory") ? "chocolate_factory" : Menu.UNKNOWN,
                title, Optional.empty(), 54, List.of(items));
        game.kernel().events().post(new MenuChanged(Optional.ofNullable(menu), previous));
    }

    private void factory(MenuItem... items) { show("Chocolate Factory", items); }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private void profile(int id) {
        chat("You are playing on profile: " + (id == 1 ? "Apple" : "Banana"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private void enable(String name, boolean enabled) {
        settings.set(Setting.toggle("items." + name + ".enabled", true), enabled);
        game.kernel().features().refresh();
    }

    private String panel() {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(new MenuContents(Optional.of(menu), List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(320, 140);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    @Test void waitOnlyCountsInTheFactory() {
        for (var pattern : List.of(HoppityEggPatterns.FOUND, RabbitPatterns.HITMAN_EGG, HoppityEggPatterns.VISITOR)) {
            show(null);
            String example = pattern.examples().getFirst();
            chat("Party > Guest: " + example);
            chat("DUPLICATE RABBIT! +512 Chocolate");
            chat("HOPPITY'S HUNT You found a Side Dish Egg in the Chocolate Factory!");
            chat(HoppityEggPatterns.ALREADY.examples().getFirst());
            factory(pane);
            assertTrue(values.get(WAIT).isEmpty());
            show(null);
            chat(example);
            advance(60);
            assertTrue(values.get(WAIT).isEmpty());
            factory(pane);
            assertEquals(30L, values.get(WAIT).orElseThrow());
            advance(7);
            factory(total);
            assertTrue(panel().contains("23s"));
            show(null);
            assertTrue(values.get(WAIT).isEmpty());
            factory(pane);
            assertEquals(30L, values.get(WAIT).orElseThrow());
            advance(30);
            assertTrue(values.get(WAIT).isEmpty());
            assertTrue(panel().isBlank());
        }
        assertTrue(game.alerts().isEmpty());
    }

    @Test void strayOrWarpEndsTheWait() {
        settings.set(PANEL, true);
        factory(pane);
        String meal = HoppityEggPatterns.FOUND.examples().getFirst();
        chat(meal);
        assertTrue(panel().contains("Next stray within"));
        factory(normal);
        assertTrue(values.get(WAIT).isEmpty());
        show(null);
        factory(pane);
        assertTrue(values.get(WAIT).isEmpty());
        chat(meal);
        game.warp("mini2A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        factory(pane);
        assertTrue(values.get(WAIT).isEmpty());
        settings.set(STRAY_WAIT, false);
        chat(meal);
        assertTrue(values.get(WAIT).isEmpty());
    }

    private SlotDecoration mark(int slot) {
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu).orElseThrow();
    }

    @Test
    void oneSoundPerAppearanceAndSessionReset() {
        game.kernel().settings().set(PANEL, true);
        var seen = listen("stray_seen");
        var catches = listen("stray_caught");
        factory(pane);
        assertTrue(panel().isBlank());
        for (int i = 0; i < 3; i++) factory(normal, total);
        assertEquals(List.of("sound PING"), game.alerts());
        assertEquals(1, seen.size());
        assertTrue(mark(2).highlight().isPresent());
        factory(caught, total);
        factory(caught, total);
        assertEquals(1, catches.size());
        assertEquals(283574L, catches.getFirst().get("chocolate"));
        assertEquals(2836, values.get(SECONDS).orElseThrow());
        assertEquals("Mandy", values.get(LAST).orElseThrow());
        String text = panel();
        assertTrue(text.contains("From strays") && !text.contains("Hitman") && !text.contains("Golden"), text);
        factory(head(3, "Golden Rabbit - Stampede"));
        assertEquals(List.of("sound PING", "sound RARE"), game.alerts());
        factory(head(3, "Golden Rabbit CAUGHT!", RabbitPatterns.STRAY_HOARD.examples().getFirst()));
        assertEquals(1, values.get(GOLDEN).orElseThrow());
        assertTrue(panel().contains("stampede"));
        game.services().trackers().tracker(Id.of("items.hoppity_rabbits")).resetSession();
        advance(1);
        assertEquals(0, values.get(STRAYS).orElseThrow());
        assertEquals(2, values.get(TOTAL).orElseThrow());
        assertTrue(values.get(LAST).isEmpty());
    }

    @Test
    void settingsRefreshAnOpenMenu() {
        factory(normal, timer());
        assertTrue(mark(2).highlight().isPresent());
        assertEquals(SlotDecoration.text("5/15", SlotText.WHITE), mark(51));
        settings.set(HIGHLIGHT, false);
        settings.set(SLOT_TEXT, false);
        settings.set(PANEL, false);
        for (var item : menu.items()) {
            assertTrue(game.services().slotOverlays().menuSlotDecoration(item, menu).isEmpty());
        }
        assertTrue(panel().isBlank());
    }

    @Test
    void silentChoicesAndShopDisabled() {
        enable("chocolate_shop", false);
        settings.set(STRAY_ALERT, "golden");
        factory(normal);
        factory(caught, total);
        assertEquals(2836, values.get(SECONDS).orElseThrow());
        assertEquals(800, values.get(ALL_TIME).orElseThrow());
        settings.set(GOLDEN_SOUND, "none");
        factory(head(2, "Golden Rabbit - Stampede"));
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void onlyObservedEscapes() {
        profile(1);
        var escapes = listen("stray_escaped");
        factory(normal);
        show(null);
        factory(pane);
        factory(normal);
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "dynamic", null));
        factory(pane);
        factory(normal);
        profile(2);
        factory(pane);
        advance(3);
        assertTrue(escapes.isEmpty());
        factory(normal);
        factory(pane);
        advance(1);
        assertEquals(1, escapes.size());
        assertEquals(1, values.get(ESCAPED).orElseThrow());
        assertTrue(lines.isEmpty());
    }

    private MenuItem timer() {
        return head(51, "Rabbit Hitman", "Available eggs: 5", "Purchased slots: 15/28",
                "Slot cooldown: 2s", "All slots in: 2s");
    }

    @Test
    void aFactoryOpenedBeforeTheProfileIdKeepsTheSlotCosts() {
        String id = "00000000-0000-0000-0000-000000000001";
        game.warp("mini1A", "hub", "Apple", id);
        show("Rabbit Hitman", head(4, "Rabbit Hitman", "Available eggs: 14", "Purchased slots: 15/28"),
                head(12, "Slot", "Cost 20,000,000 Coins"), head(13, "Slot", "Cost", "10,000,000 Coins"));
        assertEquals(30000000, values.get(COST).orElseThrow());
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "hub", null));
        factory(head(30, "Rabbit Hitman", "Available eggs: 11", "Purchased slots: 15/28"));
        profile(1);
        assertEquals(11, values.get(EGGS).orElseThrow());
        assertEquals(30000000, values.get(COST).orElseThrow());
    }

    @Test
    void recordingAndClaimBurst() {
        game.kernel().settings().set(PANEL, true);
        var claims = listen("hitman_claimed");
        factory(new MenuItem(51, "minecraft:bow", Optional.empty(), 1, "Rabbit Hitman",
                List.of("Available eggs: 15", "Purchased slots: 15/28")),
                head(13, "55,517,206,796 Chocolate", "31,737.78 per second", "All-time Chocolate: 379,343,228,937"));
        assertEquals(SlotDecoration.text("15/15", SlotText.GOLD), mark(51));
        assertEquals(379343228937L, values.get(ALL_TIME).orElseThrow());
        assertEquals(15, values.get(EGGS).orElseThrow());
        assertEquals(15, values.get(SLOTS).orElseThrow());
        assertEquals(28, values.get(MAX).orElseThrow());
        assertEquals(0, values.get(OPEN).orElseThrow());
        show("Rabbit Hitman", head(4, "Rabbit Hitman", "Available eggs: 14"),
                head(12, "Slot", "Cost 20,000,000 Coins"), head(13, "Slot", "Cost", "10,000,000 Coins"));
        assertTrue(panel().contains("Next slot"));
        assertEquals(10000000, values.get(NEXT_COST).orElseThrow());
        assertEquals(30000000, values.get(COST).orElseThrow());
        for (int i = 0; i < 3; i++) chat(RabbitPatterns.HITMAN_EGG.examples().getFirst());
        assertEquals(11, values.get(EGGS).orElseThrow());
        advance(2);
        assertEquals(List.of(Map.of("count", 3L)), claims);
        factory(head(30, "Rabbit Hitman", "Available eggs: 11", "Purchased slots: 28/28"));
        assertEquals(SlotDecoration.text("11", SlotText.WHITE), mark(30));
        assertTrue(values.get(COST).isEmpty());
    }

    @Test
    void theHitmanAttributeShortensTheWaitForASlot() {
        var attributes = values.publish(ATTR);
        for (boolean enabled : List.of(false, true)) {
            attributes.set(new AttributeLevels(Map.of("SHARD_RABBIT_MAFIOSO",
                    new AttributeLevels.Level("Hitman Cooldown", 10, 0, 0, enabled)), true, 0));
            factory(head(30, "Rabbit Hitman", "Available eggs: 11", "Purchased slots: 28/28"));
            chat(RabbitPatterns.HITMAN_EGG.examples().getFirst());
            assertEquals(enabled ? 900 : 1200, values.get(ALL_SLOTS).orElseThrow());
            assertEquals(17, values.get(OPEN).orElseThrow());
        }
        attributes.close();
    }

    @Test
    void eggsReadBeforeAHuntNobodyFollowedAreTheLeast() {
        factory(timer());
        show(null);
        assertFalse(RabbitCards.hud(values).toString().contains("at least"));
        now = SkyblockEvent.HOPPITYS_HUNT.current(now).end().plusSeconds(60);
        advance(1);
        assertTrue(RabbitCards.hud(values).toString().contains("at least 5 eggs to claim"), RabbitCards.hud(values).toString());
    }

    @Test
    void readyOnlyOnLiveTransition() {
        var ready = listen("hitman_ready");
        factory(timer());
        show(null);
        advance(1);
        assertEquals(1, values.get(ALL_SLOTS).orElseThrow());
        advance(1);
        advance(1);
        assertEquals(List.of("Hitman · 5 eggs to claim · /cf"), lines);
        assertEquals(1, ready.size());
        assertTrue(values.get(ALL_SLOTS).isEmpty());
        settings.set(HITMAN_LINE, false);
        factory(timer());
        advance(2);
        assertEquals(2, ready.size());
        assertEquals(1, lines.size());
    }

    @Test
    void noCatchUpAfterSwitchOrActivation() {
        profile(1);
        show("Chocolate Factory Milestones", goal);
        factory(timer(), total);
        show(null);
        enable("hoppity_rabbits", false);
        assertTrue(values.get(EGGS).isEmpty());
        advance(3);
        enable("hoppity_rabbits", true);
        advance(1);
        assertEquals(5, values.get(EGGS).orElseThrow());
        factory(timer(), total);
        now = now.plusSeconds(3);
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "dynamic", null));
        advance(1);
        assertTrue(lines.isEmpty(), lines.toString());
        profile(2);
        assertTrue(values.get(ALL_TIME).isEmpty());
        assertTrue(values.get(EGGS).isEmpty());
        profile(1);
        assertEquals(5, values.get(EGGS).orElseThrow());
        assertTrue(values.get(ALL_TIME).isPresent());
        assertTrue(lines.isEmpty());
    }

    @Test
    void noLineInMenuOrOutsideHunt() {
        factory(timer());
        show("Rabbit Hitman", head(4, "Rabbit Hitman", "Available eggs: 5"));
        advance(3);
        show(null);
        now = SkyblockEvent.HOPPITYS_HUNT.current(now).end();
        factory(timer());
        advance(3);
        assertTrue(lines.isEmpty());
    }

    @Test
    void milestoneCrossingAndClaimableMenu() {
        var ready = listen("chocolate_milestone_ready");
        show("Chocolate Factory Milestones", goal);
        factory(total);
        show(null);
        assertEquals(2, values.get(ETA).orElseThrow());
        advance(2);
        advance(1);
        assertEquals(List.of("Chocolate milestone ready · /cf"), lines);
        show("Chocolate Factory Milestones", head(10, goal.name(), goal.lore().getFirst(), "Click to claim!"));
        assertTrue(mark(10).highlight().isPresent());
        assertEquals(1, values.get(CLAIMABLE).orElseThrow());
        assertEquals(1, ready.size());
        var shop = head(11, "2nd Chocolate Milestone", "Spend 2M Chocolate in the Chocolate", "Click to claim!");
        show("Chocolate Shop Milestones", shop);
        show("Chocolate Shop Milestones", shop);
        assertEquals(2, ready.size());
        assertEquals("shop", ready.getLast().get("kind"));
        assertEquals(2, values.get(CLAIMABLE).orElseThrow());
    }

    @Test
    void staleEstimateNeverAlerts() {
        settings.set(ChocolateShop.ESTIMATE_MINUTES, 1L);
        show("Chocolate Factory Milestones", goal);
        factory(total);
        show(null);
        advance(61);
        assertTrue(lines.isEmpty());
        assertEquals(6800, values.get(ALL_TIME).orElseThrow());
    }
}
