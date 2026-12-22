package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.core.keys.KeyBook;
import io.github.maltenn.skyblockultimate.core.keys.KeyContext;
import io.github.maltenn.skyblockultimate.core.keys.KeyShare;
import io.github.maltenn.skyblockultimate.core.keys.KeyTemplate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Unbound by default. Only a deliberate press can reach the shared command gate. */
final class CommandKeys {
    static final int COUNT = KeyBook.COUNT;
    final KeyBook book;
    final KeyShare.Pending pending = new KeyShare.Pending();

    private final Settings settings;
    private final List<KeyMapping> keys = new ArrayList<>();
    private final boolean[] held = new boolean[COUNT];
    final CommandSend sender;
    private final ValueReader values;
    private final Alerts alerts;

    CommandKeys(Settings settings, KeyMapping.Category category, ValueReader values, Alerts alerts, CommandSend sender) {
        this.settings = settings;
        this.values = values;
        this.alerts = alerts;
        book = new KeyBook(settings);
        this.sender = sender;
        for (int n = 1; n <= COUNT; n++) {
            keys.add(KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.command_" + n,
                    InputConstants.UNKNOWN.getValue(), category)));
        }
    }

    /**
     * The setting that holds key {@code n}'s command. Kept free of Minecraft types so a unit test can
     * build every one of them: an invalid id only fails when it is created (CommandKeysTest).
     */
    static Setting<String> commandSetting(int n) {
        return KeyBook.commandSetting(n);
    }

    /** Drain even blocked and simultaneous clicks so nothing can fire on a later tick. */
    void tick(Minecraft client) {
        int first = 0;
        for (int i = 0; i < COUNT; i++) {
            KeyMapping key = keys.get(i);
            boolean pressed = false;
            while (key.consumeClick()) {
                pressed = true;
            }
            if (first == 0 && pressed && !held[i]) {
                first = i + 1;
            }
            // Ignore keyboard repeat until release, including for clicks dropped this tick.
            held[i] = (held[i] || pressed) && key.isDown();
        }
        if (first == 0 || client.player == null || client.gui.screen() != null) {
            return;
        }
        var lookup = lookup(client);
        var choice = book.plan(first).choose(lookup);
        if (choice.isEmpty()) {
            if (settings.get(KeyBook.FEEDBACK)) {
                alerts.line("Key " + first + ": nothing set for here", 2);
            }
        } else {
            var selected = choice.orElseThrow();
            var filled = KeyTemplate.fill(selected.command(), lookup);
            if (filled.missing() != null) {
                if (settings.get(KeyBook.FEEDBACK)) {
                    alerts.line("Key " + first + ": no " + filled.missing() + " now", 2);
                }
                return;
            }
            sender.send(filled.command(), "Command key " + first, " (variant " + selected.variant() + ")");
        }
    }

    Function<String, Object> lookup(Minecraft client) {
        return KeyContext.lookup(this::byName, new KeyContext.Modifiers(
                client.hasShiftDown(), client.hasControlDown(), client.hasAltDown()));
    }

    private Object byName(String name) {
        try {
            Object value = values.get(Id.of(name)).orElse(null);
            return name.equals("skyblock.held_item") && value instanceof SkyblockItem item ? item.id() : value;
        } catch (IllegalArgumentException e) {
            return null;
        }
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
