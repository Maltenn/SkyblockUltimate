package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** The game counts every repeat of a held key as a new press, so whoever counts presses tells them apart. */
class HeldKeysTest {
    /** These need no {@code PressOnce}, for the reason beside them. */
    private static final Set<String> OTHERWISE = Set.of(
            "RadialHost.java", // keeps its own held flag
            "ShareKeys.java", // Edge does the same
            "ZoomHook.java", // follows the key while it is down
            "SkyblockUltimateClient.java"); // the held HUD layer, and opening the HUD editor, which ends the counting

    @Test
    void everyKeyTellsARepeatFromAPress() throws IOException {
        var careless = new TreeSet<String>();
        try (var files = Files.walk(Path.of("src/main/java"))) {
            for (var file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String text = Files.readString(file), name = file.getFileName().toString();
                if (text.contains(".consumeClick()") && !text.contains(".fresh(") && !OTHERWISE.contains(name)) careless.add(name);
            }
        }
        assertEquals(Set.of(), careless);
    }

    /** A letter key over a menu must not act while the player types a name in an anvil or another field. */
    @Test
    void everyMenuKeyWaitsWhileANameIsTyped() throws IOException {
        var careless = new TreeSet<String>();
        try (var files = Files.walk(Path.of("src/main/java"))) {
            for (var file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String text = Files.readString(file), name = file.getFileName().toString();
                // MenuExtras is the search field itself; it listens for Ctrl+F only.
                if (text.contains("allowKeyPress(screen)") && text.contains("AbstractContainerScreen<?>")
                        && !text.contains("getFocused() instanceof EditBox") && !name.equals("MenuExtras.java")) careless.add(name);
            }
        }
        assertEquals(Set.of(), careless);
    }
}
