package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatDisplay;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;

@RegisterFeature(id = "everyday.chat_markdown", enabledByDefault = false)
public final class ChatMarkdown implements Feature {
    private static final String KEY = "everyday.chat_markdown.";
    public static final Setting<Boolean> UNDERSCORE = Setting.toggle(KEY + "underscore", false);
    public static final Setting<Boolean> UNDERLINE = Setting.toggle(KEY + "underline", false);
    public static final Setting<Boolean> SPOILERS = Setting.toggle(KEY + "spoilers", false);

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var display = context.service(ChatDisplay.class);
        var values = context.service(Values.class);
        class Session implements ChatDisplay.Decorator {
            Markdown parser = options();

            Markdown options() {
                return new Markdown(settings.get(UNDERSCORE), settings.get(UNDERLINE), settings.get(SPOILERS));
            }

            @Override
            public Decision decorate(ChatDisplay.Line line) {
                if (!parser.candidate(line.text())) return Decision.KEEP;
                String source = line.beforeLayout();
                var parts = ChatParts.split(source, Islands.id(values.get(SkyblockValues.ISLAND).orElse("")))
                        .orElse(null);
                if (parts == null) return Decision.KEEP;
                var body = parts.find(ChatParts.Kind.MESSAGE);
                String message = source.substring(body.start(), body.end());
                // Chat format always leaves the separator and message last. Fail open on other edits.
                if (!line.text().endsWith(message)) return Decision.KEEP;
                var runs = parser.parse(message, line.text().length() - message.length());
                return runs.isEmpty() ? Decision.KEEP : Decision.inline(runs);
            }
        }
        var session = new Session();
        context.own(display.add(context.featureId(), session));
        for (var option : List.of(UNDERSCORE, UNDERLINE, SPOILERS)) {
            context.own(settings.onChange(option, ignored -> {
                session.parser = session.options();
                display.invalidate();
            }));
        }
    }
}
