package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Command keybinds (roadmap area 1): ten keys, unbound by default, each sending one chat command
 * that the player chose with {@code /sbu key set <n> <command>}. One press sends one command, which
 * Hypixel allows (docs/research/hypixel-rules.md); holding the key does not repeat it.
 *
 * <p>The key itself is set in Minecraft's Controls screen ({@code key.skyblockultimate.command_N});
 * the command is the setting {@code keybinds.N.command}, so it is saved with the other settings.
 */
final class CommandKeys {
    static final int COUNT = 10;

    private final Settings settings;
    private final List<KeyMapping> keys = new ArrayList<>();
    private final List<Setting<String>> commands = new ArrayList<>();

    CommandKeys(Settings settings, KeyMapping.Category category) {
        this.settings = settings;
        for (int n = 1; n <= COUNT; n++) {
            commands.add(commandSetting(n));
            keys.add(KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.command_" + n,
                    InputConstants.UNKNOWN.getValue(), category)));
        }
    }

    /**
     * The setting that holds key {@code n}'s command. Kept free of Minecraft types so a unit test can
     * build every one of them: an invalid id only fails when it is created (CommandKeysTest).
     */
    static Setting<String> commandSetting(int n) {
        return Setting.text("keybinds.key_" + n + ".command", "");
    }

    /** Sends the command of each key pressed since the last tick, once per press. */
    void tick(Minecraft client) {
        for (int i = 0; i < COUNT; i++) {
            KeyMapping key = keys.get(i);
            boolean pressed = false;
            while (key.consumeClick()) {
                pressed = true;
            }
            if (!pressed || client.player == null || client.gui.screen() != null) {
                continue;
            }
            Optional<String> command = command(i + 1);
            if (command.isPresent()) {
                client.player.connection.sendCommand(command.get());
            }
        }
    }

    /** The command of key {@code n} (1 to 10), without the leading slash, if one is set. */
    Optional<String> command(int n) {
        String text = normalize(settings.get(commands.get(n - 1)));
        return text.isEmpty() ? Optional.empty() : Optional.of(text);
    }

    /** Sets the command of key {@code n}; an empty text clears it. */
    void set(int n, String command) {
        settings.set(commands.get(n - 1), normalize(command));
    }

    /** The key's current binding as the player sees it, such as {@code G} or {@code Not bound}. */
    String binding(int n) {
        return keys.get(n - 1).getTranslatedKeyMessage().getString();
    }

    /** Strips spaces and one leading slash: the server expects a command without it. */
    static String normalize(String command) {
        String text = command == null ? "" : command.strip();
        return text.startsWith("/") ? text.substring(1).strip() : text;
    }
}
