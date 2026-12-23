package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatMotion;

@RegisterFeature(id = "everyday.chat_motion", enabledByDefault = true)
public final class ChatGlide implements Feature {
    public static final Setting<Boolean> MESSAGES = Setting.toggle("everyday.chat_motion.messages", true);
    public static final Setting<Boolean> OPENING = Setting.toggle("everyday.chat_motion.opening", true);
    public static final Setting<Long> DURATION = Setting.wholeNumber("everyday.chat_motion.duration", 120, 60, 250);
    private static final Setting<Boolean> REDUCED = Setting.toggle("appearance.style.reduce_motion", false);

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var handle = context.own(context.service(ChatMotion.class).apply(false, false, 120));
        Runnable update = () -> {
            boolean motion = !settings.get(REDUCED);
            handle.set(settings.get(MESSAGES) && motion, settings.get(OPENING) && motion,
                    settings.get(DURATION).intValue());
        };
        update.run();
        context.own(settings.onChange(MESSAGES, ignored -> update.run()));
        context.own(settings.onChange(OPENING, ignored -> update.run()));
        context.own(settings.onChange(DURATION, ignored -> update.run()));
        context.own(settings.onChange(REDUCED, ignored -> update.run()));
    }
}
