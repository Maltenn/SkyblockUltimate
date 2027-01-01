package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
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
import java.util.OptionalInt;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StoragePreviewTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private long now = 1000;
    private final List<Map<String, Object>> saved = new ArrayList<>();

    private void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.prices().npc("DIAMOND", 8);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().equals("items.storage_page_saved")) saved.add(fields);
        });
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void profile(String name, int id) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + name), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + id), false));
    }

    private static SlotItem icon(int slot, String item) {
        return new SlotItem(slot, "minecraft:" + item, null, 1, GameText.of(item), List.of());
    }

    private static SlotItem named(int slot, String item, String name) {
        return new SlotItem(slot, "minecraft:" + item, null, 1, GameText.of(name), List.of());
    }

    private static SlotItem diamonds(int count) {
        return new SlotItem(9, "minecraft:diamond", "DIAMOND", count, GameText.of("Diamond"), List.of());
    }

    private void open(String title, int size, SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), size));
        contents(items);
    }

    private void contents(SlotItem... items) {
        game.accept(new Facts.MenuContents(1, List.of(items)));
    }

    private String hover(int slot, boolean shift) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        var panels = game.services().menuPanels();
        panels.hover(menu, menu.item(slot).orElseThrow(), shift, Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(80, 50);
        panels.hoverDrawList().replay(canvas);
        healthy();
        return canvas.toString();
    }

    @Test
    void liveChangesAndHover() {
        start();
        profile("Apple", 1);
        open("Ender Chest (2/9)", 54, diamonds(2));
        assertEquals(1L, values.get(StoragePreview.KNOWN).orElseThrow());
        assertEquals(44L, values.get(StoragePreview.FREE).orElseThrow());
        assertEquals(16.0, values.get(StoragePreview.BASE).orElseThrow());
        assertEquals(1, saved.size());
        saved.clear();
        contents(diamonds(32));
        now += 5000;
        contents(icon(0, "arrow"), diamonds(32));
        assertEquals(List.of(Map.of("kind", "ender_chest", "page", 2L, "used", 1L, "free", 44L, "full", false)), saved);
        assertEquals(256.0, values.get(StoragePreview.BASE).orElseThrow());
        game.prices().npc("DIAMOND", 10);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.NPC));
        assertEquals(320.0, values.get(StoragePreview.BASE).orElseThrow());
        now += 180_000;
        open("Storage", 54, icon(10, "ender_chest"), icon(11, "ender_chest"), icon(12, "red_stained_glass_pane"));
        String card = hover(10, false);
        for (String text : List.of("Ender Chest 2", "32", "3m", "44/45", "320")) assertTrue(card.contains(text), card);
        assertTrue(hover(11, false).contains("Not seen yet: open it once"));
        assertTrue(hover(12, false).isBlank());
        game.kernel().settings().set(StoragePreview.REQUIRE_SHIFT, true);
        assertTrue(hover(10, false).isBlank());
        assertTrue(hover(10, true).contains("32"));
    }

    @Test
    void liveEnderPagesArePurplePanes() {
        start();
        profile("Apple", 1);
        open("Ender Chest (1/9)", 54, diamonds(3));
        open("Storage", 54, named(9, "purple_stained_glass_pane", "Ender Chest Page 1"),
                named(10, "red_stained_glass_pane", "Locked Page"));
        assertEquals(1L, values.get(StoragePreview.KNOWN).orElseThrow());
        assertTrue(hover(9, false).contains("44/45"), hover(9, false));
        assertTrue(hover(10, false).isBlank());
    }

    @Test
    void panesDropPagesAcrossSwitchAndRestart() {
        start();
        profile("Apple", 1);
        open("Ender Chest", 54, diamonds(1));
        open("Small Backpack (Slot #4)", 18, diamonds(5));
        assertEquals(52L, values.get(StoragePreview.FREE).orElseThrow());
        assertEquals("backpack", saved.getLast().get("kind"));
        open("Storage", 54, icon(30, "gray_stained_glass_pane"));
        assertEquals(1L, values.get(StoragePreview.KNOWN).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
        profile("Banana", 2);
        assertEquals(0L, values.get(StoragePreview.KNOWN).orElseThrow());
        profile("Apple", 1);
        assertEquals(1L, values.get(StoragePreview.KNOWN).orElseThrow());
        game.services().flush();
        healthy();
        start();
        profile("Apple", 1);
        assertEquals(8.0, values.get(StoragePreview.BASE).orElseThrow());
        open("Storage", 54, icon(9, "black_stained_glass_pane"));
        assertEquals(0L, values.get(StoragePreview.KNOWN).orElseThrow());
        assertEquals(2, saved.size());
    }

    @Test
    void sameIconCannotReplayAnotherProfilesCard() {
        start();
        profile("Apple", 1);
        open("Ender Chest", 54, diamonds(17));
        open("Storage", 54, icon(9, "ender_chest"));
        assertTrue(hover(9, false).contains("17"));
        profile("Banana", 2);
        open("Storage", 54, icon(9, "ender_chest"));
        assertTrue(hover(9, false).contains("Not seen yet"));
        assertEquals(0L, values.get(StoragePreview.KNOWN).orElseThrow());
        profile("Apple", 1);
        open("Storage", 54, icon(9, "ender_chest"));
        assertTrue(hover(9, false).contains("17"));
    }

    @Test
    void waitsForProfileAndReadsCurrentPageOnActivation() {
        start();
        open("Ender Chest", 54, diamonds(1));
        assertTrue(saved.isEmpty());
        assertTrue(values.get(StoragePreview.KNOWN).isEmpty());
        profile("Apple", 1);
        assertEquals(0L, values.get(StoragePreview.KNOWN).orElseThrow());
        var enabled = Setting.toggle("items.storage_preview.enabled", true);
        assertTrue(game.services().menuPanels().hasHoverProviders());
        game.kernel().settings().set(enabled, false);
        game.kernel().features().refresh();
        assertFalse(game.services().menuPanels().hasHoverProviders());
        open("Ender Chest (3/9)", 54, diamonds(3));
        game.kernel().settings().set(enabled, true);
        game.kernel().features().refresh();
        assertTrue(game.services().menuPanels().hasHoverProviders());
        assertEquals(24.0, values.get(StoragePreview.BASE).orElseThrow());
    }

    private static SkyblockItem full(String id, String uuid, Optional<PetInfo> pet) {
        return new SkyblockItem(id, Optional.ofNullable(uuid), id, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), pet, Map.of());
    }

    private void details(SkyblockItem... items) {
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        game.services().menuPanels().update(new MenuContents(menu, List.of(items)), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        healthy();
    }

    @Test
    void vaultUpgradesRepriceAndSurviveRestart() {
        start();
        profile("Apple", 1);
        open("Personal Vault", 27, new SlotItem(0, "minecraft:bone", "SWORD", 1, GameText.of("Sword"), List.of()));
        details(new SkyblockItem("SWORD", Optional.of("private"), "Sword", List.of(), 1, Optional.empty(),
                "SWORD", false, Optional.empty(), 0, 1, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()));
        assertEquals(1, entries().getFirst().upgrades().missing());
        game.prices().bazaar("HOT_POTATO_BOOK", 100, 50);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertEquals(60, entries().getFirst().upgrades().coins());
        game.services().flush();
        start();
        profile("Apple", 1);
        assertEquals(60, entries().getFirst().upgrades().coins());
        assertEquals(0, entries().getFirst().upgrades().missing());
    }

    @Test
    void sharesWhatEachPageHolds() {
        start();
        assertTrue(values.get(StorageStock.STOCK).isEmpty());
        profile("Apple", 1);
        game.prices().lowestBin("BEE;4", 500);
        var pet = new SlotItem(10, "minecraft:bone", "PET", 1, GameText.of("[Lvl 1] Bee"),
                List.of(GameText.of("* Soulbound *")));
        open("Small Backpack (Slot #4)", 18, diamonds(2), pet);
        assertEquals("PET", entries().getLast().priceKey(), "until the full item was read");
        var bee = new PetInfo("BEE", Rarity.LEGENDARY, OptionalInt.of(1), 0, Optional.empty(), Optional.empty());
        details(full("DIAMOND", null, Optional.empty()));
        assertEquals("PET", entries().getLast().priceKey(), "a menu that is half changed");
        details(full("DIAMOND", null, Optional.empty()), full("PET", "own-id", Optional.of(bee)));
        var expected = List.of(new StorageStock.Entry("DIAMOND", Optional.empty(), "Diamond", 2, false),
                new StorageStock.Entry("BEE;4", Optional.of(StorageStock.fingerprint("own-id")), "[Lvl 1] Bee", 1, true));
        assertEquals(expected, entries());
        assertEquals(516.0, values.get(StoragePreview.BASE).orElseThrow());
        assertEquals(1, saved.size(), "details are no new page");
        now += 5000;
        contents(icon(0, "arrow"), diamonds(2), pet);
        assertEquals(expected, entries(), "kept while nothing moved");
        assertEquals(1, saved.size());
        assertEquals(now, values.get(StorageStock.STOCK).orElseThrow().pages().getFirst().readMillis());
        game.services().flush();
        start();
        profile("Apple", 1);
        assertEquals(expected, entries(), "after a restart");
        profile("Banana", 2);
        assertTrue(values.get(StorageStock.STOCK).orElseThrow().pages().isEmpty());
    }

    @Test
    void aTrainedPetIsWorthMoreThanOneOfLevelOne() {
        start();
        profile("Apple", 1);
        game.prices().lowestBin("BEE;4", 500).lowestBin("BEE;4+100", 9_000);
        var trained = new SlotItem(10, "minecraft:bone", "PET", 1, GameText.of("[Lvl 100] Bee"), List.of());
        open("Small Backpack (Slot #4)", 18, trained);
        details(full("PET", "own-id", Optional.of(new PetInfo("BEE", Rarity.LEGENDARY, OptionalInt.of(100), 0, Optional.empty(),
                Optional.empty()))));
        assertEquals("BEE;4", entries().getFirst().priceKey(), "what it is counted by");
        assertEquals("BEE;4+100", entries().getFirst().copyKey());
        assertEquals(9_000.0, values.get(StoragePreview.BASE).orElseThrow());
    }

    /** One of the features that share the pages reads the full items for all: another goes on when it is turned off. */
    @Test
    void fullItemsAreReadWhoeverIsTurnedOff() {
        start();
        profile("Apple", 1);
        game.prices().lowestBin("BEE;4", 500);
        var bee = full("PET", "own-id", Optional.of(new PetInfo("BEE", Rarity.LEGENDARY, OptionalInt.of(1), 0, Optional.empty(),
                Optional.empty())));
        var users = List.of("storage_preview", "storage", "kits", "clean_out", "armor_color");
        for (int i = 0; i < users.size(); i++) {
            open("Small Backpack (Slot #" + (i + 1) + ")", 18, new SlotItem(10, "minecraft:bone", "PET", 1,
                    GameText.of("[Lvl 1] Bee"), List.of()));
            details(bee);
            assertEquals("BEE;4", values.get(StorageStock.STOCK).orElseThrow().pages().get(i).entries().getFirst().priceKey(),
                    "before " + users.get(i) + " is off");
            game.kernel().settings().set(Setting.toggle("items." + users.get(i) + ".enabled", true), false);
            game.kernel().features().refresh();
            game.ticks(2);
        }
    }

    private List<StorageStock.Entry> entries() {
        return values.get(StorageStock.STOCK).orElseThrow().pages().getFirst().entries();
    }

    @Test
    void npcValuation() {
        start();
        profile("Apple", 1);
        game.prices().valuation(Valuation.NPC).lowestBin("DIAMOND", 900);
        open("Ender Chest (2/9)", 54, diamonds(2));
        assertEquals(16, values.get(StoragePreview.BASE).orElseThrow());
        open("Storage", 54, icon(10, "ender_chest"), icon(11, "ender_chest"));
        assertTrue(hover(10, false).contains("NPC"));
    }

    /** Net worth, shopping lists and Mineshaft supplies count on the pages. */
    @Test
    void othersStillKnowThePagesWithoutTheHover() {
        start();
        profile("Apple", 1);
        game.kernel().settings().set(Setting.toggle("items.storage_preview.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2);
        open("Ender Chest (2/9)", 54, diamonds(2));
        assertEquals("DIAMOND", entries().getFirst().priceKey());
        assertEquals(16.0, values.get(StoragePreview.BASE).orElseThrow());
        contents(diamonds(32));
        now += 5000;
        contents(icon(0, "arrow"), diamonds(32));
        assertEquals(32, entries().getFirst().count());
        open("Storage", 54, icon(9, "ender_chest"), icon(10, "ender_chest"));
        assertEquals("", hover(10, false).strip());
    }
}
