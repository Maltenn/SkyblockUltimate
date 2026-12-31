package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.Attributes.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.OptionalInt;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.BuyOrders;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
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

class AttributesTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Instant now = Instant.EPOCH;
    private final List<Map<String, Object>> reads = new ArrayList<>();
    private final List<Map<String, Object>> gains = new ArrayList<>();
    private final List<Map<String, Object>> maxes = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(),
                m.dependsOn(), m.features().stream().filter(f -> f.id().equals(Id.of("foraging.hunting_box")) || f.id().equals(Id.of("foraging.attributes"))).toList()));
        game = ReplayHarness.withServices(folder, () -> now, modules.toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.session().values();
        game.services().triggers().listen(Id.of("foraging.attr_read"), reads::add);
        game.services().triggers().listen(Id.of("foraging.attr_levelled"), gains::add);
        game.services().triggers().listen(Id.of("foraging.attr_maxed"), maxes::add);
        game.prices().bazaar("SHARD_MOLTHORN", 20, 10).bazaar("SHARD_STARBORN", 5, 4);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        profile(1);
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void profile(int id) {
        chat("You are playing on profile: " + (id == 1 ? "Apple" : "Pear"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private SlotItem icon(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name),
                List.of(lore).stream().map(GameText::of).toList());
    }

    private void open(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
    }

    private Menu menu() {
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private Optional<SlotDecoration> mark(int slot) {
        return game.services().slotOverlays().menuSlotDecoration(menu().item(slot).orElseThrow(), menu());
    }

    private String draw(int slot, boolean shift) {
        var panels = game.services().menuPanels();
        var layout = new ElementLayout(new FixedWidthMeasurer());
        var canvas = new TextCanvas(120, 80);
        if (slot < 0) {
            panels.update(new MenuContents(Optional.of(menu()), List.of()), Themes.MODERN, layout);
            panels.drawList().replay(canvas);
        } else {
            panels.hover(menu(), menu().item(slot).orElseThrow(), shift, Themes.MODERN, layout);
            panels.hoverDrawList().replay(canvas);
        }
        return canvas.toString();
    }

    private void box() {
        open("Hunting Box", icon(7, "Molthorn Shard", "Almighty Echo V (Global)", "Owned: 3 Shards"));
    }

    private void page(int level) {
        open("Attribute Menu", icon(9, "Almighty Echo " + AttributeEntry.ROMAN.get(level), "Global",
                "Source: Molthorn Shard (L42)", "Enabled: Yes", "Attribute Level: " + level,
                "Syphon 2 shards to level up!"), icon(12, "Echo of Elemental III", "Combat",
                "Source: Starborn Shard (L44)", "Attribute Level: 3", "Syphon 2 shards to level up!"),
                icon(13, "Nature Elemental X", "Global", "Source: Grove Shard (C1)", "Attribute Level: 10 (MAX!)"));
    }

    private String panel() { return draw(-1, false); }

    @Test void recordedProfileAndStock() {
        box();
        for (int tick : AttributeReadTest.TICKS) AttributeReadTest.replay(game, tick);
        assertEquals(10, values.get(TABLE).orElseThrow().byShard().get("SHARD_SPHINX").level());
        assertEquals(317, values.get(FOUND).orElseThrow());
        assertEquals(314, values.get(MAXED).orElseThrow());
        assertEquals(325, values.get(TOTAL).orElseThrow());
        assertEquals(3154, values.get(LEVELS).orElseThrow());
        assertEquals(3250, values.get(LEVELS_MAX).orElseThrow());
        assertEquals(0, values.get(PAGES_UNREAD).orElseThrow());
        assertEquals(12, reads.size());
        assertEquals(true, reads.getLast().get("complete"));
        assertTrue(gains.isEmpty());
        String panel = panel();
        assertTrue(panel.contains("314/325 maxed"), panel);
        assertTrue(panel.contains("No price:"), panel);
        assertFalse(panel.contains("Almighty Echo"));
        assertEquals(1, values.get(READY).orElseThrow());
        assertEquals("Echo of Elemental", values.get(CHEAPEST).orElseThrow());
        assertEquals(10, values.get(CHEAPEST_COST).orElseThrow());
        assertEquals(385, values.get(COST_TO_MAX).orElseThrow());
        assertEquals(9, values.get(UNPRICED).orElseThrow());
        var card = draw(19, false);
        assertTrue(card.contains("Almighty Echo V"), card);
        assertTrue(card.contains("3/2 in box"), card);
        assertTrue(card.contains("17 · 14 to buy"), card);
        assertEquals("5", mark(19).orElseThrow().text().orElseThrow());
        assertTrue(mark(19).orElseThrow().highlight().isPresent());
        assertEquals("10", mark(10).orElseThrow().text().orElseThrow());
        assertEquals("0", mark(11).orElseThrow().text().orElseThrow());
        AttributeReadTest.replay(game, 16981);
        assertTrue(mark(10).isEmpty());
        assertTrue(draw(10, false).contains("Cannot be leveled with shards"));
        AttributeReadTest.replay(game, 17127);
        assertEquals(3, values.get(PAGES_UNREAD).orElseThrow());
        assertTrue(panel().contains("0/3 pages read · clear the menu's filter"), panel());
    }

    @Test void chatAndBoxReset() {
        box();
        page(5);
        chat("Flatten Stats Menu is now enabled!");
        chat("Flatten Stats Menu is now disabled!");
        assertFalse(draw(9, false).contains("Switched off"));
        chat("almighty echo is now disabled!");
        assertTrue(draw(9, false).contains("Switched off"));
        chat("Almighty Echo is now enabled!");
        assertFalse(draw(9, false).contains("Switched off"));
        chat("+2 Almighty Echo Attribute (Level 6) - 3 more to upgrade!");
        assertEquals(1, gains.size());
        assertEquals(5L, gains.getFirst().get("from"));
        assertEquals(0, values.get(READY).orElseThrow());
        assertTrue(draw(9, false).contains("1/3 in box"), draw(9, false));
        now = now.plusSeconds(4);
        chat("and 7 more...");
        assertFalse(values.get(STALE).orElseThrow());
        box();
        assertEquals(1, values.get(READY).orElseThrow());
        chat("+15 Almighty Echo Attribute (Level 10) MAXED");
        assertEquals(1, maxes.size());
        assertEquals(2, gains.size());
        assertEquals(2, values.get(MAXED).orElseThrow());
        now = now.plusSeconds(3);
        chat("and 7 more...");
        assertTrue(values.get(STALE).orElseThrow());
        page(6);
        assertFalse(values.get(STALE).orElseThrow());
        var levels = values.get(LEVELS);
        chat("+1 Unknown Attribute (Level 1) - 2 more to upgrade!");
        assertTrue(values.get(STALE).orElseThrow());
        assertEquals(levels, values.get(LEVELS));
        assertTrue(panel().contains("Open the Attribute Menu"));
    }

    @Test void profilesAndBaseline() {
        open("Oddities ➜ Shards");
        assertFalse(panel().contains("Attributes"));
        page(4);
        profile(2);
        assertTrue(values.get(TABLE).isEmpty());
        assertTrue(values.get(LEVELS).isEmpty());
        assertFalse(panel().contains("Attributes"));
        page(3);
        profile(1);
        assertEquals(17, values.get(LEVELS).orElseThrow());
        page(5);
        game.accept(new Facts.MenuClosed(1));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "foraging_2", null));
        page(6);
        assertTrue(panel().contains("Attributes"), panel());
        assertTrue(gains.isEmpty());
        game.services().triggers().fire(Id.of("foraging.attr_forget"), Map.of());
        assertTrue(values.get(LEVELS).isEmpty());
        assertFalse(panel().contains("Attributes"));
        profile(2);
        assertEquals(16, values.get(LEVELS).orElseThrow());
        profile(1);
        assertTrue(values.get(LEVELS).isEmpty());
    }

    @Test void liveSettingsAndValuation() {
        box();
        page(5);
        settings.set(USE_BOX, false);
        assertFalse(mark(9).orElseThrow().highlight().isPresent());
        settings.set(SORT, "name");
        assertEquals("Almighty Echo", values.get(CHEAPEST).orElseThrow());
        settings.set(ROWS, 1L);
        assertFalse(panel().contains("Echo of Elemental"));
        settings.set(ROWS, 5L);
        settings.set(HIDE_MAXED, false);
        assertTrue(panel().contains("Nature Elemental"), panel());
        settings.set(REQUIRE_SHIFT, true);
        assertFalse(draw(9, false).contains("Next"));
        assertTrue(draw(9, true).contains("Next"));
        settings.set(HOVER, false);
        assertFalse(draw(9, true).contains("Next"));
        settings.set(SLOT_TEXT, false);
        assertTrue(mark(9).isEmpty());
        settings.set(PRICE_SOURCE, "buy_order");
        assertEquals(20, values.get(CHEAPEST_COST).orElseThrow());
        settings.set(PRICE_SOURCE, "none");
        assertTrue(values.get(CHEAPEST_COST).isEmpty());
        assertTrue(values.get(COST_TO_MAX).isEmpty());
        settings.set(PRICE_SOURCE, "insta_buy");
        game.prices().valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.NPC);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        assertTrue(values.get(COST_TO_MAX).isEmpty());
        assertTrue(panel().contains("No Bazaar on this profile"), panel());
        settings.set(PANEL, false);
        assertFalse(panel().contains("Attributes"));
        settings.set(PANEL, true);
        open("(1/3) Oddities ➜ Shards");
        assertTrue(values.get(OPEN).isEmpty());
        assertTrue(panel().contains("Attributes"));
        settings.set(BAZAAR_PANEL, false);
        assertFalse(panel().contains("Attributes"));
        page(5);
        settings.set(Setting.toggle("foraging.attributes.enabled", true), false);
        game.kernel().features().refresh();
        for (var key : List.of(FOUND, MAXED, TOTAL, LEVELS, LEVELS_MAX, READY, SHARDS_TO_MAX, COST_TO_MAX,
                UNPRICED, CHEAPEST, CHEAPEST_COST, PAGES_UNREAD, READ_AGE_MINUTES, STALE, OPEN))
            assertTrue(values.get(key).isEmpty());
        assertFalse(panel().contains("Attributes"));
    }

    @Test void openOrdersCountAndRowsOpenTheBazaar() {
        page(5);
        assertTrue(panel().contains("2 to buy"), panel());
        var order = values.publish(ValueKey.of("items.bazaar_buy_orders", BuyOrders.class));
        order.set(new BuyOrders(List.of(new BuyOrders.Order("SHARD_STARBORN", "Starborn Shard", 2))));
        // Ordered shards need no second order, so only the other one is listed.
        assertEquals("Almighty Echo", values.get(CHEAPEST).orElseThrow());
        assertTrue(panel().contains("On order"), panel());
        settings.set(USE_ORDERS, false);
        assertEquals("Echo of Elemental", values.get(CHEAPEST).orElseThrow());
        settings.set(FOCUS, "global");
        assertEquals("Almighty Echo", values.get(CHEAPEST).orElseThrow());
        assertFalse(panel().contains("Elemental"), panel());
        settings.set(FOCUS, "all");
        settings.set(USE_ORDERS, true);

        open("Bazaar ➜ \"shard\"", icon(11, "Starborn Shard"), icon(12, "Enchanted Coal"));
        assertFalse(panel().contains("Attributes"));
        assertTrue(draw(11, false).contains("On order"));
        assertFalse(draw(12, false).contains("On order"));
        assertEquals("3", mark(11).orElseThrow().text().orElseThrow());
        assertTrue(mark(12).isEmpty());

        var parts = new java.util.IdentityHashMap<io.github.maltenn.skyblockultimate.api.ui.Element,
                io.github.maltenn.skyblockultimate.api.item.PanelPart>();
        var row = new AttributePlan.Row(new AttributeEntry("Echo", "Starborn", "SHARD_STARBORN", Optional.empty(), 1,
                Optional.empty(), 3, 2, 9, Optional.empty(), true, 1), -1, 1, 5, 0);
        assertEquals(1, row.buyNext());
        assertEquals(8, row.buyMax());
        AttributeCard.overview(new AttributePlan(Map.of(), List.of(row), List.of(), 1, 0, 3, 1, 10, 0, 0, 8, 40, true, true,
                true, false, -1), new AttributeBook().coverage(0), 5, 24, null, parts);
        assertEquals(List.of("bz Starborn Shard"), parts.values().stream().map(p -> p.click().orElseThrow().command()).toList());
        order.close();
    }

    @Test void quietOnEmptyAndUnrelatedMenus() {
        settings.set(Setting.toggle("foraging.hunting_box.enabled", true), false);
        game.kernel().features().refresh();
        open("Attribute Menu", icon(5, "Attribute Menu", "Attributes Found: 1/3"));
        assertTrue(reads.isEmpty());
        assertFalse(panel().contains("Attributes"));
        page(5);
        assertTrue(panel().contains("Open your Hunting Box to count shards"), panel());
        assertEquals(445, values.get(COST_TO_MAX).orElseThrow());
        open("Attribute Transfer", icon(9, "A X", "Source: Grove Shard (C1)", "Attribute Level: 10 (MAX!)"));
        assertTrue(mark(9).isEmpty());
        assertTrue(values.get(OPEN).isEmpty());
        assertEquals(1, reads.size());
    }

    /** The Hunting Box is another feature: its shards are counted for the levels without it. */
    @Test void theBoxIsReadWithItsOwnFeatureOff() {
        settings.set(Setting.toggle("foraging.hunting_box.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
        box();
        page(5);
        assertFalse(panel().contains("Hunting Box"), panel());
        assertEquals(1, values.get(READY).orElseThrow(), "3 owned, 2 needed");
        assertTrue(values.get(BoxCard.KEY).isEmpty());
    }

    @Test void ageAndCompleteProfile() {
        box();
        now = now.plusSeconds(10800);
        settings.set(STALE_HOURS, 2L);
        page(5);
        assertTrue(panel().contains("Box read 3h ago"), panel());
        now = now.plusSeconds(60);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        assertEquals(1, values.get(READ_AGE_MINUTES).orElseThrow());
        profile(2);
        open("Attribute Menu", icon(2, "Nature Elemental X", "Global",
                "Source: Grove Shard (C1)", "Attribute Level: 10 (MAX!)"));
        assertTrue(panel().contains("1/1 maxed"), panel());
        assertFalse(panel().contains("Levels"));
        assertFalse(panel().contains("Open your Hunting Box to count shards"));
        assertEquals("", draw(2, false).strip(), "its own tooltip says all of it");
    }

    @Test void aSwitchedOffAttributeIsRed() {
        open("Attribute Menu", icon(12, "Echo of Elemental III", "Combat", "Source: Starborn Shard (L44)", "Enabled: No",
                "Attribute Level: 3", "Syphon 2 shards to level up!"), icon(13, "Nature Elemental X", "Global",
                "Source: Grove Shard (C1)", "Enabled: Yes", "Attribute Level: 10 (MAX!)"));
        assertEquals(0x66FF5555, mark(12).orElseThrow().highlight().orElseThrow());
        assertEquals("3", mark(12).orElseThrow().text().orElseThrow());
        assertTrue(draw(12, false).contains("Switched off"), draw(12, false));
        assertNotEquals(OptionalInt.of(0x66FF5555), mark(13).orElseThrow().highlight());
        assertFalse(draw(13, false).contains("Switched off"));
    }

    @Test void ownBuyOrdersCount() {
        box();
        page(5);
        assertEquals("Echo of Elemental", values.get(CHEAPEST).orElseThrow());
        var publisher = values.publish(ValueKey.of("items.bazaar_buy_orders", BuyOrders.class));
        publisher.set(new BuyOrders(List.of(new BuyOrders.Order("ATTRIBUTE_SHARD", "Starborn Shard", 1),
                new BuyOrders.Order("SHARD_STARBORN", "Starborn Shard", 4), new BuyOrders.Order("", "Wheat", 64))));
        assertTrue(values.get(CHEAPEST).isEmpty());
        assertTrue(panel().contains("On order"), panel());
        assertTrue(draw(12, false).contains("On order"));
        settings.set(USE_ORDERS, false);
        assertEquals("Echo of Elemental", values.get(CHEAPEST).orElseThrow());
        assertFalse(panel().contains("On order"));
        settings.set(USE_ORDERS, true);
        assertTrue(panel().contains("On order"));
        publisher.close();
        assertFalse(panel().contains("On order"));
    }

    /** A warp whose profile lines come after the player already opened something. */
    private void warp() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
    }

    @Test void aMenuOpenedBeforeTheProfileIsKnownIsRead() {
        warp();
        page(5);
        assertTrue(reads.isEmpty());
        profile(1);
        assertEquals(1, reads.size());
        assertTrue(panel().contains("Attributes"), panel());
        assertEquals("5", mark(9).orElseThrow().text().orElseThrow());
    }

    @Test void shardsSentAfterTheBoxWasReadCount() {
        open("Hunting Box", icon(7, "Molthorn Shard", "Almighty Echo V (Global)", "Owned: 1 Shard"));
        page(5);
        assertEquals(0, values.get(READY).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
        chat("You sent 3 Molthorn Shards to your Hunting Box.");
        assertEquals(1, values.get(READY).orElseThrow());
        page(5);
        assertTrue(draw(9, false).contains("4/2 in box"), draw(9, false));
    }

    @Test void cloakTracksChatMenusAndProfileLifetime() {
        settings.set(SORT, "cloak");
        open("Attribute Menu", icon(5, "Attribute Menu", "Attributes Found: 0/325"),
                icon(6, "Advanced Mode", "Toggled: OFF"));
        assertEquals(2, values.get(CLOAK_TARGET).orElseThrow());
        assertEquals(2, values.get(CLOAK_BUY).orElseThrow());
        assertEquals(25, values.get(CLOAK_COINS).orElseThrow());
        assertEquals(1, values.get(CLOAK_SWEEP).orElseThrow());
        assertTrue(panel().contains("David's Cloak"), panel());
        assertTrue(panel().contains("Starborn Shard"), panel());
        chat("+1 Almighty Echo Attribute (Level 1) - 2 more to upgrade!");
        assertEquals(1, values.get(CLOAK_BUY).orElseThrow());
        assertEquals(5, values.get(CLOAK_COINS).orElseThrow());
        open("Oddities ➜ Shards");
        assertTrue(panel().contains("David's Cloak"), panel());
        settings.set(CLOAK, false);
        assertFalse(panel().contains("David's Cloak"));
        assertTrue(panel().contains("Starborn Shard"));
        settings.set(CLOAK, true);
        warp();
        for (var key : List.of(CLOAK_TARGET, CLOAK_BUY, CLOAK_COINS, CLOAK_SWEEP))
            assertTrue(values.get(key).isEmpty());
        profile(1);
        assertEquals(1, values.get(CLOAK_BUY).orElseThrow());
        profile(2);
        assertTrue(values.get(CLOAK_TARGET).isEmpty());
        open("Attribute Menu", icon(5, "Attribute Menu", "Attributes Found: 150/325"),
                icon(7, "Nature Elemental X", "Global", "Source: Grove Shard (C1)", "Attribute Level: 10 (MAX!)"));
        assertTrue(values.get(CLOAK_TARGET).isEmpty());
        assertFalse(panel().contains("David's Cloak"));
    }
}
