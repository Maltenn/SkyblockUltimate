package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

/** Display only. Leave adjacent copies intact for the overhaul's counted merge by default. */
@RegisterFeature(id = "everyday.chat_repeat", enabledByDefault = false)
public final class ChatRepeat implements Feature {
    private static final String PREFIX = "everyday.chat_repeat.";
    public static final Setting<Long> WINDOW = Setting.wholeNumber(PREFIX + "window", 10, 1, 120);
    public static final Setting<Boolean> ADJACENT = Setting.toggle(PREFIX + "adjacent", false);
    public static final Setting<Boolean> BLANK_LINES = Setting.toggle(PREFIX + "blank_lines", false);
    public static final Setting<Boolean> KEEP_HOVER = Setting.toggle(PREFIX + "keep_hover", true);
    public static final Setting<Long> MIN_LENGTH = Setting.wholeNumber(PREFIX + "min_length", 3, 0, 50);
    public static final Setting<Long> BURST = Setting.wholeNumber(PREFIX + "burst", 0, 0, 100);

    public static final ValueKey<Long> HIDDEN = ValueKey.of("chat_repeat.hidden", Long.class);
    public static final ValueKey<String> LAST_LINE = ValueKey.of("chat_repeat.last_line", String.class);
    public static final ValueKey<Long> LAST_COUNT = ValueKey.of("chat_repeat.last_count", Long.class);
    public static final Id BURST_TRIGGER = Id.of("chat_repeat.burst");

    private final LongSupplier nanos;

    public ChatRepeat() {
        this(System::nanoTime);
    }

    ChatRepeat(LongSupplier nanos) {
        this.nanos = nanos;
    }

    @Override
    public void activate(FeatureContext context) {
        Settings settings = context.service(Settings.class);
        Values values = context.service(Values.class);
        Triggers triggers = context.service(Triggers.class);
        var hidden = context.own(values.publish(HIDDEN));
        var lastLine = context.own(values.publish(LAST_LINE));
        var lastCount = context.own(values.publish(LAST_COUNT));
        hidden.set(0L);
        context.own(context.service(ChatFilter.class).add(context.featureId(), new ChatFilter.Filter() {
            private final RepeatWindow window = new RepeatWindow();
            private long total;

            @Override
            public Decision decide(String line) {
                return decide(line, List.of());
            }

            @Override
            public Decision decide(String line, List<String> hover) {
                var rules = new RepeatWindow.Rules(settings.get(WINDOW), settings.get(ADJACENT),
                        settings.get(BLANK_LINES), settings.get(KEEP_HOVER), settings.get(MIN_LENGTH),
                        settings.get(BURST));
                var outcome = window.offer(line, hover.isEmpty(), nanos.getAsLong(), rules);
                long copies = window.copies();
                boolean fire = window.burst();
                if (outcome == RepeatWindow.Outcome.HIDE_REPEAT) hidden.set(++total);
                if (copies > 1) {
                    int end = Math.min(120, line.length());
                    if (end < line.length() && Character.isHighSurrogate(line.charAt(end - 1))) end--;
                    lastLine.set(line.substring(0, end));
                    lastCount.set(copies);
                }
                if (fire) triggers.fire(BURST_TRIGGER, Map.of("line", line, "count", copies));
                return outcome == RepeatWindow.Outcome.SHOW ? Decision.KEEP : Decision.HIDE;
            }
        }));
    }
}
