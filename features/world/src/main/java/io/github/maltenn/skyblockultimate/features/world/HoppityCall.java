package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.Map;

@RegisterFeature(id = "world.hoppity_call")
public final class HoppityCall implements Feature {
    private static final String ID = "world.hoppity_call";
    public static final Setting<Long> SECONDS = Setting.wholeNumber(ID + ".seconds", 7, 3, 20);
    public static final Setting<Boolean> TITLE = Setting.toggle(ID + ".title", false);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);
    public static final ValueKey<Long> LEFT = ValueKey.of(ID + "_seconds", Long.class);
    private static final ValueKey<Boolean> PING = ValueKey.of(ID + "_ping", Boolean.class);
    private static final ValueKey<Boolean> OPEN = ValueKey.of("chat_prompt.open", Boolean.class);
    private static final ValueKey<String> KIND = ValueKey.of("chat_prompt.kind", String.class);

    private FeatureContext context;
    private Values values;
    private ValuePublisher<Long> left;
    private ValuePublisher<Boolean> ping;
    private Subscription countdown;
    private long remaining;

    @Override public void activate(FeatureContext ctx) {
        context = ctx;
        values = ctx.service(Values.class);
        left = ctx.own(values.publish(LEFT));
        ping = ctx.own(values.publish(PING));
        var chat = ctx.service(ChatPatterns.class);
        ctx.own(chat.on(ctx.featureId(), AbiphonePatterns.HOPPITY, ignored -> ring()));
        ctx.own(chat.on(ctx.featureId(), AbiphonePatterns.PICKUP, ignored -> finish("_answered")));
        ctx.own(values.observe(SkyblockValues.ISLAND, ignored -> finish(null)));
        ctx.on(ServerChanged.class, ignored -> finish(null));
        ctx.on(ProfileChanged.class, change -> {
            if (change.previous().isPresent()) finish(null);
        });
    }

    private void ring() {
        if (countdown != null) return;
        Settings settings = context.service(Settings.class);
        remaining = settings.get(SECONDS);
        left.set(remaining);
        // One bounded timer. Each second publishes the next value without sampling game state.
        countdown = context.scheduler().every(20, () -> {
            if (--remaining == 0) finish("_missed");
            else left.set(remaining);
        });
        Alerts alerts = context.service(Alerts.class);
        alerts.line("Hoppity is calling · rabbit for sale", 3);
        if (settings.get(TITLE)) alerts.title("Hoppity is calling", 2);
        boolean prompted = values.get(OPEN).orElse(false) && values.get(KIND).filter("call"::equals).isPresent();
        if (!prompted && settings.get(SOUND)) {
            ping.set(true);
            alerts.sound(Alerts.Sound.PING);
        }
        context.service(Triggers.class).fire(Id.of(ID), Map.of());
    }

    private void finish(String outcome) {
        if (countdown == null) return;
        countdown.close();
        countdown = null;
        left.clear();
        ping.clear();
        if (outcome != null) context.service(Triggers.class).fire(Id.of(ID + outcome), Map.of());
    }
}
