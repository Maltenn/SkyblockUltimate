package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.ClockPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.*;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EnchantedClockTest {
    private static final String APPLE = "00000000-0000-0000-0000-000000000001";
    private static final String TITLE = "Enchanted Time Clock";
    private static final String USE = "TIME WARP! You have successfully warped time for your ";
    private Instant now = Instant.ofEpochSecond(180000);
    private ReplayHarness game;
    private final List<String> events = new ArrayList<>();
    @TempDir Path folder;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().startsWith("everyday.clock_")) events.add(id.value() + " " + fields.get("boost"));
        });
        profile();
    }

    private void profile() {
        chat("You are playing on profile: Apple");
        chat("Profile ID: " + APPLE);
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void open(String title) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
    }

    private void items(SlotItem... items) {
        game.accept(new Facts.MenuContents(1, List.of(items)));
    }

    private static SlotItem item(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:paper", null, 1, GameText.of(name),
                List.of(lore).stream().map(GameText::of).toList());
    }

    private static SlotItem charging(int slot, String name, String duration) {
        return item(slot, name, "§7Status: §c§lCHARGING", "On cooldown: " + duration);
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private <T> T get(ValueKey<T> key) {
        return game.session().values().get(key).orElse(null);
    }

    private Long left(String id) {
        return get(ValueKey.of("everyday.clock_" + id + "_left", Long.class));
    }

    private List<String> lines() {
        return game.said().stream().filter(line -> line.contains("Clock ready")).toList();
    }

    private String panel() {
        var panels = game.services().menuPanels();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(120, 100);
        panels.drawList().replay(canvas);
        return canvas.toString().replace(" ", "");
    }

    @Test void confirmationsOnly() {
        chat("Player: " + USE + "forges!");
        chat(USE + "Greenhouse!");
        assertNull(get(EnchantedClock.READY));
        assertTrue(events.isEmpty());
        for (String line : ClockPatterns.USED.examples()) {
            var text = new GameText(line, "§6§l" + line.replace("! You", "! §r§aYou"));
            game.accept(new Facts.Chat(text, false));
        }
        for (String id : List.of("chocolate_factory", "minions", "forge", "aging", "pet_training", "pet_sitter")) {
            assertEquals(172800L, left(id));
        }
        assertEquals(6, events.size());
        assertTrue(events.contains("everyday.clock_used Forge"));
        assertNull(get(EnchantedClock.VIEW));
    }

    @Test void readsPartialContentsAndMovedSlotsOnlyInClock() {
        for (String title : List.of("Enchanted Clock", "Chest")) {
            open(title);
            items(item(1, "Forge", "Status: READY"));
            assertNull(get(EnchantedClock.READY));
            game.accept(new Facts.MenuClosed(1));
        }
        open(TITLE);
        items(charging(43, "The Forge", "20 hours"));
        assertEquals(75600L, left("forge"));
        assertNull(get(EnchantedClock.VIEW));
        items(item(17, "Kat", "Status: PROBLEM"), item(22, "Fann", "Status: READY"),
                charging(3, "Greenhouse", "41 minutes"), charging(2, "Minions", "1 hour"),
                item(45, "Mystery", "Status: READY"), item(46, "Decoration", "On cooldown: 1 hour"));
        advance(0);
        assertEquals(1L, get(EnchantedClock.READY));
        assertEquals(0L, left("pet_training"));
        assertNull(left("pet_sitter"));
        assertEquals(7200L, left("minions"));
        assertEquals("Greenhouse", get(EnchantedClock.NEXT));
        assertEquals(2460L, get(EnchantedClock.NEXT_LEFT));
        assertEquals(182460L, get(EnchantedClock.NEXT_AT));
        assertTrue(get(EnchantedClock.DETAILS).toString().contains("Forge"));
        assertFalse(get(EnchantedClock.DETAILS).toString().contains("Mystery"));
        String text = panel();
        assertTrue(text.contains("Mystery") && text.contains("Problem") && !text.contains("Decoration"), text);
        assertTrue(lines().isEmpty());
        items(charging(15, "Forge", "1 minute"));
        assertEquals(60L, left("forge"));
    }

    @Test void unknownTimesAndProblemCannotAnnounce() {
        open(TITLE);
        for (String bad : List.of("2 days", "5 seconds", "1 hour 2 minutes", "999999999999 minutes")) {
            items(charging(3, "Forge", bad));
            assertNull(left("forge"));
        }
        items(charging(1, "Forge", "1,200 minutes"));
        assertEquals(72000L, left("forge"));
        items(item(1, "Forge", "Status: PROBLEM"));
        advance(73000);
        assertNull(get(EnchantedClock.VIEW));
        assertTrue(lines().isEmpty());
    }

    @Test void precisionAndContradictions() {
        chat(USE + "forges!");
        advance(900);
        open(TITLE);
        items(charging(1, "Forge", "47 hours"));
        assertEquals(171900L, left("forge"));
        items(charging(1, "Forge", "20 hours"));
        assertEquals(75600L, left("forge"));
        items(item(1, "Forge", "Status: READY"));
        advance(0);
        assertEquals(0L, left("forge"));
        assertEquals(1, lines().size());
    }

    @Test void sameMinuteAndWarp() {
        chat(USE + "forges!");
        advance(25);
        chat(USE + "minions!");
        advance(172775);
        assertTrue(lines().isEmpty());
        advance(25);
        assertEquals(1, lines().size());
        assertTrue(lines().getFirst().contains("Clock ready · Forge, Minions"));
        assertEquals(4, events.size());
        game.warp("mini2", "mining_3", "Apple", APPLE);
        advance(1);
        assertEquals(2L, get(EnchantedClock.READY));
        assertEquals(1, lines().size());
    }

    @Test void offlineAndDuringWarp() {
        open(TITLE);
        items(charging(1, "Forge", "1 minute"), charging(2, "Minions", "1 minute"),
                charging(3, "Greenhouse", "41 minutes"));
        game.services().flush();
        now = now.plusSeconds(100);
        start();
        // The card of a new session would tell it instead: WaitingTest and SessionCardTest.
        game.kernel().settings().set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("everyday.waiting.enabled", true), false);
        advance(1);
        assertEquals(1, lines().size());
        now = now.plusSeconds(3000);
        game.warp("mini2", "garden", "Apple", APPLE);
        advance(0);
        assertEquals(2, lines().size());
        assertTrue(lines().getLast().endsWith("Greenhouse"));
        game.warp("mini3", "hub", "Apple", APPLE);
        advance(1);
        assertEquals(2, lines().size());
    }

    @Test void lateProfileAndSwitches() {
        chat(USE + "forges!");
        chat("You are playing on profile: Pear");
        assertNull(left("forge"));
        open(TITLE);
        items(charging(1, "Greenhouse", "0 minutes"), charging(2, "Minions", "0 minutes"));
        game.kernel().settings().set(EnchantedClock.MINIONS, false);
        advance(1);
        assertTrue(lines().isEmpty());
        chat("Profile ID: 00000000-0000-0000-0000-000000000002");
        advance(1);
        assertNull(left("minions"));
        assertEquals(1, lines().size());
        assertTrue(lines().getFirst().endsWith("Greenhouse"));
        game.kernel().settings().set(EnchantedClock.MINIONS, true);
        game.kernel().settings().set(EnchantedClock.CARD, false);
        advance(1);
        assertNull(get(EnchantedClock.VIEW));
        assertEquals(2L, get(EnchantedClock.READY));
        assertEquals(1, lines().size());
        profile();
        assertEquals(172797L, left("forge"));
        assertNull(left("greenhouse"));
    }

    @Test void hoursWaitToUpperBound() {
        open(TITLE);
        items(charging(1, "Forge", "1 hour"));
        advance(3600);
        assertNotNull(get(EnchantedClock.VIEW));
        advance(3599);
        assertTrue(lines().isEmpty());
        advance(1);
        assertEquals(1, lines().size());
    }

    @Test void earlyMenuMergesWithSavedExactTime() {
        chat(USE + "forges!");
        advance(900);
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "mining_3", null));
        open(TITLE);
        items(charging(30, "Forge", "47 hours"), item(11, "Kat", "Status: READY"));
        profile();
        advance(1);
        assertEquals(171899L, left("forge"));
        assertEquals(0L, left("pet_sitter"));
        assertTrue(lines().isEmpty());
    }

    @Test void switchingAlertsBackOnDoesNotRepeatNews() {
        var settings = game.kernel().settings();
        settings.set(EnchantedClock.ALERT, false);
        open(TITLE);
        items(charging(1, "Forge", "1 minute"));
        advance(60);
        assertEquals(List.of("everyday.clock_ready Forge"), events);
        settings.set(EnchantedClock.ALERT, true);
        settings.set(EnchantedClock.SOUND, true);
        advance(1);
        assertTrue(lines().isEmpty());
        chat(USE + "forges!");
        advance(172800);
        assertEquals(1, lines().size());
        assertTrue(game.alerts().contains("sound PING"));
    }

    private List<String> again() {
        return game.said().stream().filter(line -> line.contains("Clock still ready")).toList();
    }

    @Test void namesAWaitingChargeAgainUntilItIsUsed() {
        game.kernel().settings().set(EnchantedClock.REPEAT, 10L);
        open(TITLE);
        items(charging(1, "Forge", "1 minute"), item(2, "Minions", "Status: PROBLEM"));
        advance(60);
        advance(599);
        assertEquals(1, lines().size());
        assertTrue(again().isEmpty());
        game.warp("mini2", "mining_3", "Apple", APPLE);
        advance(2);
        assertEquals(1, again().size(), "a warp does not start the wait again");
        assertTrue(again().getFirst().endsWith("Clock still ready · Forge"), again().toString());
        advance(600);
        assertEquals(2, again().size());
        chat(USE + "forges!");
        advance(1200);
        assertEquals(2, again().size());
        assertEquals(1, lines().size());
    }

    @Test void damagedRows() {
        assertTrue(ClockCharge.load("broken\nREADY,2,true,false,Forge\nCHARGING,0,false,false,Kat\n"
                + "CHARGING,abc,false,true,Minions\nPROBLEM,0,false,no,Fann", 100).isEmpty());
    }
}
