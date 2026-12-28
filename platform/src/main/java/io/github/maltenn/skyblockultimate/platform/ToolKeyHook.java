package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.keys.ToolKeyPlan;
import io.github.maltenn.skyblockultimate.core.keys.ToolKeyPresses;
import io.github.maltenn.skyblockultimate.core.keys.ToolKeyPresses.Action;
import io.github.maltenn.skyblockultimate.core.world.ToolKeyRegistry;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import org.lwjgl.sdl.SDLMouse;
import org.slf4j.LoggerFactory;

/**
 * The player's own movement and break keys for farming (Marc, 2026-12-28; docs/research/hypixel-rules.md, section 5).
 * One key is one of the game's own actions while the player holds it. The game asks here beside its own keys, in the
 * two places where it reads them; nothing here can press a key, and no key of the game is changed.
 *
 * <p>Client thread only. Every question checks the screen, the window, the slot and the item again, so an end in the
 * middle of a tick counts at once.
 */
public final class ToolKeyHook {
    /** On {@link KeyMapping}: a press can be kept from the game's other keys. */
    public interface Applied {
    }

    private static final Id FEATURE = Id.of("garden.farm_keys");
    private static final Setting<Boolean> SWITCH = Setting.toggle("garden.farm_keys.enabled", false);

    private static final ToolKeyPresses<InputConstants.Key> PRESSES = new ToolKeyPresses<>();
    private static final Map<Action, KeyMapping> KEYS = new EnumMap<>(Action.class);
    private static ToolKeyRegistry registry;
    private static SkyblockUltimateClient mod;
    /** The keys as last seen in Controls, and what they mean. */
    private static Map<Action, InputConstants.Key> set;
    private static ToolKeyPlan<InputConstants.Key> plan = ToolKeyPlan.of(Map.of());
    /** Changed in Controls, and not yet told. */
    private static boolean news;

    // What the last tick found. Any difference ends the keys before the next tick looks again.
    private static boolean holding;
    private static LocalPlayer player;
    private static int slot;
    private static Item item;

    private static boolean movementAsked;
    private static boolean breakAsked;
    private static boolean failed;

    private ToolKeyHook() {
    }

    static void install(ToolKeyRegistry keys, SkyblockUltimateClient client, KeyMapping.Category category) {
        registry = keys;
        mod = client;
        try {
            for (Action action : Action.values()) {
                KEYS.put(action, KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.farm_" + action.id,
                        InputConstants.UNKNOWN.getValue(), category)));
            }
        } catch (RuntimeException | LinkageError error) {
            fail(error);
        }
    }

    /** Whether every place that has to work does. In a world the game asks for movement and breaking each tick. */
    static boolean available() {
        return !failed && Applied.class.isAssignableFrom(KeyMapping.class)
                && (Minecraft.getInstance().player == null || movementAsked && breakAsked);
    }

    // ---- What the player does --------------------------------------------------------------------

    /** Every key and mouse button event, before anything else can use it up. */
    public static void event(InputConstants.Key key, int action) {
        if (action == InputConstants.PRESS) PRESSES.pressed(key);
        else if (action == InputConstants.RELEASE) PRESSES.released(key);
        else PRESSES.repeated();
    }

    /** The game wants to put this key down for all its mappings. True: it is a farming key now, and only that. */
    public static boolean take(InputConstants.Key key) {
        try {
            return PRESSES.take(key, plan.bound(), ToolKeyHook::open);
        } catch (RuntimeException | LinkageError error) {
            fail(error);
            return false;
        }
    }

    public static boolean taken(InputConstants.Key key) {
        return PRESSES.taken(key);
    }

    /** A screen opened: the game let go of all its keys, and so do we. */
    public static void ended() {
        PRESSES.end();
    }

    /**
     * After a screen the game reads its own keys from the keyboard. One that was a farming key when the screen opened must
     * not turn into its usual action while it is still held.
     */
    public static void restored() {
        for (InputConstants.Key key : PRESSES.taken()) KeyMapping.set(key, false);
    }

    // ---- What the game asks ----------------------------------------------------------------------

    /** Whether a farming key holds the action of this key of the game. */
    public static boolean moving(KeyMapping mapping) {
        movementAsked = true;
        return !PRESSES.idle() && down(mapping);
    }

    public static boolean breaking(KeyMapping mapping) {
        return !PRESSES.idle() && mapping == Minecraft.getInstance().options.keyAttack && down(mapping);
    }

    /** One press of the break key is one click. */
    public static boolean clicked(KeyMapping mapping) {
        if (mapping != Minecraft.getInstance().options.keyAttack) return false;
        breakAsked = true;
        return !PRESSES.idle() && PRESSES.click() && open();
    }

    private static boolean down(KeyMapping mapping) {
        Options options = Minecraft.getInstance().options;
        for (Action action : Action.values()) {
            if (mapping == own(options, action)) return PRESSES.down(action) && open();
        }
        return false;
    }

    private static KeyMapping own(Options options, Action action) {
        return switch (action) {
            case FORWARD -> options.keyUp;
            case BACK -> options.keyDown;
            case LEFT -> options.keyLeft;
            case RIGHT -> options.keyRight;
            case JUMP -> options.keyJump;
            case SNEAK -> options.keyShift;
            case BREAK -> options.keyAttack;
        };
    }

    /** Whether the keys count at this very moment. */
    private static boolean open() {
        if (failed || !holding || !registry.wanted()) return false;
        Minecraft client = Minecraft.getInstance();
        return client.gui.screen() == null && client.gui.overlay() == null && client.isWindowActive()
                && client.player != null && client.player == player && client.player.isAlive()
                && client.player.getInventory().getSelectedSlot() == slot && client.player.getMainHandItem().is(item);
    }

    // ---- Once a tick -----------------------------------------------------------------------------

    static void tick(Minecraft client) {
        if (failed || registry == null) return;
        try {
            if (client.player == null) {
                movementAsked = breakAsked = false;
            }
            registry.report(available());
            bindings(client);
            player = client.player;
            holding = player != null && available() && registry.holding();
            if (player != null) {
                slot = player.getInventory().getSelectedSlot();
                item = player.getMainHandItem().getItem();
            }
            if (!PRESSES.idle()) {
                if (!open()) PRESSES.end();
                PRESSES.check(ToolKeyHook::physicallyDown);
            }
        } catch (RuntimeException | LinkageError error) {
            fail(error);
        }
    }

    private static boolean physicallyDown(InputConstants.Key key) {
        if (key.getType() == InputConstants.Type.KEYBOARD) return InputConstants.isKeyDown(key.getValue());
        int buttons = SDLMouse.SDL_GetMouseState((FloatBuffer) null, (FloatBuffer) null);
        return (buttons & 1 << key.getValue() - 1) != 0;
    }

    /** The keys are set in the game's own Controls, so a change shows only by looking. */
    private static void bindings(Minecraft client) {
        Map<Action, InputConstants.Key> now = new EnumMap<>(Action.class);
        KEYS.forEach((action, mapping) -> {
            if (!mapping.isUnbound()) now.put(action, KeyMappingHelper.getBoundKeyOf(mapping));
        });
        if (!now.equals(set)) {
            Map<Action, InputConstants.Key> before = set;
            set = now;
            plan = ToolKeyPlan.of(now);
            PRESSES.end();
            // The first look at the start of the game is what the player already knows.
            if (before != null) {
                news = true;
                if (now.entrySet().stream().anyMatch(key -> !key.getValue().equals(before.get(key.getKey())))) turnOn();
            }
        }
        // Not while the player is still choosing keys.
        if (news && client.gui.screen() == null && client.player != null) {
            news = false;
            var chat = mod.services().alerts().forFeature(FEATURE);
            plan.clash(ToolKeyHook::name).ifPresent(chat::chat);
            plan.instead(uses(client.options), ToolKeyHook::name).ifPresent(chat::chat);
        }
    }

    /** Off until the player sets a key: setting one is the switch. */
    private static void turnOn() {
        var kernel = mod.kernel();
        if (kernel.settings().get(SWITCH)) return;
        kernel.settings().set(SWITCH, true);
        kernel.features().refresh();
        mod.services().alerts().forFeature(FEATURE).chat("Farming keys are on. They count while you hold a farming tool in your Garden");
    }

    private static List<ToolKeyPlan.Use<InputConstants.Key>> uses(Options options) {
        List<ToolKeyPlan.Use<InputConstants.Key>> uses = new ArrayList<>();
        for (KeyMapping mapping : options.keyMappings) {
            // Debug keys only work together with F3, and menu keys only in a menu, where no farming key counts.
            if (mapping.isUnbound() || KEYS.containsValue(mapping) || mapping.getCategory() == KeyMapping.Category.DEBUG
                    || mapping.getName().startsWith("key.skyblockultimate.menu_")) continue;
            InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(mapping);
            Action action = plan.bound().get(key);
            if (action != null && mapping != own(options, action)) {
                uses.add(new ToolKeyPlan.Use<>(key, Component.translatable(mapping.getName()).getString()));
            }
        }
        return uses;
    }

    private static String name(InputConstants.Key key) {
        return key.getDisplayName().getString();
    }

    private static void fail(Throwable error) {
        if (failed) return;
        failed = true;
        holding = false;
        PRESSES.end();
        LoggerFactory.getLogger(ToolKeyHook.class).warn("Farming keys are off after an error", error);
        if (registry != null) registry.report(false);
    }
}
