package io.github.maltenn.skyblockultimate.core.storage;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AtomicFilesTest {
    @TempDir
    Path dir;

    private static boolean looksComplete(byte[] content) {
        return new String(content, UTF_8).endsWith("}");
    }

    private Optional<String> read(Path file) throws IOException {
        return AtomicFiles.read(file, AtomicFilesTest::looksComplete).map(b -> new String(b, UTF_8));
    }

    @Test
    void writesReadsAndKeepsThePreviousVersion() throws IOException {
        Path file = dir.resolve("nested/settings.json");
        AtomicFiles.write(file, "{\"v\":1}".getBytes(UTF_8));
        AtomicFiles.write(file, "{\"v\":2}".getBytes(UTF_8));

        assertEquals(Optional.of("{\"v\":2}"), read(file));
        assertEquals("{\"v\":1}", Files.readString(AtomicFiles.backupOf(file)));
        assertFalse(Files.exists(file.resolveSibling("settings.json.tmp")));
    }

    @Test
    void fallsBackToTheBackupWhenTheFileIsDamagedOrGone() throws IOException {
        Path file = dir.resolve("settings.json");
        AtomicFiles.write(file, "{\"v\":1}".getBytes(UTF_8));
        AtomicFiles.write(file, "{\"v\":2}".getBytes(UTF_8));

        Files.writeString(file, "{\"v\":3");
        assertEquals(Optional.of("{\"v\":1}"), read(file));
        Files.delete(file);
        assertEquals(Optional.of("{\"v\":1}"), read(file));
    }

    @Test
    void missingFileIsEmpty() throws IOException {
        assertTrue(read(dir.resolve("absent.json")).isEmpty());
    }

    @Test
    void aFileThatCannotBeReadFallsBackToTheBackup(@TempDir Path folder) throws IOException {
        Path file = Files.createDirectory(folder.resolve("held.json"));
        Files.writeString(AtomicFiles.backupOf(file), "older");
        assertEquals("older", new String(AtomicFiles.read(file, bytes -> true).orElseThrow()));
    }

    @Test
    void aFileThatIsNoJsonIsReplacedByItsBackup() throws IOException {
        Path file = dir.resolve("progress.json");
        AtomicFiles.write(file, "{\"done\":[1]}".getBytes(UTF_8));
        AtomicFiles.write(file, "{\"done\":[1,2]}".getBytes(UTF_8));
        for (String damaged : new String[] {"", "\0\0\0", "{\"done\":[1", "text"}) {
            Files.writeString(file, damaged);
            assertEquals("{\"done\":[1]}", new String(AtomicFiles.read(file, AtomicFiles::isJson).orElseThrow(),
                    UTF_8), damaged);
        }
    }

    @Test
    void aFileFromANewerVersionIsKeptWhenTheGameSaves() throws IOException {
        Path file = dir.resolve("trackers.json");
        Files.writeString(file, "newer format");
        assertTrue(read(file).isEmpty());
        for (int save = 1; save <= 3; save++) {
            AtomicFiles.write(file, ("{" + save + "}").getBytes(UTF_8));
        }
        assertEquals("newer format", Files.readString(AtomicFiles.brokenOf(file)));
        assertEquals("{2}", Files.readString(AtomicFiles.backupOf(file)));
        assertEquals(Optional.of("{3}"), read(file));
    }

    @Test
    void aDamagedFileNeverReplacesTheGoodBackup() throws IOException {
        Path file = dir.resolve("settings.json");
        Files.writeString(AtomicFiles.backupOf(file), "{1}");
        Files.writeString(file, "{2");
        assertEquals(Optional.of("{1}"), read(file));
        AtomicFiles.write(file, "{3}".getBytes(UTF_8));
        assertEquals("{1}", Files.readString(AtomicFiles.backupOf(file)));
        assertEquals("{2", Files.readString(AtomicFiles.brokenOf(file)));
    }

    @Test
    void aDownloadLeavesNoCopyBehind() throws IOException {
        Path file = dir.resolve("prices.json");
        Files.writeString(file, "{2");
        assertTrue(AtomicFiles.readExpendable(file, AtomicFilesTest::looksComplete).isEmpty());
        AtomicFiles.write(file, "{3}".getBytes(UTF_8));
        assertFalse(Files.exists(AtomicFiles.brokenOf(file)));
    }
}
