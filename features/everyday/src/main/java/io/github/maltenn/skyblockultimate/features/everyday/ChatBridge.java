package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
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
import java.util.Map;

@RegisterFeature(id = "everyday.chat_bridge")
public final class ChatBridge implements Feature {
    private static final String PREFIX = "everyday.chat_bridge.";
    public static final Setting<String> BOTS = Setting.text(PREFIX + "bots", "");
    public static final Setting<Boolean> OFFICER = Setting.toggle(PREFIX + "officer", true);
    public static final Setting<String> STYLE = Setting.choice(PREFIX + "style", "guild", "guild", "short");
    public static final Setting<String> LABEL = Setting.text(PREFIX + "label", "Discord");

    public static final Setting<Boolean> COLOUR = Setting.toggle(PREFIX + "colour", true);
    public static final Setting<Boolean> NAME_COLOURS = Setting.toggle(PREFIX + "name_colours", true);

    public static final ValueKey<String> LAST_NAME = ValueKey.of("chat.bridge_last_name", String.class);
    public static final ValueKey<String> LAST_MESSAGE = ValueKey.of("chat.bridge_last_message", String.class);
    public static final ValueKey<Long> COUNT = ValueKey.of("chat.bridge_count", Long.class);
    /** "This session" runs until the game closes, and every warp starts the feature again. */
    private static final AcrossWarps<long[]> COUNTS = new AcrossWarps<>(() -> new long[1]);
    public static final Id MESSAGE = Id.of("chat.bridge_message");

    @Override
    public void activate(FeatureContext context) {
        Settings settings = context.service(Settings.class);
        Values values = context.service(Values.class);
        Triggers triggers = context.service(Triggers.class);
        var lastName = context.own(values.publish(LAST_NAME));
        var lastMessage = context.own(values.publish(LAST_MESSAGE));
        var count = context.own(values.publish(COUNT));
        var total = COUNTS.of(values);
        count.set(total[0]);
        context.own(context.service(ChatFilter.class).add(context.featureId(), new ChatFilter.Filter() {
            @Override
            public Decision decide(String line) {
                String bots = settings.get(BOTS);
                if (bots.isBlank()) return Decision.KEEP;
                var rules = BridgeRewrite.Rules.parse(bots, settings.get(OFFICER), settings.get(STYLE), settings.get(LABEL));
                var result = BridgeRewrite.rewrite(line, rules);
                if (result.isEmpty()) return Decision.KEEP;
                var bridge = result.get();
                lastName.set(bridge.name());
                String message = bridge.message();
                int end = Math.min(120, message.length());
                if (Character.isHighSurrogate(message.charAt(end - 1))) end--;
                lastMessage.set(message.substring(0, end));
                count.set(++total[0]);
                triggers.fire(MESSAGE, Map.of("name", bridge.name(), "message", message,
                        "bot", bridge.bot(), "channel", bridge.channel()));
                return settings.get(COLOUR) ? Decision.styled(BridgeLook.spans(bridge, settings.get(NAME_COLOURS)), line)
                        : Decision.replace(bridge.text());
            }
        }));
    }
}
