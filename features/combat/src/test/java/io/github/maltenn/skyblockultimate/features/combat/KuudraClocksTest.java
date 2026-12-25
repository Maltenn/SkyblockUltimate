package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ServerHeartbeat;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KuudraClocksTest {
    private static final Vec3 OUTSIDE = new Vec3(-101, 79, -106), INSIDE = new Vec3(-161, 49, -186);
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private Instant now = Instant.EPOCH;
    private Vec3 feet = OUTSIDE;
    private boolean blind;
    private long beats = 5000;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
            public boolean blinded() { return blind; }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location();
    }

    private void location() {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "kuudra", null));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void elle(TextPattern pattern) {
        chat("[NPC] Elle: " + pattern.examples().getFirst());
    }

    private void title(String text) {
        game.accept(new Facts.Title(GameText.of(text), true));
    }

    /** Client time passes, and the server ticks {@code server} times. */
    private void pass(int ticks, int server) {
        for (int i = 0; i < ticks; i++) {
            now = now.plusMillis(50);
            if (i < server) game.accept(new Facts.Heartbeat(++beats, now.toEpochMilli()));
            game.ticks(1);
        }
    }

    private void run(int tier) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of(" \u23E3 Kuudra's Hollow (T" + tier + ")"))));
        elle(KuudraPrePatterns.START);
    }

    private String card() {
        return KuudraOverviewCard.content(values).toString();
    }

    private double left() {
        return values.get(KuudraClocks.SECONDS).orElse(-1.0);
    }

    private List<Box> boxes() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Outline.class::isInstance)
                .map(s -> ((Shape.Outline) s).box()).filter(b -> b.min().y() < 40).toList();
    }

    @Test
    void cratesAndBuildCountDown() {
        run(5);
        assertTrue(card().contains("Supplies in") && card().contains("8.9s"), card());
        pass(40, 0);
        assertEquals(6.9, left(), 0.01);
        elle(KuudraPatterns.SUPPLIES);
        assertEquals(-1, left());
        elle(KuudraPatterns.COLLECTED);
        assertTrue(card().contains("Building in"), card());
        pass(110, 110);
        assertEquals(-1, left());
        assertFalse(card().contains("Building in"));
    }

    @Test
    void lagMakesItWait() {
        pass(3, 3);
        run(5);
        pass(40, 20);
        assertEquals(7.9, left(), 0.01);
        settings.set(KuudraOverview.CLOCKS, false);
        assertEquals(-1, left());
        elle(KuudraPatterns.COLLECTED);
        assertEquals(-1, left());
    }

    @Test
    void onlyTheStunnerSeesTheSwallowClock() {
        run(5);
        elle(KuudraPatterns.COLLECTED);
        pass(110, 110);
        title("3");
        assertEquals(-1, left());
        chat("Party > Alex: You purchased Human Cannonball!");
        title("3");
        assertEquals(-1, left());
        chat("You purchased Human Cannonball!");
        title("3");
        assertEquals(4.75, left(), 0.01);
        assertTrue(card().contains("Swallowed in"), card());
        pass(21, 21);
        title("2");
        assertEquals(3.75, left(), 0.01);
        title("Ready");
        assertEquals(3.75, left(), 0.01);
        pass(50, 50);
        blind = true;
        pass(2, 2);
        assertTrue(left() > 0.3 && left() <= 0.45, "" + left());
        elle(KuudraPatterns.READY);
        chat("Alex has been eaten by Kuudra!");
        assertEquals(-1, left());
    }

    @Test
    void podsAreMarkedInsideOnly() {
        run(5);
        elle(KuudraPatterns.COLLECTED);
        pass(10, 10);
        assertEquals(List.of(), boxes());
        chat("You purchased Human Cannonball!");
        title("1");
        feet = INSIDE;
        pass(4, 4);
        assertEquals(-1, left());
        assertEquals(3, boxes().size());
        assertTrue(boxes().contains(KuudraPod.MIDDLE.box));
        settings.set(KuudraOverview.PODS, "right");
        pass(2, 2);
        assertEquals(4, boxes().size());
        assertTrue(boxes().contains(KuudraPod.RIGHT.aim));
        settings.set(KuudraOverview.PODS, "off");
        assertEquals(List.of(), boxes());
        settings.set(KuudraOverview.PODS, "any");
        pass(2, 2);
        elle(KuudraPatterns.READY);
        chat("Alex has been eaten by Kuudra!");
        assertEquals(3, boxes().size());
        chat("Alex destroyed one of Kuudra's pods!");
        assertEquals(List.of(), boxes());
    }

    @Test
    void lowTiersHaveNoPodsAndAWarpForgets() {
        run(2);
        feet = INSIDE;
        elle(KuudraPatterns.COLLECTED);
        pass(4, 4);
        assertEquals(List.of(), boxes());
        chat("You purchased Human Cannonball!");
        game.accept(new Facts.Connection(false));
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location();
        title("3");
        assertEquals(-1, left());
    }

    @Test
    void heartbeatsThatAreNotTicksAreIgnored() {
        var time = new TickCountdown();
        time.accept(new ServerHeartbeat(10, 0));
        time.start(200, 0);
        assertEquals(190, time.left(500));
        time.accept(new ServerHeartbeat(15, 0));
        assertEquals(195, time.left(500));
        time.accept(new ServerHeartbeat(150, 0));
        assertEquals(190, time.left(500));
        time.accept(new ServerHeartbeat(3, 0));
        assertEquals(190, time.left(500));
        assertEquals(0, time.left(60_000));
    }
}
