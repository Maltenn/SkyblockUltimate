package io.github.maltenn.skyblockultimate.core.setting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.PauseGate;
import io.github.maltenn.skyblockultimate.core.setting.SettingsPersistence.LoadResult;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsPersistenceTest {
    @Test
    void pauseNeverDirtiesTheFile() throws IOException {
        var persistence = open();
        store.sessionOnly(PauseGate.SWITCH);
        store.set(SECONDS, 70L);
        ticks(persistence, SettingsPersistence.SAVE_DELAY_TICKS);
        byte[] before = Files.readAllBytes(file);
        for (boolean paused : List.of(true, false)) {
            store.set(PauseGate.SWITCH, paused);
            assertFalse(persistence.hasUnsavedChanges());
            ticks(persistence, SettingsPersistence.SAVE_DELAY_TICKS);
            org.junit.jupiter.api.Assertions.assertArrayEquals(before, Files.readAllBytes(file));
        }
    }

    private static final Setting<Long> SECONDS = Setting.wholeNumber("garden.timer.seconds", 30, 5, 600);

    @TempDir
    Path dir;

    private final ClientThread thread = new ClientThread();
    private final List<String> problems = new ArrayList<>();
    private Path file;

    @BeforeEach
    void setUp() {
        thread.bindToCurrentThread();
        file = dir.resolve("settings.json");
    }

    private SettingsStore store;

    private SettingsPersistence open() {
        store = new SettingsStore(thread);
        return new SettingsPersistence(store, file, Runnable::run, problems::add);
    }

    private static void ticks(SettingsPersistence persistence, int count) {
        for (int i = 0; i < count; i++) {
            persistence.tick();
        }
    }

    @Test
    void savesOnceChangesHaveSettledAndLoadsThemBack() {
        SettingsPersistence persistence = open();
        assertEquals(LoadResult.FRESH, persistence.load());

        store.set(SECONDS, 60L);
        ticks(persistence, SettingsPersistence.SAVE_DELAY_TICKS - 1);
        store.set(SECONDS, 90L);
        ticks(persistence, SettingsPersistence.SAVE_DELAY_TICKS - 1);
        assertFalse(Files.exists(file), "still settling");
        ticks(persistence, 1);
        assertTrue(Files.exists(file));
        assertFalse(persistence.hasUnsavedChanges());

        SettingsPersistence reopened = open();
        assertEquals(LoadResult.LOADED, reopened.load());
        assertEquals(90L, store.get(SECONDS));
        assertTrue(problems.isEmpty());
    }

    @Test
    void flushSavesImmediatelyForShutdown() {
        SettingsPersistence persistence = open();
        store.set(SECONDS, 45L);
        persistence.flush();
        open().load();
        assertEquals(45L, store.get(SECONDS));
    }

    @Test
    void aDamagedFileFallsBackToTheBackup() throws IOException {
        SettingsPersistence persistence = open();
        store.set(SECONDS, 45L);
        persistence.flush();
        store.set(SECONDS, 50L);
        persistence.flush();
        Files.writeString(file, "{\"_version\":1,\"garden");

        assertEquals(LoadResult.LOADED_FROM_BACKUP, open().load());
        assertEquals(45L, store.get(SECONDS));
        assertEquals(1, problems.size());
    }

    @Test
    void anUnreadableFileIsKeptAsideAndDefaultsApply() throws IOException {
        Files.writeString(file, "not json at all");
        Files.writeString(AtomicFiles.backupOf(file), "also broken");

        assertEquals(LoadResult.UNREADABLE, open().load());
        assertEquals(30L, store.get(SECONDS));
        assertEquals("not json at all", Files.readString(dir.resolve("settings.json.broken")));
        assertEquals(1, problems.size());
    }

    @Test
    void aFileThatCannotBeReadFallsBackToThePreviousVersion() throws IOException {
        Files.writeString(AtomicFiles.backupOf(file), "{\"_version\":1,\"garden.timer.seconds\":70}");
        Files.createDirectory(file); // reading it fails, as when another program holds the file
        var persistence = open();
        assertEquals(LoadResult.LOADED_FROM_BACKUP, persistence.load());
        assertEquals(70, store.get(SECONDS));
    }

    @Test
    void oneMistypedNameDoesNotResetTheRest() throws IOException {
        Files.writeString(file, "{\"_version\":1,\"Garden Timer\":5,\"garden.timer.seconds\":70}");
        var persistence = open();
        assertEquals(LoadResult.LOADED, persistence.load());
        assertEquals(70, store.get(SECONDS));
    }

    @Test
    void aFileAnotherProgramHeldAtTheStartIsNeverReplaced() throws IOException {
        Files.createDirectory(file); // reading it fails
        var persistence = open();
        assertEquals(LoadResult.UNREADABLE, persistence.load());
        Files.delete(file);
        Files.writeString(file, "{\"_version\":1,\"garden.timer.seconds\":70}"); // the other program let go
        store.set(SECONDS, 45L);
        persistence.flush();
        store.set(SECONDS, 50L);
        persistence.flush();
        assertTrue(Files.readString(dir.resolve("settings.json.broken")).contains("70"));
        open().load();
        assertEquals(50L, store.get(SECONDS));
    }

    @Test
    void aFileFromANewerVersionIsKeptBesideTheBackup() throws IOException {
        Files.writeString(file, "{\"_version\":2,\"garden.timer.seconds\":70}");
        Files.writeString(AtomicFiles.backupOf(file), "{\"_version\":1,\"garden.timer.seconds\":60}");
        var persistence = open();
        assertEquals(LoadResult.LOADED_FROM_BACKUP, persistence.load());
        store.set(SECONDS, 45L);
        persistence.flush();
        store.set(SECONDS, 50L);
        persistence.flush();
        assertTrue(Files.readString(dir.resolve("settings.json.broken")).contains("70"));
    }

    @Test
    void aSaveKeepsTheDamagedFileAndTheGoodBackup() throws IOException {
        String good = "{\"_version\":1,\"garden.timer.seconds\":70}";
        Files.writeString(AtomicFiles.backupOf(file), good);
        Files.writeString(file, "{\"_version\":1,\"garden");
        var persistence = open();
        assertEquals(LoadResult.LOADED_FROM_BACKUP, persistence.load());
        store.set(SECONDS, 80L);
        persistence.flush();
        assertEquals(good, Files.readString(AtomicFiles.backupOf(file)));
        assertEquals("{\"_version\":1,\"garden", Files.readString(dir.resolve("settings.json.broken")));
    }
}
