package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaTimes.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.command.ShareRegistry.Press;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DianaTimesTest {
    @TempDir Path folder;
    private static final ValueKey<String> MESSAGE = ValueKey.of("sbu.alert.line", String.class);
    private final List<Map<String, Object>> ends = new ArrayList<>();
    private final List<Map<String, Object>> starts = new ArrayList<>();
    private long now = 1750000000000L;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private int id = 1;

    private void setup(boolean all) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("world.diana_times"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), all ? module : only);
        game.showEveryCard();
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 64, 0)); }
        });
        game.services().triggers().listen(STARTED, starts::add);
        game.services().triggers().listen(ENDED, ends::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/17/26 mini1A"))));
        scan();
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertFalse(game.alerts().stream().anyMatch(s -> s.startsWith("chat ")));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false, List.of()));
    }

    private void scan(SeenEntity... rows) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(rows)));
    }

    private void tag(String name, int hp) {
        scan(new SeenEntity(id, SeenEntity.MOB, "", 3, 64, 0, .6, 2),
                new SeenEntity(id + 1, SeenEntity.NAME_TAG, "[Lv90] " + name + " " + hp + "M/40M❤",
                        3, 66, 0, .5, 1));
    }

    private void kill(long elapsed) {
        now += elapsed;
        scan(new SeenEntity(id, SeenEntity.DEAD, "", 3, 64, 0, 0, 0));
        id += 2;
    }

    private void start() {
        chat("Oi! You dug out a Minos Inquisitor!");
        tag("Minos Inquisitor", 40);
        now += 1200;
        tag("Minos Inquisitor", 30);
    }

    private String hud() {
        game.hud().setExpanded(true);
        var canvas = new TextCanvas(200, 100);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    @Test
    void fightAndRecords() {
        setup(false);
        settings.set(DianaTimes.RECORD_ALERT, true);
        start();
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        assertEquals("fight", values.get(STATE).orElseThrow());
        assertEquals(List.of(Map.of("kind", "minos_inquisitor", "owner", "own")), starts);
        now += 500;
        game.ticks(2);
        assertEquals(5L, values.get(TIME).orElseThrow());
        assertTrue(hud().contains("0.5s"));
        kill(3500);
        assertEquals("Inquisitor 4.0s · first time", values.get(MESSAGE).orElseThrow());
        assertEquals(1, ends.size());
        assertEquals(40L, ends.getFirst().get("average_tenths"));
        assertEquals(40L, values.get(LAST_TIME).orElseThrow());
        assertTrue(values.get(KIND).isEmpty());
        start();
        assertEquals(40L, values.get(BEST).orElseThrow());
        kill(3000);
        assertTrue(game.alerts().isEmpty());
        start();
        kill(2000);
        assertEquals(List.of("title New best 2.0s", "sound LEVEL_UP"), game.alerts());
        now += 10001;
        game.ticks(11);
        assertFalse(hud().contains("Average"));
    }

    @Test
    void question() {
        setup(false);
        chat("What a surprise! You dug out a Sphinx!");
        tag("Sphinx", 40);
        assertEquals("ready", values.get(STATE).orElseThrow());
        now += 48000;
        tag("Sphinx", 32);
        kill(22000);
        assertEquals("Sphinx 22.0s · first time · alive 1m 10s", values.get(MESSAGE).orElseThrow());
    }

    @Test
    void vanishedAndLeaving() {
        setup(false);
        start();
        now += 5100;
        scan();
        assertEquals("suspended", values.get(STATE).orElseThrow());
        now += 16000;
        game.ticks(11);
        assertTrue(values.get(STATE).isEmpty());
        id += 2;
        start();
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "garden", null));
        assertTrue(values.get(KIND).isEmpty());
        assertTrue(ends.isEmpty());
        assertTrue(values.get(MESSAGE).isEmpty());
    }

    @Test
    void nearby() {
        setup(false);
        tag("Sphinx", 20);
        kill(1000);
        assertTrue(ends.isEmpty());
        settings.set(OTHERS, true);
        tag("Sphinx", 20);
        kill(1000);
        assertEquals("other", ends.getFirst().get("owner"));
        assertEquals(-1L, ends.getFirst().get("best_tenths"));
        assertTrue(values.get(MESSAGE).isEmpty());
    }

    @Test
    void hiddenAndSeparateProfiles() {
        setup(false);
        settings.set(HUD, false);
        settings.set(LINE, false);
        chat("You are playing on profile: Apple");
        chat("Profile ID: 00000000-0000-0000-0000-000000000001");
        scan();
        start();
        assertFalse(hud().contains("Average"));
        kill(1000);
        assertEquals(10L, ends.getFirst().get("best_tenths"));
        assertTrue(values.get(MESSAGE).isEmpty());
        chat("You are playing on profile: Banana");
        chat("Profile ID: 00000000-0000-0000-0000-000000000002");
        scan();
        start();
        assertTrue(values.get(BEST).isEmpty());
        kill(2000);
        assertEquals(20L, ends.getLast().get("best_tenths"));
    }

    @Test
    void uncertainOneHitAndExtraName() {
        setup(false);
        settings.set(DianaRare.EXTRA_NAMES, "Gaia Construct");
        chat("Uh oh! You dug out a Gaia Construct!");
        tag("Gaia Construct", 40);
        kill(400);
        assertEquals("Rare creature under 0.4s · maybe yours", values.get(MESSAGE).orElseThrow());
        assertEquals("other_rare", values.get(LAST).orElseThrow());
        assertTrue(values.get(LAST_TIME).isEmpty());
        assertEquals(-1L, ends.getFirst().get("tenths"));
        assertEquals(1L, ends.getFirst().get("kills"));
    }

    @Test
    void avoidDuplicateName() {
        setup(true);
        settings.set(DianaShare.NOTIFY, false);
        settings.set(DianaRare.ALERT_END, true);
        start();
        kill(4000);
        assertTrue(values.get(MESSAGE).orElseThrow().startsWith("4.0s"));
        settings.set(Setting.toggle("world.diana_rare.enabled", true), false);
        start();
        kill(3000);
        assertTrue(values.get(MESSAGE).orElseThrow().startsWith("Inquisitor 3.0s"));
    }

    private final List<String> sent = new ArrayList<>();

    /** The player presses the Share key with its card on screen. */
    private Press share() {
        now += 1000;
        return game.services().shareOffers().press(true, sent::add);
    }

    @Test
    void oneKeySharesAMeasuredKill() {
        setup(false);
        game.services().shareOffers().setKey("G");
        start();
        kill(48200);
        assertEquals(Press.SENT, share());
        assertEquals(List.of("pc Minos Inquisitor killed in 48.2s"), sent);
        start();
        kill(72000);
        assertEquals("Minos Inquisitor killed in 1m 12s", game.services().shareOffers().next().orElseThrow().text());
        now += 20000;
        game.ticks(10);
        assertTrue(game.services().shareOffers().next().isEmpty());
        // Not yours, or not measured from the first hit: nothing to tell.
        settings.set(OTHERS, true);
        tag("Sphinx", 20);
        now += 1000;
        tag("Sphinx", 10);
        kill(1000);
        assertTrue(game.services().shareOffers().next().isEmpty());
        settings.set(DianaTimes.SHARE, false);
        start();
        kill(5000);
        assertTrue(game.services().shareOffers().next().isEmpty());
    }
}
