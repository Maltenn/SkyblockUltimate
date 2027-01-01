package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PurseChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.InstantSource;
import java.util.List;
import java.util.Locale;

/**
 * Coins per hour (roadmap A3): every rise and fall of the purse, from the verified sidebar line,
 * kept per profile with the shared tracker service. Publishes {@code coins.session},
 * {@code coins.per_hour} and {@code coins.total}.
 *
 * <p>Moving coins to or from the bank is neither income nor spending: chat names each transfer, and the purse change
 * that belongs to it is left out ({@link BankMoves}). What was bought at the Bazaar or the Auction House is left out the
 * same way, since those coins turned into items. The session can be reset with
 * {@code /sbu tracker reset coins}. The first change after a profile switch is skipped, since it is
 * the difference between two profiles.
 */
@RegisterFeature(id = "everyday.coin_tracker")
public final class CoinTracker implements Feature {
    public static final Id TRACKER = Id.of("coins");
    public static final ValueKey<Long> SESSION = ValueKey.of("coins.session", Long.class);
    public static final ValueKey<Long> PER_HOUR = ValueKey.of("coins.per_hour", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("coins.total", Long.class);
    static final Id WIDGET = Id.of("everyday.coin_tracker");
    static final String NET = "net";
    /** Paid at the Bazaar and the Auction House, less what came back: coins that turned into items. */
    static final String BOUGHT = "bought";
    public static final Setting<Boolean> PURCHASES = Setting.toggle("everyday.coin_tracker.purchases", false);

    /** Before that one payout makes a wild hourly rate: 50,000 coins after 50 seconds read 3.5M/h. */
    private static final Duration RATE_AFTER = Duration.ofMinutes(DoingNow.ENOUGH_MINUTES);

    private final BankMoves bank = new BankMoves();
    private final BankMoves trades = new BankMoves();
    private boolean skipNext;

    @Override
    public void activate(FeatureContext context) {
        Tracker tracker = context.service(Trackers.class).tracker(TRACKER);
        Values values = context.service(Values.class);
        ValuePublisher<Long> session = context.own(values.publish(SESSION));
        ValuePublisher<Long> perHour = context.own(values.publish(PER_HOUR));
        ValuePublisher<Long> total = context.own(values.publish(TOTAL));
        InstantSource clock = context.service(InstantSource.class);
        skipNext = false;
        bank.clear();
        trades.clear();
        Settings settings = context.service(Settings.class);

        Runnable publish = () -> {
            boolean all = settings.get(PURCHASES);
            session.set(Math.round(tracker.session(NET) + (all ? 0 : tracker.session(BOUGHT))));
            perHour.set(tracker.activeTime().compareTo(RATE_AFTER) < 0 ? 0
                    : Math.round(tracker.perHour(NET) + (all ? 0 : tracker.perHour(BOUGHT))));
            total.set(Math.round(tracker.total(NET) + (all ? 0 : tracker.total(BOUGHT))));
        };
        context.own(tracker.onReset(publish));
        context.own(settings.onChange(PURCHASES, ignored -> publish.run()));
        context.on(ProfileChanged.class, e -> {
            // The first name after a warp is no switch: a purse change is never measured across connections.
            if (e.previous().isPresent()) skipNext = true;
            bank.clear();
            trades.clear();
            publish.run();
        });
        context.on(PurseChanged.class, e -> {
            if (skipNext) {
                skipNext = false;
                return;
            }
            if (bank.purse(e.difference(), clock.millis())) return;
            tracker.count(NET, e.difference());
            if (trades.purse(e.difference(), clock.millis())) tracker.count(BOUGHT, -e.difference());
            publish.run();
        });
        context.own(context.service(ChatPatterns.class).on(context.featureId(), BankPatterns.MOVED, match -> {
            String shown = match.group("coins");
            double coins = BankPatterns.coins(shown);
            if (coins <= 0) return;
            boolean out = match.group("way").toLowerCase(Locale.ROOT).startsWith("withdr");
            bank.moved(out ? coins : -coins, BankPatterns.slack(shown), clock.millis()).ifPresent(counted -> {
                tracker.count(NET, -counted);
                publish.run();
            });
        }));
        for (var paid : List.of(BuyPatterns.BAZAAR, BuyPatterns.AUCTION, BuyPatterns.REFUND)) {
            context.own(context.service(ChatPatterns.class).on(context.featureId(), paid, match -> {
                String shown = match.group("coins");
                double coins = BankPatterns.coins(shown);
                trades.moved(paid == BuyPatterns.REFUND ? coins : -coins, BankPatterns.slack(shown), clock.millis())
                        .ifPresent(counted -> {
                            tracker.count(BOUGHT, -counted);
                            publish.run();
                        });
            }));
        }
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
    static final String COIN_ICON = Ui.COIN;

    static Element content(ValueReader reader) {
        if (reader.get(SESSION).isEmpty() && reader.get(PER_HOUR).isEmpty()) {
            return Element.EMPTY;
        }
        long gained = reader.get(SESSION).orElse(0L);
        long rate = reader.get(PER_HOUR).orElse(0L);
        if (rate == 0) { // still measuring: only what is known
            return Ui.card(Element.EMPTY, List.of(Ui.itemRow(COIN_ICON, "Purse gain",
                    new Span(signed(gained), (gained < 0 ? Tone.DANGER : Tone.SUCCESS).text(), true))));
        }
        return Ui.card(Element.EMPTY, List.of(
                Ui.itemRow(COIN_ICON, "Purse/h", Ui.keySpan(Format.shortNumber(rate))),
                Ui.row("Purse gain", signed(gained), gained < 0 ? Tone.DANGER : Tone.SUCCESS)));
    }

    static String signed(long value) {
        return (value >= 0 ? "+" : "") + Format.shortNumber(value);
    }
}
