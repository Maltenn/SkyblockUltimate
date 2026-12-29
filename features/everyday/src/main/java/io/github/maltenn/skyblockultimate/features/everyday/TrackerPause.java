package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;

/**
 * One key for every tracker that counts time and gains; {@code /sbu tracker pause} does the same. The pause itself lives
 * in {@link Trackers}, so it survives a warp. A small card stays while it lasts, or it would be forgotten.
 * Idea from Feesh's PauseAllTrackersCommand, no code.
 */
@RegisterFeature(id = "everyday.tracker_pause")
public final class TrackerPause implements Feature {
    public static final String ID = "everyday.tracker_pause";
    public static final ValueKey<Boolean> PAUSED = ValueKey.of("trackers.paused", Boolean.class);

    @Override
    public void activate(FeatureContext context) {
        Trackers trackers = context.service(Trackers.class);
        Alerts alerts = context.service(Alerts.class);
        ValuePublisher<Boolean> paused = context.own(context.service(Values.class).publish(PAUSED));
        paused.set(trackers.paused());
        context.own(trackers.onPause(() -> paused.set(trackers.paused())));
        context.on(FeatureKeyPressed.class, event -> {
            if (!event.feature().equals(context.featureId())) return;
            trackers.setPaused(!trackers.paused());
            alerts.urgent(trackers.paused() ? "Trackers paused" : "Trackers go on", 3);
        });
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Trackers paused")
                .placement(Placement.below(Id.of("everyday.coin_tracker"), 4))
                .content(TrackerPause::content).activity(PAUSED)
                .happening(values -> values.get(PAUSED).orElse(false))
                .preview(PAUSED, true).build()));
    }

    static Element content(ValueReader values) {
        return values.get(PAUSED).orElse(false)
                ? Ui.card(Element.EMPTY, List.of(Ui.row("Trackers", "Paused", Tone.WARNING))) : Element.EMPTY;
    }
}
