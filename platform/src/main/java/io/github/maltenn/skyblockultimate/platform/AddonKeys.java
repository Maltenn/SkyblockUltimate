package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.FeatureKeyHeld;
import io.github.maltenn.skyblockultimate.api.command.FeatureKeyTapped;
import io.github.maltenn.skyblockultimate.api.event.Event;
import io.github.maltenn.skyblockultimate.platform.chat.PressOnce;
import io.github.maltenn.skyblockultimate.platform.chat.TapOrHold;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.CustomValue;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;

/**
 * Keys that add-ons bring for their features, one entry {@code "<name>": "<feature id>"} each under the custom value
 * {@value #VALUE} of their {@code fabric.mod.json}. The game wants every key before it has started, long before a feature
 * is. The add-on names it in its language file as {@code key.skyblockultimate.<name>}. Unbound until the player picks one.
 */
final class AddonKeys {
    static final String VALUE = "skyblockultimate:keys";

    private record Key(KeyMapping mapping, Id feature, PressOnce once, TapOrHold press) {}

    private final List<Key> keys = new ArrayList<>();
    private final Predicate<Id> active;
    private final Consumer<Event> post;

    AddonKeys(KeyMapping.Category category, Predicate<Id> active, Consumer<Event> post) {
        this.active = active;
        this.post = post;
        for (var mod : FabricLoader.getInstance().getAllMods()) {
            var metadata = mod.getMetadata();
            if (!metadata.containsCustomValue(VALUE)) continue;
            try {
                for (var entry : metadata.getCustomValue(VALUE).getAsObject()) register(category, entry.getKey(), entry.getValue());
            } catch (RuntimeException | LinkageError e) {
                LoggerFactory.getLogger("skyblockultimate").warn("Keys of {} unavailable", metadata.getId(), e);
            }
        }
    }

    private void register(KeyMapping.Category category, String name, CustomValue feature) {
        var id = Id.of(feature.getAsString());
        var mapping = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate." + name,
                InputConstants.UNKNOWN.getValue(), category));
        keys.add(new Key(mapping, id, new PressOnce(), new TapOrHold()));
    }

    void tick(Minecraft client) {
        boolean screen = client.gui.screen() != null;
        for (var key : keys) {
            boolean clicked = false;
            while (key.mapping.consumeClick()) clicked = true;
            boolean down = PressOnce.down(key.mapping);
            var press = key.press.tick(key.once.fresh(clicked, screen, () -> down), down, screen);
            if (press == TapOrHold.Press.NONE || !active.test(key.feature)) continue;
            post.accept(press == TapOrHold.Press.TAP ? new FeatureKeyTapped(key.feature) : new FeatureKeyHeld(key.feature));
        }
    }
}
