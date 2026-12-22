package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatPeek;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;

@RegisterFeature(id = "everyday.chat_peek", enabledByDefault = true)
public final class ChatPeekKey implements Feature {
    public static final Setting<String> MODE = Setting.choice("everyday.chat_peek.mode", "hold", "hold", "toggle");
    public static final Setting<Boolean> SCROLL = Setting.toggle("everyday.chat_peek.scroll", true);
    public static final ValueKey<Boolean> OPEN = ValueKey.of("everyday.chat_peek_open", Boolean.class);
    public static final ValueKey<Boolean> AVAILABLE = ValueKey.of("everyday.chat_peek_available", Boolean.class);

    private ChatPeek peek;
    private ValuePublisher<Boolean> open;
    private ValuePublisher<Boolean> available;
    private Boolean lastOpen;
    private Boolean lastAvailable;

    @Override
    public void activate(FeatureContext context) {
        peek = context.service(ChatPeek.class);
        var settings = context.service(Settings.class);
        var handle = context.own(peek.apply(config(settings)));
        context.own(settings.onChange(MODE, ignored -> handle.set(config(settings))));
        context.own(settings.onChange(SCROLL, ignored -> handle.set(config(settings))));
        var values = context.service(Values.class);
        open = context.own(values.publish(OPEN));
        available = context.own(values.publish(AVAILABLE));
        lastOpen = null;
        lastAvailable = null;
        publish();
        context.scheduler().every(1, this::publish);
    }

    private static ChatPeek.Config config(Settings settings) {
        return new ChatPeek.Config(settings.get(MODE), settings.get(SCROLL));
    }

    private void publish() {
        boolean showing = peek.open();
        boolean ready = peek.available();
        if (lastOpen == null || lastOpen != showing) open.set(showing);
        if (lastAvailable == null || lastAvailable != ready) available.set(ready);
        lastOpen = showing;
        lastAvailable = ready;
    }
}
