package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import java.util.OptionalDouble;
import java.util.Set;

@RegisterFeature(id = "foraging.tree_quiet", enabledByDefault = false)
public final class TreeQuiet implements Feature {
    public static final Setting<Long> VOLUME = Setting.wholeNumber("foraging.tree_quiet.volume", 25, 0, 100);
    public static final Setting<Long> CUSTOM = Setting.wholeNumber("foraging.tree_quiet.custom", 25, 0, 100);
    private Subscription level = () -> {};

    @Override public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var values = context.service(Values.class);
        var sounds = context.service(Sounds.class);
        Runnable refresh = () -> {
            level.close();
            var setting = switch (Islands.id(values.get(SkyblockValues.ISLAND).orElse(""))) {
                case "galatea", "torrhus_canyon" -> CUSTOM;
                default -> VOLUME;
            };
            int percent = settings.get(setting).intValue();
            level = percent == 100 ? () -> {} : sounds.quiet(new Sounds.Level(
                    Set.of("minecraft:entity.creaking.death"), OptionalDouble.empty(), percent));
        };
        context.own(() -> level.close());
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh.run()));
        context.own(settings.onChange(VOLUME, ignored -> refresh.run()));
        context.own(settings.onChange(CUSTOM, ignored -> refresh.run()));
        refresh.run();
    }
}
