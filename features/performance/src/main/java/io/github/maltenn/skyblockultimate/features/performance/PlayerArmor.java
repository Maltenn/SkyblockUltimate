package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Armor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Set;

/** Skip selected player equipment layers while preserving the avatar. */
@RegisterFeature(id = "performance.armor", enabledByDefault = false)
public final class PlayerArmor implements Feature {
    private static final String PREFIX = "performance.armor.";
    public static final Setting<String> WHO = Setting.choice(PREFIX + "who", "others", "others", "everyone", "self");
    public static final Setting<Boolean> HEAD = Setting.toggle(PREFIX + "head", false);
    public static final Setting<Boolean> CHEST = Setting.toggle(PREFIX + "chest", true);
    public static final Setting<Boolean> LEGS = Setting.toggle(PREFIX + "legs", true);
    public static final Setting<Boolean> FEET = Setting.toggle(PREFIX + "feet", true);
    public static final Setting<Boolean> HEADS = Setting.toggle(PREFIX + "heads", false).more();
    public static final Setting<Boolean> PREVIEWS = Setting.toggle(PREFIX + "previews", true).more();
    public static final Setting<Long> OPACITY = Setting.wholeNumber(PREFIX + "opacity", 0, 0, 90);
    public static final Setting<String> WHERE = Setting.choice(PREFIX + "where", "busy", "everywhere", "busy");

    static final ValueKey<Boolean> ACTIVE = ValueKey.of("performance.armor_active", Boolean.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("performance.armor_available", Boolean.class);
    static final ValueKey<Long> PLAYERS = ValueKey.of("performance.armor_players", Long.class);

    private Settings settings;
    private Values values;
    private RenderLimits render;
    private RenderLimits.Handle handle;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<Boolean> available;
    private ValuePublisher<Long> players;
    private Armor applied;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        render = context.service(RenderLimits.class);
        handle = context.own(render.apply(Limits.NONE));
        applied = Armor.NONE;
        active = context.own(values.publish(ACTIVE));
        available = context.own(values.publish(AVAILABLE));
        players = context.own(values.publish(PLAYERS));
        for (Setting<?> setting : List.of(WHO, HEAD, CHEST, LEGS, FEET, HEADS, PREVIEWS, OPACITY, WHERE)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.scheduler().every(20, this::publishStatus);
        refresh();
    }

    private Armor selection() {
        String island = values.get(SkyblockValues.ISLAND).orElse("");
        if (!IslandRules.armor(island, settings.get(WHERE))) return Armor.NONE;
        String who = settings.get(WHO);
        return new Armor(!who.equals("self"), !who.equals("others"), settings.get(HEAD), settings.get(CHEST),
                settings.get(LEGS), settings.get(FEET), settings.get(HEADS), settings.get(PREVIEWS),
                settings.get(OPACITY).intValue());
    }

    private void refresh() {
        Armor next = selection();
        if (!next.equals(applied)) {
            handle.set(next.active() ? new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                    RenderLimits.FishingFocus.NONE, RenderLimits.OtherHooks.NONE, RenderLimits.Distances.NONE,
                    RenderLimits.ParticleRules.NONE, RenderLimits.Dying.NONE, RenderLimits.Clutter.NONE,
                    RenderLimits.Fire.NONE, RenderLimits.StatusIcons.NONE, RenderLimits.Lava.NONE,
                    RenderLimits.TreeDebris.NONE, RenderLimits.Props.NONE, RenderLimits.EndScene.NONE, next) : Limits.NONE);
            applied = next;
        }
        if (values.get(ACTIVE).orElse(!next.active()) != next.active()) active.set(next.active());
        publishStatus();
    }

    private void publishStatus() {
        boolean hooked = render.armorAvailable();
        long count = render.armorPlayers();
        if (values.get(AVAILABLE).orElse(!hooked) != hooked) available.set(hooked);
        if (values.get(PLAYERS).orElse(-1L) != count) players.set(count);
    }
}
