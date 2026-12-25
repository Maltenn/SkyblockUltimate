package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ContestCapeTest {
    private static final String PROFILE = "12345678-1234-1234-1234-123456789ab1";
    private static final ValueKey<String> CLOAK = ValueKey.of("items.equipment_cloak", String.class);
    private static final SlotItem GOLD = item(10, "Early Spring 17th, Year 473", "Melon Slice Contest",
            "You placed in the GOLD bracket!", "Click to claim reward!");
    private static final SlotItem PLAIN = item(11, "Early Spring 20th, Year 473", "Wheat Contest", "Click to claim reward!");
    private static final SlotItem DONE = item(12, "Early Spring 14th, Year 473", "Wheat Contest",
            "You placed in the GOLD bracket!");
    private static final SlotItem BULK = item(49, "Bulk Claim");
    private Instant now = Instant.parse("2026-12-21T12:00:00Z");
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<String> cloak;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.warp("mini1", "garden", "Apple", PROFILE);
        cloak = values.publish(CLOAK);
    }

    @AfterEach void healthy() {
        cloak.close();
        assertEquals(List.of(), game.errors());
    }

    private static SlotItem item(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:paper", null, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private void open(SlotItem... items) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Your Contests"), 54));
        game.accept(new Facts.MenuContents(1, List.of(items)));
    }

    private void carry(SkyblockItem... items) {
        var slots = new HashMap<Integer, SkyblockItem>();
        for (var i : items) slots.put(9 + slots.size(), i);
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    private Menu menu() { return game.kernel().services().get(SkyblockState.class).menu().orElseThrow(); }

    private boolean marked(int slot) {
        return game.services().slotOverlays().menuSlotDecoration(menu().item(slot).orElseThrow(), menu())
                .filter(d -> d.corner().filter("!"::equals).isPresent()).isPresent();
    }

    private boolean warns() {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        var contents = new MenuContents(Optional.of(menu()), List.of());
        if (panels.update(contents, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer())).height() == 0) return false;
        var canvas = new TextCanvas(120, 80);
        panels.drawList().replay(canvas);
        return canvas.toString().contains("Zorro's Cape");
    }

    private Optional<String> stopped(String name) {
        return game.services().itemGuard().check(ShopReadTest.item(name), ItemGuard.Action.MENU);
    }

    @Test void onlyForOwnersWhoAreNotWearingIt() {
        cloak.set("Blooming Lotus Cloak");
        open(GOLD, PLAIN, DONE, BULK);
        assertFalse(warns() || marked(10), "never seen a cape");
        carry(ShopReadTest.item("ZORROS_CAPE"));
        assertTrue(warns());
        assertTrue(marked(10) && marked(49));
        assertFalse(marked(11), "no medal to add to");
        assertFalse(marked(12), "already claimed");
        carry();
        cloak.set("Blooming Zorro's Cape");
        assertFalse(warns() || marked(10));
        open(PLAIN, DONE, BULK);
        cloak.set("Lotus Cloak");
        assertFalse(warns() || marked(49), "nothing to win here");
    }

    @Test void unknownCloakSaysNothing() {
        carry(ShopReadTest.item("ZORROS_CAPE"));
        carry();
        open(GOLD);
        assertFalse(warns());
        cloak.set("Empty");
        assertTrue(warns());
    }

    @Test void remembersTheCapeForAWhile() {
        cloak.set("Zorro's Cape");
        cloak.set("Lotus Cloak");
        game.warp("mini2", "hub", "Apple", PROFILE);
        open(GOLD);
        assertTrue(warns());
        now = now.plusSeconds(100 * 86400L);
        game.warp("mini3", "hub", "Apple", PROFILE);
        open(GOLD);
        assertFalse(warns(), "sold, most likely");
    }

    @Test void storageCountsAlsoWhenReadBeforeTheStart() {
        var entry = new StorageStock.Entry("ZORROS_CAPE", Optional.empty(), "Zorro's Cape", 1, false);
        try (var stock = values.publish(StorageStock.STOCK)) {
            var enabled = Setting.toggle("garden.contest_cape.enabled", true);
            game.kernel().settings().set(enabled, false);
            game.kernel().features().refresh();
            stock.set(new StorageStock(List.of(new StorageStock.Page("ender_chest", 1, now.toEpochMilli(), List.of(entry)))));
            game.kernel().settings().set(enabled, true);
            game.kernel().features().refresh();
            cloak.set("Lotus Cloak");
            open(GOLD);
            assertTrue(warns());
        }
    }

    @Test void anotherProfileDoesNotInheritTheCape() {
        cloak.set("Zorro's Cape");
        game.accept(new Facts.Chat(GameText.of("Profile ID: 12345678-1234-1234-1234-123456789ab2"), false));
        assertEquals("12345678-1234-1234-1234-123456789ab2", values.get(SkyblockValues.PROFILE_ID).orElseThrow());
        cloak.set("Lotus Cloak");
        open(GOLD);
        assertFalse(warns());
    }

    @Test void stopsTheFirstClickUnlessTurnedOff() {
        cloak.set("Lotus Cloak");
        carry(ShopReadTest.item("ZORROS_CAPE"));
        open(GOLD, PLAIN, BULK);
        String gold = "Early Spring 17th, Year 473";
        game.kernel().settings().set(ContestCape.STOP, false);
        assertTrue(game.services().itemGuard().isEmpty());
        game.kernel().settings().set(ContestCape.STOP, true);
        assertFalse(game.services().itemGuard().isEmpty());
        assertTrue(stopped(gold).isPresent() && stopped("Bulk Claim").isPresent());
        assertTrue(stopped("Early Spring 20th, Year 473").isEmpty() && stopped("Close").isEmpty());
        cloak.set("Zorro's Cape");
        assertTrue(game.services().itemGuard().isEmpty());
        game.accept(new Facts.MenuClosed(1));
    }

    @Test void asksOnceForTheWholeVisit() {
        String gold = "Early Spring 17th, Year 473";
        cloak.set("Lotus Cloak");
        open(GOLD, BULK);
        assertTrue(stopped(gold).isEmpty(), "no cape we know of");
        carry(ShopReadTest.item("ZORROS_CAPE"));
        assertTrue(stopped(gold).isPresent());
        assertTrue(stopped(gold).isEmpty(), "the second click claims");
        assertTrue(stopped("Bulk Claim").isEmpty(), "answered for the others too");
        assertTrue(warns(), "the panel still says it");
        game.accept(new Facts.MenuClosed(1));
        open(GOLD, BULK);
        assertTrue(stopped("Bulk Claim").isPresent(), "a new visit is a new question");
    }
}
