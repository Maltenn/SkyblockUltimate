package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraBuild.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KuudraBuildTest {
    private static final String PROMPT = "Sneak and punch to build!";
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long seconds;
    private final List<Map<String, Object>> events = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path dir) {
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochSecond(seconds),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        settings.set(DONE_ALERT, true);
        game.services().triggers().listen(Id.of("combat.kuudra_build"), events::add);
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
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

    private void build() {
        chat("[NPC] Elle: The supplies are in the lava!");
        for (int i = 1; i <= 6; i++) chat("Alex recovered one of Elle's supplies! (" + i + "/6)");
        assertEquals("build", values.get(KuudraSupplies.PHASE).orElseThrow());
        assertTrue(game.session().mobs().watchedBlocks().isEmpty());
    }

    @Test
    void freshRowAndPersonalSpeed() {
        build();
        assertFalse(content(values).toString().contains("Fresh"));
        chat("Party > Alex: FRESH");
        assertTrue(content(values).toString().contains("Alex 10s"));
        assertFalse(content(values).toString().contains("×2"));
        chat(KuudraFreshPatternsTest.OWN);
        String card = content(values).toString();
        assertTrue(card.contains("Fresh") && card.contains("You 10s") && !card.contains("×2"));
        settings.set(KuudraFresh.ROW, false);
        assertFalse(content(values).toString().contains("Fresh"));
        settings.set(KuudraFresh.ROW, true);
        seconds = 10;
        game.ticks(20);
        assertFalse(content(values).toString().contains("×2"));
        assertFalse(content(values).toString().contains("Fresh"));
    }

    private void scan(String... tags) {
        var rows = new ArrayList<SeenEntity>();
        for (int i = 0; i < tags.length; i++) {
            rows.add(new SeenEntity(i + 1, SeenEntity.NAME_TAG, tags[i], 5 * (i + 1), 64, 0, 0, 0));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, rows));
    }

    private void progress(int n) {
        scan("Progress 45%", PROMPT, "Complete!", "Building Progress " + n + "% (3 Players Helping)");
    }

    private Optional<Edit> edit(String text) {
        return game.services().nameTagText().edit(new Tag(1, text, List.of(new Span(text, 1, false))));
    }

    private void cleared() {
        for (var key : List.of(PERCENT, ESTIMATE, HELPERS, PILES_LEFT, PILES_TOTAL, PILE_DISTANCE, RATE, ETA)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
        assertEquals(Element.EMPTY, content(values));
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    @Test
    void wholeRun() {
        scan("Progress 45%", "Ballista 10%");
        cleared();
        assertEquals(SupplyRun.PILE_BLOCKS, game.session().mobs().watchedBlocks());
        build();
        assertTrue(content(values).toString().contains("Go closer"));
        settings.set(STUN_PERCENT, 60L);
        int warnings = Collections.frequency(game.alerts(), "sound WARNING");
        progress(40);
        assertEquals(40L, values.get(PERCENT).orElseThrow());
        assertFalse(values.get(ESTIMATE).orElseThrow());
        assertEquals(2L, values.get(PILES_LEFT).orElseThrow());
        assertEquals(3L, values.get(PILES_TOTAL).orElseThrow());
        assertEquals(3L, values.get(HELPERS).orElseThrow());
        assertEquals(5.0, values.get(PILE_DISTANCE).orElseThrow());
        var shapes = game.services().worldShapes().shapes();
        assertEquals(4, shapes.size());
        var labels = new ArrayList<String>();
        for (var shape : shapes) {
            if (shape instanceof Shape.Label label) {
                assertFalse(label.throughWalls());
                assertTrue(label.showDistance());
                labels.add(label.text());
            } else {
                var box = assertInstanceOf(Shape.Outline.class, shape);
                assertFalse(box.throughWalls());
                assertFalse(box.filled());
            }
        }
        assertEquals(List.of("45%", "Build"), labels);
        settings.set(BEAM, true);
        settings.set(MARKER_RANGE, 6L);
        assertEquals(3, game.services().worldShapes().shapes().size());
        seconds = 5;
        progress(50);
        assertEquals(2.0, values.get(RATE).orElseThrow());
        assertEquals(25L, values.get(ETA).orElseThrow());
        assertTrue(content(values).toString().contains("at 60% · in 5s"));
        seconds = 10;
        progress(60);
        progress(62);
        assertEquals(1, Collections.frequency(game.alerts(), "title Go stun"));
        assertEquals(warnings + 1, Collections.frequency(game.alerts(), "sound WARNING"));
        assertEquals(1, events.stream().filter(e -> e.get("kind").equals("stun")).count());
        progress(54);
        assertEquals(Map.of("kind", "drop", "percent", 54L, "tier", -1L, "delta", 8L), events.getLast());
        seconds++;
        progress(48);
        progress(52);
        assertEquals(List.of("Build dropped 8%"), lines.stream().filter(s -> s.startsWith("Build dropped")).toList());
        assertEquals(1, Collections.frequency(events,
                Map.of("kind", "step", "percent", 50L, "tier", -1L, "delta", 0L)));
        chat("[NPC] Elle: The ballista is ready!");
        game.readLines();
        assertEquals(1, Collections.frequency(lines, "Ballista built"));
        assertNotEquals(Element.EMPTY, content(values));
        seconds += 3;
        scan("Ballista 99%");
        cleared();
    }

    @Test
    void lowerTierAndSilentCompletion() {
        build();
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of(" ⏣ Kuudra's Hollow (T2)"))));
        assertEquals(2L, values.get(KuudraHealth.TIER).orElseThrow());
        settings.set(STUN_PERCENT, 60L);
        settings.set(DONE_ALERT, false);
        int warnings = Collections.frequency(game.alerts(), "sound WARNING");
        progress(60);
        progress(100);
        chat("[NPC] Elle: The ballista is ready!");
        assertFalse(game.alerts().contains("title Go stun"));
        assertEquals(warnings, Collections.frequency(game.alerts(), "sound WARNING"));
        assertFalse(lines.contains("Ballista built"));
        assertEquals(1, events.stream().filter(e -> e.get("kind").equals("done")).count());
    }

    @Test
    void renderingAndEstimate() {
        settings.set(TAGS, "hide");
        assertTrue(edit("Progress 45%").isEmpty());
        build();
        scan("Progress 45%", "Completed");
        assertTrue(values.get(ESTIMATE).orElseThrow());
        assertTrue(content(values).toString().contains("~72%"));
        for (var text : List.of(PROMPT, "Progress 45%", "Completed", "Ballista 42%")) {
            assertTrue(edit(text).orElseThrow().hidden());
        }
        assertTrue(edit("45").isEmpty());
        assertTrue(edit("[Lv90] Zombie 2,000/2,000❤").isEmpty());
        settings.set(TAGS, "compact");
        assertTrue(edit(PROMPT).isEmpty());
        assertEquals("45%", edit("Progress 45%").orElseThrow().spans().getFirst().text());
        assertEquals(new Span("Ballista 100%", 0x6EE7B7, true),
                edit("Building Progress 100%").orElseThrow().spans().getFirst());
        settings.set(TAGS, "keep");
        assertTrue(edit("Progress 45%").isEmpty());
        assertTrue(edit(PROMPT).isEmpty());
        location("hub");
        cleared();
    }

    @Test
    void independentOfSupplies() {
        settings.set(Setting.toggle("combat.kuudra_supplies.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(KuudraSupplies.PHASE).isEmpty());
        scan(PROMPT);
        cleared();
        settings.set(STUN_PERCENT, 15L);
        progress(20);
        assertEquals(20L, values.get(PERCENT).orElseThrow());
        seconds = 2;
        scan(PROMPT);
        assertNotEquals(Element.EMPTY, content(values));
        seconds = 4;
        scan(PROMPT);
        cleared();
        progress(30);
        assertEquals(1, events.stream().filter(e -> e.get("kind").equals("stun")).count());
        settings.set(TAGS, "hide");
        assertTrue(edit(PROMPT).orElseThrow().hidden());
        settings.set(Setting.toggle("combat.kuudra_build.enabled", true), false);
        game.kernel().features().refresh();
        cleared();
        assertTrue(edit(PROMPT).isEmpty());
    }

    @Test
    void basicNeedsNoStunnerWithKuudraHealthOffEither() {
        settings.set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("combat.kuudra_health.enabled", true), false);
        game.kernel().features().refresh();
        build();
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of(" ⏣ Kuudra's Hollow (T1)"))));
        settings.set(STUN_PERCENT, 60L);
        progress(60);
        assertFalse(game.alerts().contains("title Go stun"), game.alerts()::toString);
    }

    @Test
    void oneFinishedPileInViewIsNotTheBallista() {
        build();
        scan("Progress 100%");
        assertFalse(lines.contains("Ballista built"), lines.toString());
        progress(60);
        assertEquals(60L, values.get(PERCENT).orElseThrow());
        chat("[NPC] Elle: The ballista is ready!");
        assertEquals(1, Collections.frequency(lines, "Ballista built"));
    }
}
