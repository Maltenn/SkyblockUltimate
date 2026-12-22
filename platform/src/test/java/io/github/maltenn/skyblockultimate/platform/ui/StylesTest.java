package io.github.maltenn.skyblockultimate.platform.ui;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StylesTest {
    @Test
    void aFailedWriteIsTriedAgain(@TempDir Path temp) throws Exception {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        SettingsStore settings = new SettingsStore(thread);
        // A file where the folder should be: nothing can be written.
        Path folder = Files.writeString(temp.resolve("config"), "");
        Styles.install(folder, Runnable::run);
        Styles.publish(settings);
        assertFalse(Files.exists(folder.resolve("style.json")));
        Files.delete(folder);
        Files.createDirectories(folder);
        Styles.publish(settings);
        assertTrue(Files.exists(folder.resolve("style.json")));
    }
}
