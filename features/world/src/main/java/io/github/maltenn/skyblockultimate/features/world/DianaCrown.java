package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "world.diana_crown", islands = {"hub"})
public final class DianaCrown implements Feature {
    private static final String PREFIX = "world.diana_crown.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> MAXED_LINE = Setting.toggle(PREFIX + "maxed_line", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false).onlyIf(MAXED_LINE);
    public static final Setting<Boolean> REMIND = Setting.toggle(PREFIX + "remind", false);
    /** Told once per game and profile, so a warp says nothing again. */
    private static final Kept<boolean[]> TOLD = new Kept<>(() -> new boolean[1]);
    private static final ValueKey<Boolean> RITUAL = ValueKey.of("mayor.perk.mythological_ritual.active", Boolean.class);
    static final ValueKey<DianaCrownCard> CARD = ValueKey.of("diana.crown_card", DianaCrownCard.class);
    static final ValueKey<Long> SESSION = ValueKey.of("diana.crown_session", Long.class);
    static final ValueKey<Boolean> RECENT = ValueKey.of("diana.crown_recent", Boolean.class);
    static final Id GAIN = Id.of("diana.crown_gain");
    static final Id DIGIT = Id.of("diana.crown_digit");
    static final Id MAXED = Id.of("diana.crown_maxed");

    /** Tracker label: the crown this profile wore last. */
    private static final String WORN = "worn";

    private final DianaCrownWatch watch = new DianaCrownWatch();
    private final List<ValuePublisher<?>> outputs = new ArrayList<>();
    private ValuePublisher<Long> coins, session, rate, term, total, maxed, profit, profitRate, nextSeconds, maxSeconds;
    private ValuePublisher<Double> percent, magicFind;
    private ValuePublisher<DianaCrownCard> card;
    private ValuePublisher<Boolean> recent;
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private Tracker tracker;
    private DianaCrownBook book;
    private Prices prices;
    private Triggers triggers;
    private Alerts alerts;
    private DianaCrownReading worn;
    private long recentUntil;

    private <T> ValuePublisher<T> output(FeatureContext context, ValueKey<T> key) {
        var publisher = context.own(values.publish(key));
        outputs.add(publisher);
        return publisher;
    }

    private ValuePublisher<Long> counter(FeatureContext context, String name) {
        return output(context, ValueKey.of("diana.crown_" + name, Long.class));
    }

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        tracker = context.service(Trackers.class).tracker(Id.of("diana_crown"));
        book = new DianaCrownBook(tracker);
        coins = counter(context, "coins");
        session = output(context, SESSION);
        rate = counter(context, "per_hour");
        term = counter(context, "term");
        total = counter(context, "total");
        maxed = counter(context, "maxed");
        profit = counter(context, "profit");
        profitRate = counter(context, "profit_per_hour");
        nextSeconds = counter(context, "next_digit_seconds");
        maxSeconds = counter(context, "maxed_seconds");
        percent = output(context, ValueKey.of("diana.crown_percent", Double.class));
        magicFind = output(context, ValueKey.of("diana.crown_magic_find", Double.class));
        card = output(context, CARD);
        recent = output(context, RECENT);
        context.own(context.service(Hud.class).add(HudWidget.builder("world.diana_crown").hiddenByDefault()
                .name("Crown of Avarice").placement(Placement.below(Id.of("world.diana_magic_find"), 4))
                .happening(r -> r.get(RECENT).orElse(false))
                .content(r -> r.get(CARD).map(c -> c.render(r.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(CARD, DianaCrownCard.preview()).preview(RECENT, true).build()));
        for (var key : List.of(SkyblockValues.PROFILE, SkyblockValues.PROFILE_ID, SkyblockValues.ISLAND,
                SkyblockValues.SERVER, RITUAL))
            context.own(values.observe(key, ignored -> reset()));
        context.own(values.observe(SkyblockValues.ARMOR_HELMET, ignored -> sample()));
        context.own(settings.onChange(HUD, ignored -> refresh()));
        TOLD.open(context);
        context.own(context.service(ChatPatterns.class).on(context.featureId(), BurrowPatterns.DUG, ignored -> remind()));
        context.own(context.service(ModCommands.class).add(context.featureId(), "crown", new Resets()));
        context.scheduler().every(20, () -> {
            if (values.get(SESSION).isPresent()) refresh();
        });
        reset();
        if (active()) refresh();
    }

    /** Each view starts over on its own; the crown on your head keeps its baseline, so nothing is lost or counted twice. */
    private final class Resets implements ModCommands.Command {
        @Override
        public String run(String input) {
            if (!active()) throw new IllegalArgumentException("Go to the Hub during Diana's event first");
            String answer = switch (input.strip().toLowerCase(Locale.ROOT)) {
                case "reset session" -> {
                    tracker.resetSession();
                    yield "This session's crown coins start from zero";
                }
                case "reset event", "reset term" -> {
                    book.resetTerm();
                    yield "This event's crown coins start from zero";
                }
                case "reset profile" -> {
                    book.resetTotal();
                    yield "Your crown coins of all time start from zero";
                }
                default -> throw new IllegalArgumentException("Start a count over with /sbu crown reset session, reset event or reset profile");
            };
            refresh();
            return answer;
        }

        @Override
        public List<String> suggest(String typed) {
            return List.of("reset session", "reset event", "reset profile");
        }
    }

    private boolean active() {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).filter("hub"::equals).isPresent()
                && values.get(RITUAL).orElse(true);
    }

    private void reset() {
        // The cached helmet can still belong to the previous world. Wait for a fresh sample.
        worn = null;
        recentUntil = 0;
        watch.reset();
        outputs.forEach(ValuePublisher::clear);
        if (!active()) return;
        book.advance(MythTerm.termYear(clock.instant()));
        resume();
    }

    /**
     * The profile id and the server name come seconds after the helmet was read, and the helmet is not
     * read again before the crown takes coins. A crown this profile wore before keeps its count, or
     * the first gain after every warp would only become the new baseline.
     */
    private void resume() {
        var reading = values.get(SkyblockValues.ARMOR_HELMET).filter(DianaCrownReading::crown)
                .flatMap(DianaCrownReading::read).orElse(null);
        if (reading == null || reading.uuid().isBlank() || values.get(SkyblockValues.PROFILE_ID).isEmpty()
                || !tracker.label(WORN).equals(Optional.of(reading.uuid()))) return;
        worn = reading;
        watch.sample(reading);
        refresh();
    }

    /** At a dig, never while standing around: the crown was worn on this profile before and another helmet is on now. */
    private void remind() {
        if (!settings.get(REMIND) || !active() || worn != null || book.total() == 0) return;
        if (values.get(SkyblockValues.ARMOR_HELMET).filter(DianaCrownReading::crown).isPresent()) return;
        var told = TOLD.of(values);
        if (told[0]) return;
        told[0] = true;
        alerts.asked("Crown of Avarice is not on", 4);
    }

    private void sample() {
        if (!active()) return;
        var helmet = values.get(SkyblockValues.ARMOR_HELMET);
        if (helmet.filter(DianaCrownReading::crown).isEmpty()) {
            watch.reset();
            worn = null;
            refresh();
            return;
        }
        worn = DianaCrownReading.read(helmet.orElseThrow()).orElse(null);
        if (worn == null) {
            refresh();
            return;
        }
        if (!worn.uuid().isBlank() && values.get(SkyblockValues.PROFILE_ID).isPresent()) tracker.setLabel(WORN, worn.uuid());
        var gain = watch.sample(worn);
        if (gain.coins() > 0) {
            book.add(MythTerm.termYear(clock.instant()), gain);
            recentUntil = clock.millis() + 600_000;
        }
        refresh();
        if (gain.coins() == 0) return;
        long count = worn.coins();
        triggers.fire(GAIN, Map.of("coins", gain.coins(), "crown", count,
                "session", (long) tracker.session("coins"), "term", book.coins()));
        if (gain.digit()) triggers.fire(DIGIT, Map.of("digits", (long) Long.toString(count).length(), "crown", count));
        if (gain.maxed()) {
            triggers.fire(MAXED, Map.of("maxed", book.maxed()));
            if (settings.get(MAXED_LINE)) {
                alerts.line("Crown of Avarice maxed · swap to your next crown", 4);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.LEVEL_UP);
            }
        }
    }

    private static <T extends Number> void publish(ValuePublisher<T> output, T value) {
        if (value.doubleValue() > 0) output.set(value);
        else output.clear();
    }

    private void refresh() {
        if (!active()) return;
        book.advance(MythTerm.termYear(clock.instant()));
        long earned = (long) tracker.session("coins");
        long hourly = Math.round(tracker.perHour("coins"));
        var view = new DianaCrownCard(worn == null ? 0 : worn.coins(), worn == null ? 0 : worn.magicFind().orElse(0),
                earned, hourly, book.coins(), book.total(), book.totalMaxed(), book.lastTerm(), CrownWorth.read(prices));
        publish(coins, view.coins());
        publish(session, earned);
        publish(rate, hourly);
        publish(term, view.term());
        publish(total, view.total());
        publish(maxed, book.maxed());
        publish(profit, view.worth().profit(earned));
        publish(profitRate, view.worth().profit(hourly));
        boolean participating = worn != null && earned > 0;
        publish(percent, participating ? view.percent() : 0.0);
        publish(magicFind, view.magicFind());
        publish(nextSeconds, participating ? view.seconds(DianaCrownWatch.nextDigit(view.coins())) : 0L);
        publish(maxSeconds, participating ? view.seconds(DianaCrownWatch.MAX) : 0L);
        if (participating && settings.get(HUD)) card.set(view);
        else card.clear();
        if (earned == 0 || clock.millis() >= recentUntil) recentUntil = 0;
        if (participating && recentUntil != 0) recent.set(true);
        else recent.clear();
    }
}
