package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.features.performance.FullBright;
import io.github.maltenn.skyblockultimate.platform.chat.PressOnce;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;

/** Keys that show or hide something of one feature. All but the one for what the player does are unbound at first. */
final class FeatureKeys {
    static final String DOING = "doing";

    /** Key name under {@code key.skyblockultimate.} and the features it belongs to. */
    private static final Map<String, List<Id>> KEYS = Map.of("plot_borders", List.of(Id.of("garden.plots")),
            "area_list", List.of(Id.of("world.areas")), "guides", List.of(Id.of("world.guides")),
            "quests", List.of(Id.of("world.quests")), "warps", List.of(Id.of("everyday.warp_screen")),
            DOING, List.of(Id.of("everyday.activity")), "pause_trackers", List.of(Id.of("everyday.tracker_pause")),
            "skip_place", List.of(Id.of("foraging.critters"), Id.of("foraging.honeyhive"), Id.of("foraging.floor_drops"),
                    Id.of("foraging.safari")));

    /** Keys that turn a whole feature on and off, also while it is off. */
    private static final Map<String, Id> SWITCHES = Map.of("full_bright", FullBright.ID);

    private final Map<KeyMapping, Id> switches = new LinkedHashMap<>();
    private final Map<KeyMapping, List<Id>> keys = new LinkedHashMap<>();
    /** These switch something on and off, so a held key that the keyboard repeats must count once. */
    private final Map<KeyMapping, PressOnce> once = new HashMap<>();
    private final Predicate<Id> active;
    private final Consumer<FeatureKeyPressed> post;
    private final Consumer<Id> flip;

    FeatureKeys(KeyMapping.Category category, Predicate<Id> active, Consumer<FeatureKeyPressed> post,
            Consumer<Id> flip) {
        this.active = active;
        this.post = post;
        this.flip = flip;
        KEYS.forEach((name, features) -> register(name, category, key -> keys.put(key, features)));
        SWITCHES.forEach((name, feature) -> register(name, category, key -> switches.put(key, feature)));
    }

    private void register(String name, KeyMapping.Category category, Consumer<KeyMapping> to) {
        try {
            var key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate." + name,
                    name.equals(DOING) ? InputConstants.KEY_B : InputConstants.UNKNOWN.getValue(), category));
            once.put(key, new PressOnce());
            to.accept(key);
        } catch (RuntimeException | LinkageError e) {
            LoggerFactory.getLogger("skyblockultimate").warn("Key {} unavailable", name, e);
        }
    }

    private boolean fresh(KeyMapping key, Minecraft client) {
        boolean pressed = false;
        while (key.consumeClick()) pressed = true;
        return once.get(key).fresh(pressed, client.gui.screen() != null, () -> PressOnce.down(key));
    }

    void tick(Minecraft client) {
        keys.forEach((key, features) -> {
            if (fresh(key, client)) features.stream().filter(active).map(FeatureKeyPressed::new).forEach(post);
        });
        switches.forEach((key, feature) -> {
            if (fresh(key, client)) flip.accept(feature);
        });
    }
}
