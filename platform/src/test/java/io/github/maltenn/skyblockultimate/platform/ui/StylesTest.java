package io.github.maltenn.skyblockultimate.platform.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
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

    /** Trying a pack's look and going back: the name of the style worn and "Last mix" are as before. */
    @Test
    void tryingALookLeavesNoTrace(@TempDir Path folder) throws Exception {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        SettingsStore settings = new SettingsStore(thread);
        Styles.install(folder, Runnable::run);
        Styles.wear(settings, Styles.read("SBU1-UkgKJQVQYSi44IWSJlvkxP4"), "Mine");
        settings.set(ChatStyle.SIZE, 90L);
        String mine = Styles.code(settings), rest = Styles.rest(settings);
        var kept = Styles.saved().entries();

        Styles.tryOn(settings, Styles.read("SBU1-UpAJAytwAUi5oKWSgKZEj4Y"));
        assertFalse(Styles.code(settings).equals(mine));
        Styles.tryOn(settings, Styles.read(mine));
        Styles.rest(settings, rest);

        assertEquals(mine, Styles.code(settings));
        assertEquals(rest, Styles.rest(settings));
        assertEquals(kept, Styles.saved().entries());
        assertTrue(rest.contains("Mine"));
        // Only once it is given up for good.
        Styles.replaced(mine);
        assertEquals(mine, Styles.saved().entries().getFirst().code());
        assertTrue(Styles.saved().entries().getFirst().last());
        // One of the three looks as it comes needs no keeping.
        Styles.replaced(Styles.code(new SettingsStore(thread)));
        assertEquals(mine, Styles.saved().entries().getFirst().code());
    }
}
