package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.CrateSpot.*;
import static io.github.maltenn.skyblockultimate.features.combat.KuudraPriority.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class KuudraPriorityTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now;
    private final List<Map<String, Object>> done = new ArrayList<>();
    private static final String START = "[NPC] Elle: Okay adventurers, I will go and fish up Kuudra!";
    private static final String CALL = "Party > [MVP+] Alex: No Shop!";

    @BeforeEach
    void setup(@TempDir Path dir) {
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(Id.of("combat.kuudra_priority_done"), done::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("kuudra");
    }

    @AfterEach
    void clean() { assertEquals(List.of(), game.errors()); }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private void scan(CrateSpot player, SeenEntity... entities) {
        var p = player.pickup;
        game.accept(new Facts.Entities("Me", p.x(), p.y(), p.z(), List.of(entities)));
    }

    private void begin(CrateSpot pre) {
        chat(START);
        assertEquals(PreWatch.BLOCKS, game.session().mobs().watchedBlocks());
        scan(pre);
        chat("[NPC] Elle: Head over to the main platform, I will join you when I get a bite!");
        chat("[NPC] Elle: Not again!");
    }

    private List<Shape.Label> labels() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Label.class::isInstance)
                .map(Shape.Label.class::cast).filter(l -> l.argb() == 0xFFFFCA62).toList();
    }

    private void quiet() {
        assertTrue(labels().isEmpty());
        assertEquals(Element.EMPTY, content(values));
        for (var key : List.of(PRIORITY, DROP, PICKUP)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void bothHeldIdsAndRunReset() {
        for (String block : PreWatch.BLOCKS) {
            begin(TRIANGLE);
            quiet();
            var piles = new SeenEntity[] {
                    new SeenEntity(1, SeenEntity.CARRIED_BLOCK, block, -67, 55, -122, 0, 0),
                    new SeenEntity(2, SeenEntity.CARRIED_BLOCK, block, -143, 55, -125, 0, 0),
                    new SeenEntity(3, SeenEntity.CARRIED_BLOCK, block, -65, 55, -87, 0, 0)};
            scan(TRIANGLE, piles);
            now += 3001;
            scan(TRIANGLE, piles);
            assertEquals("shop", values.get(MISSING).orElseThrow());
            assertEquals("Go X Cannon", values.get(PRIORITY).orElseThrow());
            assertEquals(List.of(new Shape.Label(X_CANNON.pickup.add(0, 3, 0), "X Cannon",
                    0xFFFFCA62, false, true)), labels());
            assertInstanceOf(Element.Box.class, content(values));
            assertTrue(content(values).toString().contains("Crate"));
            game.ticks(41); // Let the title expire before the next identical title.
            chat(START);
            quiet();
            assertTrue(values.get(MISSING).isEmpty());
            assertTrue(values.get(SPOT).isEmpty());
        }
        assertEquals(2, Collections.frequency(game.alerts(), "title Go X Cannon"));
    }

    @Test
    void partyAndDrop() {
        begin(EQUALS);
        chat(CALL);
        assertEquals("Square → place on Shop", values.get(PRIORITY).orElseThrow());
        assertEquals("shop", values.get(DROP).orElseThrow());
        assertEquals(2, labels().size());
        assertTrue(labels().stream().noneMatch(Shape.Label::throughWalls));
        scan(EQUALS, new SeenEntity(4, SeenEntity.NAME_TAG, "✓ SUPPLIES RECEIVED ✓", -98, 78, -112, 0, 0));
        quiet();
        assertEquals(List.of(Map.of("pickup", "square", "how", "filled")), done);
    }

    @Test
    void twoStepsAndNoRepeatedTitle() {
        begin(SLASH);
        chat("Party > Me: No Slash!");
        chat("Party > Me: No Slash!");
        assertEquals("Square first, then Shop", values.get(PRIORITY).orElseThrow());
        chat("Alex recovered one of Elle's supplies! (1/6)");
        assertEquals("square", values.get(PICKUP).orElseThrow());
        chat("Me recovered one of Elle's supplies! (2/6)");
        assertEquals("shop", values.get(PICKUP).orElseThrow());
        assertEquals(1, Collections.frequency(game.alerts(), "title Square first, then Shop"));
        assertEquals(1, Collections.frequency(game.alerts(), "title Go Shop"));
        chat("Alex recovered one of Elle's supplies! (6/6)");
        quiet();
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
    }

    @Test
    void baselineAfterIslandChange() {
        begin(EQUALS);
        chat(CALL);
        assertTrue(values.get(PRIORITY).isPresent());
        location("hub");
        quiet();
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
        chat(CALL);
        assertTrue(values.get(MISSING).isEmpty());
        location("kuudra");
        var alerts = List.copyOf(game.alerts());
        chat(CALL);
        scan(EQUALS, new SeenEntity(1, SeenEntity.CARRIED_BLOCK, "minecraft:player_head", -65, 76, -87, 0, 0));
        assertEquals("shop", values.get(MISSING).orElseThrow());
        quiet();
        assertEquals(alerts, game.alerts());
    }

    @Test
    void liveSettingsAndEnd() {
        settings.set(TITLE, false);
        settings.set(SOUND, true);
        begin(EQUALS);
        chat(CALL);
        assertFalse(game.alerts().contains("title Square → place on Shop"));
        assertTrue(game.alerts().contains("sound PING"), "The sound does not need the big message");
        settings.set(PRE, "x");
        assertEquals("Go X Cannon", values.get(PRIORITY).orElseThrow());
        settings.set(HUD, false);
        assertEquals(Element.EMPTY, content(values));
        assertEquals(1, labels().size());
        settings.set(MARKERS, false);
        settings.set(HUD, true);
        assertNotEquals(Element.EMPTY, content(values));
        assertTrue(labels().isEmpty());
        settings.set(USE_CALLS, false);
        quiet();
        settings.set(USE_CALLS, true);
        chat("[NPC] Elle: OMG! Great work collecting my supplies!");
        quiet();
        assertTrue(values.get(MISSING).isEmpty());
        assertTrue(values.get(SPOT).isEmpty());
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
        chat("[NPC] Elle: Not again!");
        quiet();
    }

    @Test
    void lateArrivalLavaFirstAndSettings() {
        chat(START);
        game.accept(new Facts.Entities("Me", 0, 0, 0, List.of()));
        chat("[NPC] Elle: Head over to the main platform, I will join you when I get a bite!");
        scan(TRIANGLE);
        chat("Party > Alex ✦: no Equals");
        quiet();
        settings.set(SOUND, true);
        chat("[NPC] Elle: ARGH! All of the supplies fell into the lava! You need to retrieve them quickly!");
        assertEquals("Go X Cannon", values.get(PRIORITY).orElseThrow());
        settings.set(ADVANCED, true);
        assertEquals("Go Shop", values.get(PRIORITY).orElseThrow());
        assertEquals(1, Collections.frequency(game.alerts(), "sound PING"));
        chat("[NPC] Elle: Not again!");
        scan(TRIANGLE, new SeenEntity(1, SeenEntity.CARRIED_BLOCK, "minecraft:chest", -65, 76, -87, 0, 0));
        quiet();
        settings.set(INFER, false);
        now = 3000;
        game.ticks(3);
        assertTrue(values.get(MISSING).isEmpty());
        settings.set(INFER, true);
        assertEquals("triangle,shop", values.get(MISSING).orElseThrow());
    }

    @Test
    void disablingReleasesEverything() {
        begin(X);
        chat(CALL);
        settings.set(Setting.toggle("combat.kuudra_priority.enabled", true), false);
        game.kernel().features().refresh();
        quiet();
        assertTrue(values.get(SPOT).isEmpty());
        assertTrue(values.get(MISSING).isEmpty());
        assertEquals(SupplyRun.PILE_BLOCKS, game.session().mobs().watchedBlocks());
    }
}
