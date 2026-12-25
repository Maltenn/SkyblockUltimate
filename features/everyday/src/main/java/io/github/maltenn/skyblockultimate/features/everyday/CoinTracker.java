package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PurseChanged;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;

/**
 * Coins per hour (roadmap A3): every rise and fall of the purse, from the verified sidebar line,
 * kept per profile with the shared tracker service. Publishes {@code coins.session},
 * {@code coins.per_hour} and {@code coins.total}.
 *
 * <p>Bank deposits and withdrawals move the purse too; the session can be reset with
 * {@code /sbu tracker reset coins}. The first change after a profile switch is skipped, since it is
 * the difference between two profiles.
 */
@RegisterFeature(id = "everyday.coin_tracker")
public final class CoinTracker implements Feature {
    public static final Id TRACKER = Id.of("coins");
    public static final ValueKey<Long> SESSION = ValueKey.of("coins.session", Long.class);
    public static final ValueKey<Long> PER_HOUR = ValueKey.of("coins.per_hour", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("coins.total", Long.class);
    static final String NET = "net";

    private boolean skipNext;

    @Override
    public void activate(FeatureContext context) {
        Tracker tracker = context.service(Trackers.class).tracker(TRACKER);
        Values values = context.service(Values.class);
        ValuePublisher<Long> session = context.own(values.publish(SESSION));
        ValuePublisher<Long> perHour = context.own(values.publish(PER_HOUR));
        ValuePublisher<Long> total = context.own(values.publish(TOTAL));
        skipNext = false;

        Runnable publish = () -> {
            session.set(Math.round(tracker.session(NET)));
            perHour.set(Math.round(tracker.perHour(NET)));
            total.set(Math.round(tracker.total(NET)));
        };
        context.own(tracker.onReset(publish));
        context.on(ProfileChanged.class, e -> {
            // The first name after a warp is no switch: a purse change is never measured across connections.
            if (e.previous().isPresent()) skipNext = true;
            publish.run();
        });
        context.on(PurseChanged.class, e -> {
            if (skipNext) {
                skipNext = false;
                return;
            }
            tracker.add(NET, e.difference());
            publish.run();
        });
        // The rate decays while idle, so refresh it now and then.
        context.scheduler().every(100, publish);
        publish.run();

        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.coin_tracker")
                .name("hud.everyday.coin_tracker")
                .placement(Placement.below(Id.of("everyday.skill_tracker"), 4))
                .content(CoinTracker::content)
                .activity(SESSION) // purse changes; the rate decays on its own
                .hiddenByDefault() // density first: the player adds it in the editor
                .preview(SESSION, 3_400_000L)
                .preview(PER_HOUR, 1_200_000L)
                .build()));
    }

    /** The coin symbol (the game's coin icons are gold up to 10M). */
    static final String COIN_ICON = "gold_ingot";

    static Element content(ValueReader reader) {
        if (reader.get(SESSION).isEmpty() && reader.get(PER_HOUR).isEmpty()) {
            return Element.EMPTY;
        }
        long gained = reader.get(SESSION).orElse(0L);
        long rate = reader.get(PER_HOUR).orElse(0L);
        if (rate == 0) { // still measuring: only what is known
            return Ui.card(Element.EMPTY, List.of(Ui.itemRow(COIN_ICON, "Session coins",
                    new Span(signed(gained), (gained < 0 ? Tone.DANGER : Tone.SUCCESS).text(), true))));
        }
        return Ui.card(Element.EMPTY, List.of(
                Ui.itemRow(COIN_ICON, "Coins/h", new Span(Format.shortNumber(rate), ThemeTokens.TEXT, true)),
                Ui.row("Session coins", signed(gained), gained < 0 ? Tone.DANGER : Tone.SUCCESS)));
    }

    static String signed(long value) {
        return (value >= 0 ? "+" : "") + Format.shortNumber(value);
    }
}
