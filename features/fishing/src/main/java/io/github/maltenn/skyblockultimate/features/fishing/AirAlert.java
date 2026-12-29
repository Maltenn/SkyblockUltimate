package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.AIR_SECONDS;
import static io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.LOW_AIR;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import java.util.Map;

@RegisterFeature(id = "fishing.air")
public final class AirAlert implements Feature {
    public static final Setting<Long> WARNING = Setting.wholeNumber("fishing.air.seconds", 4, 1, 15);
    public static final Setting<Boolean> SOUND = Setting.toggle("fishing.air.sound", true);
    private static final AcrossWarps<Breath.Dive> DIVE = new AcrossWarps<>(Breath.Dive::new);

    @Override
    public void activate(FeatureContext context) {
        var values = context.service(Values.class);
        var position = context.service(PlayerPosition.class);
        var settings = context.service(Settings.class);
        var alerts = context.service(Alerts.class);
        var triggers = context.service(Triggers.class);
        var breath = new Breath(DIVE.of(values));
        var seconds = context.own(values.publish(AIR_SECONDS));
        var low = context.own(values.publish(LOW_AIR));
        low.set(false);
        context.own(context.service(Hud.class).add(HudWidget.builder("fishing.air").hiddenByDefault()
                .name("hud.fishing.air").placement(Placement.below(Id.of("combat.slayer"), 4))
                .takesTurns("fishing.tracker", 50).activity(LOW_AIR)
                .happening(v -> v.get(LOW_AIR).orElse(false)).content(AirAlert::line)
                .preview(LOW_AIR, true).preview(AIR_SECONDS, 4L).build()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> {
            breath.reset();
            seconds.clear();
            low.set(false);
        }));
        context.scheduler().every(1, () -> {
            long before = breath.seconds();
            boolean wasLow = breath.low();
            boolean warn = breath.sample(position.vitals().orElse(null), settings.get(WARNING));
            if (before != breath.seconds()) {
                if (breath.seconds() == 0) seconds.clear();
                else seconds.set(breath.seconds());
            }
            if (wasLow != breath.low()) low.set(breath.low());
            if (warn) {
                // Drowning starts within seconds.
                alerts.title("Air " + breath.seconds() + "s", 1.5);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.BELL);
                triggers.fire(LOW_AIR.id(), Map.of("seconds", breath.seconds()));
            }
        });
    }

    static Element line(ValueReader values) {
        if (!values.get(LOW_AIR).orElse(false)) return Element.EMPTY;
        return values.get(AIR_SECONDS).map(s -> Ui.card(Ui.row("Air", s + "s left", Tone.WARNING)))
                .orElse(Element.EMPTY);
    }
}
