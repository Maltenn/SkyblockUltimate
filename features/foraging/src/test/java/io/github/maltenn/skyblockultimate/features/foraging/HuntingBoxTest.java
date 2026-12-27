package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.HuntingBox.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Element;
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

class HuntingBoxTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Instant now = Instant.EPOCH;
    private final List<Map<String, Object>> reads = new ArrayList<>();
    private final List<Map<String, Object>> ready = new ArrayList<>();
    private static final String SENT = "You sent a Cinderbat Shard to your Hunting Box.";

    @BeforeEach void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(),
                m.dependsOn(), m.features().stream().filter(f -> f.id().equals(Id.of("foraging.hunting_box"))).toList()));
        game = ReplayHarness.withServices(folder, () -> now, modules.toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.session().values();
        game.services().triggers().listen(Id.of("foraging.box_read"), reads::add);
        game.services().triggers().listen(Id.of("foraging.box_level_ready"), ready::add);
        game.prices().bazaar("SHARD_CINDER_BAT", 20, 10).bazaar("SHARD_BIRRIES", 30, 25);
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

    private void first() {
        open("[1/2] Hunting Box", icon(10, "Cinderbat Shard", "Agility IV (Combat)", "Owned: 2 Shards",
                "Syphon 3 more shards to level up!", "R2"));
    }

    private void second() {
        open("Hunting Box (2/2)", icon(10, "Birries", "Wisdom X [Foraging]", "Owned: 4 Shards", "C1"),
                icon(11, "Bat", "Power II [Combat]", "Owned: 3 Shards", "Syphon 3 more Shards to level up!", "U7"),
                new SlotItem(12, "minecraft:gray_stained_glass_pane", null, 1, GameText.of(" "), List.of()));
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

    @Test void wholeBoxAndSlotViews() {
        assertEquals(Element.EMPTY, BoxCard.render(values));
        assertNotEquals(Element.EMPTY, BoxCard.render(BoxCard.widget().previewReader()));
        first();
        assertEquals(20L, values.get(VALUE).orElseThrow());
        assertEquals(1L, values.get(PAGES_UNREAD).orElseThrow());
        assertEquals(false, reads.getFirst().get("complete"));
        assertTrue(draw(-1, false).contains("1/2 pages read"));
        now = now.plusSeconds(90000);
        second();
        assertEquals(2, reads.size());
        assertEquals(true, reads.getLast().get("complete"));
        assertEquals(120L, values.get(VALUE).orElseThrow());
        assertEquals(9L, values.get(SHARDS).orElseThrow());
        assertEquals(3L, values.get(KINDS).orElseThrow());
        assertEquals(3L, values.get(UNPRICED).orElseThrow());
        assertEquals(100L, values.get(SURPLUS_VALUE).orElseThrow());
        assertEquals(4L, values.get(SURPLUS_SHARDS).orElseThrow());
        assertEquals("Birries", values.get(TOP_SELL).orElseThrow());
        assertEquals(1L, values.get(READY).orElseThrow());
        assertEquals(0L, values.get(PAGES_UNREAD).orElseThrow());
        assertEquals(1500L, values.get(READ_AGE_MINUTES).orElseThrow());
        assertTrue(BoxCard.render(values).toString().contains("Old count"));
        String panel = draw(-1, false);
        assertTrue(panel.contains("120+") && panel.contains("Birries") && panel.contains("3 without a price"), panel);
        String hover = draw(10, false);
        assertTrue(hover.contains("10/10") && hover.contains("Worth of all") && hover.contains("100"), hover);
        assertEquals("4", mark(10).orElseThrow().text().orElseThrow());
        assertNotEquals(mark(10).orElseThrow().highlight(), mark(11).orElseThrow().highlight());
        assertTrue(mark(12).isEmpty());
        assertFalse(draw(12, false).contains("Owned"));
        settings.set(REQUIRE_SHIFT, true);
        assertFalse(draw(10, false).contains("Owned"));
        assertTrue(draw(10, true).contains("Owned"));
        settings.set(KEEP_NAMES, "birries");
        assertTrue(values.get(TOP_SELL).isEmpty());
        assertTrue(mark(10).isEmpty());
        settings.set(SORT, "count");
        String byCount = draw(-1, false);
        assertTrue(byCount.contains("Cinderbat"), byCount);
    }

    @Test void pendingAndPricesOffMenu() {
        first();
        open("Bazaar", icon(10, "Cinderbat", "Owned: 30 Shards"));
        assertFalse(draw(-1, false).contains("Hunting Box"));
        assertFalse(draw(10, false).contains("Owned"));
        assertTrue(mark(10).isEmpty());
        settings.set(ALERT_READY, true);
        settings.set(SOUND, true);
        chat(SENT);
        chat(SENT);
        assertEquals(2L, values.get(SENT_PENDING).orElseThrow());
        assertEquals(1, ready.size());
        assertEquals(3L, ready.getFirst().get("owned"));
        game.ticks(2);
        assertEquals(List.of("sound PING"), game.alerts());
        assertEquals(40L, values.get(VALUE).orElseThrow());
        game.prices().bazaar("SHARD_CINDER_BAT", 30, 15);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(60L, values.get(VALUE).orElseThrow());
        settings.set(PRICE_SOURCE, "sell_order");
        assertEquals(120L, values.get(VALUE).orElseThrow());
        settings.set(INCLUDE_SENT, false);
        assertEquals(60L, values.get(VALUE).orElseThrow());
        assertEquals(1, reads.size());
        settings.set(INCLUDE_SENT, true);
        profile(2);
        assertEquals(0L, values.get(SHARDS).orElseThrow());
        assertEquals(Element.EMPTY, BoxCard.render(values));
        profile(1);
        assertEquals(4L, values.get(SHARDS).orElseThrow());
        assertEquals(2L, values.get(SENT_PENDING).orElseThrow());
        first();
        assertEquals(0L, values.get(SENT_PENDING).orElseThrow());
        game.services().triggers().fire(Id.of("foraging.box_forget"), Map.of());
        assertEquals(0L, values.get(SHARDS).orElseThrow());
        assertEquals(Element.EMPTY, BoxCard.render(values));
        profile(2);
        profile(1);
        assertEquals(0L, values.get(SHARDS).orElseThrow());
    }

    @Test void deactivateAndReadAlreadyOpenMenu() {
        second();
        assertTrue(draw(10, false).contains("Owned"));
        assertTrue(draw(-1, false).contains("Hunting Box"));
        var enabled = Setting.toggle("foraging.hunting_box.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertTrue(mark(10).isEmpty());
        assertFalse(draw(10, false).contains("Owned"));
        assertFalse(draw(-1, false).contains("Hunting Box"));
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertTrue(mark(10).isPresent());
        assertEquals(2, reads.size());
    }

    @Test void theSameBoxAfterAnotherMenuIsShownAgain() {
        second();
        assertTrue(draw(10, false).contains("Owned"));
        open("SkyBlock Menu", icon(10, "Your Skills", "Owned: 4 Shards"));
        open("SkyBlock Menu", icon(10, "Your Skills", "Owned: 5 Shards"));
        assertFalse(draw(10, false).contains("Owned"));
        assertTrue(mark(10).isEmpty());
        second();
        assertTrue(draw(10, false).contains("Owned"));
        assertEquals("4", mark(10).orElseThrow().text().orElseThrow());
    }

    private void valuation(Valuation next) {
        game.prices().valuation(next);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
    }

    @Test void countsOnlyWhereShardsHaveNoNpcPrice() {
        first();
        second();
        assertEquals(120L, values.get(VALUE).orElseThrow());
        valuation(Valuation.NPC);
        assertTrue(values.get(VALUE).isEmpty() && values.get(SURPLUS_VALUE).isEmpty() && values.get(UNPRICED).isEmpty());
        assertTrue(values.get(TOP_SELL).isEmpty(), "nothing to sell");
        settings.set(SORT, "value");
        String panel = draw(-1, false);
        assertFalse(panel.contains("coins") || panel.contains("?") || panel.contains("without a price"), panel);
        assertTrue(panel.indexOf("Birries") < panel.indexOf(".Bat.") && panel.indexOf(".Bat.") < panel.indexOf("Cinderbat"),
                "most owned first: " + panel);
        assertFalse(draw(10, false).contains("Price each"));
        assertTrue(mark(10).isPresent());
        game.prices().npc("SHARD_BIRRIES", 3);
        valuation(Valuation.NPC);
        assertEquals(12L, values.get(VALUE).orElseThrow());
        assertEquals(5L, values.get(UNPRICED).orElseThrow());
        assertEquals("Birries", values.get(TOP_SELL).orElseThrow());
        assertTrue(draw(-1, false).contains("12+"));
        settings.set(PRICE_SOURCE, "sell_order");
        assertEquals(160L, values.get(VALUE).orElseThrow());
        settings.reset(PRICE_SOURCE);
        valuation(Valuation.MARKET);
        assertEquals(120L, values.get(VALUE).orElseThrow());
    }

    @Test void aSavedSourceAndAWarpWithALateProfile() {
        first();
        valuation(Valuation.NPC);
        // The warp as the server sends it: a new connection first, the profile lines later.
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        profile(1);
        assertEquals(2L, values.get(SHARDS).orElseThrow());
        assertTrue(values.get(VALUE).isEmpty());
        game.kernel().settings().loadJson("{\"_version\":1,\"foraging.hunting_box.price_source\":\"insta_sell\"}");
        valuation(Valuation.NPC);
        assertEquals(20L, values.get(VALUE).orElseThrow());
    }

    @Test void aBoxOpenedBeforeTheProfileIsKnownIsRead() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        second();
        assertTrue(reads.isEmpty());
        profile(1);
        assertEquals(1, reads.size());
        assertTrue(draw(-1, false).contains("Hunting Box"));
        assertTrue(mark(10).isPresent());
        profile(2);
        assertEquals(1, reads.size(), "not taken over by another profile");
        assertEquals(0L, values.get(SHARDS).orElseThrow());
    }

    @Test void aBoxClosedBeforeTheProfileIsKnownIsNotRead() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        second();
        game.accept(new Facts.MenuClosed(1));
        profile(1);
        assertTrue(reads.isEmpty());
    }
}
