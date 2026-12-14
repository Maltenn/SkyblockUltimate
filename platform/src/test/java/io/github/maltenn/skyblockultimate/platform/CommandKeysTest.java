package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * CI never starts the game, so a setting id that is only built at startup would crash the client
 * unnoticed (as {@code keybinds.1.command} did). This builds every command-key setting here instead.
 */
class CommandKeysTest {
    @Test
    void everyCommandKeySettingHasAValidUniqueId() {
        Set<String> ids = new HashSet<>();
        for (int n = 1; n <= CommandKeys.COUNT; n++) {
            Setting<String> setting = CommandKeys.commandSetting(n);
            ids.add(setting.id().toString());
        }
        assertEquals(CommandKeys.COUNT, ids.size());
    }

    @Test
    void commandsLoseTheirLeadingSlash() {
        assertEquals("warp garden", CommandKeys.normalize(" /warp garden "));
        assertEquals("pt", CommandKeys.normalize("pt"));
        assertEquals("", CommandKeys.normalize(null));
    }
}
