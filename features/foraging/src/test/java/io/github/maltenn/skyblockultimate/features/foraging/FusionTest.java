package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.Fusion.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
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

class FusionTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Instant now = Instant.EPOCH;
    private final List<Map<String, Object>> reads = new ArrayList<>();
    private final List<Map<String, Object>> done = new ArrayList<>();
    private static final String LINE = "FUSION! You obtained Bolt Shard x2!";

    @BeforeEach void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(),
                m.dependsOn(), m.features().stream().filter(f -> f.id().equals(Id.of("foraging.hunting_box")) || f.id().equals(Id.of("foraging.fusion"))).toList()));
        game = ReplayHarness.withServices(folder, () -> now, modules.toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.session().values();
        game.services().triggers().listen(Id.of("foraging.fusion_read"), reads::add);
        game.services().triggers().listen(Id.of("foraging.fusion_done"), done::add);
        game.prices().bazaar("SHARD_CINDER_BAT", 20, 10).bazaar("SHARD_BIRRIES", 30, 25).bazaar("SHARD_BOLT", 250, 200);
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
        open("Hunting Box", icon(19, "Cinderbat Shard", "Agility IV (Combat)", "Owned: 37 Shards"),
                icon(20, "Birries", "Wisdom X [Foraging]", "Owned: 16 Shards"));
    }

    private void confirm() {
        open("Confirm Fusion", icon(19, "Cinderbat", "Required to fuse: 5"),
                icon(20, "Birries", "Required to fuse: 2"), icon(2, "?", "Bolt NEW SHARD"));
    }

    private void page(String title) {
        open(title, icon(19, "Cinderbat", "Agility IV (Combat)"), icon(20, "Birries", "Wisdom X [Foraging]"),
                icon(21, "Bolt", "Owned: 1 Shard"));
    }

    @Test void previewAndRepeats() {
        box();
        confirm();
        String view = draw(-1, false);
        for (String part : List.of("Cinderbat", "5 of 37", "Birries", "2 of 16", "Bolt", "Profit from all 7")) {
            assertTrue(view.contains(part), view);
        }
        assertEquals(1, reads.size());
        assertEquals("confirm", values.get(OPEN).orElseThrow());
        assertEquals("Bolt", values.get(OUTPUT).orElseThrow());
        assertTrue(values.get(NEW).orElseThrow());
        assertEquals(100, values.get(PROFIT).orElseThrow());
        assertEquals(7, values.get(REPEATS).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
        assertTrue(values.get(OPEN).isEmpty());
        now = now.plusSeconds(10);
        chat("PURE REPTILE");
        chat(LINE);
        chat("PURE REPTILE!");
        chat("PURE REPTILE");
        assertEquals(1, values.get(REPTILES_SESSION).orElseThrow());
        assertEquals(true, done.getFirst().get("inputs_known"));
        page("Fusion Box");
        now = now.plusSeconds(50);
        chat(LINE);
        assertEquals(600, values.get(PROFIT_SESSION).orElseThrow());
        assertEquals(4, values.get(SHARDS_SESSION).orElseThrow());
        assertEquals("5", mark(19).orElseThrow().text().orElseThrow());
        assertTrue(mark(21).isEmpty());
        assertTrue(draw(-1, false).contains("1 with no known fusion cost yet"));
        confirm();
        assertTrue(draw(-1, false).contains("5 of 27"));
        chat("FUSION! You obtained a Dreadwing Shard!");
        assertEquals(false, done.getLast().get("inputs_known"));
        assertEquals(1, values.get(UNPRICED_SESSION).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
        now = now.plusSeconds(11);
        chat(LINE);
        chat("PURE REPTILE");
        assertEquals(3, done.size());
        assertEquals(1, values.get(REPTILES_SESSION).orElseThrow());
        box();
        confirm();
        assertEquals(7, values.get(REPEATS).orElseThrow());
    }

    @Test void readingOneBoxPageKeepsTheOthersAdjusted() {
        open("(1/2) Hunting Box", icon(19, "Cinderbat Shard", "Agility IV (Combat)", "Owned: 37 Shards"));
        open("(2/2) Hunting Box", icon(20, "Birries", "Wisdom X [Foraging]", "Owned: 16 Shards"));
        confirm();
        chat(LINE);
        open("(2/2) Hunting Box", icon(20, "Birries", "Wisdom X [Foraging]", "Owned: 14 Shards"));
        confirm();
        String view = draw(-1, false);
        assertTrue(view.contains("5 of 32"), view);
        assertTrue(view.contains("2 of 14"), view);
    }

    @Test void profilesAndSettings() {
        box();
        confirm();
        settings.set(PRICE_SOURCE, "sell_order");
        assertEquals(90, values.get(PROFIT).orElseThrow());
        settings.set(PRICE_SOURCE, "none");
        assertTrue(values.get(PROFIT).isEmpty());
        assertFalse(draw(-1, false).contains("Used"));
        settings.set(LOG, false);
        chat(LINE);
        assertTrue(done.isEmpty());
        settings.set(LOG, true);
        chat(LINE);
        profile(2);
        assertEquals(0, values.get(LEARNED).orElseThrow());
        assertEquals(0, values.get(FUSIONS_TOTAL).orElseThrow());
        profile(1);
        assertEquals(2, values.get(LEARNED).orElseThrow());
        assertEquals(1, values.get(FUSIONS_TOTAL).orElseThrow());
        assertEquals(1, values.get(FUSIONS_SESSION).orElseThrow());
        page("Fusion Box");
        assertTrue(mark(19).isPresent());
        settings.set(SLOT_TEXT, false);
        assertTrue(mark(19).isEmpty());
        chat(LINE);
        game.services().triggers().fire(Id.of("foraging.fusion_reset"), Map.of());
        assertEquals(0, values.get(FUSIONS_SESSION).orElseThrow());
        assertEquals(2, values.get(FUSIONS_TOTAL).orElseThrow());
        settings.set(PRICE_SOURCE, "insta_sell");
        page("Shard Fusion");
        String panel = draw(-1, false);
        assertTrue(panel.contains("On this page") && panel.indexOf("Bolt") < panel.indexOf("Birries"), panel);
        settings.set(ROWS, 1L);
        assertFalse(draw(-1, false).contains("Birries"));
        settings.set(PANEL, false);
        assertFalse(draw(-1, false).contains("Results"));
        assertTrue(draw(19, false).contains("Owned"));
        settings.set(REQUIRE_SHIFT, true);
        assertFalse(draw(19, false).contains("Owned"));
        assertTrue(draw(19, true).contains("Owned"));
        settings.set(HOVER, false);
        assertFalse(draw(19, true).contains("Owned"));
        confirm();
        settings.set(Setting.toggle("foraging.fusion.enabled", true), false);
        game.kernel().features().refresh();
        for (var key : List.of(OPEN, OUTPUT, NEW, READY_TO_LEVEL, PROFIT, REPEATS, FUSIONS_TOTAL, FUSIONS_SESSION,
                SHARDS_SESSION, PROFIT_SESSION, UNPRICED_SESSION, REPTILES_SESSION, LEARNED)) {
            assertTrue(values.get(key).isEmpty());
        }
    }

    @Test void marketChangesAndSlotLimits() {
        confirm();
        game.prices().valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.NPC);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        assertTrue(values.get(PROFIT_SESSION).isEmpty());
        assertTrue(values.get(PROFIT).isEmpty());
        assertTrue(draw(-1, false).contains("No Bazaar on this profile"));
        assertEquals(1, reads.size());
        open("Fusion Box", icon(19, "Cinderbat", "Owned: 5,000 Shards"), icon(20, "Birries", "Owned: 1 Shard"));
        assertEquals("999+", mark(19).orElseThrow().text().orElseThrow());
        assertEquals("0", mark(20).orElseThrow().text().orElseThrow());
    }

    @Test void standaloneAndQuiet() {
        settings.set(Setting.toggle("foraging.hunting_box.enabled", true), false);
        game.kernel().features().refresh();
        open("Confirm Fusion", icon(20, "?", "Bolt"));
        assertTrue(values.get(OPEN).isEmpty());
        assertFalse(draw(-1, false).contains("Fusion"));
        confirm();
        assertTrue(values.get(REPEATS).isEmpty());
        assertTrue(draw(-1, false).contains("needed"));
        open("Confirm Fusion", icon(20, "Birries", "Owned: 7 Shards", "Required to fuse: 2"));
        assertEquals(3, values.get(REPEATS).orElseThrow());
        assertTrue(draw(-1, false).contains("Result not read yet"));
    }

    @Test void repeatAcrossWorldsAndLateDouble() {
        box();
        confirm();
        game.accept(new Facts.MenuClosed(1));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "village", null));
        now = now.plusSeconds(60);
        page("Fusion Box");
        chat(LINE);
        assertEquals(true, done.getFirst().get("inputs_known"));
        now = now.plusSeconds(11);
        chat("PURE REPTILE");
        assertEquals(0, values.get(REPTILES_SESSION).orElseThrow());
        assertEquals("6", mark(19).orElseThrow().text().orElseThrow());
    }

    @Test void theMachineShowsWhatWasJustMade() {
        box();
        confirm();
        assertTrue(draw(-1, false).contains("x1"), draw(-1, false));
        chat(LINE);
        page("Fusion Box");
        String view = draw(-1, false);
        assertTrue(view.contains("Bolt") && view.contains("made"), view);
        assertFalse(view.contains("Pure Reptile"), view);
        chat("PURE REPTILE");
        page("Fusion Box");
        assertTrue(draw(-1, false).contains("Pure Reptile"), draw(-1, false));
        now = now.plusSeconds(61);
        page("Fusion Box");
        assertFalse(draw(-1, false).contains("Pure Reptile"));
    }

    @Test void fusionBoxListsWhatIsWorthRepeating() {
        box();
        confirm();
        assertTrue(draw(-1, false).contains("Counts one until"));
        page("Fusion Box");
        String view = draw(-1, false);
        assertTrue(view.contains("×7 · +700"), view);
        assertTrue(view.contains("5 Cinderbat + 2 Birries"), view);
        chat(LINE);
        // Two shards come out: 400 for 100, six more times.
        view = draw(-1, false);
        assertTrue(view.contains("×6 · +1.8k"), view);
        assertTrue(draw(19, false).contains("2 Birries"));
        assertFalse(draw(21, false).contains("Birries"));
        confirm();
        assertEquals(300, values.get(PROFIT).orElseThrow());
        assertTrue(draw(-1, false).contains("x2"));
        assertFalse(draw(-1, false).contains("Counts one until"));
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        page("Fusion Box");
        assertTrue(draw(-1, false).contains("×6 · +1.8k"));
        settings.set(KNOWN, false);
        assertFalse(draw(-1, false).contains("+1.8k"));
        assertFalse(draw(19, false).contains("2 Birries"));
        settings.set(KNOWN, true);
        game.prices().bazaar("SHARD_BOLT", 40, 30);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertFalse(draw(-1, false).contains("5 Cinderbat"));
        game.prices().valuation(io.github.maltenn.skyblockultimate.api.price.Valuation.NPC);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        assertTrue(draw(-1, false).contains("5 Cinderbat"));
    }

    /** A warp whose profile lines come after the player already opened something. */
    private void warp() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
    }

    @Test void aMachineOpenedBeforeTheProfileIsKnownIsRead() {
        box();
        warp();
        confirm();
        assertTrue(reads.isEmpty());
        profile(1);
        assertEquals(1, reads.size());
        assertTrue(draw(-1, false).contains("Fusion"), draw(-1, false));
    }

    @Test void shardsSentAfterTheBoxWasReadCount() {
        box();
        game.accept(new Facts.MenuClosed(1));
        chat("You sent 5 Cinderbat Shards to your Hunting Box.");
        confirm();
        assertTrue(draw(-1, false).contains("of 42"), draw(-1, false));
    }
}
