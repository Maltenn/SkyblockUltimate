package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature.Where;
import io.github.maltenn.skyblockultimate.api.item.TooltipScroll;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;

@RegisterFeature(id = "items.tooltip_scroll", where = Where.ALWAYS)
public final class TooltipScrolling implements Feature {
    private static final String PREFIX = "items.tooltip_scroll.";
    public static final Setting<Long> STEP = Setting.wholeNumber(PREFIX + "step", 20, 5, 60);
    public static final Setting<Boolean> IN_CHAT = Setting.toggle(PREFIX + "in_chat", true);
    public static final Setting<Boolean> REVERSED = Setting.toggle(PREFIX + "reversed", false).more();
    private Subscription active;

    @Override
    public void activate(FeatureContext context) {
        Settings settings = context.service(Settings.class);
        TooltipScroll scroll = context.service(TooltipScroll.class);
        Runnable apply = () -> {
            if (active != null) active.close();
            active = scroll.allow(new TooltipScroll.Rules(settings.get(STEP).intValue(), settings.get(IN_CHAT),
                    settings.get(REVERSED)));
        };
        apply.run();
        context.own((Subscription) () -> active.close());
        context.own(settings.onChange(STEP, ignored -> apply.run()));
        context.own(settings.onChange(IN_CHAT, ignored -> apply.run()));
        context.own(settings.onChange(REVERSED, ignored -> apply.run()));
    }
}
