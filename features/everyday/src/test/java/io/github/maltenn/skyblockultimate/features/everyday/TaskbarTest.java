package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TaskbarTest {
    private Instant now = Instant.parse("2026-12-24T12:00:00Z");
    private ReplayHarness game;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var ids = List.of("everyday.timers", "everyday.sounds", "everyday.reminders", "everyday.party_invite");
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> ids.contains(f.id().value())).toList()));
        settings = game.kernel().settings();
        settings.set(SoundBoard.FLASH, true);
        warp("mini1");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void warp(String server) {
        game.warp(server, "hub", "Apple", "00000000-0000-0000-0000-000000000001");
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private void run(String command) {
        var result = game.services().modCommands().run(command);
        assertTrue(result.done(), result.text());
    }

    private void flashes(long expected) {
        assertEquals(expected, game.alerts().stream().filter("attention"::equals).count(), game.alerts().toString());
    }

    private void invite() {
        String rule = "-".repeat(53);
        game.accept(new Facts.Chat(GameText.of(rule + "\nAlex has invited you to join their party!\n"
                + "You have 60 seconds to accept. Click here to join!\n" + rule), false));
    }

    @Test
    void oncePerNoticeAcrossWarps() {
        run("timer 10s");
        run("remind 20s Tea");
        invite();
        flashes(1);
        warp("mini2");
        advance(10);
        flashes(2);
        advance(10);
        flashes(3);
        warp("mini3");
        advance(30);
        flashes(3);
    }

    @Test
    void noAutomaticRunsLapsBestsOrSilentFinishes() {
        settings.set(Timers.B_START_CHAT, "go");
        settings.set(Timers.B_SECONDS, 10L);
        game.accept(new Facts.Chat(GameText.of("go"), false));
        run("timer pause b");
        run("timer pause b");
        run("timer start a");
        advance(5);
        run("timer lap a");
        advance(5);
        run("timer finish a");
        flashes(0);
        settings.set(Timers.ZERO_ALERT, false);
        run("timer 10s");
        advance(10);
        flashes(0);
    }

    @Test
    void triggerRestartReplacesTheManualRun() {
        settings.set(Timers.B_START_ON, "dungeon.blood_spawned");
        settings.set(Timers.B_RESTART, true);
        run("timer 10s");
        advance(5);
        game.services().triggers().fire(Id.of("dungeon.blood_spawned"), Map.of());
        game.ticks(1);
        advance(5);
        assertEquals(5L, game.session().values().get(Id.of("timers.b_seconds")).orElseThrow());
        advance(5);
        flashes(0);
    }

    @Test
    void onlyTheFirstPeriodWasStartedByThePlayer() {
        settings.set(Timers.B_REPEAT, true);
        run("timer 10s");
        advance(35);
        flashes(1);
        advance(10);
        flashes(1);
    }

    @Test
    void onlyVisibleIncomingMessagesOncePerBurst() {
        var chat = game.services().chatFilter();
        chat.decide("To [MVP+] Eisengolem: Boop!");
        chat.decide("From stash: coins");
        var hidden = chat.add(Id.of("test.hide"), line -> ChatFilter.Decision.HIDE);
        chat.decide("From nea89o: hiii");
        hidden.close();
        flashes(0);
        chat.decide("From [MVP+] Eisengolem: Boop!");
        flashes(1);
        chat.decide("From nea89o: hiii");
        warp("mini2");
        advance(4);
        chat.decide("From nea89o: hiii");
        flashes(1);
        advance(1);
        chat.decide("From nea89o: hiii");
        flashes(2);
    }

    @Test
    void switchOff() {
        settings.set(SoundBoard.FLASH, false);
        run("timer 10s");
        run("remind 10s Tea");
        invite();
        game.services().chatFilter().decide("From nea89o: hiii");
        advance(10);
        flashes(0);
    }

    @Test
    void featuresOff() {
        run("timer 10s");
        run("remind 10s Tea");
        for (String feature : List.of("timers", "sounds", "reminders", "party_invite")) {
            settings.set(Setting.toggle("everyday." + feature + ".enabled", true), false);
        }
        game.kernel().features().refresh();
        invite();
        game.services().chatFilter().decide("From nea89o: hiii");
        advance(10);
        flashes(0);
    }
}
