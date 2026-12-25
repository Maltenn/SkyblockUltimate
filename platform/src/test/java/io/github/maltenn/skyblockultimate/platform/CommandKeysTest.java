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
        assertEquals("pc Hyperion", CommandKeys.normalize("/pc \u00a76Hyperion\u00a7r")); // a section sign disconnects
        assertEquals("", CommandKeys.normalize(null));
    }

    @Test
    void aKeyHeldThroughItsOwnWarpSendsOnce() {
        var once = CommandKeys.presses();
        var clicked = new boolean[CommandKeys.COUNT];
        clicked[2] = true;
        assertEquals(3, CommandKeys.pick(0, once, clicked, false, i -> i == 2));
        assertEquals(0, CommandKeys.pick(0, once, clicked, false, i -> i == 2), "the keyboard repeats");
        // The loading screen clears the game's own key state and takes the presses.
        assertEquals(0, CommandKeys.pick(0, once, new boolean[CommandKeys.COUNT], true, i -> i == 2));
        assertEquals(0, CommandKeys.pick(0, once, clicked, false, i -> i == 2), "still the same press");
        assertEquals(0, CommandKeys.pick(0, once, new boolean[CommandKeys.COUNT], false, i -> false));
        assertEquals(3, CommandKeys.pick(0, once, clicked, false, i -> i == 2), "a new press");
    }

    @Test
    void aCombinationLeavesOutThePlainKey() {
        var clicked = new boolean[CommandKeys.COUNT];
        clicked[0] = true;
        assertEquals(5, CommandKeys.pick(5, CommandKeys.presses(), clicked, false, i -> true));
    }
}
