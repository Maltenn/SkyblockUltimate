package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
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
    private static final Map<String, Id> KEYS = Map.of("plot_borders", Id.of("garden.plots"));

    private final Map<KeyMapping, Id> keys = new LinkedHashMap<>();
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
    }

    void tick(Minecraft client) {
        keys.forEach((key, feature) -> {
            boolean pressed = false;
            while (key.consumeClick()) pressed = true;
            if (pressed && client.gui.screen() == null && active.test(feature)) post.accept(new FeatureKeyPressed(feature));
        });
    }
}
