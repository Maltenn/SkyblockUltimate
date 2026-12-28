package io.github.maltenn.skyblockultimate.core.walk;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.walk.WalkTape.Change;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class WalkTapeTest {
    private static final Look AHEAD = new Look(0, 0);
    private static final Vec3 START = new Vec3(0, 70, 0), FIRST = new Vec3(20, 70, 0), SECOND = new Vec3(20, 70, 30);
    private final WalkTape tape = new WalkTape(List.of(START, FIRST, SECOND), List.of());

    /** Half a block per tick, as a slow player walks. */
    private Change walk(Vec3 from, Vec3 to) {
        int ticks = (int) Math.ceil(from.distanceTo(to) * 2);
        for (int i = 0; i <= ticks; i++) {
            double t = i / (double) ticks;
            var change = tape.tick(from.add((to.x() - from.x()) * t, (to.y() - from.y()) * t, (to.z() - from.z()) * t),
                    AHEAD, WalkTape.GROUND, 100);
            if (change == Change.TELEPORTED || change == Change.TOO_LONG) return change;
        }
        return Change.NONE;
    }

    @Test
    void oneStretchAfterTheOther() {
        assertEquals(Change.NONE, tape.tick(START, AHEAD, 1, 100), "nothing before the start");
        assertTrue(tape.start(0));
        assertEquals(Change.NONE, tape.tick(new Vec3(0, 70, -30), AHEAD, 1, 100));
        assertEquals(START, tape.target().orElseThrow());
        assertEquals(Change.BEGAN, tape.tick(START, AHEAD, 1, 100));
        assertEquals(FIRST, tape.target().orElseThrow());
        walk(START, FIRST);
        var first = tape.clicked(FIRST, AHEAD, 1).orElseThrow();
        assertEquals(1, first.number());
        assertEquals(START, first.steps().getFirst().feet());
        assertEquals(FIRST, first.steps().getLast().feet());
        assertTrue(tape.rolling(), "the next one begins where this one ended");
        walk(FIRST, SECOND);
        assertEquals(2, tape.clicked(SECOND, AHEAD, 1).orElseThrow().number());
        assertEquals(0, tape.next());
        assertFalse(tape.start(0), "all done");
        assertEquals(2, tape.done().size());
    }

    @Test
    void anotherSoulOnTheWayEndsNothing() {
        tape.start(2);
        tape.tick(FIRST, AHEAD, 1, 100);
        assertTrue(tape.clicked(FIRST, AHEAD, 1).isEmpty());
        assertTrue(tape.rolling());
    }

    @Test
    void aTeleportThrowsTheStretchAway() {
        tape.start(1);
        tape.tick(START, AHEAD, 1, 100);
        assertEquals(Change.TELEPORTED, tape.tick(FIRST, AHEAD, 1, 100));
        assertFalse(tape.rolling());
        assertEquals(1, tape.next());
        assertEquals(START, tape.target().orElseThrow(), "back to where it begins");
        assertTrue(tape.clicked(FIRST, AHEAD, 1).isEmpty());
    }

    @Test
    void standingStillCostsNothing() {
        tape.start(1);
        for (int i = 0; i < 500; i++) tape.tick(START, AHEAD, 1, 100);
        walk(START, FIRST);
        var steps = tape.clicked(FIRST, AHEAD, 1).orElseThrow().steps();
        assertTrue(steps.size() < 50, "steps: " + steps.size());
        assertTrue(steps.get(1).tick() >= 500, "the wait shows in the ticks");
        tape.start(1);
        Change last = Change.NONE;
        for (int i = 0; i < 6_002 && last != Change.TOO_LONG; i++) last = tape.tick(START, AHEAD, 1, 100);
        assertEquals(Change.TOO_LONG, last);
    }

    @Test
    void redoReplacesOneAndGoesOnWithTheNextMissing() {
        tape.start(1);
        walk(START, FIRST);
        tape.clicked(FIRST, AHEAD, 1);
        tape.start(1);
        assertFalse(tape.rolling());
        tape.tick(START, AHEAD, 1, 300);
        walk(START, FIRST);
        assertEquals(300, tape.clicked(FIRST, AHEAD, 1).orElseThrow().speed());
        assertEquals(1, tape.done().size());
        assertEquals(2, tape.next());
        assertThrows(IllegalArgumentException.class, () -> tape.start(3));
    }

    @Test
    void theFileKeepsEveryStep() {
        tape.start(1);
        walk(START, FIRST);
        tape.clicked(FIRST, new Look(-170.2f, 12.3f), 0);
        byte[] file = WalkFile.write("hub", "26.4", "1", tape.done().values());
        assertEquals(List.copyOf(tape.done().values()), WalkFile.read(file));
        assertEquals(1, new WalkTape(List.of(START, FIRST, SECOND), WalkFile.read(file)).done().size());
        assertTrue(new WalkTape(List.of(START, SECOND, FIRST), WalkFile.read(file)).done().isEmpty(), "the soul moved");
        assertThrows(RuntimeException.class, () -> WalkFile.read("{}".getBytes(StandardCharsets.UTF_8)));
    }

    /** The order knows every soul of the Hub that the free guide knows, each once. */
    @Test
    void hubHasEverySoulOnce() throws IOException {
        var stops = WalkFile.stops("hub");
        var souls = new HashSet<Vec3>();
        for (var each : JsonParser.parseString(Files.readString(Path.of("../features/world/src/main/resources/data/world/fairy_souls.json")))
                .getAsJsonObject().getAsJsonObject("islands").getAsJsonArray("hub")) {
            var at = each.getAsJsonArray();
            souls.add(new Vec3(at.get(0).getAsInt() + .5, at.get(1).getAsInt() + .5, at.get(2).getAsInt() + .5));
        }
        assertEquals(82, stops.size());
        assertEquals(souls, new HashSet<>(stops.subList(1, stops.size())));
        new WalkTape(stops, List.of());
    }
}
