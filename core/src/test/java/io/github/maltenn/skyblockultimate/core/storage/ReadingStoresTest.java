package io.github.maltenn.skyblockultimate.core.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.QuiverHistory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The last pet and quiver of each profile, kept over a restart. */
class ReadingStoresTest {
    private static final PetReading BEE = new PetReading("Bee", 100, Rarity.LEGENDARY, 5.5, -1, -1, "", true, false);
    private static final PetReading TIGER = PetReading.identity("Tiger", 85, false);

    @TempDir
    Path folder;
    private final List<String> problems = new ArrayList<>();
    private final ArrayDeque<Runnable> disk = new ArrayDeque<>();

    private PetStore pets() {
        return new PetStore(folder.resolve("pets.json"), disk::add, problems::add);
    }

    private QuiverStore quivers() {
        return new QuiverStore(folder.resolve("quivers.json"), disk::add, problems::add);
    }

    private void write() {
        while (!disk.isEmpty()) {
            disk.remove().run();
        }
    }

    @Test
    void aPetIsWrittenOnceTheWaitIsOverAndASlowOlderWriteIsDropped() {
        PetStore pets = pets();
        assertEquals(Optional.empty(), pets.last("a"));
        pets.remember("a", BEE);
        for (int i = 0; i < 99; i++) {
            pets.tick();
        }
        assertTrue(disk.isEmpty());
        pets.tick();
        assertEquals(1, disk.size());
        pets.remember("a", BEE);
        for (int i = 0; i < 200; i++) {
            pets.tick();
        }
        assertEquals(1, disk.size(), "the same reading again needs no write");
        pets.remember("a", TIGER);
        pets.flush();
        write();
        assertEquals(TIGER, pets().last("a").orElseThrow());
        assertEquals(List.of(), problems);
    }

    @Test
    void aDamagedPetFileComesBackFromItsBackup() throws IOException {
        PetStore pets = pets();
        pets.remember("a", BEE);
        pets.flush();
        pets.remember("a", TIGER);
        pets.flush();
        Path file = folder.resolve("pets.json");
        String good = Files.readString(file);
        for (String bad : List.of("", "null", "[]", "{", "{}", good.substring(0, good.length() / 2),
                good.replace("\"version\":1", "\"version\":2"), good.replace("85", "201"), good.replace("85", "-1"),
                good.replace("\"Tiger\"", "null"), "{\"version\":1,\"profiles\":{\"a\":null}}")) {
            Files.writeString(file, bad);
            assertEquals(Optional.of(BEE), pets().last("a"), bad);
        }
    }

    @Test
    void aQuiverSurvivesARestartAndDamage() throws IOException {
        var first = new QuiverHistory.Snapshot("Flint Arrow", Map.of("Flint Arrow", 2880L));
        var second = new QuiverHistory.Snapshot("", Map.of("Flint Arrow", 64L));
        QuiverStore quivers = quivers();
        quivers.remember("a", first);
        for (int i = 0; i < 100; i++) {
            quivers.tick();
        }
        write();
        assertEquals(first, quivers().last("a").orElseThrow());
        quivers.remember("a", second);
        quivers.flush();
        Path file = folder.resolve("quivers.json");
        String good = Files.readString(file);
        assertEquals(second, quivers().last("a").orElseThrow());
        for (String bad : List.of("null", good.replace("64", "2881"), good.replace("64", "-1"), good.replace("64", "null"),
                good.replace("\"selected\":\"\"", "\"selected\":null"), good.replace("{\"Flint Arrow\":64}", "5"))) {
            Files.writeString(file, bad);
            assertEquals(Optional.of(first), quivers().last("a"), bad);
        }
        assertEquals(List.of(), problems);
    }

    @Test
    void aDiskThatRefusesIsSaidAndTheReadingStays() throws IOException {
        Files.writeString(folder.resolve("file"), "x");
        PetStore pets = new PetStore(folder.resolve("file").resolve("pets.json"), Runnable::run, problems::add);
        QuiverStore quivers = new QuiverStore(folder.resolve("file").resolve("quivers.json"), Runnable::run, problems::add);
        problems.clear();
        pets.remember("a", BEE);
        pets.flush();
        quivers.remember("a", new QuiverHistory.Snapshot("", Map.of()));
        quivers.flush();
        assertEquals(2, problems.size());
        assertEquals(BEE, pets.last("a").orElseThrow());
    }
}
