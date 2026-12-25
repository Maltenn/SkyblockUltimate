package io.github.maltenn.skyblockultimate.platform.ui;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.dungeons.ChestClose;
import io.github.maltenn.skyblockultimate.platform.SwallowedKey;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * One key press closes a secret chest the way Esc does, through the screen's own close. Never a held key, a mouse
 * click or a chest with an item on the cursor, and never any other menu. On any error the keys stay the game's.
 */
public final class ChestCloser {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final Set<String> TITLES = Set.of("Chest", "Large Chest");
    private static final Set<String> TITLE_KEYS = Set.of("container.chest", "container.chestDouble");
    /** Held together with a click or another key, so a press of one says nothing about the chest. */
    private static final Set<Integer> MODIFIERS = Set.of(InputConstants.KEY_LSHIFT, InputConstants.KEY_RSHIFT,
            InputConstants.KEY_LCONTROL, InputConstants.KEY_RCONTROL, InputConstants.KEY_LALT, InputConstants.KEY_RALT,
            InputConstants.KEY_LGUI, InputConstants.KEY_RGUI);
    private static boolean failed;

    private ChestCloser() {}

    /** Registered after the menus' own key handlers, so a key that one of them took never gets here. */
    public static void register(Values values, BooleanSupplier typing) {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (failed || !(screen instanceof ContainerScreen chest) || !secret(chest.getTitle())) return;
            ScreenKeyboardEvents.allowKeyPress(screen).register(
                    (current, key) -> !close(client.options, chest, key, values, typing));
        });
    }

    /** A plain chest, in any language. Reward chests and Hypixel's menus have titles of their own. */
    static boolean secret(Component title) {
        return title.getContents() instanceof TranslatableContents text ? TITLE_KEYS.contains(text.getKey())
                : TITLES.contains(title.getString());
    }

    /** @param kept a key the game itself uses in a menu or anywhere */
    static boolean closes(String keys, boolean repeat, boolean movement, boolean kept) {
        return !repeat && (movement || keys.equals(ChestClose.ANY) && !kept);
    }

    private static boolean close(Options options, ContainerScreen chest, KeyEvent key, Values values, BooleanSupplier typing) {
        if (failed) return false;
        try {
            var keys = values.get(ChestClose.ACTIVE);
            if (keys.isEmpty() || typing.getAsBoolean() || !chest.getMenu().getCarried().isEmpty()
                    || !closes(keys.get(), key.repeat(), movement(options, key), kept(options, key))) {
                return false;
            }
            chest.onClose();
            closed(key.key(), movement(options, key));
            return true;
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LOG.warn("Cannot close secret chests by key", e);
            return false;
        }
    }

    /**
     * The game counts every repeat of a held key as a new press, so the key that closed the chest would open the chat
     * or send its command next. A movement key goes on moving the player.
     */
    static void closed(int key, boolean movement) {
        if (!movement) SwallowedKey.GAME.swallow(key);
    }

    /** Sneak and sprint are left out: Shift takes a whole stack and Ctrl belongs to shortcuts. */
    private static boolean movement(Options options, KeyEvent key) {
        return !kept(options, key) && matches(key, options.keyUp, options.keyDown, options.keyLeft, options.keyRight,
                options.keyJump);
    }

    private static boolean kept(Options options, KeyEvent key) {
        int code = key.key();
        return key.isEscape() || MODIFIERS.contains(code)
                || code >= InputConstants.KEY_F1 && code <= InputConstants.KEY_F12
                || code >= InputConstants.KEY_F13 && code <= InputConstants.KEY_F24
                || matches(key, options.keyInventory, options.keyDrop, options.keySwapOffhand, options.keyPickItem,
                        options.keyScreenshot, options.keyFullscreen)
                || matches(key, options.keyHotbarSlots);
    }

    private static boolean matches(KeyEvent key, KeyMapping... mappings) {
        return Stream.of(mappings).anyMatch(mapping -> mapping.matches(key));
    }
}
