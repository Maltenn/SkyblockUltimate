package io.github.maltenn.skyblockultimate.domain.playtest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class PlaytestTest {
    private static final String SMALL = """
            {"areas": [
              {"id": "a", "name": "A", "where": "Hub", "minutes": 10, "steps": [
                {"id": "one", "title": "One", "todo": ["do one"]},
                {"id": "two", "title": "Two", "todo": ["do two"], "optional": true, "where": "Mines"}
              ]},
              {"id": "b", "name": "B", "where": "Garden", "minutes": 5, "steps": [
                {"id": "three", "title": "Three", "todo": ["do three"], "judge": ["ok?"], "features": ["farm-rate"], "enable": ["garden.farming"]}
              ]}
            ]}
            """;

    @Test
    void builtInRouteLoadsAndEveryFeatureIsAParityRow() throws IOException {
        PlaytestScript script = PlaytestScript.builtIn();
        assertTrue(script.areas().size() >= 8);
        assertTrue(script.steps().size() >= 40);
        Path parity = Path.of("..", "docs", "parity.md");
        if (!Files.exists(parity)) {
            return;
        }
        Set<String> rows = new HashSet<>();
        Matcher m = Pattern.compile("(?m)^\\| ([a-z0-9-]+) \\|").matcher(Files.readString(parity));
        while (m.find()) {
            rows.add(m.group(1));
        }
        Set<String> featureIds = new HashSet<>();
        Pattern registered = Pattern.compile("@RegisterFeature\\(id = \"([^\"]+)\"");
        try (var files = Files.walk(Path.of("..", "features"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                Matcher r = registered.matcher(Files.readString(file));
                while (r.find()) {
                    featureIds.add(r.group(1));
                }
            }
        }
        for (PlaytestScript.Step step : script.steps()) {
            for (String feature : step.features()) {
                assertTrue(rows.contains(feature), step.id() + " names unknown parity row " + feature);
            }
            for (String feature : step.enable()) {
                assertTrue(featureIds.contains(feature), step.id() + " enables unknown feature " + feature);
            }
        }
    }

    @Test
    void parsesAreasStepsAndDefaults() {
        PlaytestScript script = PlaytestScript.parse(new StringReader(SMALL));
        assertEquals(15, script.minutes());
        PlaytestScript.Step two = script.steps().get(1);
        assertEquals("a.two", two.id());
        assertEquals("Mines", two.where());
        assertTrue(two.optional());
        assertEquals("Hub", script.steps().get(0).where());
        assertEquals(List.of("farm-rate"), script.steps().get(2).features());
        assertEquals(List.of("garden.farming"), script.steps().get(2).enable());
        assertEquals(5, script.area("a").orElseThrow().requiredMinutes());
    }

    @Test
    void theRouteIsReadWhenSomebodyAsksForIt() {
        int[] reads = {0};
        Playtest run = new Playtest(() -> {
            reads[0]++;
            return PlaytestScript.parse(new StringReader(SMALL));
        }, List.of("a.one", "gone.step"));
        assertFalse(run.running());
        assertEquals(Optional.empty(), run.current());
        assertEquals(0, run.enables().size());
        run.stop();
        assertEquals(0, reads[0]);
        assertEquals(List.of("a.one"), run.done());
        assertTrue(run.start("", true));
        assertEquals("a.two", run.current().orElseThrow().id());
        assertEquals(1, reads[0]);
    }

    @Test
    void theQuickRunStaysOutOfTheWholeRoute() {
        PlaytestScript script = PlaytestScript.builtIn();
        var quick = script.area("quick").orElseThrow();
        assertTrue(quick.extra());
        assertTrue(script.steps().containsAll(quick.steps()));
        assertTrue(script.route().stream().noneMatch(s -> s.area().equals("quick")));
        assertEquals(script.steps().size() - quick.steps().size(), script.route().size());

        Playtest run = new Playtest(() -> script, List.of("quick.menus"));
        assertTrue(run.start("quick", false));
        assertEquals("quick.dungeon", run.current().orElseThrow().id());
        assertEquals(quick.steps().size(), run.length());
        assertTrue(run.start("", true));
        assertEquals(script.route().size(), run.length());
        assertEquals("hub", run.current().orElseThrow().area());
    }

    @Test
    void rejectsMistakes() {
        assertThrows(IllegalArgumentException.class, () -> PlaytestScript.parse(new StringReader("{}")));
        assertThrows(IllegalArgumentException.class, () -> PlaytestScript.parse(new StringReader(
                "{\"areas\":[{\"id\":\"a\",\"name\":\"A\",\"where\":\"x\",\"steps\":[{\"id\":\"s\",\"title\":\"S\"}]}]}")));
        assertThrows(IllegalArgumentException.class, () -> PlaytestScript.parse(new StringReader(
                "{\"areas\":[{\"id\":\"a\",\"name\":\"A\",\"where\":\"x\",\"steps\":[{\"id\":\"s\",\"title\":\"S\","
                        + "\"todo\":[\"" + "x".repeat(PlaytestScript.MAX_LINE + 1) + "\"]}]}]}")));
        assertThrows(IllegalArgumentException.class, () -> PlaytestScript.parse(new StringReader(
                "{\"areas\":[{\"id\":\"a\",\"name\":\"A\",\"where\":\"x\",\"steps\":["
                        + "{\"id\":\"s\",\"title\":\"S\",\"todo\":[\"t\"]},{\"id\":\"s\",\"title\":\"S\",\"todo\":[\"t\"]}]}]}")));
    }

    @Test
    void walksARunAndResumesAtTheFirstOpenStep() {
        PlaytestScript script = PlaytestScript.parse(new StringReader(SMALL));
        Playtest run = new Playtest(() -> script, List.of("a.one", "gone.step"));
        assertEquals(List.of("a.one"), run.done());
        assertFalse(run.current().isPresent());
        assertTrue(run.start("", false));
        assertEquals("b.three", run.current().orElseThrow().id()); // the optional step stays out
        assertEquals(2, run.length());
        assertTrue(run.start("", true));
        assertEquals("a.two", run.current().orElseThrow().id());
        assertEquals(2, run.position());
        assertEquals("b.three", run.skip().orElseThrow().id());
        assertFalse(run.isDone("a.two"));
        assertTrue(run.next().isEmpty());
        assertTrue(run.finished());
        assertTrue(run.isDone("b.three"));
        assertEquals("b.three", run.back().orElseThrow().id());

        assertFalse(run.start("nope", true));
        assertTrue(run.start("B", false));
        assertEquals(Set.of("garden.farming"), run.enables());
        assertEquals("b", run.scope());
        // Every step of B is done: the run starts at its first step again.
        assertEquals("b.three", run.current().orElseThrow().id());
        assertEquals(1, run.doneIn(script.area("b").orElseThrow()));
        run.stop();
        assertTrue(run.current().isEmpty());
    }

    @Test
    void logLinesCarryTypeWallAndTick() {
        PlaytestScript.Step step = PlaytestScript.parse(new StringReader(SMALL)).steps().get(2);
        JsonObject line = JsonParser.parseString(PlaytestLog.step(1000, 20, step, 3, 3)).getAsJsonObject();
        assertEquals("step", line.get("type").getAsString());
        assertEquals(1000, line.get("wall").getAsLong());
        assertEquals(20, line.get("tick").getAsLong());
        assertEquals("b.three", line.get("step").getAsString());
        assertEquals("farm-rate", line.getAsJsonArray("features").get(0).getAsString());
        JsonObject mic = JsonParser.parseString(PlaytestLog.mic(5, "on", "x.wav", 16000, null)).getAsJsonObject();
        assertFalse(mic.has("tick"));
        assertEquals(16000, mic.get("rate").getAsInt());
        assertEquals("all", JsonParser.parseString(PlaytestLog.session(1, 2, "r.jsonl", "", 4))
                .getAsJsonObject().get("scope").getAsString());
    }
}
