package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.*;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.everyday.Cakes.*;
import static io.github.maltenn.skyblockultimate.features.everyday.CakeReadTest.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.*;
import java.nio.file.Path;
import java.time.Instant;
import java.util.stream.IntStream;
import org.junit.jupiter.api.io.TempDir;

class CakesTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Instant now = CakeBookTest.START.minusSeconds(30);
    private final List<Map<String, Object>> added = new ArrayList<>(), claims = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();
    private static final Setting<Boolean> ENABLED = Setting.toggle("everyday.cakes.enabled", true);

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().stream()
                .map(m -> new ModuleDescriptor(m.id(), m.dependsOn(), m.features().stream()
                        .filter(f -> f.id().value().equals("everyday.cakes")).toList()))
                .toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        assertFalse(settings.get(REMINDER) || settings.get(LAST_CALL), "off until the player asks");
        settings.set(REMINDER, true);
        settings.set(LAST_CALL, true);
        values = game.session().values();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        travel("hub");
        game.services().triggers().listen(Id.of("everyday.cake_added"), added::add);
        game.services().triggers().listen(Id.of("everyday.cake_claimed"), claims::add);
        values.observe(ValueKey.of("sbu.alert.line", String.class), value -> value.ifPresent(lines::add));
    }

    @AfterEach void healthy() {
        assertEquals(List.of(), game.errors());
        assertTrue(game.alerts().isEmpty(), () -> game.alerts().toString());
    }

    private void travel(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void enable(boolean enabled) {
        settings.set(ENABLED, enabled);
        game.kernel().features().refresh();
    }

    private void inventory(SkyblockItem... items) {
        var slots = new HashMap<Integer, SkyblockItem>();
        for (int i = 0; i < items.length; i++) slots.put(i, items[i]);
        game.kernel().events().post(new InventorySnapshot(slots));
    }

    private Menu open(String title, int... years) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, Arrays.stream(years).mapToObj(year ->
                new SlotItem(year, "minecraft:cake", "NEW_YEAR_CAKE", 1,
                        GameText.of("New Year Cake (Year " + year + ")"), List.of())).toList()));
        return menu();
    }

    private Menu menu() {
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private String panel(SkyblockItem... items) {
        var panels = game.services().menuPanels();
        var layout = new ElementLayout(new FixedWidthMeasurer());
        if (panels.update(new MenuContents(Optional.of(menu()), List.of(items)), Themes.MODERN, layout).height() == 0)
            return "";
        var canvas = new TextCanvas(120, 80);
        panels.drawList().replay(canvas);
        return canvas.toString().replace(" ", "").replace(".", "");
    }

    @Test void collectionAndViews() {
        inventory();
        open("New Year Cake Bag");
        var cakes = IntStream.rangeClosed(1, 51).mapToObj(CakeReadTest::cake).toArray(SkyblockItem[]::new);
        var card = panel(cakes);
        assertTrue(card.contains("Owned51/530"), card);
        assertEquals(51L, values.get(COUNT).orElseThrow());
        assertEquals(479L, values.get(MISSING).orElseThrow());
        assertTrue(added.isEmpty());
        inventory(cake(300), bag(52));
        assertEquals(List.of(Map.of("year", 300, "place", "inventory")), added);
        assertTrue(panel(cakes).contains("Notinthebag1"));
        settings.set(BAG_PANEL, false);
        assertEquals("", panel(cakes));
        settings.set(BAG_PANEL, true);
        assertTrue(panel(cakes).contains("Notinthebag1"));
        travel("dynamic");
        inventory(cake(300), bag(52));
        assertEquals(1, added.size());
        assertTrue(lines.isEmpty());
        var page = open("Auctions: \"New Year Cake\"", 1, 52);
        assertEquals("auctions_browser", page.type());
        var overlays = game.services().slotOverlays();
        assertTrue(overlays.menuSlotDecoration(page.items().getFirst(), page).isEmpty());
        var green = overlays.menuSlotDecoration(page.items().getLast(), page).orElseThrow();
        assertEquals(0x403adf86, green.highlight().orElseThrow());
        assertEquals("52", green.text().orElseThrow());
        assertTrue(panel().contains("Missinghere1"), this::panel);
        assertTrue(panel().contains("OpenyourCakeBagtoupdate"), this::panel);
        settings.set(OWNED, true);
        assertTrue(overlays.menuSlotDecoration(page.items().getFirst(), page).isPresent());
        settings.set(AH_PANEL, false);
        assertEquals("", panel());
        settings.set(AH_PANEL, true);
        open("BIN Auction View", 52);
        assertTrue(panel().contains("Year52Missing"), this::panel);
        open("Chest");
        assertFalse(overlays.hasMenuSlotProviders());
        open("Auctions Browser", 52);
        enable(false);
        assertTrue(game.services().menuPanels().isEmpty());
        assertFalse(overlays.hasMenuSlotProviders());
        for (var key : List.of(COUNT, MISSING, NEWEST, IN_BAG)) assertTrue(values.get(key).isEmpty());
        assertTrue(values.get(CLAIMED).isEmpty());
    }

    @Test void loadingAndReplacement() {
        open("Chest");
        panel(cake(10));
        assertTrue(values.get(COUNT).isEmpty());
        travel("dynamic");
        game.accept(new Facts.MenuClosed(1));
        open("Chest");
        panel(cake(10));
        open("Ender Chest (5/5)");
        panel(cake(20));
        panel();
        assertEquals(2L, values.get(COUNT).orElseThrow());
        panel(bag(3));
        assertEquals(1L, values.get(COUNT).orElseThrow());
        assertEquals(3L, values.get(IN_BAG).orElseThrow());
    }

    private void at(int seconds) {
        now = CakeBookTest.START.plusSeconds(seconds);
        game.ticks(21);
    }

    @Test void reminderAndClaim() {
        inventory(cake(1));
        at(0);
        assertEquals(List.of("New Year Cake: visit the Baker"), lines);
        assertEquals(false, values.get(CLAIMED).orElseThrow());
        game.ticks(100);
        travel("dynamic");
        enable(false);
        enable(true);
        at(100);
        assertEquals(1, lines.size());
        chat("You claimed a New Year Cake!");
        chat("You claimed a New Year Cake!");
        assertEquals(List.of(Map.of("year", 531)), claims);
        assertTrue(values.get(CLAIMED).orElseThrow());
        at(3000);
        assertEquals(1, lines.size());
        at(3600);
        assertTrue(values.get(CLAIMED).isEmpty());
    }

    @Test void lastCallOnce() {
        inventory(cake(1));
        at(0);
        at(2999);
        assertEquals(1, lines.size());
        at(3000);
        game.ticks(100);
        enable(false);
        enable(true);
        at(3300);
        assertEquals(List.of("New Year Cake: visit the Baker", "New Year Cake: 10 min left"), lines);
    }

    /** Joining in the last minutes: the real time left, and one line, because a second one would hide the first. */
    @Test void aLateLastCallSaysTheRealTime() {
        inventory(cake(1));
        at(3420);
        assertEquals(List.of("New Year Cake: 3 min left"), lines);
        at(3425);
        assertEquals(1, lines.size());
    }

    @Test void nonCollectorAndBaker() {
        inventory();
        at(0);
        at(3000);
        assertTrue(lines.isEmpty());
        open("Baker");
        assertTrue(values.get(CLAIMED).orElseThrow());
        assertEquals(1, claims.size());
    }

    @Test void currentCakeAlsoClaims() {
        inventory();
        at(0);
        inventory(cake(531));
        assertEquals(1, claims.size());
        assertTrue(lines.isEmpty());
    }

    @Test void bagBeforeCapturedSlotsAndSilentSettings() {
        open("(2/6) Accessory Bag");
        assertEquals("", panel(bag(51)));
        assertEquals(51L, values.get(IN_BAG).orElseThrow());
        settings.set(REMINDER, false);
        settings.set(LAST_CALL, false);
        inventory(cake(1));
        at(0);
        at(3000);
        assertTrue(lines.isEmpty());
        assertFalse(values.get(CLAIMED).orElseThrow());
        enable(false);
        assertTrue(values.get(CLAIMED).isEmpty());
    }

    @Test void profiles() {
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16");
        inventory(cake(1));
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17");
        assertTrue(values.get(COUNT).isEmpty());
        inventory(cake(2), cake(3));
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16");
        assertEquals(1L, values.get(COUNT).orElseThrow());
        assertTrue(added.isEmpty());
    }

    @Test void recordedBag() throws Exception {
        var recording = Recording.read(Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz"));
        game.play(new Recording(recording.facts().stream().filter(t -> t.tick() == 12019).toList()));
        assertEquals("(2/6) Accessory Bag", menu().title());
        assertEquals(51L, values.get(IN_BAG).orElseThrow());
    }

    @Test void aChestOnAVisitedIslandHoldsTheOwnersCakes() {
        travel("dynamic");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK GUEST"), List.of()));
        open("Chest");
        panel(cake(10));
        assertTrue(values.get(COUNT).isEmpty());
    }
}
