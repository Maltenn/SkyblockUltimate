package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.ItemDisplays;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Props;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import java.util.List;
import java.util.Set;

/** Hides capsules in the air and on the ground. A Masterful one is only ever hidden close by. */
@RegisterFeature(id = "foraging.capsule_filter", islands = {"safari"}, enabledByDefault = false)
public final class CapsuleFilter implements Feature {
    private static final String PREFIX = "foraging.capsule_filter.";
    private static final String PLAIN = "CRITTER_CAPSULE", MASTER = "MASTERFUL_CRITTER_CAPSULE";
    public static final Setting<String> FLYING = Setting.choice(PREFIX + "flying", "near", "near", "always", "off");
    public static final Setting<Double> NEAR = Setting.number(PREFIX + "near", 2, .5, 6).onlyIfNot(FLYING, "off");
    public static final Setting<Boolean> DROPPED = Setting.toggle(PREFIX + "dropped", true);

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var handle = context.own(context.service(RenderLimits.class).apply(limits(settings)));
        for (Setting<?> setting : List.of(FLYING, NEAR, DROPPED)) {
            context.own(settings.onChange(setting, ignored -> handle.set(limits(settings))));
        }
    }

    private static Limits limits(Settings settings) {
        double near = settings.get(NEAR);
        var flying = switch (settings.get(FLYING)) {
            case "always" -> new ItemDisplays(Set.of(PLAIN), Set.of(MASTER), near);
            case "near" -> new ItemDisplays(Set.of(), Set.of(PLAIN, MASTER), near);
            default -> ItemDisplays.NONE;
        };
        var props = new Props(Set.of(), Set.of(), Set.of(), settings.get(DROPPED) ? Set.of(PLAIN) : Set.of(), false, flying);
        if (!props.active()) return Limits.NONE;
        return new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                RenderLimits.FishingFocus.NONE, RenderLimits.OtherHooks.NONE, RenderLimits.Distances.NONE,
                RenderLimits.ParticleRules.NONE, RenderLimits.Dying.NONE, RenderLimits.Clutter.NONE,
                RenderLimits.Fire.NONE, RenderLimits.StatusIcons.NONE, RenderLimits.Lava.NONE,
                RenderLimits.TreeDebris.NONE, props, RenderLimits.EndScene.NONE);
    }
}
