package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.render.ItemFlourish;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.Map;

@RegisterFeature(id = "dungeons.save_animation", enabledByDefault = false)
public final class SaveAnimation implements Feature {
    private static final String PREFIX = "dungeons.save_animation.";
    public static final Setting<Boolean> BONZO = Setting.toggle(PREFIX + "bonzo", true);
    public static final Setting<Boolean> SPIRIT = Setting.toggle(PREFIX + "spirit", true);
    public static final Setting<Boolean> PHOENIX = Setting.toggle(PREFIX + "phoenix", true);
    public static final Setting<Boolean> REMNANT = Setting.toggle(PREFIX + "remnant", true);
    public static final Setting<Boolean> ITEM = Setting.toggle(PREFIX + "item", true);
    public static final Setting<Boolean> PARTICLES = Setting.toggle(PREFIX + "particles", true);
    public static final Setting<String> SOUND = Setting.text(PREFIX + "sound", "game:minecraft:item.totem.use 50%");
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of("dungeon.save_animation_available", Boolean.class);

    private final Map<String, Long> last = new HashMap<>();

    @Override
    public void activate(FeatureContext context) {
        var flourish = context.service(ItemFlourish.class);
        var available = context.own(context.service(Values.class).publish(AVAILABLE));
        available.set(flourish.available());
        context.scheduler().every(20, () -> available.set(flourish.available()));
        watch(context, SaverPatterns.BONZO, BONZO, Saver.BONZO.key, "BONZO_MASK");
        watch(context, SaverPatterns.SPIRIT, SPIRIT, Saver.SPIRIT.key, "SPIRIT_MASK");
        watch(context, SaverPatterns.PHOENIX, PHOENIX, Saver.PHOENIX.key, "PET:PHOENIX");
        watch(context, SaverPatterns.REMNANT, REMNANT, "remnant", "REMNANT_OF_THE_EYE");
    }

    private void watch(FeatureContext context, TextPattern pattern, Setting<Boolean> enabled,
                       String key, String picture) {
        var settings = context.service(Settings.class);
        var time = context.service(InstantSource.class);
        context.own(context.service(ChatPatterns.class).on(context.featureId(), pattern, _ -> {
            if (!settings.get(enabled)) return;
            long now = time.millis();
            Long previous = last.get(key);
            if (previous != null && now - previous < 1000) return;
            last.put(key, now);

            boolean item = settings.get(ITEM);
            boolean particles = settings.get(PARTICLES);
            if (item || particles) {
                var helmet = context.service(Values.class).get(SkyblockValues.ARMOR_HELMET)
                        .map(SkyblockItem::id).filter(id -> Saver.ofItem(id).map(s -> s.key.equals(key)).orElse(false));
                context.service(ItemFlourish.class).play(new ItemFlourish.Request(helmet.orElse(picture),
                        "minecraft:totem_of_undying", helmet.isPresent(), item, particles));
            }
            SoundChoice.parse(settings.get(SOUND)).filter(c -> c.kind() != SoundChoice.Kind.NONE)
                    .ifPresent(context.service(Alerts.class)::play);
            context.service(Triggers.class).fire(Id.of("dungeon.save_animation"), Map.of("saver", key));
        }));
    }
}
