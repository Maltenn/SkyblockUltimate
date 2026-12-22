package io.github.maltenn.skyblockultimate.platform.radial;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.State;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.command.RadialRegistry;
import io.github.maltenn.skyblockultimate.core.keys.KeyTemplate;
import io.github.maltenn.skyblockultimate.features.everyday.Radial;
import io.github.maltenn.skyblockultimate.platform.CommandSend;
import io.github.maltenn.skyblockultimate.platform.MenuSounds;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** A press opens one snapshot. Only a player selection can reach the shared sender. */
public final class RadialHost {
    static final Logger LOG = LoggerFactory.getLogger(RadialHost.class);
    private final RadialRegistry registry;
    private final CommandSend sender;
    private final HudHost hud;
    private final Settings settings;
    private final BooleanSupplier active;
    private final Function<Minecraft, Function<String, Object>> lookup;
    private KeyMapping key;
    private boolean held;

    public RadialHost(KeyMapping.Category category, RadialRegistry registry, CommandSend sender, HudHost hud,
                      Settings settings, BooleanSupplier active, Function<Minecraft, Function<String, Object>> lookup) {
        this.registry = registry;
        this.sender = sender;
        this.hud = hud;
        this.settings = settings;
        this.active = active;
        this.lookup = lookup;
        try {
            key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.radial",
                    InputConstants.UNKNOWN.getValue(), category));
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("Shortcut wheel key unavailable", e);
        }
    }

    public boolean registered() { return key != null; }

    public void tick(Minecraft client) {
        if (key == null) return;
        boolean pressed = false;
        while (key.consumeClick()) pressed = true;
        // Opening a screen clears the mapping. Keep ignoring repeat after a click or Escape.
        boolean fresh = pressed && !held;
        if (held || pressed) {
            var binding = KeyMappingHelper.getBoundKeyOf(key);
            held = binding.getType() == InputConstants.Type.KEYBOARD
                    ? InputConstants.isKeyDown(binding.getValue()) : key.isDown();
        }
        if (!fresh || !held || client.gui.screen() != null || !ready(client)) return;
        var slices = registry.open();
        if (slices.isEmpty()) return;
        var values = lookup.apply(client);
        boolean[] enabled = new boolean[slices.size()];
        for (int i = 0; i < enabled.length; i++) {
            var slice = slices.get(i);
            enabled[i] = slice.state() == State.NORMAL && fill(slice, values) != null;
        }
        var level = client.level;
        long revision = registry.revision();
        client.gui.setScreen(new RadialScreen(hud, key, slices, enabled, settings.get(Radial.CLICK),
                settings.get(Appearance.REDUCE_MOTION),
                () -> client.level == level && registry.revision() == revision && ready(client), this::send));
    }

    private boolean ready(Minecraft client) {
        return client.isWindowActive() && client.player != null && client.level != null && active.getAsBoolean();
    }

    private static String fill(MenuButton slice, Function<String, Object> values) {
        try {
            return KeyTemplate.fill(slice.command(), values).command();
        } catch (IllegalArgumentException invalidTemplate) {
            return null;
        }
    }

    private void send(MenuButton slice) {
        String command = fill(slice, lookup.apply(Minecraft.getInstance()));
        if (command != null && sender.send(command, "Radial " + slice.id(), "")) {
            registry.used(slice);
            MenuSounds.click();
        }
    }
}
