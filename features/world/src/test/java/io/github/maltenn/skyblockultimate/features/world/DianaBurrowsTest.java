package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaBurrows.*;
import static io.github.maltenn.skyblockultimate.features.world.ArrowShapeTest.packets;
import static io.github.maltenn.skyblockultimate.features.world.ArrowShapeTest.SLOPE;
import static io.github.maltenn.skyblockultimate.features.world.ArrowShapeTest.FLAT;
import static io.github.maltenn.skyblockultimate.features.world.ArrowShapeTest.GREEN;
import static io.github.maltenn.skyblockultimate.features.world.ArrowShapeTest.RED;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.ClickFaces;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.api.world.ParticleSeen;
import io.github.maltenn.skyblockultimate.api.world.ParticleSent;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.domain.world.AreaFact;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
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
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Test;

class DianaBurrowsTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> held;
    private int dust;
    private int opens, closes, sentOpens, sentCloses;
    private final List<Map<String, Object>> guesses = new ArrayList<>(), answers = new ArrayList<>();
    private boolean packets = true;
    private long now;
    private Vec3 feet = new Vec3(.5, 70, .5);
    private Vec3 target = new Vec3(12.5, 70, .5);
    private final List<Map<String, Object>> found = new ArrayList<>(), cleared = new ArrayList<>();

    private final List<Vec3> reads = new ArrayList<>();
    private int open = 16;

    private void sight() {
        game.services().setVisibleBlocks(new VisibleBlocks() {
            public boolean available() { return true; }

            public Optional<ClickFaces> clickFaces(Vec3 corner) {
                reads.add(corner);
                if (open < 0) return Optional.empty();
                var patch = List.of(corner.add(0, 1.004, 0), corner.add(.25, 1.004, 0), corner.add(.4, 1.004, .5),
                        corner.add(.25, 1.004, 1), corner.add(0, 1.004, 1));
                return Optional.of(new ClickFaces(corner, 64, open, open == 0 ? List.of() : List.of(patch)));
            }
        });
    }

    private void start(boolean available) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        settings.set(DianaBurrows.LINE, true);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.services().setParticles(new Particles() {
            public boolean available() { return available; }
            public boolean sentAvailable() { return packets; }
            public Subscription watchSent(Set<String> types) {
                if (types.equals(Set.of(LynxMark.PARTICLE))) return () -> { };
                if (types.equals(Set.of(BurrowParticles.DUST))) {
                    dust++;
                    return () -> dust--;
                }
                assertEquals(Set.of(BurrowParticles.TREASURE), types);
                sentOpens++;
                return () -> sentCloses++;
            }
            public Subscription watch(Set<String> types) {
                assertEquals(BurrowParticles.ALL, types);
                opens++;
                return () -> closes++;
            }
        });
        game.services().triggers().listen(SpadeGuesser.GUESSED, guesses::add);
        game.services().triggers().listen(SpadeGuesser.CLEARED, answers::add);
        game.services().triggers().listen(FOUND, found::add);
        game.services().triggers().listen(CLEARED, cleared::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1A", "hub");
        held = values.publish(SkyblockValues.HELD_ITEM);
        assertEquals(0, opens);
        equip();
    }

    @Test void learnsAndReloadsPerProfile() {
        start(true);
        String profile = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
        chat(profile);
        dig();
        arrive();
        var travel = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class)
                .tracker(io.github.maltenn.skyblockultimate.api.Id.of("diana_travel"));
        assertEquals(1L, TravelTimes.decode(travel.label("times").orElseThrow()).trips());
        assertEquals(1L, values.get(TRAVEL_TRIPS).orElseThrow());
        chat("Profile ID: 791d6a3b-23ea-4541-80b5-771facc73b16");
        assertTrue(values.get(TRAVEL_TRIPS).isEmpty());
        chat(profile);
        assertEquals(1L, values.get(TRAVEL_TRIPS).orElseThrow());
    }

    @Test void chainsSurviveAGameRestart() {
        start(true);
        String profile = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
        chat(profile);
        chat("You dug out a Griffin Burrow! (2/8)");
        assertEquals(1L, values.get(CHAINS_ACTIVE).orElseThrow());
        game.services().flush();
        now += 600_000;
        opens = closes = 0;
        start(true);
        assertTrue(values.get(CHAINS_ACTIVE).isEmpty());
        chat(profile);
        assertEquals(1L, values.get(CHAINS_ACTIVE).orElseThrow());
        var digs = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(CHAIN_DUG, digs::add);
        chat("You dug out a Griffin Burrow! (3/8)");
        assertEquals(false, digs.getFirst().get("started"));
        // Another profile has its own chains.
        chat("Profile ID: 791d6a3b-23ea-4541-80b5-771facc73b16");
        assertTrue(values.get(CHAINS_ACTIVE).isEmpty());
    }

    @Test void aTypedWarpOutsideTheRouteListIsNoFlight() {
        start(true);
        var travel = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class)
                .tracker(io.github.maltenn.skyblockultimate.api.Id.of("diana_travel"));
        for (boolean routeWarps : new boolean[] {true, false}) {
            settings.set(ROUTE_WARPS, routeWarps);
            feet = new Vec3(.5, 70, .5);
            dig();
            now += 700;
            feet = new Vec3(-160.5, 62, -106.5); // /warp crypt
            game.ticks(2);
            now += 800;
            feet = new Vec3(-160.5, 62, -130.5);
            game.ticks(2);
            chat("You dug out a Griffin Burrow! (2/4)");
            assertEquals(0, TravelTimes.decode(travel.label("times").orElseThrow()).flights());
        }
        assertEquals(2L, values.get(TRAVEL_TRIPS).orElseThrow());
    }

    @Test void aNewGuessSuggestsTheSameWarpAgain() {
        start(true);
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(WARP_SUGGESTED, events::add);
        settings.set(ROUTE_COST, "blocks");
        settings.set(ROUTE_WARP_COST, 1L);
        settings.set(ROUTE_WARP_MIN, 0L);
        settings.set(WarpSuggest.LANDINGS, "castle 60 70 0");
        settings.set(ROUTE_WARP_LIST, "castle");
        target = new Vec3(5.5, 70, .5);
        treasure();
        target = new Vec3(60.5, 70, .5);
        feet = new Vec3(.5, 70, 30.5);
        cast();
        game.ticks(8);
        int first = events.size();
        target = new Vec3(75.5, 70, .5);
        cast();
        game.ticks(8);
        assertEquals(2, guesses.size());
        assertEquals("castle", values.get(ROUTE_WARP).orElseThrow());
        assertEquals(first + 1, events.size());
    }

    @Test void theProfileIdAfterLandingKeepsWhatWasFound() {
        start(true);
        treasure();
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16");
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        chat("Profile ID: 791d6a3b-23ea-4541-80b5-771facc73b16");
        assertTrue(values.get(KNOWN).filter(n -> n > 0).isEmpty());
    }

    private void arrive() {
        now += 1500;
        feet = new Vec3(50.5, 70, .5);
        game.ticks(2);
        chat("You dug out a Griffin Burrow! (2/4)");
    }

    @Test void rareOrLearningDisabledAbortsEvenIfBrief() {
        start(true);
        settings.set(Setting.toggle("world.diana_rare.enabled", true), false);
        game.kernel().features().refresh();
        var rare = values.publish(DianaRare.DISTANCE);
        dig();
        rare.set(20L);
        rare.clear();
        arrive();
        assertTrue(values.get(TRAVEL_TRIPS).isEmpty());
        settings.set(LEARN_TRAVEL, false);
        settings.set(LEARN_TRAVEL, true);
        feet = new Vec3(.5, 70, .5);
        now += 1500;
        game.ticks(2);
        dig();
        assertTrue(values.get(TRAVEL_TRIPS).isEmpty());
    }

    @Test void interruptedTripsDoNotTeach() {
        start(true);
        dig();
        location("mini1A", "garden");
        location("mini1A", "hub");
        arrive();
        assertTrue(values.get(TRAVEL_TRIPS).isEmpty());
        feet = new Vec3(.5, 70, .5);
        chat("You dug out a Griffin Burrow! (4/4)");
        arrive();
        assertTrue(values.get(TRAVEL_TRIPS).isEmpty());
    }

    @Test void keyClearsOnLandingAndReturnIsSilent() {
        start(true);
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(WARP_SUGGESTED, events::add);
        settings.set(ROUTE_WARP_LIST, "castle");
        settings.set(WarpSuggest.LANDINGS, "castle 12 70 0");
        settings.set(ROUTE_WARP_MIN, 0L);
        game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class)
                .tracker(io.github.maltenn.skyblockultimate.api.Id.of("diana_travel")).setLabel("times", "castle 0.01 0");
        dig();
        location("mini2B", "garden");
        location("mini1A", "hub");
        equip();
        game.ticks(4);
        pair();
        assertEquals("castle", values.get(ROUTE_WARP).orElseThrow());
        assertTrue(values.get(ROUTE_SECONDS).isPresent());
        assertTrue(values.get(SAVING_SECONDS).isPresent());
        feet = new Vec3(12.5, 70, .5);
        game.ticks(1);
        assertTrue(values.get(ROUTE_WARP).isEmpty());
        assertTrue(values.get(SAVING_SECONDS).isEmpty());
        dig();
        assertTrue(values.get(TRAVEL_TRIPS).isEmpty());
        assertTrue(events.isEmpty());
    }

    private void pair() {
        target = new Vec3(12.5, 70, .5);
        treasure();
        target = new Vec3(25.5, 70, .5);
        treasure();
    }

    @Test void routeBaselineAndIslandReset() {
        start(true);
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(WARP_SUGGESTED, events::add);
        settings.set(ROUTE_COST, "blocks");
        settings.set(ROUTE_WARP_COST, 1L);
        settings.set(ROUTE_WARP_MIN, 0L);
        settings.set(WarpSuggest.LANDINGS, "castle 12 70 0;da 12 70 0");
        settings.set(ROUTE_WARP_LIST, "castle");
        pair();
        assertTrue(events.isEmpty());
        assertEquals(2L, values.get(ROUTE_STOPS).orElseThrow());
        assertEquals(14L, values.get(ROUTE_LENGTH).orElseThrow());
        assertEquals(11L, values.get(ROUTE_SAVING).orElseThrow());
        assertEquals("castle", values.get(ROUTE_WARP).orElseThrow());
        assertTrue(shapes().toString().contains("1 · Treasure"));
        assertTrue(shapes().toString().contains("2 · Treasure"));
        assertFalse(shapes().toString().contains("/warp") || hud().contains("/warp"), "the warp is on a key");
        settings.set(ROUTE_WARP_LIST, "da");
        assertEquals(1, events.size());
        location("mini2B", "garden");
        assertTrue(values.get(ROUTE_WARP).isEmpty());
        assertTrue(values.get(ROUTE_STOPS).isEmpty());
        assertEquals(1, events.size());
        location("mini1A", "hub");
        equip();
        pair();
        assertEquals("da", values.get(ROUTE_WARP).orElseThrow());
        assertEquals(1, events.size());
        settings.set(ROUTE_WARP_LIST, "castle");
        game.ticks(8);
        assertEquals(2, events.size());
        assertEquals("castle", events.getLast().get("warp"));
        feet = new Vec3(12.5, 70, .5);
        dig();
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        assertTrue(values.get(ROUTE_LENGTH).isEmpty());
        assertTrue(values.get(ROUTE_STOPS).isEmpty());
        assertTrue(values.get(ROUTE_SAVING).isEmpty());
        assertTrue(values.get(ROUTE_WARP).isEmpty());
        assertFalse(hud().contains("Route"));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    @Test void chainGuessBecomesTreasure() {
        beginArrow();
        arrow(SLOPE, GREEN);
        assertTrue(shapes().toString().contains("Guess 1/2 · 2/4"));
        assertEquals(2L, values.get(CHAIN_NEXT_STEP).orElseThrow());
        assertEquals(4L, values.get(CHAIN_NEXT_LENGTH).orElseThrow());
        assertFalse(values.get(CHAIN_NEXT_END).orElseThrow());
        feet = target = new Vec3(60.5, 74, -3.5);
        game.ticks(4);
        treasure();
        assertEquals(2, found.getLast().get("step"));
        assertTrue(shapes().toString().contains("Treasure · 2/4"));
        assertTrue(hud().contains("Treasure 2/4"));
        assertTrue(hud().contains("1/7"));
        settings.set(CHAIN_STEP, false);
        assertFalse(shapes().toString().contains("2/4"));
        assertFalse(hud().contains("2/4"), "the card follows the switch too");
        assertEquals(2L, values.get(CHAIN_NEXT_STEP).orElseThrow());
    }

    @Test void endColourAndQuietCompletion() {
        start(true);
        var finished = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(CHAIN_FINISHED, finished::add);
        feet = ArrowShapeTest.START.add(0, -1, 0);
        chat("You dug out a Griffin Burrow! (3/4)");
        arrow(SLOPE, GREEN);
        assertTrue(values.get(CHAIN_NEXT_END).orElseThrow());
        assertEquals(CHAIN_END_COLOUR, assertInstanceOf(Shape.Outline.class, shapes().getFirst()).argb());
        settings.set(COLOR_CHAIN_END, "123456");
        feet = target = new Vec3(60.5, 74, -3.5);
        game.ticks(4);
        treasure();
        assertEquals(0xFF123456, assertInstanceOf(Shape.Outline.class, shapes().getFirst()).argb());
        settings.set(CHAIN_END, false);
        assertEquals(0xFFE0AF68, assertInstanceOf(Shape.Outline.class, shapes().getFirst()).argb());
        now += 60_000;
        chat("You finished the Griffin burrow chain! (4/4)");
        assertEquals(Map.of("length", 4, "minutes", 1L, "active", 0), finished.getFirst());
        assertTrue(values.get(CHAINS_ACTIVE).isEmpty());
        assertTrue(values.get(CHAIN_NEXT_END).isEmpty());
        assertFalse(hud().contains("Chain done"));
    }

    @Test void serverChangePreservesCountSilentlyAndChainsAloneStayHidden() {
        start(true);
        var events = new ArrayList<Map<String, Object>>();
        for (var id : List.of(CHAIN_DUG, CHAIN_FINISHED, CHAIN_FAILED))
            game.services().triggers().listen(id, events::add);
        feet = ArrowShapeTest.START.add(0, -1, 0);
        dig();
        dig();
        assertEquals(Map.of("index", 1, "length", 4, "active", 2, "started", true), events.getLast());
        arrow(SLOPE, GREEN);
        assertTrue(values.get(CHAIN_NEXT_STEP).isPresent());
        settings.set(ALERT, true);
        location("mini2B", "hub");
        location("mini1A", "hub");
        assertEquals(2L, values.get(CHAINS_ACTIVE).orElseThrow());
        assertEquals(2, events.size());
        assertEquals(2L, values.get(CHAIN_NEXT_STEP).orElseThrow());
        assertTrue(shapes().toString().contains("Guess 1/2 · 2/4"));
        assertFalse(hud().contains("Chain done"));
        settings.set(GUESS, false);
        assertTrue(shapes().isEmpty());
        held.clear();
        assertFalse(hud().contains("Burrows"));
        assertFalse(hud().contains("Chains"));
    }

    @Test void finishNoticeSharesThrottleAndProfileResetsSilently() {
        start(true);
        settings.set(ALERT, true);
        chat("You dug out a Griffin Burrow! (3/8)");
        chat("You dug out a Griffin Burrow!");
        assertEquals(1L, values.get(CHAINS_ACTIVE).orElseThrow());
        chat("You dug out a Griffin Burrow! (7/8)");
        chat("You finished the Griffin burrow chain! (8/8)");
        assertTrue(hud().contains("Chain done"));
        treasure();
        assertFalse(hud().contains("Treasure burrow found"));
        game.kernel().events().post(new ProfileChanged(Optional.of("old"), "new"));
        assertTrue(values.get(CHAINS_ACTIVE).isEmpty());
        assertTrue(shapes().isEmpty());
    }

    @Test void spadeStepAndExpiry() {
        start(true);
        var failures = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(CHAIN_FAILED, failures::add);
        dig();
        target = feet.add(60, 0, 0);
        cast();
        assertEquals(2L, values.get(CHAIN_NEXT_STEP).orElseThrow());
        now += BurrowChains.EXPIRE;
        game.ticks(4);
        assertEquals(Map.of("reason", "expired", "index", 1, "length", 4, "active", 0), failures.getFirst());
        assertTrue(values.get(CHAINS_ACTIVE).isEmpty());
        assertTrue(values.get(CHAIN_NEXT_STEP).isEmpty());
    }

    @Test void counterlessDigResolvesNearbyMobWithoutChangingCount() {
        start(true);
        dig();
        chat("Oi! You dug out a Minos Inquisitor!");
        chat("You dug out a Griffin Burrow!");
        chat(" ☠ You fell into the void.");
        assertEquals(1L, values.get(CHAINS_ACTIVE).orElseThrow());
    }

    @Test void ownDeathAndPoof() {
        start(true);
        var failures = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(CHAIN_FAILED, failures::add);
        dig();
        dig();
        chat("Oi! You dug out a Minos Inquisitor!");
        chat("☠ Someone was killed by Zombie.");
        assertTrue(failures.isEmpty());
        chat(" ☠ You were killed by Minos Hunter.");
        assertEquals(Map.of("reason", "death", "index", 1, "length", 4, "active", 1), failures.getFirst());
        treasure();
        chat("Poof! You have cleared your griffin burrows!");
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(CHAINS_ACTIVE).isEmpty());
        assertEquals(1, failures.size());
        assertTrue(cleared.isEmpty());
    }

    /** SBO 153489e6: nothing is left to dig where its mob killed the player. */
    @Test void dyingToTheMobRemovesItsBurrow() {
        start(true);
        mobBurrow();
        feet = target;
        chat("Oi! You dug out a Minos Inquisitor!");
        feet = target.add(15, 0, 0);
        chat(" ☠ You were killed by Minos Inquisitor.");
        assertEquals(1, cleared.size());
        assertEquals("died", cleared.getFirst().get("reason"));
        assertEquals("mob", cleared.getFirst().get("kind"));
    }

    @Test void dyingLaterOrElsewhereKeepsTheBurrow() {
        start(true);
        mobBurrow();
        chat(" ☠ You fell into the void.");
        feet = target.add(-10, 0, 0);
        chat("Oi! You dug out a Minos Inquisitor!");
        chat(" ☠ You were killed by Minos Inquisitor.");
        assertTrue(cleared.isEmpty());
    }

    private void mobBurrow() {
        for (int i = 0; i < 2; i++) {
            now += 500;
            puff(BurrowParticles.ENCHANT);
            puff(BurrowParticles.MOB);
        }
        game.ticks(4);
        assertEquals("mob", found.getFirst().get("kind"));
    }

    private void dig() {
        game.accept(new Facts.Chat(GameText.of("You dug out a Griffin Burrow! (1/4)"), false));
    }

    private void arrow(Vec3 direction, Vec3 band) {
        for (var packet : packets(ArrowShapeTest.START, direction, band, now))
            game.kernel().events().post(packet);
    }

    private void beginArrow() {
        start(true);
        feet = ArrowShapeTest.START.add(0, -1, 0);
        dig();
        assertEquals(1, dust);
    }

    @Test void arrowWindowAndIsland() {
        start(true);
        feet = ArrowShapeTest.START;
        arrow(SLOPE, GREEN);
        assertTrue(guesses.isEmpty());
        game.accept(new Facts.Chat(GameText.of("You finished the Griffin Burrow chain! (4/4)"), false));
        assertEquals(0, dust);
        dig();
        now += 4000;
        game.ticks(4);
        assertEquals(0, dust);
        settings.set(ARROW, false);
        dig();
        assertEquals(0, dust);
        settings.set(ARROW, true);
        location("mini2B", "garden");
        dig();
        assertEquals(0, dust);
    }

    @Test void arrowJoinsRouteAndResetsSilently() {
        beginArrow();
        arrow(SLOPE, GREEN);
        assertEquals(0, dust);
        assertEquals("arrow", values.get(SpadeGuesser.SOURCE).orElseThrow());
        assertEquals(2L, values.get(SpadeGuesser.CANDIDATES).orElseThrow());
        assertTrue(shapes().toString().contains("Guess 1/2"));
        assertEquals(60, guesses.getFirst().get("x"));
        settings.set(ALERT, true);
        location("mini2B", "hub");
        location("mini1A", "hub");
        arrow(SLOPE, GREEN);
        assertEquals(1, guesses.size());
        assertTrue(answers.isEmpty());
        assertTrue(shapes().toString().contains("Guess 1/2"), "the burrow is still there");
        assertEquals("arrow", values.get(SpadeGuesser.SOURCE).orElseThrow());
        assertEquals(2, game.session().mobs().areaRequests().size());
        assertFalse(hud().contains("Arrow guess"));
        location("mini2B", "garden");
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(SpadeGuesser.SOURCE).isEmpty());
        assertTrue(game.session().mobs().areaRequests().isEmpty());
    }

    /** Dig one step here and read the arrow it leaves. */
    private void step(Vec3 start, int index) {
        now += 20_000;
        feet = start.add(0, -1, 0);
        game.ticks(4);
        chat("You dug out a Griffin Burrow! (" + index + "/4)");
        for (var packet : packets(start, SLOPE, GREEN, now)) game.kernel().events().post(packet);
    }

    private long guessLabels() {
        return shapes().stream().filter(s -> s instanceof Shape.Label l && l.text().contains("Guess")).count();
    }

    @Test void everyRunningChainKeepsItsGuess() {
        start(true);
        step(ArrowShapeTest.START, 1);
        step(ArrowShapeTest.START.add(0, 0, 40), 1);
        assertEquals(2, guessLabels());
        assertTrue(answers.isEmpty());
        assertEquals(2L, values.get(ROUTE_STOPS).orElseThrow());
        assertEquals(2, shapes().stream().filter(s -> s instanceof Shape.Label l && l.text().contains("2/4")).count());
        // Longer than a free guess lasts, both chains are still open.
        now += 700_000;
        game.ticks(4);
        assertEquals(2, guessLabels());
        // The first chain goes on, the second one waits.
        step(new Vec3(60.5, 75, -3.5), 2);
        assertEquals(2, guessLabels());
        assertEquals("dug", answers.getFirst().get("reason"));
        assertEquals(1, answers.size());
        assertTrue(shapes().toString().contains("3/4"));
        assertTrue(shapes().toString().contains("2/4"));
        feet = new Vec3(110.5, 75, -28.5);
        chat("You dug out a Griffin Burrow! (3/4)");
        assertEquals(1, guessLabels());
        chat("You finished the Griffin burrow chain! (4/4)");
        assertEquals(1, guessLabels());
        assertTrue(shapes().toString().contains("2/4"));
        now += BurrowChains.EXPIRE;
        game.ticks(4);
        assertEquals(0, guessLabels());
        assertTrue(game.session().mobs().areaRequests().isEmpty());
        assertTrue(game.errors().isEmpty());
    }

    @Test void burrowsAndGuessesWaitForTheReturnToTheHub() {
        String id = "00000000-0000-0000-0000-000000000001";
        start(true);
        game.warp("mini1A", "hub", "Apple", id);
        equip();
        step(ArrowShapeTest.START, 1);
        step(ArrowShapeTest.START.add(0, 0, 40), 1);
        target = feet.add(-20, 0, 0);
        treasure();
        int finds = found.size(), told = guesses.size();
        settings.set(ALERT, true);
        game.warp("mini3C", "dynamic", "Apple", id);
        assertTrue(shapes().isEmpty());
        assertTrue(game.session().mobs().areaRequests().isEmpty());
        now += 300_000;
        game.warp("mini2B", "hub", "Apple", id);
        equip();
        game.ticks(4);
        assertEquals(2, guessLabels());
        assertEquals(1L, values.get(TREASURE).orElseThrow());
        assertEquals(3L, values.get(ROUTE_STOPS).orElseThrow());
        assertEquals(finds, found.size());
        assertEquals(told, guesses.size());
        assertTrue(game.alerts().isEmpty());
        // Not there anymore: beside it for three seconds and nothing shows.
        feet = target;
        game.ticks(4);
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        now += 3000;
        game.ticks(4);
        assertEquals(0L, values.get(KNOWN).orElseThrow());
        game.warp("mini2B", "hub", "Pear", "00000000-0000-0000-0000-000000000002");
        equip();
        game.ticks(4);
        assertEquals(0, guessLabels());
        assertTrue(game.errors().isEmpty());
    }

    @Test void wordsSayHowFarTheArrowPoints() {
        beginArrow();
        assertFalse(shapes().toString().contains("Near"));
        arrow(SLOPE, GREEN);
        assertTrue(shapes().toString().contains("Near · up to 117 blocks"));
        assertEquals("near", values.get(ARROW_RANGE).orElseThrow());
        settings.set(ARROW_WORDS, false);
        assertFalse(shapes().toString().contains("Near"));
        settings.set(ARROW_WORDS, true);
        assertTrue(shapes().toString().contains("Near"));
        feet = feet.add(13, 0, 0);
        game.ticks(4);
        assertFalse(shapes().toString().contains("Near"), "the player is on the way");
        assertTrue(values.get(ARROW_RANGE).isEmpty());
        assertTrue(shapes().toString().contains("Guess"));
    }

    @Test void wordsGoWithTheArrowItself() {
        beginArrow();
        arrow(SLOPE, RED);
        assertTrue(shapes().toString().contains("Far · over 280 blocks"), "also when no block fits");
        now += SpadeGuesser.ARROW_SHOWN;
        game.ticks(4);
        assertFalse(shapes().toString().contains("Far"));
        dig();
        arrow(new Vec3(1, 0, 0), GREEN);
        assertTrue(shapes().toString().contains("Near"));
        dig();
        assertFalse(shapes().toString().contains("Near"), "the next dig draws its own");
    }

    @Test void failedArrowOnlyHints() {
        beginArrow();
        arrow(SLOPE, RED);
        assertTrue(guesses.isEmpty());
        assertTrue(hud().contains("Use the spade"));
        assertFalse(hud().contains("Arrow guess"));
        assertTrue(game.alerts().isEmpty());
        now += 10_000;
        game.ticks(4);
        assertFalse(hud().contains("Use the spade"));
    }

    @Test void replayInvalidColumnsAndCap() {
        beginArrow();
        arrow(new Vec3(1, 0, 0), GREEN);
        assertEquals(32, game.session().mobs().areaRequests().size());
        var invalid = HubGroundTest.column(new Vec3(11, 72, 20), "stone", "air");
        game.accept(new Facts.Entities("Me", 10, 73, 20, List.of(AreaFact.encode(invalid))));
        game.ticks(4);
        assertEquals("invalid", answers.getFirst().get("reason"));
        assertEquals(12, guesses.getLast().get("x"));
        assertEquals(32, game.session().mobs().areaRequests().size());
        settings.set(ARROW, false);
        assertTrue(game.session().mobs().areaRequests().isEmpty());
    }

    @Test void aCastAtAChainThatRanOutAsksForAnother() {
        beginArrow();
        arrow(new Vec3(1, 0, 0), GREEN);
        var goal = guesses.getLast();
        now += BurrowChains.EXPIRE;
        game.ticks(4);
        assertTrue(values.get(SpadeGuesser.DISTANCE).isEmpty());
        target = new Vec3((int) goal.get("x") + .5, (int) goal.get("y") + 1, (int) goal.get("z") + .5);
        int before = guesses.size();
        cast();
        assertEquals(before, guesses.size());
        assertTrue(hud().contains("Use the spade"), hud());
        now += 10_000;
        cast();
        assertEquals(before + 1, guesses.size());
    }

    @Test void aCastAtAChainThatRanOutLeavesTheOtherChainsAlone() {
        start(true);
        step(ArrowShapeTest.START, 1);
        var goal = guesses.getLast();
        now += 1_200_000;
        step(ArrowShapeTest.START.add(0, 0, 40), 1);
        assertEquals(2, guessLabels());
        now += BurrowChains.EXPIRE - 1_200_000;
        game.ticks(4);
        assertEquals(1, guessLabels());
        String kept = shapes().toString();
        int before = guesses.size();
        target = new Vec3((int) goal.get("x") + .5, (int) goal.get("y") + 1, (int) goal.get("z") + .5);
        cast();
        game.ticks(4);
        assertEquals(before, guesses.size());
        assertEquals(kept, shapes().toString());
        assertTrue(game.errors().isEmpty());
    }

    @Test void advanceWithoutAlertThenDig() {
        beginArrow();
        settings.set(ALERT, true);
        settings.set(SOUND, true);
        arrow(FLAT, new Vec3(255, 255, 0));
        assertTrue(hud().contains("Arrow guess"));
        feet = new Vec3(115.5, 73, 76.5);
        game.ticks(4);
        now += 3000;
        game.ticks(4);
        assertEquals("disproven", answers.getFirst().get("reason"));
        assertEquals(2, guesses.getLast().get("candidate"));
        assertEquals(130, guesses.getLast().get("x"));
        assertEquals(1, game.alerts().size());
        feet = new Vec3(130.5, 73, 84.5);
        dig();
        assertEquals("dug", answers.getLast().get("reason"));
        assertTrue(values.get(SpadeGuesser.SOURCE).isEmpty());
    }

    @Test void narrowAmbiguousOrApproximateCasts() {
        start(true);
        var chain = new ArrowChain(ArrowLineTest.line(FLAT, BurrowParticles.ArrowBand.MID));
        var current = new SpadeGuess(chain, "arrow", 22, now);
        var goal = new SpadeCurve.Fit(160, 72, 100);
        var other = new SpadeCurve.Fit(159, 72, 101);
        var area = new SpadeGuess(other, 4, 8, now);
        var ambiguous = SpadeGuesser.combine(current, null, List.of(goal, other), 2);
        var approximate = SpadeGuesser.combine(current, area, List.of(), 8);
        for (var narrowed : List.of(ambiguous, approximate)) {
            assertEquals("both", narrowed.source);
            assertTrue(narrowed.exact());
            assertEquals(goal, narrowed.chain.current());
            assertEquals(0, narrowed.radius);
        }
        var miss = new SpadeCurve.Fit(0, 72, 0);
        assertNull(SpadeGuesser.combine(current, null, List.of(miss, other), 2));
        assertNull(SpadeGuesser.combine(current, new SpadeGuess(miss, 4, 8, now), List.of(), 8));
    }

    @Test void knownDigRejectsForeignStartAndFindEndsChain() {
        start(true);
        feet = target = ArrowShapeTest.START.add(0, -1, 0);
        game.ticks(4);
        treasure();
        assertEquals(1, found.size());
        dig();
        for (var packet : packets(ArrowShapeTest.START.add(2, 0, 0), SLOPE, GREEN, now))
            game.kernel().events().post(packet);
        assertTrue(guesses.isEmpty());
        arrow(SLOPE, GREEN);
        assertEquals(1, guesses.size());
        feet = target = new Vec3(60.5, 74, -3.5);
        game.ticks(4);
        treasure();
        assertEquals("found", answers.getFirst().get("reason"));
        assertTrue(values.get(SpadeGuesser.SOURCE).isEmpty());
        assertTrue(game.session().mobs().areaRequests().isEmpty());
    }

    @Test void exactCastIntersects() {
        beginArrow();
        arrow(SLOPE, GREEN);
        target = new Vec3(110.5, 75, -29.5);
        cast();
        assertEquals("both", values.get(SpadeGuesser.SOURCE).orElseThrow());
        assertTrue(values.get(SpadeGuesser.EXACT).orElseThrow());
        assertTrue(values.get(SpadeGuesser.CANDIDATES).isEmpty());
        assertEquals(110, guesses.getLast().get("x"));
    }

    @Test void exactCastElsewhereReplacesArrow() {
        beginArrow();
        arrow(SLOPE, GREEN);
        target = feet.add(12, 0, 0);
        cast();
        assertEquals("spade", values.get(SpadeGuesser.SOURCE).orElseThrow());
        assertEquals("replaced", answers.getFirst().get("reason"));
        assertEquals(1, game.session().mobs().areaRequests().size(), "only the ground of the cast's own block");
    }

    private void equip() { held.set(SpadeCheckTest.item("ANCESTRAL_SPADE", "")); }

    private void location(String server, String island) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, island, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/17/26 " + server))));
    }

    @AfterEach
    void clean() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void puff(String type) {
        for (int i = -2; i <= 2; i++)
            game.kernel().events().post(new ParticleSeen(type, target.add(i * .18, .1, 0), now));
    }

    private void treasure() {
        for (int i = 0; i < 2; i++) {
            now += 500;
            puff(BurrowParticles.ENCHANT);
            puff(BurrowParticles.TREASURE);
        }
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    private String hud() {
        game.hud().setExpanded(true);
        var canvas = new TextCanvas(200, 100);
        game.hud().frame(canvas, new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return canvas.toString();
    }

    private void noCover() {
        assertTrue(values.get(BurrowFaces.COVERED).isEmpty());
        assertTrue(values.get(BurrowFaces.PERCENT).isEmpty());
        assertFalse(shapes().toString().contains("step aside"));
        assertFalse(shapes().stream().anyMatch(Shape.Quad.class::isInstance));
    }

    @Test void patchesReplaceOnlyTheFillUntilTheBodyGoes() {
        start(true);
        sight();
        settings.set(MARK, "both");
        settings.set(FILLED, true);
        target = feet.add(3, 0, 0);
        treasure();
        assertEquals(new Vec3(3, 69, 0), reads.getFirst());
        var marker = Box.block(3, 69, 0).grow(.02);
        int colour = BurrowKind.TREASURE.colour;
        assertTrue(shapes().contains(new Shape.Outline(marker, colour, false, true)));
        // Five corners: one piece with four, and a triangle.
        Vec3 first = new Vec3(3, 70.004, 0), bend = new Vec3(3.25, 70.004, 1), last = new Vec3(3, 70.004, 1);
        int fill = colour & 0xFFFFFF | 0x60000000;
        assertTrue(shapes().contains(new Shape.Quad(first, new Vec3(3.25, 70.004, 0), new Vec3(3.4, 70.004, .5), bend, fill)));
        assertTrue(shapes().contains(new Shape.Quad(first, bend, last, last, fill)));
        assertTrue(values.get(BurrowFaces.COVERED).orElseThrow());
        assertEquals(25L, values.get(BurrowFaces.PERCENT).orElseThrow());
        assertFalse(shapes().toString().contains("step aside"));
        open = 0;
        game.ticks(1);
        assertTrue(shapes().toString().contains("Treasure · step aside"));
        assertEquals(0L, values.get(BurrowFaces.PERCENT).orElseThrow());
        assertTrue(shapes().contains(new Shape.Outline(marker, colour, false, true)));
        open = -1;
        game.ticks(1);
        noCover();
        assertTrue(shapes().contains(new Shape.Outline(marker, colour, true, true)));
        assertTrue(game.alerts().isEmpty());
    }

    @Test void onlyChecksNearHeldEnabledRitualBurrows() {
        start(true);
        sight();
        target = feet.add(8, 0, 0);
        treasure();
        game.ticks(5);
        held.clear();
        feet = target;
        game.ticks(5);
        assertTrue(reads.isEmpty());
        equip();
        assertFalse(reads.isEmpty());
        held.clear();
        noCover();
        equip();
        settings.set(OPEN_FACES, false);
        noCover();
        reads.clear();
        game.ticks(5);
        assertTrue(reads.isEmpty());
        settings.set(OPEN_FACES, true);
        assertTrue(values.get(BurrowFaces.COVERED).isPresent());
        values.publish(RITUAL).set(false);
        noCover();
        assertTrue(shapes().isEmpty());
    }

    @Test void exactGuessUsesItsBlockAndColour() {
        start(true);
        sight();
        target = feet.add(60, 0, 0);
        cast();
        feet = target.add(-3, 0, 0);
        game.ticks(5);
        assertEquals(new Vec3(60, 69, 0), reads.getFirst());
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Quad q
                && (q.argb() & 0xFFFFFF) == (BurrowKind.GUESS.colour & 0xFFFFFF)));
    }

    @Test void diggingClearsImmediately() {
        start(true);
        sight();
        target = feet.add(2, 0, 0);
        treasure();
        assertTrue(values.get(BurrowFaces.COVERED).isPresent());
        feet = target;
        dig();
        noCover();
        reads.clear();
        game.ticks(5);
        assertTrue(reads.isEmpty());
    }

    @Test void onlyThreeNearestAndNoCoverSurvivesWarp() {
        start(true);
        sight();
        for (int x : List.of(6, 4, -4, 2)) {
            target = feet.add(x, 0, 0);
            treasure();
        }
        reads.clear();
        game.ticks(1);
        assertEquals(3, reads.size());
        assertEquals(2, reads.getFirst().x());
        assertFalse(reads.contains(new Vec3(6, 69, 0)));
        assertTrue(values.get(BurrowFaces.COVERED).isPresent());
        String id = "00000000-0000-0000-0000-000000000001";
        game.warp("mini2B", "mining_3", "Apple", id);
        noCover();
        assertTrue(shapes().isEmpty());
        game.warp("mini3C", "hub", "Apple", id);
        game.ticks(5);
        assertEquals(4L, values.get(KNOWN).orElseThrow());
        assertTrue(game.alerts().isEmpty());
        assertTrue(game.errors().isEmpty());
    }

    @Test void otherLiveModesNeverCheck() {
        start(true);
        sight();
        target = feet.add(3, 0, 0);
        for (String mode : List.of("foraging_1", "combat_1")) {
            location("mini2B", mode);
            treasure();
            game.ticks(5);
        }
        assertTrue(reads.isEmpty());
    }

    @Test
    void markersSettingsAndDig() {
        start(true);
        assertEquals(1, opens);
        treasure();
        assertEquals(4, shapes().size());
        var box = assertInstanceOf(Shape.Outline.class, shapes().get(0));
        assertEquals(0xFFE0AF68, box.argb());
        assertFalse(box.throughWalls());
        assertEquals(new Shape.Beam(target, box.argb()), shapes().get(1));
        assertEquals(new Shape.Label(target.add(0, 1.5, 0), "1 · Treasure", box.argb(), false, true), shapes().get(2));
        assertEquals(new Shape.Guide(target, false, box.argb(), false), shapes().get(3));
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        assertEquals(1L, values.get(TREASURE).orElseThrow());
        assertEquals(12L, values.get(DISTANCE).orElseThrow());
        assertEquals("treasure", values.get(NEXT).orElseThrow());
        assertEquals(1, found.size());
        assertEquals("treasure", found.getFirst().get("kind"));
        assertTrue(game.alerts().isEmpty());
        assertTrue(hud().contains("Treasure"));
        settings.set(MARK, "both");
        assertTrue(((Shape.Guide) shapes().getLast()).throughWalls());
        assertTrue(((Shape.Outline) shapes().getFirst()).throughWalls());
        settings.set(BEAMS, false);
        assertEquals(3, shapes().size());
        assertTrue(game.services().worldShapes().tagged().stream().anyMatch(group -> "diana".equals(group.category())));
        settings.set(LINE, false);
        assertEquals(2, shapes().size());
        settings.set(OUTLINE, false);
        settings.set(COLOR_TREASURE, "012345");
        assertEquals(List.of(new Shape.Label(target.add(0, 1.5, 0), "1 · Treasure", 0xFF012345, true, true)), shapes());
        feet = target;
        game.accept(new Facts.Chat(GameText.of("You dug out a Griffin Burrow! (1/4)"), false));
        assertEquals("dug", cleared.getFirst().get("reason"));
        assertTrue(shapes().isEmpty());
        assertEquals(0L, values.get(KNOWN).orElseThrow());
        assertTrue(values.get(NEXT).isEmpty());
        assertTrue(values.get(DISTANCE).isEmpty());
    }

    @Test
    void graceRitualAndIsland() {
        start(true);
        treasure();
        held.clear();
        now += 2999;
        game.ticks(4);
        assertEquals(0, closes);
        now += 5000;
        game.ticks(4);
        assertEquals(1, closes);
        assertEquals(4, shapes().size());
        equip();
        assertEquals(2, opens);
        var ritual = values.publish(RITUAL);
        ritual.set(false);
        assertEquals(2, closes);
        treasure();
        assertTrue(shapes().isEmpty());
        ritual.clear();
        treasure();
        assertEquals(4, shapes().size());
        location("mini1A", "garden");
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(KNOWN).isEmpty());
        assertEquals(opens, closes);
    }

    @Test
    void lobbyAndFeatureReset() {
        start(true);
        treasure();
        location("mini2B", "hub");
        assertEquals(4, shapes().size());
        equip();
        treasure();
        assertEquals(4, shapes().size());
        assertEquals(1, found.size());
        settings.set(Setting.toggle("world.diana_burrows.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(KNOWN).isEmpty());
        assertEquals(opens, closes);
    }

    @Test
    void hints() {
        start(false);
        assertEquals(0, opens);
        assertTrue(hud().contains("Spade particles cannot be read"));
    }

    @Test
    void plainThenTypedAndOnlyOneNotice() {
        start(true);
        held.clear();
        assertTrue(hud().contains("Hold the spade to scan"));
        equip();
        settings.set(ALERT, true);
        settings.set(SOUND, true);
        puff(BurrowParticles.ENCHANT);
        now += 500;
        puff(BurrowParticles.ENCHANT);
        game.ticks(4);
        assertEquals("unknown", found.getFirst().get("kind"));
        assertTrue(hud().contains("Burrow found"));
        now += 2200;
        puff(BurrowParticles.START);
        now += 500;
        puff(BurrowParticles.START);
        assertEquals(2, found.size());
        assertEquals("unknown", found.getLast().get("from"));
        assertEquals("start", found.getLast().get("kind"));
        assertEquals(List.of("sound PING"), game.alerts());
    }

    private void use(String item) {
        game.kernel().events().post(new ItemUsed(SpadeCheckTest.item(item, ""), feet.add(0, 1.62, 0),
                new Vec3(1, 0, 0), now));
    }

    private void cast() {
        use("ANCESTRAL_SPADE");
        var curve = new SpadeCurve(feet.add(1, 1.62, 0), new Vec3(1, 0, 0));
        for (Vec3 p : SpadeCurveTest.sample(curve, target, 4)) {
            now += 100;
            game.kernel().events().post(SpadeTrailTest.point(p, now));
        }
    }

    @Test
    void guessJoinsRouteAndYieldsToFind() {
        start(true);
        target = feet.add(60, 0, 0);
        cast();
        assertEquals(1, guesses.size());
        assertEquals(true, guesses.getFirst().get("exact"));
        assertEquals(60L, values.get(SpadeGuesser.DISTANCE).orElseThrow());
        assertEquals(0L, values.get(SpadeGuesser.RADIUS).orElseThrow());
        assertEquals(0L, values.get(KNOWN).orElseThrow());
        assertEquals(new Shape.Outline(Box.block(60, 69, 0), 0xFFB18CFF, false, false), shapes().getFirst());
        assertEquals(new Shape.Guide(target, false, 0xFFB18CFF, false), shapes().getLast());
        assertTrue(hud().contains("Guess"));
        feet = target;
        game.ticks(4);
        treasure();
        assertEquals("found", answers.getFirst().get("reason"));
        assertEquals(1, found.size());
        assertTrue(values.get(SpadeGuesser.EXACT).isEmpty());
        assertEquals(1, shapes().stream().filter(Shape.Outline.class::isInstance).count());
        assertEquals(1L, values.get(TREASURE).orElseThrow());
    }

    @Test
    void fallbackShowsFlatAreaOnlyAfterEightPoints() {
        start(true);
        use("ANCESTRAL_SPADE");
        Vec3 start = feet.add(1, 1.62, 0);
        var curve = new SpadeCurve(start, new Vec3(1, 0, 0));
        Vec3 end = feet.add(60.25, 0, 0);
        for (int i = 0; i < 10; i++) {
            if (i < 8) assertTrue(guesses.isEmpty());
            now += 100;
            game.kernel().events().post(SpadeTrailTest.point(curve.at(end, i / curve.steps(end)), now));
        }
        assertEquals(1, guesses.size());
        assertEquals(8, guesses.getFirst().get("points"));
        assertFalse(values.get(SpadeGuesser.EXACT).orElseThrow());
        assertEquals(2L, values.get(SpadeGuesser.RADIUS).orElseThrow());
        assertEquals(new Shape.Outline(Box.around(feet.add(60, 0, 0), 4, 0), 0xFFB18CFF, false, false),
                shapes().getFirst());
        assertTrue(shapes().get(2).toString().contains("Guess · within 2 m"));
        sight();
        feet = feet.add(57, 0, 0);
        game.ticks(5);
        assertTrue(values.get(SpadeGuesser.RADIUS).isPresent());
        assertTrue(reads.isEmpty());
    }

    @Test
    void aFirstEstimateNearAKnownBurrowDoesNotEndTheCast() {
        start(true);
        Vec3 origin = feet;
        target = origin.add(56, 0, 0);
        feet = target;
        game.ticks(4);
        treasure();
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        feet = origin;
        game.ticks(4);
        now += 1000;
        use("ANCESTRAL_SPADE");
        var curve = new SpadeCurve(feet.add(1, 1.62, 0), new Vec3(1, 0, 0));
        // The eighth point says 60 blocks, within the circle around the burrow at 56. The rest bends away from it.
        Vec3 end = feet.add(60.25, 0, 0);
        for (int i = 0; i < 16; i++) {
            now += 100;
            Vec3 point = curve.at(end, i / curve.steps(end)).add(0, 0, i < 8 ? 0 : .05 * (i - 7) * (i - 7));
            game.kernel().events().post(SpadeTrailTest.point(point, now));
            if (i == 7) assertTrue(guesses.isEmpty(), "that burrow is known");
        }
        assertFalse(guesses.isEmpty(), "the later points name another place");
    }

    @Test
    void silenceAndDig() {
        start(true);
        cast();
        now += 3000;
        game.ticks(4);
        assertEquals("disproven", answers.getFirst().get("reason"));
        assertEquals(sentOpens, sentCloses);
        cast();
        feet = target;
        game.accept(new Facts.Chat(GameText.of("You dug out a Griffin Burrow! (1/4)"), false));
        assertEquals("dug", answers.getLast().get("reason"));
        assertTrue(shapes().isEmpty());
    }

    @Test
    void trailLavaDoesNotCompeteWithMobVotes() {
        start(true);
        use("ARCHAIC_SPADE");
        game.kernel().events().post(SpadeTrailTest.point(target, now));
        for (int i = 0; i < 2; i++) {
            now += 500;
            puff(BurrowParticles.ENCHANT);
            puff(BurrowParticles.TREASURE);
            puff(BurrowParticles.MOB);
        }
        assertEquals(1L, values.get(MOB).orElseThrow());
        assertEquals(0L, values.get(TREASURE).orElseThrow());
    }

    @Test
    void failedUsePreservesPreviousGuessAndReplacementIsAtomic() {
        start(true);
        use("STICK");
        assertEquals(0, sentOpens);
        use("DEIFIC_SPADE");
        now += 1100;
        game.kernel().events().post(SpadeTrailTest.point(target, now));
        assertTrue(guesses.isEmpty());
        cast();
        use("ANCESTRAL_SPADE");
        now += 1500;
        game.ticks(4);
        assertEquals(1, guesses.size());
        assertTrue(answers.isEmpty());
        assertTrue(values.get(SpadeGuesser.EXACT).orElseThrow());
        target = target.add(25, 0, 0);
        cast();
        assertEquals("replaced", answers.getFirst().get("reason"));
        assertEquals(2, guesses.size());
        settings.set(GUESS, false);
        assertEquals(sentOpens, sentCloses);
        assertTrue(shapes().isEmpty());
    }

    @Test
    void noPacketHookLeavesClusterDetectionWorking() {
        packets = false;
        start(true);
        cast();
        assertEquals(0, sentOpens);
        assertTrue(guesses.isEmpty());
        treasure();
        assertEquals(1L, values.get(TREASURE).orElseThrow());
    }

    @Test
    void onlyActiveInRitualHubAndQuietOnReturn() {
        start(true);
        var ritual = values.publish(RITUAL);
        ritual.set(false);
        cast();
        ritual.clear();
        for (String island : List.of("dynamic", "garden")) {
            location("mini1A", island);
            cast();
        }
        assertEquals(0, sentOpens);
        assertTrue(guesses.isEmpty());
        location("mini1A", "hub");
        equip();
        settings.set(ALERT, true);
        settings.set(SOUND, true);
        cast();
        assertEquals(List.of("sound PING"), game.alerts());
        location("mini1A", "mining_3");
        now += 5000;
        location("mini1A", "hub");
        assertTrue(values.get(SpadeGuesser.EXACT).orElseThrow());
        assertEquals(sentOpens, sentCloses);
        assertEquals(1, guesses.size());
        assertTrue(answers.isEmpty());
        assertEquals(List.of("sound PING"), game.alerts());
    }

    @Test void chainProgressSurvivesAWarp() {
        start(true);
        game.warp("mini1A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        equip();
        chat("You dug out a Griffin Burrow! (3/8)");
        game.warp("mini3C", "dynamic", "Apple", "00000000-0000-0000-0000-000000000001");
        now += 60_000;
        game.warp("mini2B", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        equip();
        assertEquals(1L, values.get(CHAINS_ACTIVE).orElseThrow());
        game.warp("mini2B", "hub", "Pear", "00000000-0000-0000-0000-000000000002");
        equip();
        assertTrue(values.get(CHAINS_ACTIVE).isEmpty());
    }

    private void ground(String block, String above) {
        var column = HubGroundTest.column(new Vec3(Math.floor(target.x()), target.y() - 1, Math.floor(target.z())),
                block, above);
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of(AreaFact.encode(column))));
    }

    @Test
    void aCastOnGroundThatCannotHoldABurrowIsDropped() {
        start(true);
        target = feet.add(60, 0, 0);
        cast();
        ground("grass_block", "air");
        game.ticks(4);
        assertTrue(answers.isEmpty());
        ground("stone", "air");
        game.ticks(4);
        assertEquals("invalid", answers.getFirst().get("reason"));
        assertTrue(shapes().isEmpty());
        assertTrue(hud().contains("Use the spade"));
        assertTrue(game.hud().happening(Id.of("world.diana_burrows")));
        assertTrue(game.session().mobs().areaRequests().isEmpty());
    }

    @Test
    void aSecondCastAtAMarkedBurrowSaysWhereToStand() {
        start(true);
        target = feet.add(60, 0, 0);
        Vec3 place = feet;
        feet = target;
        game.ticks(4);
        treasure();
        feet = place;
        game.ticks(4);
        cast();
        now += 3100;
        game.ticks(8);
        String from = values.get(CAST_FROM).orElseThrow();
        assertNotEquals(SpadeAdvice.HERE, from);
        assertTrue(hud().contains("Cast from "));
        assertFalse(hud().contains("/warp"));
        settings.set(CAST_ADVICE, false);
        assertTrue(values.get(CAST_FROM).isEmpty());
        settings.set(CAST_ADVICE, true);
        assertTrue(values.get(CAST_FROM).isPresent());
        location("mini2B", "hub");
        assertTrue(values.get(CAST_FROM).isEmpty());
    }

    /** Source of the idea: SBO's Look For Max Chains. Each cast is kept until the chains are all known. */
    @Test
    void collectsChainsBeforeTheFirstDig() {
        start(true);
        settings.set(ALL_CHAINS, true);
        assertEquals(SpadeAdvice.HERE, values.get(CAST_FROM).orElseThrow(), "with nothing known any place finds one");
        assertTrue(hud().contains("Cast here"));
        target = feet.add(60, 0, 0);
        cast();
        now += 3100;
        game.ticks(4);
        assertEquals(1, outlines());
        Vec3 home = feet;
        feet = home.add(0, 0, 30);
        target = feet.add(40, 0, 0);
        cast();
        now += 3100;
        game.ticks(4);
        assertEquals(2, outlines(), "the first guess waits");
        assertTrue(answers.isEmpty());
        // Three more casts at the waiting ones bring nothing new. The fourth ends the search.
        for (int i = 0; i < 4; i++) {
            assertTrue(values.get(CAST_FROM).isPresent(), "cast " + i);
            cast();
            now += 3100;
            game.ticks(4);
        }
        assertTrue(values.get(CAST_FROM).isEmpty() || !hud().contains("Cast here"));
        assertEquals(2, outlines(), () -> shapes() + " " + answers);
        chat("You dug out a Griffin Burrow! (1/4)");
        game.ticks(4);
        assertTrue(values.get(CAST_FROM).isEmpty(), "inside a chain the spade follows it");
    }

    private long outlines() {
        return shapes().stream().filter(Shape.Outline.class::isInstance).count();
    }

    private void burrowAt(double x) {
        target = new Vec3(x, 70, .5);
        treasure();
    }

    private int colour() { return assertInstanceOf(Shape.Outline.class, shapes().getFirst()).argb(); }

    @Test
    void theMarkerLimitKeepsTheNearestAndStillCountsAll() {
        start(true);
        settings.set(ROUTE, "nearest");
        settings.set(OUTLINE, false);
        settings.set(LINE, false);
        settings.set(MARK, "outline");
        burrowAt(20.5);
        burrowAt(12.5);
        assertEquals(1, shapes().size(), "only the next burrow has a beam");
        settings.set(BEAMS_ALL, true);
        assertEquals(2, shapes().size());
        settings.set(MAX_MARKERS, 1L);
        assertEquals(List.of(new Shape.Beam(new Vec3(12.5, 70, .5), BurrowKind.TREASURE.colour)), shapes());
        assertEquals(2L, values.get(KNOWN).orElseThrow());
        assertTrue(hud().contains("2 Treasure"));
        // Close up a beam only hides the ground.
        settings.set(BEAM_DISTANCE, 12L);
        assertTrue(shapes().isEmpty());
        settings.set(BEAM_DISTANCE, 11L);
        assertEquals(1, shapes().size());
    }

    @Test
    void labelsWithoutNumbersAndUnusableColours() {
        start(true);
        treasure();
        assertTrue(shapes().toString().contains("1 · Treasure"));
        settings.set(NUMBERS, false);
        assertTrue(shapes().toString().contains("Treasure"));
        assertFalse(shapes().toString().contains("1 · "));
        for (String wrong : List.of("reddish", "12345", "zzzzzz", "#12345", "   ")) {
            settings.set(COLOR_TREASURE, wrong);
            assertEquals(BurrowKind.TREASURE.colour, colour(), wrong);
        }
        settings.set(COLOR_TREASURE, " 80123456 ");
        assertEquals(0x80123456, colour());
    }

    @Test
    void theCardRestsWhileTheMarksSayItAll() {
        start(true);
        var card = Id.of("world.diana_burrows");
        treasure();
        assertTrue(hud().contains("Burrows") && hud().contains("Treasure"), "the details key still shows it");
        assertFalse(game.hud().happening(card));
        settings.set(MARK, "outline");
        hud();
        assertTrue(game.hud().happening(card), "without labels the card is all there is");
        settings.set(MARK, "name");
        hud();
        assertFalse(game.hud().happening(card));
    }

    @Test
    void hidingTheCardKeepsTheMarkers() {
        start(true);
        treasure();
        settings.set(HUD, false);
        assertFalse(hud().contains("Burrows"));
        assertEquals(4, shapes().size());
        settings.set(HUD, true);
        assertTrue(hud().contains("1 Treasure"));
    }

    @Test
    void aBurrowThatStopsSparklingGoesOnlyWhenYouWouldSeeIt() {
        start(true);
        settings.set(ALERT, true);
        settings.set(SOUND, true);
        burrowAt(12.5);
        // Too far away for its particles: it stays, however long that takes.
        feet = new Vec3(-60.5, 70, .5);
        now += 60_000;
        game.ticks(4);
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        // Nearby without the spade nothing sparkles either.
        held.clear();
        feet = new Vec3(.5, 70, .5);
        now += 10_000;
        game.ticks(4);
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        equip();
        now += 2999;
        game.ticks(4);
        assertTrue(cleared.isEmpty());
        now += 1;
        game.ticks(4);
        assertEquals("gone", cleared.getFirst().get("reason"));
        assertEquals(0L, values.get(KNOWN).orElseThrow());
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(NEXT).isEmpty());
        assertEquals(1, game.alerts().size());
    }

    @Test
    void smokeTakesOnlyTheBurrowItRisesFrom() {
        start(true);
        burrowAt(20.5);
        burrowAt(12.5);
        game.kernel().events().post(new ParticleSeen(BurrowParticles.SMOKE, new Vec3(12.5, 70.5, .5), now));
        assertEquals(1, cleared.size());
        assertEquals("smoke", cleared.getFirst().get("reason"));
        assertEquals(12, cleared.getFirst().get("x"));
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        assertEquals(20L, values.get(DISTANCE).orElseThrow());
    }

    @Test
    void aSecondFindWithinTwoSecondsIsMarkedWithoutAnotherSound() {
        start(true);
        settings.set(ALERT, true);
        settings.set(SOUND, true);
        burrowAt(12.5);
        burrowAt(20.5);
        assertEquals(2, found.size());
        assertEquals(1, game.alerts().size());
        assertEquals(2L, values.get(KNOWN).orElseThrow());
        now += 2000;
        burrowAt(-12.5);
        assertEquals(2, game.alerts().size());
    }

    @Test
    void withoutAPositionNothingIsMarkedAndNothingBreaks() {
        start(true);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return false; }
            public Optional<Vec3> feet() { return Optional.empty(); }
        });
        game.ticks(4);
        treasure();
        dig();
        cast();
        chat("Oi! You dug out a Minos Inquisitor!");
        game.ticks(20);
        assertTrue(shapes().isEmpty());
        assertTrue(found.isEmpty());
        assertTrue(values.get(NEXT).isEmpty());
    }

    @Test
    void aWarpKeepsWhatIsFoundAndTheSameSpotIsNoNews() {
        start(true);
        String id = "00000000-0000-0000-0000-000000000001";
        game.warp("mini2B", "hub", "Apple", id);
        equip();
        treasure();
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        game.warp("mini3C", "hub", "Apple", id);
        equip();
        // The burrow is the player's, not the lobby's.
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        assertTrue(shapes().toString().contains("1 · Treasure"));
        assertTrue(cleared.isEmpty());
        treasure();
        assertEquals(1, found.size());
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        game.warp("mini4D", "hub", "Pear", "00000000-0000-0000-0000-000000000002");
        equip();
        assertTrue(shapes().isEmpty());
        assertEquals(0L, values.get(KNOWN).orElseThrow());
    }

    @Test
    void burrowsWaitForARareMob() {
        start(true);
        target = feet.add(60, 0, 0);
        cast();
        assertFalse(shapes().isEmpty());
        settings.set(DianaShare.LABELS, false);
        settings.set(DianaShare.LINE, false);
        settings.set(Setting.toggle("world.chat_coords.enabled", true), false);
        game.kernel().services().get(io.github.maltenn.skyblockultimate.api.trigger.Triggers.class).fire(
                Id.of("world.chat_marker_added"), Map.of("sender", "Bob", "channel", "party",
                        "note", "Minos Inquisitor", "x", 84, "y", 64, "z", 0));
        assertTrue(values.get(DianaShare.NEAREST).isPresent());
        assertFalse(shapes().isEmpty());
        settings.set(RARE_FOCUS, true);
        assertTrue(shapes().isEmpty());
        settings.set(DianaShare.RECEIVE, false);
        assertFalse(shapes().isEmpty());
    }

    @Test
    void theFreeFacesWaitForARareMobToo() {
        start(true);
        sight();
        target = feet.add(3, 0, 0);
        treasure();
        assertTrue(shapes().stream().anyMatch(Shape.Quad.class::isInstance));
        settings.set(DianaShare.LABELS, false);
        settings.set(DianaShare.LINE, false);
        settings.set(Setting.toggle("world.chat_coords.enabled", true), false);
        settings.set(RARE_FOCUS, true);
        game.kernel().services().get(io.github.maltenn.skyblockultimate.api.trigger.Triggers.class).fire(
                Id.of("world.chat_marker_added"), Map.of("sender", "Bob", "channel", "party",
                        "note", "Minos Inquisitor", "x", 84, "y", 64, "z", 0));
        assertTrue(values.get(DianaShare.NEAREST).isPresent());
        assertEquals(List.of(), shapes());
        settings.set(DianaShare.RECEIVE, false);
        assertTrue(shapes().stream().anyMatch(Shape.Quad.class::isInstance));
    }

    @Test
    void otherArrowBlocksOnRequest() {
        beginArrow();
        arrow(new Vec3(1, 0, 0), GREEN);
        long usual = shapes().stream().filter(Shape.Outline.class::isInstance).count();
        settings.set(ARROW_OTHERS, true);
        assertEquals(usual + 12, shapes().stream().filter(Shape.Outline.class::isInstance).count());
    }

    @Test
    void threeCastsWithoutATrailSaySoOnce() {
        start(true);
        for (int i = 0; i < 7; i++) {
            assertEquals(i >= 3, game.said().stream().anyMatch(s -> s.contains("/pq extreme")), "cast " + i);
            use("ANCESTRAL_SPADE");
            now += 3500;
            game.ticks(4);
        }
        assertEquals(1, game.said().stream().filter(s -> s.contains("/pq extreme")).count());
    }

    /** A right click on a burrow digs it and draws no trail, whatever the particle setting is. */
    @Test
    void digsAreNoSilentCasts() {
        start(true);
        for (int i = 2; i < 7; i++) {
            use("ANCESTRAL_SPADE");
            now += 100;
            chat("You dug out a Griffin Burrow! (" + i + "/8)");
            now += 3500;
            game.ticks(4);
        }
        assertTrue(game.said().stream().noneMatch(s -> s.contains("/pq extreme")));
    }

    @Test
    void clicksOnAKnownBurrowAreNoSilentCasts() {
        start(true);
        target = feet.add(3, 0, 0);
        treasure();
        assertFalse(shapes().isEmpty());
        for (int i = 0; i < 5; i++) {
            use("ANCESTRAL_SPADE");
            now += 3100;
            treasure();
            game.ticks(4);
        }
        assertTrue(game.said().stream().noneMatch(s -> s.contains("/pq extreme")));
    }

    /** One answered cast proves the particles arrive, also when the next cast cut its trail short. */
    @Test
    void aTrailInBetweenStartsTheCountAnew() {
        start(true);
        target = feet.add(60, 0, 0);
        for (int i = 0; i < 4; i++) {
            use("ANCESTRAL_SPADE");
            now += 3500;
            game.ticks(4);
            cast();
        }
        assertTrue(game.said().stream().noneMatch(s -> s.contains("/pq extreme")));
    }

    @Test
    void castsNextToAKnownBurrowSayNothingAboutParticles() {
        start(true);
        target = feet.add(3, 0, 0);
        treasure();
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        for (int i = 0; i < 5; i++) {
            treasure();
            use("ANCESTRAL_SPADE");
            now += 3500;
            game.ticks(4);
        }
        assertEquals(1L, values.get(KNOWN).orElseThrow());
        assertTrue(game.said().stream().noneMatch(s -> s.contains("/pq extreme")));
    }
}
