package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.MenuFocusRulesTest.item;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class MenuFocusTest {
    private final SkyblockItem bound = item("HYPERION", "SWORD", "* Soulbound *");
    private final SkyblockItem sword = item("HYPERION", "SWORD");
    private final TooltipLine auction = new TooltipLine("Soulbound: can't be auctioned", TooltipLine.GRAY);
    private final TooltipLine bazaar = new TooltipLine("Not sold at the Bazaar", TooltipLine.GRAY);
    private ReplayHarness game;
    private Settings settings;
    private int lookups;
    private boolean product;
    private long version;
    @TempDir Path folder;

    private void start(boolean loaded) {
        var descriptor = new GeneratedModule().modules().stream().flatMap(m -> m.features().stream())
                .filter(f -> f.id().equals(Id.of("items.menu_focus"))).findFirst().orElseThrow();
        assertEquals(14, descriptor.settings().get().size());
        // FixedPrices always has an empty bazaarUpdated(), even after adding products.
        var market = new MenuFocusRules.PriceFacts() {
            @Override public boolean loaded() { return true; }
            @Override public long version() { return version; }
            @Override public boolean product(String id) {
                lookups++;
                return product;
            }
        };
        var feature = loaded ? new FeatureDescriptor(descriptor.id(), descriptor.scope(), descriptor.rating(),
                descriptor.enabledByDefault(), () -> new MenuFocus(market), descriptor.settings()) : descriptor;
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(Id.of("items"), Set.of(), List.of(feature)));
        settings = game.kernel().settings();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("hub");
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
    }

    private Menu open(String title) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of()));
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private OptionalInt tint(SkyblockItem item, Menu menu) {
        return game.services().slotOverlays().playerSlotTint(35, item, menu);
    }

    private List<TooltipLine> lines(SkyblockItem item) {
        return game.services().tooltips().lines(item);
    }

    @AfterEach
    void noErrors() {
        assertEquals(List.of(), game.errors());
    }

    @Test
    void onlyDimmedPlayerSnapshotsGetReasonsAndMarksCompose() {
        start(false);
        var menu = open("Auction House");
        var overlays = game.services().slotOverlays();
        var mark = Optional.of(SlotDecoration.highlight(0x40808080));
        overlays.addPlayerSlots(Id.of("mark"), (slot, stack, surface) -> mark);
        assertTrue(lines(bound).isEmpty());
        assertEquals(0x8C000000, tint(bound, menu).orElseThrow());
        assertEquals(mark, overlays.playerSlotDecoration(35, Optional.of(bound), SlotSurface.INVENTORY));
        assertEquals(List.of(auction), lines(bound));
        assertTrue(lines(item("HYPERION", "SWORD", "* Soulbound *")).isEmpty());
        settings.set(MenuFocus.STRENGTH, 20L);
        assertTrue(lines(bound).isEmpty());
        assertEquals(0x33000000, tint(bound, menu).orElseThrow());
        settings.set(MenuFocus.REASON, false);
        assertTrue(tint(bound, menu).isPresent());
        assertTrue(lines(bound).isEmpty());
        settings.set(MenuFocus.REASON, true);
        assertTrue(tint(bound, menu).isPresent());
        assertTrue(tint(sword, menu).isEmpty());
        assertTrue(lines(bound).isEmpty());
        assertTrue(tint(bound, menu).isPresent());
        game.accept(new Facts.MenuClosed(1));
        assertTrue(lines(bound).isEmpty());
        assertTrue(tint(bound, menu).isEmpty());
        assertTrue(tint(bound, open("Farming ➜ Wheat")).isEmpty());
    }

    @Test
    void switchAndWarpForgetReasonsAndPricesInvalidateCachedVerdicts() {
        start(true);
        assertTrue(tint(bound, open("Auction House")).isPresent());
        assertEquals(List.of(auction), lines(bound));
        var menu = open("Bazaar ➜ Farming");
        assertTrue(lines(bound).isEmpty());
        assertTrue(tint(bound, menu).isPresent());
        assertEquals(List.of(bazaar), lines(bound));
        assertTrue(tint(bound, menu).isPresent());
        assertEquals(1, lookups);
        location("dynamic");
        assertTrue(lines(bound).isEmpty());
        assertTrue(tint(bound, menu).isPresent());
        assertEquals(2, lookups);
        location("hub");
        assertTrue(lines(bound).isEmpty());
        assertTrue(tint(bound, menu).isPresent());
        assertEquals(3, lookups);
        product = true;
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertTrue(lines(bound).isEmpty());
        assertTrue(tint(bound, menu).isEmpty());
        assertTrue(tint(bound, menu).isEmpty());
        assertEquals(4, lookups);
    }

    /** A repaint of the same menu keeps the verdicts but not the drawn list; the item list loads without an event. */
    @Test
    void repaintsReuseVerdictsUntilTheItemListOrTheMenuChanges() {
        start(true);
        assertTrue(tint(bound, open("Bazaar ➜ Farming")).isPresent());
        assertEquals(1, lookups);
        for (int i = 1; i <= 5; i++) {
            game.accept(new Facts.MenuContents(1, List.of(new io.github.maltenn.skyblockultimate.domain.fact.SlotItem(
                    5, "paper", null, i, GameText.of("Wheat"), List.of()))));
            assertTrue(lines(bound).isEmpty());
            assertTrue(tint(bound, game.kernel().services().get(SkyblockState.class).menu().orElseThrow()).isPresent());
            assertEquals(List.of(bazaar), lines(bound));
        }
        assertEquals(1, lookups);
        product = true;
        version++;
        assertTrue(tint(bound, open("Bazaar ➜ Mining")).isEmpty());
        assertEquals(2, lookups);
        assertTrue(tint(bound, open("Auction House")).isPresent());
        assertEquals(List.of(auction), lines(bound));
        assertTrue(tint(bound, open("Bazaar ➜ Mining")).isEmpty());
        assertEquals(3, lookups);
    }

    @Test
    void movingToAnEarlierSlotKeepsTheReason() {
        start(false);
        var menu = open("Auction House");
        assertTrue(tint(bound, menu).isPresent());
        assertTrue(game.services().slotOverlays().playerSlotTint(0, bound, menu).isPresent());
        assertTrue(tint(sword, menu).isEmpty());
        assertEquals(List.of(auction), lines(bound));
        assertTrue(game.services().slotOverlays().playerSlotTint(0, sword, menu).isEmpty());
        assertTrue(lines(bound).isEmpty());
    }

    @Test
    void disablingReleasesBothProvidersAndReactivationStartsFresh() {
        start(false);
        var menu = open("Co-op Auction House");
        assertTrue(tint(bound, menu).isPresent());
        var enabled = Setting.toggle("items.menu_focus.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertFalse(game.services().slotOverlays().hasPlayerSlotTints());
        assertTrue(lines(bound).isEmpty());
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertTrue(lines(bound).isEmpty());
        assertTrue(tint(bound, menu).isPresent());
        assertEquals(List.of(auction), lines(bound));
    }

    @Test
    void eachGroupCanBeDisabledInPlace() {
        start(false);
        var star = item("SKYBLOCK_MENU", "");
        Map<String, Setting<Boolean>> groups = Map.of("Auction House", MenuFocus.AUCTION,
                "Bazaar ➜ Farming", MenuFocus.BAZAAR, "Trading with Player", MenuFocus.TRADE,
                "Accessory Bag (2/3)", MenuFocus.ACCESSORY_BAG, "Sack of Sacks", MenuFocus.SACK_OF_SACKS,
                "Salvage Items", MenuFocus.SALVAGE, "Ender Chest (2/9)", MenuFocus.STORAGE,
                "Potion Bag", MenuFocus.BAGS, "Stats & Equipment", MenuFocus.EQUIPMENT,
                "Attribute Fusion", MenuFocus.STATIONS);
        groups.forEach((title, toggle) -> {
            var menu = open(title);
            assertTrue(tint(star, menu).isPresent(), title);
            settings.set(toggle, false);
            assertTrue(lines(star).isEmpty());
            assertTrue(tint(star, menu).isEmpty());
            settings.set(toggle, true);
            assertTrue(tint(star, menu).isPresent());
        });
        assertTrue(tint(star, open("Anvil")).isEmpty());
        assertTrue(tint(star, open("Large Mining Sack")).isEmpty());
    }

    @Test
    void refusedItemsFollowTheirMenusSwitch() {
        start(false);
        Map<String, Setting<Boolean>> menus = Map.of("Ender Chest (2/9)", MenuFocus.STORAGE,
                "Trading with Player", MenuFocus.TRADE, "Create Auction", MenuFocus.AUCTION, "Salvage Items", MenuFocus.SALVAGE);
        Map<String, String> refused = Map.of("Ender Chest (2/9)", "BUILDERS_WAND", "Trading with Player", "CAT_TALISMAN",
                "Create Auction", "INFINIDIRT_WAND", "Salvage Items", "SKYBLOCK_MENU");
        menus.forEach((title, toggle) -> {
            var item = item(refused.get(title), "");
            var menu = open(title);
            assertTrue(tint(item, menu).isPresent(), title);
            settings.set(toggle, false);
            assertTrue(tint(item, menu).isEmpty(), title);
            assertTrue(lines(item).isEmpty(), title);
        });
    }

    @Test
    void shopsAndChestsNeedTheirContentsOrIsland() {
        start(false);
        var donated = new SkyblockItem("X", Optional.empty(), "X", List.of(), 1, Optional.empty(), "SWORD", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(),
                Map.of("donated_museum", 1));
        assertTrue(tint(donated, open("Weaponsmith")).isEmpty());
        game.accept(new Facts.MenuContents(1, List.of(new io.github.maltenn.skyblockultimate.domain.fact.SlotItem(49,
                "minecraft:hopper", null, 1, GameText.of("Sell Item"), List.of(GameText.of("them to this Shop!"))))));
        var shop = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        assertTrue(tint(donated, shop).isPresent());
        settings.set(MenuFocus.NPC_SHOP, false);
        assertTrue(tint(donated, shop).isEmpty());

        assertTrue(tint(bound, open("Large Chest")).isEmpty());
        location("dynamic");
        assertTrue(tint(bound, open("Large Chest")).isPresent());
        assertTrue(tint(item("X", "SWORD", "* Co-op Soulbound *"), open("Large Chest")).isEmpty());
    }

    /** Swaps like the real one: the features keep the service, its answers change. */
    private ItemUpgrades list;

    private void startWithList() {
        start(false);
        game.kernel().services().register(ItemUpgrades.class, new ItemUpgrades() {
            @Override public List<List<UpgradeCost>> starCosts(String id) { return List.of(); }
            @Override public Optional<Prestige> prestige(String id) { return Optional.empty(); }
            @Override public Optional<String> previousTier(String id) { return Optional.empty(); }
            @Override public boolean salvageable(String id) { return list != null && list.salvageable(id); }
            @Override public Optional<Boolean> auctionable(String id) {
                return list == null ? Optional.empty() : list.auctionable(id);
            }
        });
        var enabled = Setting.toggle("items.menu_focus.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        settings.set(enabled, true);
        game.kernel().features().refresh();
    }

    @Test
    void theItemListArrivesAndChangesWhileTheMenuIsOpen() {
        startWithList();
        var crystal = item("AMBER_CRYSTAL", "");
        var pump = item("PRISMAPUMP", "");
        var refused = List.of(new TooltipLine("Can't be auctioned", TooltipLine.GRAY));
        var slots = game.services().slotOverlays();
        var menu = open("Create Auction");
        // Still loading: only the bundled list answers.
        assertTrue(slots.playerSlotTint(0, crystal, menu).isEmpty());
        assertTrue(slots.playerSlotTint(1, pump, menu).isPresent());
        list = MenuFocusRulesTest.list();
        game.prices().name("AMBER_CRYSTAL", "Amber Crystal");
        assertTrue(slots.playerSlotTint(0, crystal, menu).isPresent());
        assertTrue(slots.playerSlotTint(1, pump, menu).isEmpty());
        assertEquals(refused, lines(crystal));
        assertTrue(lines(pump).isEmpty());
        // Tomorrow's list no longer says so.
        list = null;
        game.prices().name("AMBER_CRYSTAL", "Amber Crystal");
        assertTrue(slots.playerSlotTint(0, crystal, menu).isEmpty());
        assertTrue(slots.playerSlotTint(1, pump, menu).isPresent());
        assertTrue(lines(crystal).isEmpty());
        assertEquals(refused, lines(pump));
    }

    @Test
    void aWarpKeepsAskingTheList() {
        startWithList();
        list = MenuFocusRulesTest.list();
        var crystal = item("AMBER_CRYSTAL", "");
        assertTrue(tint(crystal, open("Auction House")).isPresent());
        game.warp("mini2B", "crimson_isle", "Apple", "00000000-0000-0000-0000-000000000001");
        assertTrue(lines(crystal).isEmpty());
        assertTrue(tint(crystal, open("Auction House")).isPresent());
        assertTrue(tint(item("ENCHANTED_BOOK", ""), open("Auction House")).isEmpty());
    }
}
