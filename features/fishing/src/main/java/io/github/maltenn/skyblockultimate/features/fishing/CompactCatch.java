package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;

/**
 * Everyday rules, categories and ChatRepeat get first choice. Their hidden or replaced lines
 * bypass this filter. A catch they consume also consumes its hidden announcement via raw dispatch.
 */
@RegisterFeature(id = "fishing.compact_catch")
public final class CompactCatch implements Feature {
    static final Setting<Boolean> ENABLED = Setting.toggle("fishing.compact_catch.enabled", true);
    public static final Setting<Boolean> DOUBLE_HOOK = Setting.toggle("fishing.compact_catch.double_hook", true);
    public static final Setting<Boolean> SHORTEN = Setting.toggle("fishing.compact_catch.shorten", true);
    public static final Setting<Boolean> KEEP_RARE = Setting.toggle("fishing.compact_catch.keep_rare", false);
    public static final Setting<Boolean> HOVER = Setting.toggle("fishing.compact_catch.hover", true);

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        settings.get(DOUBLE_HOOK);
        settings.get(SHORTEN);
        settings.get(KEEP_RARE);
        settings.get(HOVER);
        var game = context.service(SkyblockState.class);
        var lines = new CatchLines(pattern -> {
            try {
                return game.compiled(pattern);
            } catch (IllegalArgumentException missing) {
                return pattern.compiled();
            }
        });
        var filter = new CompactFilter(lines, settings, context.service(InstantSource.class),
                context.service(Alerts.class));
        context.own(context.service(ChatFilter.class).add(context.featureId(), filter));
        context.scheduler().every(2, filter::expire);
        context.own(settings.onChange(DOUBLE_HOOK, ignored -> filter.clear()));
        var values = context.service(Values.class);
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> filter.clear()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> filter.clear()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> filter.clear()));

        // Wait for the announcement in the fact queue before consuming an earlier filter's catch.
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SeaCreatureSpecies.DOUBLE_HOOK, m -> filter.recorded(m.text())));
        context.own(chat.on(context.featureId(), SeaCreatureSpecies.DOUBLE_HOOK_ALT, m -> filter.recorded(m.text())));
        SeaCreatureSpecies.PATTERNS.values().forEach(pattern ->
                context.own(chat.on(context.featureId(), pattern, m -> filter.recordedCatch())));
    }
}
