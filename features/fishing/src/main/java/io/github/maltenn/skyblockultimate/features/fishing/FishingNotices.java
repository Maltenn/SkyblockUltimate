package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.FishingPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.Map;
import java.util.Optional;

@RegisterFeature(id = "fishing.notices")
public final class FishingNotices implements Feature {
    public static final Setting<Boolean> BUCKET = Setting.toggle("fishing.notices.bucket", true);
    public static final Setting<String> LIGHT = Setting.choice("fishing.notices.light", "bait", "bait", "always", "off");
    public static final Setting<Boolean> SOUND = Setting.toggle("fishing.notices.sound", false);
    public static final ValueKey<Boolean> NIGHT = ValueKey.of("fishing.night", Boolean.class);

    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private RecentFishing fishing;
    private ValuePublisher<Boolean> night;
    private Boolean previous;
    private long last;

    @Override
    public void activate(FeatureContext ctx) {
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        alerts = ctx.service(Alerts.class);
        triggers = ctx.service(Triggers.class);
        clock = ctx.service(InstantSource.class);
        fishing = new RecentFishing(ctx, () -> {}, () -> previous = null);
        night = ctx.own(values.publish(NIGHT));
        previous = null;
        readClock();
        ctx.own(values.observe(SkyblockValues.TIME, ignored -> readClock()));
        ctx.own(values.observe(SkyblockValues.TIME_VISIBLE, ignored -> readClock()));
        var chat = ctx.service(ChatPatterns.class);
        ctx.own(chat.on(ctx.featureId(), FishingPatterns.CHUM, match -> returned(match.group("bucket"))));
        ctx.own(chat.on(ctx.featureId(), FishingPatterns.CHUMCAP, match -> returned(match.group("bucket"))));
    }

    private void returned(String bucket) {
        triggers.fire(Id.of("fishing.bucket_returned"), Map.of("bucket", bucket));
        if (settings.get(BUCKET) && fishing.active()) line(bucket + " is back · place it again");
    }

    private void readClock() {
        Optional<String> time = values.get(SkyblockValues.TIME);
        if (time.isEmpty() || !values.get(SkyblockValues.TIME_VISIBLE).orElse(true)) {
            night.clear();
            return;
        }
        // sidebar.time already supplies h:mmam or h:mmpm without the weather icon.
        String text = time.get();
        int hour = Integer.parseInt(text, 0, text.indexOf(':'), 10) % 12 + (text.endsWith("pm") ? 12 : 0);
        boolean dark = hour < 6 || hour >= 19;
        long now = clock.millis();
        boolean changed = previous != null && previous != dark && now >= last && now - last <= 60_000;
        previous = dark;
        last = now;
        night.set(dark);
        if (!changed || !fishing.active()) return;

        String phase = dark ? "Night" : "Day";
        triggers.fire(Id.of("fishing.light_changed"), Map.of("phase", phase));
        String mode = settings.get(LIGHT);
        if (mode.equals("off")) return;
        String bait = values.get(FishingBait.TYPE).orElse("");
        if (bait.equals(dark ? "Light Bait" : "Dark Bait")) {
            line(phase + " · switch to " + (dark ? "Dark Bait" : "Light Bait"));
        } else if (mode.equals("always")) {
            line(phase + " started");
        }
    }

    private void line(String text) {
        alerts.line(text, 3);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }
}
