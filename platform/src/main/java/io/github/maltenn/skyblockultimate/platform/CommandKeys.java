package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.core.keys.ComboMatcher;
import io.github.maltenn.skyblockultimate.core.keys.KeyBook;
import io.github.maltenn.skyblockultimate.core.keys.KeyCombo;
import io.github.maltenn.skyblockultimate.core.keys.KeyContext;
import io.github.maltenn.skyblockultimate.core.keys.KeyShare;
import io.github.maltenn.skyblockultimate.core.keys.KeyTemplate;
import io.github.maltenn.skyblockultimate.core.keys.KeysPage;
import io.github.maltenn.skyblockultimate.platform.chat.PressOnce;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Unbound by default. Only a deliberate press can reach the shared command gate. */
final class CommandKeys {
    static final int COUNT = KeyBook.COUNT;
    private static final Pattern COLOUR = Pattern.compile("\u00a7.?");
    final KeyBook book;
    final KeyShare.Pending pending = new KeyShare.Pending();

    private final Settings settings;
    private final List<KeyMapping> keys = new ArrayList<>();
    private final PressOnce[] once = presses();
    final CommandSend sender;
    private final ValueReader values;
    private final Alerts alerts;
    private final ComboMatcher combos = new ComboMatcher();
    private final Set<String> down = new HashSet<>();
    private boolean combosChanged = true;
    private int combo;

    CommandKeys(Settings settings, KeyMapping.Category category, ValueReader values, Alerts alerts, CommandSend sender) {
        this.settings = settings;
        this.values = values;
        this.alerts = alerts;
        book = new KeyBook(settings);
        this.sender = sender;
        book.onChange(() -> combosChanged = true);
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

    /** One physical press, between two ticks. True when it completed a combination. Sends nothing itself. */
    boolean combo(String key, boolean ctrl, boolean shift, boolean alt) {
        if (combosChanged) {
            combosChanged = false;
            combos.set(book.combos());
        }
        if (combos.isEmpty() || KeyCombo.modifier(key)) return false;
        var client = Minecraft.getInstance();
        if (client.player == null || client.gui.screen() != null) {
            combos.reset();
            return false;
        }
        int found;
        try {
            found = combos.press(new KeyCombo.Step(ctrl, shift, alt, key), System.nanoTime() / 1_000_000,
                    settings.get(KeyBook.SEQUENCE_MS));
        } catch (IllegalArgumentException notForUs) {
            combos.reset();
            return false;
        }
        if (found > 0 && combo == 0) combo = found;
        return found > 0;
    }

    /** Without the keyboard hook: which keys of our combinations went down since the last tick. */
    private void poll() {
        if (ComboHook.applied()) return;
        for (KeyCombo wanted : book.combos().values()) {
            for (var step : wanted.steps()) {
                var key = ComboHook.byName(step.key());
                if (key.getType() != InputConstants.Type.KEYBOARD || key == InputConstants.UNKNOWN) continue;
                boolean pressed = InputConstants.isKeyDown(key.getValue());
                if (!pressed) down.remove(step.key());
                else if (down.add(step.key())) combo(step.key(), ComboHook.ctrl(), ComboHook.shift(), ComboHook.alt());
            }
        }
    }

    /** Drain even blocked and simultaneous clicks so nothing can fire on a later tick. */
    void tick(Minecraft client) {
        poll();
        // One press is one command: a combination leaves out the plain key it ends on.
        int first = combo;
        combo = 0;
        boolean[] clicked = new boolean[COUNT];
        for (int i = 0; i < COUNT; i++) {
            KeyMapping key = keys.get(i);
            while (key.consumeClick()) {
                clicked[i] = true;
            }
        }
        first = pick(first, once, clicked, client.gui.screen() != null, i -> PressOnce.down(keys.get(i)));
        if (first == 0 || client.player == null || client.gui.screen() != null) {
            return;
        }
        var lookup = lookup(client);
        var choice = book.plan(first).choose(lookup);
        if (choice.isEmpty()) {
            if (settings.get(KeyBook.FEEDBACK)) {
                alerts.urgent("Key " + first + ": nothing set for here", 2);
            }
        } else {
            var selected = choice.orElseThrow();
            var filled = KeyTemplate.fill(selected.command(), lookup);
            if (filled.missing() != null) {
                if (settings.get(KeyBook.FEEDBACK)) {
                    alerts.urgent("Key " + first + ": no " + filled.missing() + " now", 2);
                }
                return;
            }
            sender.send(filled.command(), "Command key " + first, " (variant " + selected.variant() + ")");
        }
    }

    static PressOnce[] presses() {
        var presses = new PressOnce[COUNT];
        Arrays.setAll(presses, i -> new PressOnce());
        return presses;
    }

    /**
     * The key to act on, 0 for none. Every key is asked each tick, so a key held since an earlier press, also one held
     * through the loading screen of its own warp, does not count again before it is let go.
     */
    static int pick(int combo, PressOnce[] once, boolean[] clicked, boolean screenOpen, IntPredicate down) {
        int first = combo;
        for (int i = 0; i < once.length; i++) {
            int key = i;
            if (once[i].fresh(clicked[i], screenOpen, () -> down.test(key)) && first == 0) first = i + 1;
        }
        return first;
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

    /** What the editor shows beside our own settings. */
    KeysPage.Game game() {
        return new KeysPage.Game() {
            @Override
            public String binding(int n) {
                return keys.get(n - 1).isUnbound() ? "" : CommandKeys.this.binding(n);
            }

            @Override
            public String keyName(String key) {
                var known = ComboHook.byName(key);
                return known == InputConstants.UNKNOWN ? key : known.getDisplayName().getString();
            }

            @Override
            public String usedFor(String key) {
                var known = ComboHook.byName(key);
                for (KeyMapping mapping : Minecraft.getInstance().options.keyMappings) {
                    if (!mapping.isUnbound() && KeyMappingHelper.getBoundKeyOf(mapping).equals(known)) {
                        return Component.translatable(mapping.getName()).getString();
                    }
                }
                return "";
            }

            @Override
            public Function<String, Object> lookup() {
                return CommandKeys.this.lookup(Minecraft.getInstance());
            }
        };
    }

    /**
     * Strips spaces, colour codes and one leading slash: the server expects a command without them, and disconnects a
     * player who sends a section sign.
     */
    static String normalize(String command) {
        String text = command == null ? "" : COLOUR.matcher(command).replaceAll("").strip();
        return text.startsWith("/") ? text.substring(1).strip() : text;
    }
}
