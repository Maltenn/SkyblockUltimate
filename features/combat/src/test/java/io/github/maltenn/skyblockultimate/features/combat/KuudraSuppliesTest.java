package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraSupplies.*;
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

class KuudraSuppliesTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long seconds;
    private final List<String> phases = new ArrayList<>();
    private final List<Map<String, Object>> deliveries = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path dir) {
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochSecond(seconds),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(Id.of("combat.kuudra_phase"), data -> phases.add((String) data.get("phase")));
        game.services().triggers().listen(Id.of("combat.kuudra_supply_recovered"), deliveries::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("kuudra");
    }

    @AfterEach
    void clean() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void scan() {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(1, SeenEntity.CARRIED_BLOCK, "minecraft:chest", 10, 64, 1, 0, 0),
                new SeenEntity(2, SeenEntity.NAME_TAG, "Supply chest here", 20, 64, 0, 0, 0),
                new SeenEntity(3, SeenEntity.NAME_TAG, "Supply received", 2, 64, 0, 0, 0))));
    }

    @Test
    void infernalKeepsBossThroughLair() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of(" \u23E3 Kuudra's Hollow (T5)"))));
        chat("[NPC] Elle: " + KuudraPatterns.CLEARED.examples().getFirst());
        assertEquals("boss", values.get(PHASE).orElseThrow());
        chat("[NPC] Elle: " + KuudraPatterns.LAIR.examples().getFirst());
        assertEquals(List.of("boss"), phases);
        chat("[NPC] Elle: " + KuudraPatterns.END.examples().getFirst());
        assertEquals(List.of("boss", "done"), phases);
    }

    @Test
    void infernalReachesTheLairWithKuudraHealthOff() {
        settings.set(Setting.toggle("combat.kuudra_health.enabled", true), false);
        game.kernel().features().refresh();
        infernalKeepsBossThroughLair();
    }

    @Test
    void fullRunAndExit() {
        assertEquals("arrival", values.get(PHASE).orElseThrow());
        assertEquals(Element.EMPTY, content(values));
        assertEquals(SupplyRun.PILE_BLOCKS, game.session().mobs().watchedBlocks());
        chat("[NPC] Elle: The supplies are in the lava!");
        scan();
        assertEquals(SupplyRun.PILE_BLOCKS, game.session().mobs().watchedBlocks());
        assertEquals(1L, values.get(PILES).orElseThrow());
        assertEquals(10.0, values.get(DISTANCE).orElseThrow());
        chat("You grabbed supplies!");
        chat("Alex recovered one of Elle's supplies! (3/6)");
        assertTrue(values.get(CARRYING).orElseThrow());
        assertEquals(20.0, values.get(DISTANCE).orElseThrow());
        assertEquals(3L, values.get(DONE).orElseThrow());
        assertEquals(6L, values.get(TOTAL).orElseThrow());
        String card = content(values).toString();
        for (String row : List.of("Supplies", "3/6", "Phase", "Nearest", "20.0 m", "Carrying", "Yes")) {
            assertTrue(card.contains(row), card);
        }
        assertEquals(false, deliveries.getFirst().get("self"));
        chat("[VIP] Me recovered one of Elle's supplies! (4/6)");
        assertEquals(Map.of("player", "Me", "count", 4L, "total", 6L, "self", true), deliveries.getLast());
        assertFalse(values.get(CARRYING).orElseThrow());
        chat("Alex recovered one of Elle's supplies! (6/6)");
        chat("Alex recovered one of Elle's supplies! (6/6)");
        assertEquals(1, Collections.frequency(game.alerts(), "title Supplies done"));
        assertEquals("build", values.get(PHASE).orElseThrow());
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
        assertTrue(values.get(DISTANCE).isEmpty());
        assertTrue(content(values).toString().contains("6/6"));
        chat("[NPC] Elle: The ballista is ready!");
        assertEquals(SupplyRun.PILE_BLOCKS, game.session().mobs().watchedBlocks());
        scan();
        assertTrue(content(values).toString().contains("Fuel"));
        chat("[NPC] Elle: Follow me to the lair!");
        assertEquals(List.of("supplies", "build", "fuel", "boss"), phases);
        assertEquals(Element.EMPTY, content(values));
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
        location("hub");
        for (var key : List.of(PHASE, DONE, TOTAL, PILES, CARRYING, DISTANCE)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void settingsAndTimeoutRefreshOnScanAndSpotsSurviveReentry() {
        scan();
        settings.set(LINE, true);
        settings.set(HUD, false);
        scan();
        assertTrue(game.services().worldShapes().shapes().stream().anyMatch(Shape.Line.class::isInstance));
        assertEquals(Element.EMPTY, content(values));
        chat("You retrieved supplies!");
        seconds = 60;
        scan();
        assertFalse(values.get(CARRYING).orElseThrow());
        location("hub");
        assertTrue(values.get(DISTANCE).isEmpty());
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
        location("kuudra");
        game.accept(new Facts.Entities("Me", 100, 64, 0, List.of()));
        chat("You picked up supplies!");
        assertEquals(80.0, values.get(DISTANCE).orElseThrow());
    }
}
