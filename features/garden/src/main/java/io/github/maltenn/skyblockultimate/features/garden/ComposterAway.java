package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;

/** Remembers when the Composter runs dry, so the rest of SkyBlock can say so. Only the Garden shows its supplies. */
@RegisterFeature(id = "garden.composter_away")
public final class ComposterAway implements Feature {
    public static final Setting<Boolean> ALERT = Setting.toggle("garden.composter_away.alert", true);
    static final ValueKey<Long> LEFT = ValueKey.of("garden.composter_left", Long.class);
    private static final String EMPTY_AT = "empty_at";

    /** When a visit elsewhere last knew the Composter to be running, so a warp does not hide its end. */
    private static final class Seen {
        long running;
    }

    private static final Kept<Seen> KEPT = new Kept<>(Seen::new);

    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private Tracker tracker;
    private ValuePublisher<Long> left;
    private Seen seen;
    private boolean known;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        settings.get(ALERT);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        left = context.own(values.publish(LEFT));
        seen = KEPT.open(context);
        known = values.get(SkyblockValues.PROFILE_ID).isPresent();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            seen = KEPT.of(values);
            // A stopped Composter reads the same from here on, so what came before the profile counts now.
            if (!known && id.isPresent()) values.get(ComposterCost.EMPTY_IN).ifPresent(this::read);
            known = id.isPresent();
            tick();
        }));
        context.own(values.observe(ComposterCost.EMPTY_IN, seconds -> seconds.ifPresent(this::read)));
        context.own(context.service(Hud.class).add(HudWidget.builder("garden.composter_away").hiddenByDefault()
                .name("Composter").settings("garden.composter_away")
                .placement(Placement.below(Id.of("garden.hud"), 4))
                .content(ComposterAway::card).preview(LEFT, 11_400L).build()));
        context.scheduler().every(20, this::tick);
        tick();
    }

    private void read(long seconds) {
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        long at = clock.millis() / 1000 + seconds;
        long saved = saved();
        // The estimate moves by a few seconds with every tab update: that is not worth a write.
        if (saved == 0 || Math.abs(at - saved) > 60) tracker.setLabel(EMPTY_AT, Long.toString(at));
        // The Garden's own alerts speak up while you are there.
        seen.running = 0;
        tick();
    }

    private long saved() {
        return tracker.label(EMPTY_AT).flatMap(SavedNumbers::whole).orElse(0L);
    }

    private void tick() {
        long at = values.get(SkyblockValues.PROFILE_ID).isPresent() ? saved() : 0;
        if (at == 0) {
            left.clear();
            return;
        }
        long now = clock.millis() / 1000;
        long seconds = Math.max(0, at - now);
        left.set(seconds > 60 ? Math.ceilDiv(seconds, 60) * 60 : seconds);
        if (values.get(ComposterCost.EMPTY_IN).isPresent()) return;
        if (seconds > 0) {
            seen.running = at;
        } else if (seen.running == at) {
            // It ran when we last looked: one that was already empty on joining is no news.
            seen.running = 0;
            triggers.fire(Id.of("garden.composter_empty"), Map.of("minutes", (now - at) / 60));
            if (settings.get(ALERT)) alerts.line("Your Composter is empty", 3);
        }
    }

    private static Element card(ValueReader reader) {
        long seconds = reader.get(LEFT).orElse(-1L);
        if (seconds < 0) return Element.EMPTY;
        return Ui.card(Element.EMPTY, List.of(seconds == 0 ? Ui.row("Composter", "Empty", Tone.WARNING)
                : Ui.row("Composter", SkyblockCalendar.countdown(Duration.ofSeconds(seconds)) + " left")));
    }
}
