package io.github.maltenn.skyblockultimate.domain.fact;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CaptureFileTest {
    private long now = Instant.parse("2026-12-29T16:00:00Z").toEpochMilli();
    private final InstantSource clock = () -> Instant.ofEpochMilli(now);

    @TempDir
    Path folder;

    @Test
    void everyKindComesBackWithItsTime() throws Exception {
        var file = new CaptureFile(folder, 1 << 20, clock);
        List<Fact> facts = List.of(new Facts.MenuClick(13, 0), new Facts.Command("warp mines"),
                new Facts.Pose(1.5, 64, -3.25, 90, 10, true), new Facts.Shown("card", "mining.commissions", "Goblin Slayer"),
                new Facts.Guide("mining.commission_route", 12, 1, 2, 3), new Facts.Chat(GameText.of("Hi"), false),
                new Facts.Held(0, "DUNGEONBREAKER", "Dungeonbreaker", List.of("Charges: 20/20")),
                new Facts.ItemTry("drop", -1, "STICK", "Stick", false), new Facts.Broke("minecraft:stone", 1, 2, -3),
                new Facts.ParticlesNear(Map.of("minecraft:dust#ff0000", 12)),
                new Facts.People(List.of(new Facts.People.Person("Somebody", 1.5, 64, 2, 90, ""))),
                new Facts.DungeonMap(3, null, List.of(new Facts.DungeonMap.Mark("player", 4.5, 6, 8, ""))));
        file.start();
        for (Fact fact : facts) {
            now += 50;
            file.add(7, fact);
        }
        assertTrue(file.shutdown(60), "all is written"); // a build PC can be very busy
        var read = read(files().getFirst());
        assertEquals(facts, read.stream().map(TimedFact::fact).toList());
        assertEquals(now, read.getLast().at());
        assertEquals(now - 550, read.getFirst().at());
    }

    @Test
    void aNewFileBeginsWhereTheOldOneEnds() throws Exception {
        var file = new CaptureFile(folder, 1 << 20, clock);
        file.start();
        file.add(1, new Facts.Connection(true));
        file.start(); // in the same second: another name
        file.add(2, new Facts.Connection(false));
        assertTrue(file.shutdown(60), "all is written"); // a build PC can be very busy
        assertEquals(2, files().size());
        assertEquals(2, files().stream().mapToInt(f -> read(f).size()).sum());
        assertFalse(file.isOpen());
    }

    @Test
    void theOldestGoFirstAndNothingElseIsTouched() throws Exception {
        Files.write(folder.resolve("2026-12-01_10-00-00.jsonl.gz"), new byte[600]);
        Files.write(folder.resolve("2026-12-02_10-00-00.jsonl.gz"), new byte[600]);
        Files.write(folder.resolve("on"), new byte[0]);
        Files.write(folder.resolve("holiday.jsonl.gz"), new byte[5000]);
        var file = new CaptureFile(folder, 1000, clock);
        file.start();
        assertTrue(file.shutdown(60), "all is written"); // a build PC can be very busy
        assertFalse(Files.exists(folder.resolve("2026-12-01_10-00-00.jsonl.gz")));
        assertTrue(Files.exists(folder.resolve("2026-12-02_10-00-00.jsonl.gz")));
        assertTrue(Files.exists(folder.resolve("on")));
        assertTrue(Files.exists(folder.resolve("holiday.jsonl.gz")));
    }

    @Test
    void aFolderThatCannotBeWrittenIsSaidOnce() throws Exception {
        Path blocked = Files.write(folder.resolve("blocked"), new byte[1]);
        var file = new CaptureFile(blocked, 1000, clock);
        file.start();
        file.add(1, new Facts.Connection(true));
        assertTrue(file.shutdown(60), "all is written"); // a build PC can be very busy
        assertNotNull(file.takeProblem());
        assertEquals(null, file.takeProblem());
    }

    @Test
    void aFolderThatIsBusyForAMomentLosesNothing() throws Exception {
        Path busy = Files.write(folder.resolve("busy"), new byte[1]);
        var file = new CaptureFile(busy, 1000, clock);
        file.start();
        file.add(1, new Facts.Connection(true));
        Files.delete(busy);
        assertTrue(file.shutdown(60), "all is written");
        assertEquals(null, file.takeProblem());
        try (var all = Files.list(busy)) {
            assertEquals(1, read(all.findFirst().orElseThrow()).size());
        }
    }

    private List<Path> files() throws IOException {
        try (var all = Files.list(folder)) {
            return all.filter(f -> f.toString().endsWith(".gz")).sorted().toList();
        }
    }

    private static List<TimedFact> read(Path file) {
        try (var in = new GZIPInputStream(Files.newInputStream(file))) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().map(FactCodec::decode).toList();
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
