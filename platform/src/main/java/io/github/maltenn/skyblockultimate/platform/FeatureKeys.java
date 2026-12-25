package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.platform.chat.PressOnce;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;

/** Keys that show or hide something of one feature. Each is unbound until the player picks one. */
final class FeatureKeys {
    /** Key name under {@code key.skyblockultimate.} and the feature it belongs to. */
    private static final Map<String, Id> KEYS = Map.of("plot_borders", Id.of("garden.plots"),
            "area_list", Id.of("world.areas"), "guides", Id.of("world.guides"));

    private final Map<KeyMapping, Id> keys = new LinkedHashMap<>();
    /** These switch something on and off, so a held key that the keyboard repeats must count once. */
    private final Map<KeyMapping, PressOnce> once = new HashMap<>();
    private final Predicate<Id> active;
    private final Consumer<FeatureKeyPressed> post;

    FeatureKeys(KeyMapping.Category category, Predicate<Id> active, Consumer<FeatureKeyPressed> post) {
        this.active = active;
        this.post = post;
        KEYS.forEach((name, feature) -> {
            try {
                keys.put(KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate." + name,
                        InputConstants.UNKNOWN.getValue(), category)), feature);
            } catch (RuntimeException | LinkageError e) {
                LoggerFactory.getLogger("skyblockultimate").warn("Key {} unavailable", name, e);
            }
        });
        keys.keySet().forEach(key -> once.put(key, new PressOnce()));
    }

    void tick(Minecraft client) {
        keys.forEach((key, feature) -> {
            boolean pressed = false;
            while (key.consumeClick()) pressed = true;
            boolean fresh = once.get(key).fresh(pressed, client.gui.screen() != null, () -> PressOnce.down(key));
            if (fresh && active.test(feature)) post.accept(new FeatureKeyPressed(feature));
        });
    }
}
