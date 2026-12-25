package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;

/** Says which keys close a secret chest; the platform's {@code ChestCloser} acts on a press. Off by default. */
@RegisterFeature(id = "dungeons.chest_close", islands = {"dungeon"}, enabledByDefault = false)
public final class ChestClose implements Feature {
    public static final String MOVEMENT = "movement", ANY = "any";
    public static final Setting<String> KEYS = Setting.choice("dungeons.chest_close.keys", MOVEMENT, MOVEMENT, ANY);
    /** {@link #MOVEMENT} or {@link #ANY}; absent when chests close as always. */
    public static final ValueKey<String> ACTIVE = ValueKey.of("dungeon.chest_close_keys", String.class);

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var active = context.own(context.service(Values.class).publish(ACTIVE));
        active.set(settings.get(KEYS));
        context.own(settings.onChange(KEYS, active::set));
    }
}
