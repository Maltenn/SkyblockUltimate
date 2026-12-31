package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BeachBallTest {
    private static final String START = BeachBallPatterns.START.examples().get(0);
    private static final String GIANT_START = BeachBallPatterns.START.examples().get(1);
    private static final String GIANT_END = BeachBallPatterns.GIANT_RESULT.examples().getFirst();

    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Vec3 feet = new Vec3(0, 70, 0);
    private int age;
    private final List<Map<String, Object>> done = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                feature -> feature.enabledByDefault() && feature.id().value().equals("everyday.beach_ball"),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        values = game.session().values();
        game.services().triggers().listenAll((id, fields) -> {
            if (id.equals(Id.of("beach_ball.done"))) done.add(fields);
        });
        game.warp("mini1", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private static SeenEntity ball(int id, String skin, double x, double y, double z, long age) {
        return new SeenEntity(id, SeenEntity.HEAD, "texture:" + skin, x, y, z, 0.5, 2, skin, age);
    }

    private void see(SeenEntity... balls) {
        now = now.plusMillis(200);
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of(balls)));
        game.ticks(4);
    }

    /** Ten reads for each flight of 40 ticks, drifting along x. */
    private void fly(int reads, String skin, SeenEntity... others) {
        for (int i = 0; i < reads; i++, age += 4) {
            double t = age % 40;
            var all = new ArrayList<>(List.of(others));
            all.add(ball(7, skin, 0.05 * age, 71.2 + .8 * t - .02 * t * t, 0, age));
            see(all.toArray(SeenEntity[]::new));
        }
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private String card() {
        return BeachBall.content(values).toString();
    }

    @Test
    void nothingIsReadBeforeTheStartLine() {
        fly(30, BeachBallSkins.NORMAL);
        assertEquals(Element.EMPTY, BeachBall.content(values));
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(BeachBall.BOUNCES).isEmpty());
    }

    @Test
    void aPauseOfTheTrackersHoldsTheTreatsAndNotTheResult() {
        game.services().trackers().setPaused(true);
        chat(GIANT_END);
        assertEquals(1, done.size());
        assertEquals(0L, done.getFirst().get("session"));
        assertEquals(0L, values.get(BeachBall.TREATS).orElse(0L));
    }

    @Test
    void countsYourBallAndMarksTheSpot() {
        chat(START);
        // An older ball flies closer by, a new one of somebody else farther off.
        fly(6, BeachBallSkins.NORMAL, ball(3, BeachBallSkins.NORMAL, 0, 72, 0, 900),
                ball(4, BeachBallSkins.NORMAL, 20, 72, 0, 3));
        var ring = shapes().stream().filter(Shape.Round.class::isInstance).map(Shape.Round.class::cast).findFirst().orElseThrow();
        assertEquals(2, ring.center().x(), 0.15);
        assertEquals(70.05, ring.center().y(), 1e-6);
        int away = ring.argb();
        feet = new Vec3(2, 70, 0);
        fly(1, BeachBallSkins.NORMAL);
        ring = (Shape.Round) shapes().getFirst();
        assertNotEquals(away, ring.argb());
        fly(20, BeachBallSkins.NORMAL);
        assertEquals(2L, values.get(BeachBall.BOUNCES).orElseThrow());
        assertTrue(card().contains("2/40"));
        assertTrue(game.said().isEmpty());
    }

    private void bar(String text) {
        game.accept(new Facts.Chat(GameText.of(text), true));
    }

    /** SkyHanni #6838: the game says the count itself. */
    @Test
    void theActionBarCountsBetterThanTheFlight() {
        bar("62,085/1,710     Bounces: 3     297/297 Mana");
        assertTrue(values.get(BeachBall.BOUNCES).isEmpty(), "no ball of yours is up");
        chat(START);
        fly(3, BeachBallSkins.NORMAL);
        bar("62,085/1,710     Bounces: 8     297/297 Mana");
        fly(1, BeachBallSkins.NORMAL);
        assertEquals(8L, values.get(BeachBall.BOUNCES).orElseThrow());
        assertEquals("8", ((Shape.Label) shapes().get(1)).text());
        // Out of sight in the crowd, but the game still counts.
        for (int i = 9; i < 60; i++) {
            bar("62,085/1,710     Bounces: " + i + "     297/297 Mana");
            see();
        }
        assertEquals(59L, values.get(BeachBall.BOUNCES).orElseThrow());
        assertEquals(1, game.said().size() + game.alerts().size());
        for (int i = 0; i < 40; i++) see();
        assertTrue(values.get(BeachBall.UP).isEmpty());
        chat(START);
        age = 0;
        fly(2, BeachBallSkins.NORMAL);
        assertEquals(0L, values.get(BeachBall.BOUNCES).orElseThrow(), "a new ball starts again");
    }

    @Test
    void aJumpDoesNotLiftTheRing() {
        chat(START);
        fly(4, BeachBallSkins.NORMAL);
        feet = new Vec3(0, 71.2, 0);
        fly(2, BeachBallSkins.NORMAL);
        assertEquals(70.05, ((Shape.Round) shapes().getFirst()).center().y(), 1e-6);
    }

    @Test
    void saysOnceThatMorePaysNothing() {
        chat(START);
        fly(10 * 43, BeachBallSkins.NORMAL);
        assertEquals(List.of("everyday.beach_ball line: 40 bounces · full 20 Fishy Treats"), game.said());
        assertTrue(card().contains("Full treats"));
    }

    @Test
    void resultEndsTheBallAndKeepsTheBest() {
        chat(START);
        fly(12, BeachBallSkins.NORMAL);
        chat("INSANE! You kept the Bouncy Beach Ball in the air for 187 bounces and earned 20 Fishy Treats!");
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(BeachBall.UP).isEmpty());
        assertEquals(187L, values.get(BeachBall.BEST).orElseThrow());
        assertTrue(card().contains("187 bounces"));
        chat("AW MAN! You kept the Bouncy Beach Ball in the air for 0 bounces and earned 1 Fishy Treat!");
        assertEquals(187L, values.get(BeachBall.BEST).orElseThrow());
        assertEquals(21L, values.get(BeachBall.TREATS).orElseThrow());
        assertEquals(2L, values.get(BeachBall.BALLS).orElseThrow());
        assertEquals(Map.of("bounces", 0L, "treats", 1L, "giant", false, "session", 21L), done.getLast());
        now = now.plusSeconds(31);
        game.ticks(20);
        assertEquals(Element.EMPTY, BeachBall.content(values));
    }

    @Test
    void giantBallShowsTheTimeAndNoSpot() {
        chat(GIANT_START);
        assertTrue(card().contains("60s"));
        fly(20, BeachBallSkins.GIANT);
        assertTrue(shapes().isEmpty());
        assertEquals(1L, values.get(BeachBall.BOUNCES).orElseThrow());
        chat(GIANT_END);
        assertEquals(5L, values.get(BeachBall.TREATS).orElseThrow());
        assertTrue(values.get(BeachBall.BEST).isEmpty());
        chat(GIANT_START);
        now = now.plusSeconds(76);
        game.ticks(20);
        assertTrue(values.get(BeachBall.UP).isEmpty());
    }

    @Test
    void aGiantBallBesideYoursChangesNothing() {
        chat(START);
        fly(14, BeachBallSkins.NORMAL);
        chat(GIANT_START);
        chat(GIANT_END);
        fly(10, BeachBallSkins.NORMAL);
        assertEquals(2L, values.get(BeachBall.BOUNCES).orElseThrow());
        assertTrue(card().contains("2/40"));
    }

    @Test
    void aBallThatIsGoneTakesTheCardWithIt() {
        chat(START);
        fly(8, BeachBallSkins.NORMAL);
        for (int i = 0; i < 15; i++) see();
        assertEquals(Element.EMPTY, BeachBall.content(values));
        assertTrue(shapes().isEmpty());
        chat(START);
        for (int i = 0; i < 30; i++) see(ball(3, BeachBallSkins.NORMAL, 0, 72, 0, 900));
        assertEquals(Element.EMPTY, BeachBall.content(values));
    }

    @Test
    void aWarpEndsTheBallButNotTheSession() {
        chat(START);
        fly(8, BeachBallSkins.NORMAL);
        chat("AW MAN! You kept the Bouncy Beach Ball in the air for 0 bounces and earned 1 Fishy Treat!");
        chat(START);
        fly(4, BeachBallSkins.NORMAL);
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(Element.EMPTY, BeachBall.content(values));
        assertTrue(shapes().isEmpty());
        assertEquals(1L, values.get(BeachBall.TREATS).orElseThrow());
    }

    @Test
    void playersCannotFakeTheLine() {
        assertFalse(BeachBallPatterns.RESULT.compiled().matcher(
                "[MVP+] Alex: You kept the Bouncy Beach Ball in the air for 9 bounces and earned 20 Fishy Treats!").matches());
        assertTrue(BeachBallPatterns.RESULT.compiled().matcher(
                "GOOD! You kept the Bouncy Beach Ball in the air for 1 bounce and earned 2 Fishy Treats!").matches());
    }

    @Test
    void theMarkAndTheLineCanBeOff() {
        game.kernel().settings().set(BeachBall.LANDING, false);
        game.kernel().settings().set(BeachBall.FULL_LINE, false);
        chat(START);
        fly(10 * 41 + 3, BeachBallSkins.NORMAL);
        assertTrue(shapes().isEmpty());
        assertTrue(game.said().isEmpty());
        assertEquals(41L, values.get(BeachBall.BOUNCES).orElseThrow());
    }
}
