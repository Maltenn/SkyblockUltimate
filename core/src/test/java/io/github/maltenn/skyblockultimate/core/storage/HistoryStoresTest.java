package io.github.maltenn.skyblockultimate.core.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.QuiverHistory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** A save that did not work (a full disk, a file another program holds) is tried again when the game closes. */
class HistoryStoresTest {
    @TempDir
    Path dir;

    private final List<String> problems = new ArrayList<>();

    @Test
    void thePetIsSavedAtTheEndAfterAFailedSave() throws IOException {
        Path file = dir.resolve("pets.json");
        Path blocked = Files.createDirectory(dir.resolve("pets.json.tmp"));
        PetReading reading = PetReading.identity("Bee", 100, false);
        var store = new PetStore(file, Runnable::run, problems::add);
        store.remember("one", reading);
        for (int i = 0; i < 100; i++) store.tick();
        assertEquals(1, problems.size());
        Files.delete(blocked);
        store.flush();
        assertEquals(Optional.of(reading), new PetStore(file, Runnable::run, problems::add).last("one"));
    }

    @Test
    void theQuiverIsSavedAtTheEndAfterAFailedSave() throws IOException {
        Path file = dir.resolve("quivers.json");
        Path blocked = Files.createDirectory(dir.resolve("quivers.json.tmp"));
        var reading = new QuiverHistory.Snapshot("Flint Arrow", Map.of("Flint Arrow", 64L));
        var store = new QuiverStore(file, Runnable::run, problems::add);
        store.remember("one", reading);
        for (int i = 0; i < 100; i++) store.tick();
        assertEquals(1, problems.size());
        Files.delete(blocked);
        store.flush();
        assertEquals(Optional.of(reading), new QuiverStore(file, Runnable::run, problems::add).last("one"));
    }
}
