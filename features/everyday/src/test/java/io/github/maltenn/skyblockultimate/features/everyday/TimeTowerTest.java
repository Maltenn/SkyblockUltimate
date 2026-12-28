package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TimeTowerTest {
    @TempDir Path folder;
    private Instant now = Instant.ofEpochSecond(10000);
    private ReplayHarness game;
    private Values values;
    private final List<String> events = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.kernel().settings().set(TimeTower.CHAT, true);
        game.kernel().settings().set(TimeTower.FULL_REPEAT_MINUTES, 30L);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listenAll((id, fields) -> {
            if (id.value().startsWith("everyday.time_tower_")) events.add(id.value() + fields.get("charges"));
        });
        profile("Apple", 1);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void profile(String name, int id) {
        chat("You are playing on profile: " + name);
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private void menu(String... lines) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Chocolate Factory"), 54));
        game.accept(new Facts.MenuContents(1, List.of(TowerPatternsTest.item(lines))));
    }

    private void close() {
        game.accept(new Facts.MenuClosed(1));
    }

    private void advance(long seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private void row(String text, Tone tone) {
        assertEquals(Ui.card(Ui.keyRow("Time Tower", text, tone)), TimeTower.content(values));
    }

    @Test
    void deadlinesHudAndRepeat() {
        menu("Charges: 0/3", "Next Charge: 7h 40m", "Status: INACTIVE");
        close();
        assertTrue(values.get(TimeTower.KNOWN).orElseThrow());
        assertEquals(85200L, values.get(TimeTower.FULL_IN).orElseThrow());
        assertEquals(0L, values.get(TimeTower.ACTIVE).orElseThrow());
        row("0/3 charges · next in 7h 40m", Tone.NEUTRAL);
        advance(27600);
        assertEquals(List.of("everyday.time_tower_charge1"), events);
        assertTrue(game.alerts().isEmpty());
        game.kernel().settings().set(TimeTower.CHARGE_ALERT, true);
        advance(28800);
        assertEquals(List.of("chat [SBU] Time Tower charge ready · 2/3"), game.alerts());
        advance(10080);
        row("2/3 charges · next in 5h 12m", Tone.SUCCESS);
        advance(18720);
        row("3/3 charges · full", Tone.WARNING);
        assertEquals(0L, values.get(TimeTower.FULL_IN).orElseThrow());
        assertTrue(values.get(TimeTower.NEXT_CHARGE).isEmpty());
        assertEquals("everyday.time_tower_full3", events.getLast());
        assertTrue(game.alerts().containsAll(List.of("title Time Tower full", "sound BELL",
                "chat [SBU] Time Tower: 3/3 charges, use one now (/cf)")));
        int total = events.size();
        advance(1799);
        assertEquals(total, events.size());
        advance(1);
        assertEquals(total + 1, events.size());
        game.kernel().settings().set(TimeTower.HUD, false);
        assertEquals(Element.EMPTY, TimeTower.content(values));
    }

    @Test
    void activationAndBothExpiryPaths() {
        chat(TowerPatterns.ACTIVATED.examples().getFirst());
        advance(3600);
        assertFalse(values.get(TimeTower.KNOWN).orElseThrow());
        assertEquals(Element.EMPTY, TimeTower.content(values));
        assertTrue(events.isEmpty());
        menu("Charges: 3/3", "Status: INACTIVE");
        close();
        chat(TowerPatterns.ACTIVATED.examples().getFirst());
        assertEquals("everyday.time_tower_activated2", events.getLast());
        assertEquals(28800L, values.get(TimeTower.NEXT_CHARGE).orElseThrow());
        advance(1080);
        row("42m left", Tone.SUCCESS);
        assertTrue(game.alerts().isEmpty());
        advance(2520);
        assertEquals("everyday.time_tower_expired2", events.getLast());
        assertTrue(game.alerts().containsAll(List.of("title Time Tower ended", "sound PING",
                "chat [SBU] Time Tower ended: 2 charges left")));
        chat(TowerPatterns.EXPIRED.examples().getFirst());
        assertEquals(3, game.alerts().size());
        chat(TowerPatterns.ACTIVATED.examples().getFirst());
        chat(TowerPatterns.EXPIRED.examples().getFirst());
        assertEquals("everyday.time_tower_expired1", events.getLast());
    }

    @Test
    void mutedInMenuAndWhileActive() {
        game.kernel().settings().set(TimeTower.CHARGE_ALERT, true);
        menu("Charges: 2/3", "Next Charge: 5s");
        advance(5);
        assertTrue(events.contains("everyday.time_tower_full3"));
        menu("Charges: 2/3", "Next Charge: 5s", "Status: ACTIVE 45m");
        close();
        advance(1800);
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void settingsMuteAlertsButKeepTriggers() {
        var settings = game.kernel().settings();
        settings.set(TimeTower.FULL_ALERT, false);
        settings.set(TimeTower.EXPIRED_ALERT, false);
        menu("Charges: 2/3", "Next Charge: 1s");
        close();
        advance(1);
        chat(TowerPatterns.ACTIVATED.examples().getFirst());
        advance(3600);
        assertTrue(events.contains("everyday.time_tower_expired2"));
        settings.set(TimeTower.FULL_ALERT, true);
        settings.set(TimeTower.CHARGE_ALERT, true);
        settings.set(TimeTower.TITLE, false);
        settings.set(TimeTower.SOUND, false);
        settings.set(TimeTower.CHAT, false);
        advance(28800);
        assertEquals("everyday.time_tower_full3", events.getLast());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void profileSwitchDelayedIdAndOfflineCatchUp() {
        menu("Charges: 1/3", "Next Charge: 1h");
        close();
        chat("You are playing on profile: Banana");
        assertTrue(values.get(TimeTower.CHARGES).isEmpty());
        menu("Charges: 2/4", "Next Charge: 3h");
        close();
        profile("Banana", 2);
        profile("Apple", 1);
        assertEquals(1L, values.get(TimeTower.CHARGES).orElseThrow());
        game.services().flush();
        healthy();
        now = now.plusSeconds(72000);
        start();
        assertEquals(1L, values.get(TimeTower.WASTED).orElseThrow());
        row("3/3 charges · full", Tone.WARNING);
        profile("Banana", 2);
        row("4/4 charges · full", Tone.WARNING);
    }

    /** Hypixel opens a new connection on every island change. */
    private void warp() {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "mining_3", null));
        profile("Apple", 1);
    }


    @Test
    void warpDoesNotRepeatFull() {
        menu("Charges: 3/3", "Status: INACTIVE");
        close();
        long before = events.stream().filter("everyday.time_tower_full3"::equals).count();
        assertEquals(1, before);
        warp();
        advance(60);
        assertEquals(3L, values.get(TimeTower.CHARGES).orElseThrow());
        assertEquals(1, events.stream().filter("everyday.time_tower_full3"::equals).count());
        advance(1800);
        assertEquals(2, events.stream().filter("everyday.time_tower_full3"::equals).count());
    }

    @Test
    void oneChargeIsNotCharges() {
        menu("Charges: 2/3", "Status: INACTIVE");
        close();
        chat(TowerPatterns.ACTIVATED.examples().getFirst());
        advance(3600);
        assertTrue(game.alerts().contains("chat [SBU] Time Tower ended: 1 charge left"), game.alerts().toString());
    }
}
