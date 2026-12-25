package io.github.maltenn.skyblockultimate.core.alert;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SoundFolderTest {
    @Test void scansSafely(@TempDir Path root) throws IOException {
        var folder = new SoundFolder(root, Runnable::run);
        assertTrue(folder.scan().readable());
        Path dir = folder.directory;
        for (String name : List.of("z.wav", "a b.ogg", "x.mp3", "x.flac", ".hidden.wav", "a..b.wav", "bare")) {
            Files.createFile(dir.resolve(name));
        }
        Files.createDirectory(dir.resolve("folder.ogg"));
        Files.write(dir.resolve("large.wav"), new byte[4 * 1024 * 1024 + 1]);
        int skipped = 6;
        try {
            Files.createSymbolicLink(dir.resolve("link.wav"), dir.resolve("z.wav"));
            skipped++;
        } catch (UnsupportedOperationException | IOException unavailable) {
            // Windows can require elevated privileges for symlinks.
        }
        var scan = folder.scan();
        assertEquals(List.of("a b.ogg", "x.mp3", "z.wav"), scan.files());
        assertEquals(skipped, scan.skipped().size());
        for (int i = 0; i < 200; i++) Files.createFile(dir.resolve(i + ".wav"));
        assertEquals(200, folder.scan().files().size());
        assertEquals(skipped + 3, folder.scan().skipped().size());
    }
}
