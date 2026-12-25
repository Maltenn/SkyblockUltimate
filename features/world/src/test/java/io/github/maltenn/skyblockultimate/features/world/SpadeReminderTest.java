package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaBurrows.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SpadeReminderTest {
    private static final String FINISH = "You finished the Griffin burrow chain! (4/4)";
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private final List<Map<String, Object>> events = new ArrayList<>();
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Vec3 feet = new Vec3(.5, 70, .5);
    private long now;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.services().setParticles(new Particles() {
            public boolean available() { return true; }
            public boolean sentAvailable() { return true; }
            public Subscription watch(Set<String> types) { return () -> {}; }
        });
        game.services().triggers().listen(SPADE_TRIGGER, events::add);
        game.warp("mini1A", "hub", "Apple", PROFILE);
        values.publish(SkyblockValues.HELD_ITEM).set(SpadeCheckTest.item("ANCESTRAL_SPADE", ""));
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }
    private void ticks(int n) { now += 50L * n; game.ticks(n); }
    private boolean due() { return values.get(SPADE_DUE).orElse(false); }

    private void cast() {
        game.kernel().events().post(new ItemUsed(SpadeCheckTest.item("ANCESTRAL_SPADE", ""),
                feet.add(0, 1.62, 0), new Vec3(1, 0, 0), now));
    }

    private void mark(int blocks) {
        Vec3 home = feet;
        feet = home.add(blocks, 0, 0);
        ticks(4);
        for (int puff = 0; puff < 2; puff++) {
            ticks(10);
            for (String type : List.of(BurrowParticles.ENCHANT, BurrowParticles.TREASURE))
                for (int i = -2; i <= 2; i++)
                    game.kernel().events().post(new ParticleSeen(type, feet.add(i * .18, .1, 0), now));
        }
        feet = home;
        ticks(4);
        assertEquals(1L, values.get(KNOWN).orElseThrow());
    }

    @Test void oncePerFinishWithAnEarlierCastAndTwoChains() {
        cast();
        chat(FINISH);
        ticks(29);
        assertFalse(due());
        ticks(1);
        assertTrue(due());
        ticks(100);
        assertEquals(List.of(Map.of("length", 4)), events);
        assertEquals(List.of("world.diana_burrows line: Chain done · use your spade"), game.said());
        assertTrue(game.alerts().isEmpty());
        chat("You dug out a Griffin Burrow! (7/8)");
        assertFalse(due());
        settings.set(SPADE_SOUND, true);
        chat("You finished the Griffin burrow chain! (8/8)");
        ticks(30);
        assertEquals(Map.of("length", 8), events.get(1));
        assertEquals(List.of("sound PING"), game.alerts());
        cast();
        assertFalse(due());
    }

    @Test void partialDigAndPlayerQuotesAreSilent() {
        chat("You dug out a Griffin Burrow! (3/4)");
        chat("Bob: " + FINISH);
        chat("You dug out a Griffin Burrow!");
        ticks(40);
        assertTrue(events.isEmpty());
        chat("You completed a burrow chain!");
        ticks(30);
        assertEquals(List.of(Map.of()), events);
    }

    @Test void quickCastCancelsEvenWithoutGuesses() {
        for (boolean enabled : List.of(true, false)) {
            settings.set(GUESS, enabled);
            chat(FINISH);
            ticks(25);
            cast();
            ticks(30);
        }
        assertTrue(events.isEmpty());
    }

    @Test void nearbyBurrowSuppresses() {
        mark(89);
        chat(FINISH);
        ticks(30);
        assertTrue(events.isEmpty());
    }

    @Test void distantBurrowAndCustomRange() {
        mark(91);
        chat("You finished the Griffin Burrow chain! (4/4)");
        ticks(30);
        assertTrue(due());
        settings.set(SPADE_DISTANCE, 91L);
        chat(FINISH);
        ticks(30);
        assertFalse(due());
        assertEquals(1, events.size());
    }

    @Test void anotherActiveChainWithARouteWinsEvenFarAway() {
        mark(100);
        chat("You dug out a Griffin Burrow! (1/8)");
        chat(FINISH);
        ticks(30);
        assertTrue(values.get(NEXT).isPresent());
        assertTrue(events.isEmpty());
    }

    @Test void onlyAnOpenGuessCounts() {
        cast();
        var curve = new SpadeCurve(feet.add(1, 1.62, 0), new Vec3(1, 0, 0));
        for (Vec3 point : SpadeCurveTest.sample(curve, feet.add(60, 0, 0), 4)) {
            now += 100;
            game.kernel().events().post(SpadeTrailTest.point(point, now));
        }
        chat(FINISH);
        ticks(30);
        assertEquals(60L, values.get(SpadeGuesser.DISTANCE).orElseThrow());
        assertTrue(events.isEmpty());
        feet = feet.add(60, 0, 0);
        ticks(4);
        ticks(64);
        assertTrue(values.get(SpadeGuesser.DISTANCE).isEmpty());
        chat(FINISH);
        ticks(30);
        assertTrue(due());
    }

    @Test void openArrowTargetOfAnotherChainSuppresses() {
        feet = ArrowShapeTest.START.add(0, -1, 0);
        chat("You dug out a Griffin Burrow! (1/8)");
        for (var packet : ArrowShapeTest.packets(ArrowShapeTest.START, ArrowShapeTest.SLOPE, ArrowShapeTest.GREEN, now))
            game.kernel().events().post(packet);
        chat(FINISH);
        ticks(30);
        assertEquals(1L, values.get(CHAINS_ACTIVE).orElseThrow());
        assertEquals("arrow", values.get(SpadeGuesser.SOURCE).orElseThrow());
        assertTrue(events.isEmpty());
    }

    @Test void visibleAdviceAlreadyGaveTheNextAction() {
        mark(60);
        settings.set(SPADE_DISTANCE, 0L);
        cast();
        var curve = new SpadeCurve(feet.add(1, 1.62, 0), new Vec3(1, 0, 0));
        for (Vec3 point : SpadeCurveTest.sample(curve, feet.add(60, 0, 0), 4)) {
            now += 100;
            game.kernel().events().post(SpadeTrailTest.point(point, now));
        }
        ticks(64);
        assertTrue(values.get(CAST_FROM).isPresent());
        chat(FINISH);
        ticks(30);
        assertTrue(events.isEmpty());
    }

    @Test void betterCastSiteOnlyWithAdvice() {
        mark(30);
        settings.set(SPADE_DISTANCE, 20L);
        settings.set(ROUTE_WARP_LIST, "castle");
        chat(FINISH);
        ticks(30);
        assertTrue(game.said().getLast().endsWith("Chain done · cast from /warp castle"));
        settings.set(CAST_ADVICE, false);
        chat(FINISH);
        ticks(30);
        assertTrue(game.said().getLast().endsWith("Chain done · use your spade"));
        assertEquals(2, game.said().size());
    }

    @Test void warpAwayAndBackDropsBothPendingAndDue() {
        for (int delay : List.of(10, 30)) {
            chat(FINISH);
            ticks(delay);
            assertEquals(delay == 30, due());
            game.warp("mini2B", "dynamic", "Apple", PROFILE);
            game.warp("mini3C", "hub", "Apple", PROFILE);
            ticks(40);
            assertFalse(due());
        }
        assertEquals(1, events.size());
    }

    @Test void deathProfileRitualAndSettingChangesCancel() {
        chat(FINISH);
        chat("☠ You were killed by Minos Champion.");
        ticks(30);
        chat(FINISH);
        chat("Profile ID: 00000000-0000-0000-0000-000000000002");
        ticks(30);
        chat(FINISH);
        var ritual = values.publish(RITUAL);
        ritual.set(false);
        chat(FINISH);
        ritual.set(true);
        ticks(30);
        settings.set(SPADE_REMINDER, false);
        chat(FINISH);
        ticks(30);
        assertTrue(events.isEmpty());
    }

    private void fight() {
        chat(FINISH);
        chat("Uh oh! You dug out a Gaia Construct!");
        game.accept(new Facts.Entities("Me", 0, 70, 0, List.of(
                new SeenEntity(1, SeenEntity.MOB, "", 3, 70, 0, .6, 2),
                new SeenEntity(2, SeenEntity.NAME_TAG, "[Lv90] Gaia Construct 12.4M/40M❤", 3, 72, 0, .5, 1))));
        ticks(30);
        assertTrue(events.isEmpty());
    }

    @Test void waitForMobToDisappear() {
        fight();
        ticks(60);
        game.accept(new Facts.Entities("Me", 0, 70, 0, List.of()));
        ticks(4);
        assertTrue(due());
        assertEquals(1, events.size());
    }

    @Test void dropAfterOneMinute() {
        fight();
        ticks(1170);
        game.accept(new Facts.Entities("Me", 0, 70, 0, List.of()));
        ticks(4);
        assertTrue(events.isEmpty());
    }

    @Test void tieredMobsAndLynxesKeepItWaiting() {
        for (var fight : Map.of("a Gaia Construct", "Exalted Gaia Construct", "a Minotaur", "Stalwart Minotaur",
                "Siamese Lynxes", "Bagheera").entrySet()) {
            chat(FINISH);
            chat("Uh oh! You dug out " + fight.getKey() + "!");
            game.accept(new Facts.Entities("Me", 0, 70, 0, List.of(
                    new SeenEntity(1, SeenEntity.MOB, "", 3, 70, 0, .6, 2),
                    new SeenEntity(2, SeenEntity.NAME_TAG, "[Lv90] \uE07E " + fight.getValue() + " 12.4M/40M\uE010",
                            3, 72, 0, .5, 1))));
            ticks(40);
            assertTrue(events.isEmpty(), fight.getValue());
            game.accept(new Facts.Entities("Me", 0, 70, 0, List.of()));
            ticks(4);
            assertEquals(1, events.size(), fight.getValue());
            events.clear();
            now += 60_000;
        }
    }

    @Test void archaicAndEruditeChainsCount() {
        for (int length : List.of(6, 10)) {
            chat("You dug out a Griffin Burrow! (1/" + length + ")");
            assertEquals(1L, values.get(CHAINS_ACTIVE).orElseThrow());
            for (int i = 2; i < length; i++) chat("You dug out a Griffin Burrow! (" + i + "/" + length + ")");
            chat("You finished the Griffin burrow chain! (" + length + "/" + length + ")");
            assertTrue(values.get(CHAINS_ACTIVE).isEmpty());
            ticks(30);
            assertEquals(Map.of("length", length), events.getLast());
        }
        assertEquals(2, events.size());
    }
}
