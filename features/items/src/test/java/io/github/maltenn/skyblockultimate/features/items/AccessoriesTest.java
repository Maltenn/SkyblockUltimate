package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.AccessoryBag.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.ServerChanged;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import org.junit.jupiter.api.io.TempDir;

class AccessoriesTest {
    @TempDir Path folder;

    private void open(ReplayHarness game, int n, String name) {
        var menu = new Menu("accessory_bag", "(" + n + "/2) Accessory Bag", Optional.of(n + "/2"), 54,
                List.of(AccessoryBagReadTest.dye(10, name),
                        AccessoryBagReadTest.dye(47, "Need more room?", "Current Accessory Bag Slots: 1/3")));
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(new MenuContents(Optional.of(menu), List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
    }

    @Test void pagesBudgetAndCrossing() {
        var game = ReplayHarness.withServices(folder, InstantSource.system(),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.kernel().services().register(ItemUpgrades.class, AccessoryAdviceTest.ITEMS);
        game.prices().name("A", "First").name("B", "Second").lowestBin("A", 600).lowestBin("B", 900);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Purse: 2,000"))));
        var values = game.session().values();
        var alerts = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("accessory.cheap_mp"), alerts::add);
        game.kernel().settings().set(Accessories.ALERT, 100L);
        var missing = ValueKey.of("accessory.missing", Long.class);
        assertTrue(values.get(missing).isEmpty());
        open(game, 1, "First");
        assertTrue(values.get(missing).isEmpty());
        assertEquals(1L, values.get(ValueKey.of("accessory.pages_unread", Long.class)).orElseThrow());
        open(game, 2, "Second");
        assertEquals(2L, values.get(missing).orElseThrow());
        assertEquals(2L, values.get(ValueKey.of("accessory.free_slots", Long.class)).orElseThrow());
        assertEquals("First", values.get(ValueKey.of("accessory.best", String.class)).orElseThrow());
        assertEquals(3L, values.get(ValueKey.of("accessory.best_mp", Long.class)).orElseThrow());
        assertEquals(600., values.get(ValueKey.of("accessory.best_cost", Double.class)).orElseThrow());
        assertEquals(200., values.get(ValueKey.of("accessory.best_coins_per_mp", Double.class)).orElseThrow());
        assertEquals(6L, values.get(ValueKey.of("accessory.plan_mp", Long.class)).orElseThrow());
        assertEquals(1500., values.get(ValueKey.of("accessory.plan_cost", Double.class)).orElseThrow());
        assertTrue(alerts.isEmpty());
        var first = new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false);
        game.accept(first);
        assertEquals(2L, values.get(missing).orElseThrow());
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000002"), false));
        assertTrue(values.get(missing).isEmpty());
        assertTrue(values.get(ValueKey.of("accessory.best", String.class)).isEmpty());
        game.accept(first);
        assertEquals(2L, values.get(missing).orElseThrow());
        for (int price : List.of(300, 600, 200)) {
            game.prices().lowestBin("A", price);
            game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        }
        assertEquals(1, alerts.size());
        game.kernel().events().post(new ServerChanged());
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertEquals(1, alerts.size());
        assertEquals(List.of(), game.errors());
    }

    private ReplayHarness bag(InstantSource clock) {
        var game = ReplayHarness.withServices(folder, clock, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.kernel().services().register(ItemUpgrades.class, AccessoryAdviceTest.ITEMS);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        return game;
    }

    /** The parts under the pointer, from the top of the card down. */
    private List<PanelPart> show(ReplayHarness game, MenuContents contents) {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        var size = panels.update(contents, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(150, 200);
        panels.drawList().replay(canvas);
        drawn = canvas.toString();
        var found = new LinkedHashSet<PanelPart>();
        for (float y = 0; y < size.height(); y++) panels.partAt(size.width() / 2, y).ifPresent(found::add);
        return List.copyOf(found);
    }

    private String drawn = "";

    @Test void rowsSearchTheMarketAndTheSwitchFilters() {
        var game = bag(InstantSource.system());
        var ring = AccessoryBagReadTest.stack(AccessoryAdviceTest.TAL, Rarity.COMMON, false);
        game.prices().name("A", "First").name("B", "Second").lowestBin("A", 600).bazaar("B", 900, 800)
                .bazaar(AccessoryAdvice.RECOMBOBULATOR, 10_000, 9_000).name(AccessoryAdvice.RECOMBOBULATOR, "Recombobulator 3000");
        var menu = new Menu("accessory_bag", "Accessory Bag", Optional.empty(), 54, List.of(
                AccessoryBagReadTest.dye(10, "First"), AccessoryBagReadTest.dye(11, "Second"),
                new MenuItem(12, "minecraft:paper", Optional.of(ring.id()), 1, ring.name(), ring.lore())));
        var contents = new MenuContents(Optional.of(menu), List.of(ring));
        var parts = show(game, contents);
        assertTrue(drawn.contains("Upgrades"), drawn);
        var clicks = parts.stream().flatMap(p -> p.click().stream()).map(MenuButtons.MenuButton::command).toList();
        assertEquals(List.of("ahs First", "bz Second", "bz Recombobulator 3000"), clicks);
        assertEquals(List.of(10), parts.stream().filter(p -> p.click().isPresent()).findFirst().orElseThrow().slots());
        parts.getFirst().local().orElseThrow().run();
        assertEquals("new", game.kernel().settings().get(Accessories.SHOW));
        assertEquals(2, show(game, contents).stream().filter(p -> p.click().isPresent()).count());
        parts.getFirst().local().orElseThrow().run();
        assertEquals(List.of("bz Recombobulator 3000"), show(game, contents).stream().flatMap(p -> p.click().stream())
                .map(MenuButtons.MenuButton::command).toList());
        parts.getFirst().local().orElseThrow().run();
        game.kernel().settings().set(Accessories.CLICK, "wiki");
        assertTrue(show(game, contents).stream().allMatch(p -> p.click().isEmpty()));
        assertEquals(List.of(), game.errors());
    }

    @Test void longListsTurnTheirPages() {
        var game = bag(InstantSource.system());
        var items = new ArrayList<MenuItem>();
        for (int i = 0; i < 8; i++) {
            game.prices().name("A" + i, "Item " + i).lowestBin("A" + i, 100 * (i + 1));
            items.add(AccessoryBagReadTest.dye(10 + i, "Item " + i));
        }
        var contents = new MenuContents(Optional.of(new Menu("accessory_bag", "Accessory Bag", Optional.empty(), 54, items)), List.of());
        game.kernel().settings().set(Accessories.ROWS, 6L);
        var parts = show(game, contents);
        assertTrue(drawn.contains("1–6 of 8 · more"), drawn);
        parts.get(parts.size() - 2).local().orElseThrow().run();
        parts = show(game, contents);
        assertTrue(drawn.contains("7–8 of 8") && drawn.contains("Item 7") && !drawn.contains("Item 0"), drawn);
        parts.get(parts.size() - 2).local().orElseThrow().run();
        show(game, contents);
        assertTrue(drawn.contains("Item 0"), drawn);
        assertTrue(drawn.contains("What to get next"), drawn);
        // No game window here, so the page cannot open, and says so.
        assertEquals("Can't open it right now", game.services().modCommands().run("ap").text());
        assertEquals(List.of(), game.errors());
    }

    @Test void enrichmentsAreCountedAndRemembered() {
        var game = bag(InstantSource.system());
        var bare = AccessoryBagReadTest.stack("BARE", Rarity.LEGENDARY, false);
        var low = AccessoryBagReadTest.stack("LOW", Rarity.EPIC, false);
        var done = io.github.maltenn.skyblockultimate.domain.item.ItemReader.read(
                Map.of("id", "DONE", "talisman_enrichment", "magic_find"), "Done", List.of(), 1).orElseThrow();
        assertTrue(AccessoryBag.read(menu(bare, low), new MenuContents(Optional.empty(), List.of(bare, low)), game.prices())
                .owned().getFirst().plain());
        assertFalse(AccessoryBag.read(menu(low), new MenuContents(Optional.empty(), List.of(low)), game.prices())
                .owned().getFirst().plain());
        // Recorded: the line itself, on an accessory whose old attribute may be missing.
        var lined = io.github.maltenn.skyblockultimate.domain.item.ItemReader.read(Map.of("id", "HASTE_ARTIFACT"),
                "\uE068 Haste Artifact", List.of("Skilled Game Stage", "", "Accessory Power: +16", "",
                        "This has been \uE068 Enriched and will", "grant an additional Tuning Point.", "",
                        "a LEGENDARY ACCESSORY a"), 1).orElseThrow();
        assertEquals(Rarity.LEGENDARY, lined.rarity().orElseThrow());
        assertFalse(AccessoryBag.read(menu(lined), new MenuContents(Optional.empty(), List.of(lined)), game.prices())
                .owned().getFirst().plain());
        assertFalse(AccessoryBag.read(menu(done), new MenuContents(Optional.empty(), List.of(done)), game.prices())
                .owned().getFirst().plain());
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        show(game, new MenuContents(Optional.of(menu(bare, low)), List.of(bare, low)));
        var count = ValueKey.of("accessory.not_enriched", Long.class);
        assertEquals(1, game.session().values().get(count).orElseThrow());
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000002"), false));
        assertTrue(game.session().values().get(count).isEmpty());
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000001"), false));
        assertEquals(1, game.session().values().get(count).orElseThrow(), "kept with the page");
    }

    private static Menu menu(SkyblockItem... items) {
        var slots = new ArrayList<MenuItem>();
        for (var item : items) {
            slots.add(new MenuItem(10 + slots.size(), "minecraft:paper", Optional.of(item.id()), 1, item.name(), item.lore()));
        }
        return new Menu("accessory_bag", "Accessory Bag", Optional.empty(), 54, slots);
    }

    private static <T> Optional<T> value(ReplayHarness game, String key, Class<T> type) {
        return game.session().values().get(ValueKey.of("accessory." + key, type));
    }

    private ReplayHarness play(InstantSource clock) {
        var game = ReplayHarness.withServices(folder, clock, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.kernel().services().register(ItemUpgrades.class, AccessoryAdviceTest.ITEMS);
        game.prices().name("A", "First").name("B", "Second").lowestBin("A", 600).lowestBin("B", 900);
        game.warp("mini1", "hub", "Apple", APPLE);
        return game;
    }

    private static final String APPLE = "00000000-0000-0000-0000-000000000001";

    @Test void theBagIsRememberedThroughAWarp() {
        var game = play(InstantSource.system());
        open(game, 1, "First");
        game.warp("mini2", "garden", "Apple", APPLE);
        assertEquals("First", value(game, "best", String.class).orElseThrow());
        assertEquals(1L, value(game, "pages_unread", Long.class).orElseThrow());
        assertTrue(value(game, "missing", Long.class).isEmpty(), "half a bag does not say how many are missing");
        open(game, 2, "Second");
        assertEquals(2L, value(game, "missing", Long.class).orElseThrow());
        assertTrue(value(game, "pages_unread", Long.class).isEmpty());
        assertEquals(List.of(), game.errors());
    }

    @Test void theBudgetReplacesThePurse() {
        var game = play(InstantSource.system());
        open(game, 1, "First");
        open(game, 2, "Second");
        assertTrue(value(game, "plan_mp", Long.class).isEmpty(), "no purse on the sidebar yet");
        game.kernel().settings().set(Accessories.BUDGET, 700L);
        assertEquals(3L, value(game, "plan_mp", Long.class).orElseThrow());
        assertEquals(600., value(game, "plan_cost", Double.class).orElseThrow());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Purse: 2,000"))));
        assertEquals(3L, value(game, "plan_mp", Long.class).orElseThrow());
        game.kernel().settings().set(Accessories.BUDGET, 0L);
        assertEquals(6L, value(game, "plan_mp", Long.class).orElseThrow());
        assertEquals(List.of(), game.errors());
    }

    @Test void aCheapUpgradeIsAnnouncedOnceAnHour() {
        var now = new java.util.concurrent.atomic.AtomicReference<>(java.time.Instant.ofEpochSecond(100_000));
        var game = play(now::get);
        var alerts = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("accessory.cheap_mp"), alerts::add);
        game.kernel().settings().set(Accessories.ALERT, 100L);
        open(game, 1, "First");
        price(game, 300);
        assertEquals(List.of("First"), alerts.stream().map(a -> a.get("name")).toList());
        // A price that jumps around the limit, also after a warp.
        price(game, 600);
        price(game, 300);
        game.warp("mini2", "garden", "Apple", APPLE);
        price(game, 600);
        price(game, 300);
        assertEquals(1, alerts.size());
        now.set(now.get().plusSeconds(3600));
        price(game, 600);
        price(game, 300);
        assertEquals(2, alerts.size());
        assertEquals(List.of(), game.errors());
    }

    private static void price(ReplayHarness game, double coins) {
        game.prices().lowestBin("A", coins);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
    }

    @Test void anEmptyBagSaysNothing() {
        var game = play(InstantSource.system());
        var menu = new Menu("accessory_bag", "Accessory Bag", Optional.empty(), 54, List.of());
        var panels = game.services().menuPanels();
        panels.update(new MenuContents(Optional.of(menu), List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        assertTrue(value(game, "missing", Long.class).isEmpty());
        assertTrue(value(game, "best", String.class).isEmpty());
        assertEquals(List.of(), game.errors());
    }
}
