package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class IslandBeaconTest {
    @TempDir Path folder;
    private Instant now = Instant.ofEpochSecond(100000);
    private ReplayHarness game;
    private Values values;
    private final List<String> events = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.kernel().settings().set(IslandBeacon.CHAT, true);
        values = game.session().values();
        island("dynamic");
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().startsWith("everyday.beacon_")) {
                events.add(id.value().substring("everyday.beacon_".length()) + " "
                        + (fields.containsKey("stat") ? fields.get("seconds_left") + " " + fields.get("stat")
                        : fields.get("seconds_since")));
            }
        });
        profile("Apple", 1);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void island(String name) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, name, null));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void profile(String name, int id) {
        chat("You are playing on profile: " + name);
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private void open(String title, String item, String... lines) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(38, "minecraft:paper", null, 1,
                GameText.of(item), List.of(lines).stream().map(GameText::of).toList()))));
    }

    private void power(String time) {
        open("Beacon V", "Fuel", "Power: " + time, "Current Stat: +5 ✯ Magic Find");
        close();
    }

    private void close() {
        game.accept(new Facts.MenuClosed(1));
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private void restart(long seconds) {
        game.services().flush();
        healthy();
        now = now.plusSeconds(seconds);
        start();
        advance(0);
    }

    @Test
    void hudAndThresholdsOnOtherIslands() {
        power("1d 4h");
        assertTrue(values.get(IslandBeacon.KNOWN).orElseThrow());
        assertEquals(5L, values.get(IslandBeacon.TIER).orElseThrow());
        assertEquals(200800L, values.get(IslandBeacon.ENDS_AT).orElseThrow());
        assertEquals(Ui.card(Ui.keyRow("Beacon", "1d 4h left · +5 Magic Find", Tone.NEUTRAL)), IslandBeacon.content(values));
        game.kernel().settings().set(IslandBeacon.SHOW_STAT, false);
        assertEquals(Ui.card(Ui.keyRow("Beacon", "1d 4h left", Tone.NEUTRAL)), IslandBeacon.content(values));
        island("hub");
        advance(79320);
        assertEquals(Ui.card(Ui.row("Beacon", "5h 58m left", Tone.WARNING)), IslandBeacon.content(values));
        assertEquals(79320L, values.get(IslandBeacon.READ_AGO).orElseThrow());
        advance(1);
        advance(21479);
        advance(5);
        assertEquals(Ui.card(Ui.row("Beacon", "Empty", Tone.DANGER)), IslandBeacon.content(values));
        assertTrue(values.get(IslandBeacon.ENDS_AT).isEmpty());
        assertEquals(List.of("read 100800 +5 ✯ Magic Find", "low 21480 +5 ✯ Magic Find", "empty 0"), events);
        assertEquals(List.of("title Beacon low · 5h 58m", "sound BELL", "chat [SBU] Beacon power: 5h 58m left",
                "title Beacon out of power", "sound PING", "chat [SBU] Your island Beacon ran out of power just now"),
                game.alerts());
        game.kernel().settings().set(IslandBeacon.HUD, false);
        assertEquals(Element.EMPTY, IslandBeacon.content(values));
    }

    @Test
    void wrongIslandAndBingo() {
        island("hub");
        power("1s");
        assertFalse(values.get(IslandBeacon.KNOWN).orElseThrow());
        island("dynamic");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Ⓑ Bingo"))));
        power("2s");
        advance(5);
        assertEquals(Element.EMPTY, IslandBeacon.content(values));
        assertTrue(events.isEmpty());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void mutedInMenuAndBySettings() {
        open("Beacon", "Power", "Power: 3s");
        advance(1);
        advance(2);
        close();
        assertEquals(List.of("read 3 ", "low 2 ", "empty 0"), events);
        var settings = game.kernel().settings();
        settings.set(IslandBeacon.TITLE, false);
        settings.set(IslandBeacon.SOUND, false);
        settings.set(IslandBeacon.CHAT, false);
        power("1h");
        advance(1);
        advance(3600);
        assertEquals(6, events.size());
        assertEquals("empty 1", events.getLast());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void offlineExpiryReminderAndRefill() {
        power("1h");
        restart(7200);
        advance(1);
        assertEquals(List.of("title Beacon out of power", "sound PING",
                "chat [SBU] Your island Beacon ran out of power 1h ago"), game.alerts());
        open("Beacon", "Fuel", "No power!");
        close();
        advance(1);
        profile("Pear", 2);
        profile("Apple", 1);
        advance(1);
        assertEquals(3, game.alerts().size());
        restart(60);
        assertEquals(List.of("chat [SBU] Island Beacon has no power"), game.alerts());
        power("5m");
        advance(1);
        advance(299);
        assertEquals("empty 0", events.getLast());
        assertEquals(7, game.alerts().size());
    }

    @Test
    void lateIdAndSelectedStat() {
        power("8h");
        chat("You are playing on profile: Pear");
        assertTrue(values.get(IslandBeacon.STATE).isEmpty());
        power("2d");
        profile("Pear", 2);
        advance(20);
        open("Profile Stat Upgrades", "Strength", "Currently selected!");
        close();
        assertEquals(20L, values.get(IslandBeacon.READ_AGO).orElseThrow());
        restart(10);
        assertEquals(28770L, values.get(IslandBeacon.SECONDS_LEFT).orElseThrow());
        assertEquals("+5 ✯ Magic Find", values.get(IslandBeacon.STAT).orElseThrow());
        profile("Pear", 2);
        assertEquals(172770L, values.get(IslandBeacon.SECONDS_LEFT).orElseThrow());
        assertEquals("Strength", values.get(IslandBeacon.STAT).orElseThrow());
    }

    @Test
    void thresholdChangesImmediately() {
        var settings = game.kernel().settings();
        settings.set(IslandBeacon.WARN_HOURS, 0L);
        settings.set(IslandBeacon.LOW_ALERT, false);
        settings.set(IslandBeacon.EMPTY_ALERT, false);
        power("1h");
        advance(1);
        assertEquals("active", values.get(IslandBeacon.STATE).orElseThrow());
        settings.set(IslandBeacon.WARN_HOURS, 1L);
        assertEquals("low", values.get(IslandBeacon.STATE).orElseThrow());
        advance(3599);
        assertEquals(3, events.size());
        assertTrue(game.alerts().isEmpty());
    }

    /** Hypixel opens a new connection on every island change. */
    private void warp() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "mining_3", null));
        profile("Apple", 1);
    }


    @Test
    void warpDoesNotRepeatTheJoinReminder() {
        power("1s");
        advance(5);
        restart(100);
        String reminder = "chat [SBU] Island Beacon has no power";
        assertEquals(1, game.alerts().stream().filter(reminder::equals).count());
        warp();
        advance(1);
        assertEquals("empty", values.get(IslandBeacon.STATE).orElseThrow());
        assertEquals(1, game.alerts().stream().filter(reminder::equals).count());
    }

    @Test
    void theBeaconOfAVisitedIslandIsNotYours() {
        power("1d 4h");
        advance(1);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK GUEST"), List.of()));
        power("2s");
        advance(5);
        assertEquals(1, events.size(), events.toString());
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
        assertTrue(values.get(IslandBeacon.ENDS_AT).orElseThrow() > 100000);
    }

    @Test
    void theChosenEffectIsMarked() {
        for (String line : List.of("Active stat boost!", "Click to select!")) {
            open("Profile Stat Upgrades", "Strength", line);
            var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
            assertEquals(line.startsWith("Active"), game.services().slotOverlays()
                    .menuSlotDecoration(menu.items().getFirst(), menu).flatMap(d -> d.highlight().stream().boxed().findFirst())
                    .isPresent());
            close();
        }
    }
}
