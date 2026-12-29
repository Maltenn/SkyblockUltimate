package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The part of {@link ChatFilters} for a line that came a moment ago. Display only. Copies right after each other are left
 * to the chat's look by default, which counts them.
 */
final class ChatRepeat {
    private static final String PREFIX = "everyday.chat_filter.repeats_";
    static final Setting<Boolean> ON = Setting.toggle("everyday.chat_filter.repeats", false).main();
    static final Setting<Long> WINDOW = Setting.wholeNumber(PREFIX + "window", 10, 1, 120).more().onlyIf(ON);
    static final Setting<Boolean> ADJACENT = Setting.toggle(PREFIX + "adjacent", false).more().onlyIf(ON);
    static final Setting<Boolean> BLANK_LINES = Setting.toggle(PREFIX + "blank_lines", false).more().onlyIf(ON);
    static final Setting<Boolean> KEEP_HOVER = Setting.toggle(PREFIX + "keep_hover", true).more().onlyIf(ON);
    static final Setting<Long> MIN_LENGTH = Setting.wholeNumber(PREFIX + "min_length", 3, 0, 50).more().onlyIf(ON);
    static final Setting<Long> BURST = Setting.wholeNumber(PREFIX + "burst", 0, 0, 100).more().onlyIf(ON);

    public static final ValueKey<Long> HIDDEN = ValueKey.of("chat_repeat.hidden", Long.class);
    public static final ValueKey<String> LAST_LINE = ValueKey.of("chat_repeat.last_line", String.class);
    public static final ValueKey<Long> LAST_COUNT = ValueKey.of("chat_repeat.last_count", Long.class);
    public static final Id BURST_TRIGGER = Id.of("chat_repeat.burst");

    private final Settings settings;
    private final Triggers triggers;
    private final ValuePublisher<Long> hidden;
    private final ValuePublisher<String> lastLine;
    private final ValuePublisher<Long> lastCount;

    private ChatRepeat(FeatureContext context) {
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        hidden = context.own(values.publish(HIDDEN));
        lastLine = context.own(values.publish(LAST_LINE));
        lastCount = context.own(values.publish(LAST_COUNT));
    }

    /** Hides repeats while {@link #ON} is on. */
    static void join(FeatureContext context) {
        var repeats = new ChatRepeat(context);
        var chat = context.service(ChatFilter.class);
        var kind = ChatFilter.Kind.of("Repeated messages", repeats.settings, ON);
        var filter = new Subscription[1];
        Consumer<Boolean> turn = on -> {
            if (filter[0] != null) filter[0].close();
            filter[0] = on ? chat.add(context.featureId(), ChatFilter.Filter.named(kind, repeats.new Copies())) : null;
            if (on) repeats.hidden.set(0L);
            else repeats.clear();
        };
        turn.accept(repeats.settings.get(ON));
        context.own(repeats.settings.onChange(ON, turn));
        context.own(() -> {
            if (filter[0] != null) filter[0].close();
        });
    }

    private void clear() {
        hidden.clear();
        lastLine.clear();
        lastCount.clear();
    }

    private final class Copies implements ChatFilter.Filter {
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
            var outcome = window.offer(line, hover.isEmpty(), System.nanoTime(), rules);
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
    }
}
