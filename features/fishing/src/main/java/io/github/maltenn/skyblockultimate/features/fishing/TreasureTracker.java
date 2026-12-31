package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@RegisterFeature(id = "fishing.treasure")
public final class TreasureTracker implements Feature {
    private static final String PREFIX = "fishing.treasure.";
    private static final String UNPRICED = "npc_unpriced";
    /** What the player's pause holds. Streaks, casts and dyes are state and go on. */
    private static final Set<String> GAINS = Set.of("good", "great", "outstanding", "value", "unpriced");
    private static final String DYE_ID = "DYE_TREASURE";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<String> SHOW = Setting.choice(PREFIX + "show", "session", "session", "profile").onlyIf(HUD);
    public static final Setting<Boolean> ALERT_OUTSTANDING = Setting.toggle(PREFIX + "alert_outstanding", true);
    public static final Setting<Boolean> ALERT_DYE = Setting.toggle(PREFIX + "alert_dye", true);
    public static final Setting<Long> STREAK_ALERT = Setting.wholeNumber(PREFIX + "streak_alert", 0, 0, 50);
    public static final Setting<Long> DRY_ALERT = Setting.wholeNumber(PREFIX + "dry_alert", 0, 0, 100000);
    public static final Setting<Boolean> SHOW_VALUE = Setting.toggle(PREFIX + "value", true).onlyIf(HUD);

    public static final ValueKey<Long> SESSION = ValueKey.of("fishing.treasure_session", Long.class);
    public static final ValueKey<Long> GOOD = ValueKey.of("fishing.treasure_good", Long.class);
    public static final ValueKey<Long> GREAT = ValueKey.of("fishing.treasure_great", Long.class);
    public static final ValueKey<Long> OUTSTANDING = ValueKey.of("fishing.treasure_outstanding", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("fishing.treasure_total", Long.class);
    public static final ValueKey<Long> PER_HOUR = ValueKey.of("fishing.treasure_per_hour", Long.class);
    public static final ValueKey<Long> VALUE = ValueKey.of("fishing.treasure_value", Long.class);
    public static final ValueKey<Long> STREAK = ValueKey.of("fishing.treasure_streak", Long.class);
    public static final ValueKey<Long> BEST_STREAK = ValueKey.of("fishing.treasure_best_streak", Long.class);
    public static final ValueKey<Long> DRY = ValueKey.of("fishing.treasure_dry", Long.class);
    public static final ValueKey<Long> DRY_GREAT = ValueKey.of("fishing.treasure_dry_great", Long.class);
    public static final ValueKey<Long> DRY_OUTSTANDING = ValueKey.of("fishing.treasure_dry_outstanding", Long.class);
    public static final ValueKey<Long> DYES = ValueKey.of("fishing.treasure_dyes", Long.class);
    public static final ValueKey<Long> DRY_DYE = ValueKey.of("fishing.treasure_dry_dye", Long.class);
    public static final ValueKey<Double> DYE_PERCENT = ValueKey.of("fishing.treasure_dye_percent", Double.class);
    public static final ValueKey<Double> SHARE = ValueKey.of("fishing.treasure_share", Double.class);
    public static final ValueKey<String> LAST = ValueKey.of("fishing.treasure_last", String.class);

    private record Card(String share, String grades, String value, String streak, String dry,
                        boolean warning, String dye, String odds) {}
    private static final ValueKey<Card> CARD = ValueKey.of("fishing.treasure_card", Card.class);

    private Values values;
    private Settings settings;
    private Prices prices;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private Tracker tracker;
    private TreasureLog log;
    private HelmetDrops helmet;
    /** Dye lines the helmet has not answered yet. */
    private int undecided;
    private static final Setting<Boolean> ENABLED = Setting.toggle("fishing.treasure.enabled", true);
    /** The streaks and last catch outlive the restart that every island change brings. */
    private static final AcrossWarps<TreasureLog.Run> RUN = new AcrossWarps<>(TreasureLog.Run::new);
    private TreasureLog.Run run;
    private boolean cast;
    private long dryBefore = -1;
    private long previousReels, previousCatches;
    private ValuePublisher<Long> session, good, great, outstanding, total, rate, value, streak, best;
    private ValuePublisher<Long> dry, dryGreat, dryOutstanding, dyes, dryDye;
    private ValuePublisher<Double> share, dyePercent;
    private ValuePublisher<String> last;
    private ValuePublisher<Card> card;

    @Override
    public void activate(FeatureContext context) {
        FishingActivity.READING.join(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(Id.of("fishing_treasure"));
        log = new TreasureLog(new TreasureLog.Store() {
            public void add(String key, long amount) {
                if (GAINS.contains(key)) tracker.count(key, amount);
                else tracker.add(key, amount);
            }
            public long total(String key) { return Math.round(tracker.total(key)); }
            public String read(String key) { return tracker.label(key).orElse("0"); }
            public void write(String key, String text) { tracker.setLabel(key, text); }
        }, run = RUN.of(values));
        context.own(() -> {
            if (!settings.get(ENABLED)) RUN.forget(values);
        });
        session = context.own(values.publish(SESSION));
        good = context.own(values.publish(GOOD));
        great = context.own(values.publish(GREAT));
        outstanding = context.own(values.publish(OUTSTANDING));
        total = context.own(values.publish(TOTAL));
        rate = context.own(values.publish(PER_HOUR));
        value = context.own(values.publish(VALUE));
        streak = context.own(values.publish(STREAK));
        best = context.own(values.publish(BEST_STREAK));
        dry = context.own(values.publish(DRY));
        dryGreat = context.own(values.publish(DRY_GREAT));
        dryOutstanding = context.own(values.publish(DRY_OUTSTANDING));
        dyes = context.own(values.publish(DYES));
        dryDye = context.own(values.publish(DRY_DYE));
        share = context.own(values.publish(SHARE));
        dyePercent = context.own(values.publish(DYE_PERCENT));
        last = context.own(values.publish(LAST));
        card = context.own(values.publish(CARD));

        settings.get(ALERT_OUTSTANDING);
        settings.get(ALERT_DYE);
        settings.get(STREAK_ALERT);
        context.own(settings.onChange(HUD, ignored -> refresh()));
        context.own(settings.onChange(SHOW, ignored -> refresh()));
        context.own(settings.onChange(SHOW_VALUE, ignored -> refresh()));
        context.own(settings.onChange(DRY_ALERT, ignored -> refresh()));
        context.own(values.observe(FishingTracker.ACTIVE, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            cast = false;
            dryBefore = -1;
            id.ifPresent(profile -> run = RUN.of(values, profile));
            log.resume(run);
            publish();
        }));
        cast = values.get(SkyblockValues.BOBBER_TENTHS).isPresent();
        context.own(values.observe(SkyblockValues.BOBBER_TENTHS, next -> {
            boolean reel = cast && next.isEmpty();
            cast = next.isPresent();
            if (reel) {
                checkReset();
                log.reel(clock.instant());
                publish();
            }
        }));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), TreasurePatterns.TREASURE, this::caught));
        context.own(chat.on(context.featureId(), TreasurePatterns.DYE, match -> {
            if (!"Treasure Dye".equals(match.group("dye"))) return;
            Instant at = clock.instant();
            undecided++;
            helmet.offer("Treasure Dye", settled -> {
                undecided--;
                long count = settled.outcome().count(1);
                if (count > 0) dye(TreasureLog.Source.CHAT, at, count);
            });
        }));
        context.on(ItemGained.class, gain -> {
            // While the helmet decides, its answer counts the dye.
            if (undecided == 0 && gain.count() > 0 && DYE_ID.equals(gain.id())) {
                dye(TreasureLog.Source.ITEM, clock.instant(), 1);
            }
        });
        context.scheduler().every(20, () -> {
            if (previousReels != 0 || previousCatches != 0) refresh();
        });
        publish();
        context.own(context.service(Hud.class).add(widget()));
        undecided = 0;
        helmet = HelmetDrops.open(context);
    }

    private void caught(TextMatch match) {
        long count = match.group("count") != null ? match.number("count")
                : match.group("suffix") != null ? match.number("suffix") : 1;
        if (count <= 0 || count > Integer.MAX_VALUE) return;
        String item = match.group("item").strip();
        boolean coins = item.equalsIgnoreCase("Coins");
        long amount = coins ? count : prices.idForName(item)
                .map(key -> Math.round(count * FishingProfit.price(prices, key))).orElse(0L);
        TreasureGrade grade = TreasureGrade.of(match.group("grade"));
        checkReset();
        if (!coins && FishingProfit.unknown(prices, amount)) tracker.count(UNPRICED, 1);
        long before = log.streak();
        var result = log.treasure(grade, amount, clock.instant());
        String quantity = coins ? String.format(Locale.US, "%,d ", count) : count == 1 ? "" : count + "x ";
        run.last = grade + " · " + quantity + item;
        publish();
        triggers.fire(Id.of("fishing.treasure_catch"), Map.of("grade", grade.name(), "item", item,
                "count", count, "value", amount, "streak", result.streak(), "dry_before", result.dryBefore()));
        if (result.streak() > 0 && result.streak() == settings.get(STREAK_ALERT) && result.streak() > before) {
            triggers.fire(Id.of("fishing.treasure_streak"), Map.of("streak", result.streak(), "best", log.bestProfile()));
            alerts.asked("minecraft:chest", "Treasure streak · " + result.streak(), 3);
            alerts.sound(Alerts.Sound.LEVEL_UP);
        }
        if (grade == TreasureGrade.OUTSTANDING && settings.get(ALERT_OUTSTANDING)) alert("Outstanding catch!");
    }

    private void dye(TreasureLog.Source source, Instant at, long count) {
        checkReset();
        log.dye(at, source, count).ifPresent(drop -> {
            long amount = count * Math.round(prices.valuation() == Valuation.NPC ? prices.worthOf(DYE_ID).orElse(0)
                    : prices.usualBin(DYE_ID).orElseGet(() -> prices.averageBin(DYE_ID, 1).orElse(0)));
            if (FishingProfit.unknown(prices, amount)) tracker.count(UNPRICED, 1);
            log.credit(amount);
            publish();
            triggers.fire(Id.of("fishing.treasure_dye"), Map.of("treasures", drop.treasuresSince(),
                    "reels", drop.reelsSince(), "value", amount, "source", source.name().toLowerCase(Locale.ROOT)));
            if (settings.get(ALERT_DYE)) alert("Treasure Dye");
        });
    }

    private void alert(String text) {
        alerts.notice("minecraft:chest", text, 3);
        alerts.sound(Alerts.Sound.LEVEL_UP);
    }

    private long amount(String key, boolean profile) {
        return Math.round(profile ? tracker.total(key) : tracker.session(key));
    }

    // Manual session resets have no event. Check before processing the next reward too.
    private void checkReset() {
        if (previousReels > tracker.session("reels") || previousCatches >
                tracker.session("good") + tracker.session("great") + tracker.session("outstanding")) {
            log.reset();
            previousReels = previousCatches = 0;
        }
    }

    private void refresh() {
        checkReset();
        log.expire(clock.instant());
        publish();
    }

    private void publish() {
        previousReels = amount("reels", false);
        long g = amount("good", false), gr = amount("great", false), o = amount("outstanding", false);
        previousCatches = g + gr + o;
        session.set(previousCatches);
        good.set(g);
        great.set(gr);
        outstanding.set(o);
        total.set(amount("good", true) + amount("great", true) + amount("outstanding", true));
        rate.set(Math.round(tracker.perHour("good") + tracker.perHour("great") + tracker.perHour("outstanding")));
        value.set(amount("value", false));
        if (run.last == null) last.clear();
        else last.set(run.last);
        streak.set(log.streak());
        best.set(log.bestProfile());
        dry.set(log.dryAny());
        dryGreat.set(log.dryGreat());
        dryOutstanding.set(log.dryOutstanding());
        dyes.set(amount("dye", true));
        dryDye.set(log.dryDye());
        var since = log.sinceDye();
        dyePercent.set(Math.round(since.percent() * 100) / 100.0);
        if (previousReels < 20) share.clear();
        else share.set(100.0 * tracker.session("matched") / previousReels);
        long threshold = settings.get(DRY_ALERT);
        // Only a reel that just crossed it counts, not a dry count read after a warp or restart.
        boolean crossed = log.dryAny() == dryBefore + 1;
        dryBefore = log.dryAny();
        if (crossed && threshold > 0 && dryBefore == threshold) {
            triggers.fire(Id.of("fishing.treasure_dry"), Map.of("reels", threshold, "grade", "any"));
        }
        if (!settings.get(HUD) || !values.get(FishingTracker.ACTIVE).orElse(false)) {
            card.clear();
            return;
        }
        boolean profile = settings.get(SHOW).equals("profile");
        long reels = amount("reels", profile);
        String percent = reels < 20 ? "" : String.format(Locale.ROOT, "%.1f",
                100.0 * amount("matched", profile) / reels).replace(".0", "") + "% of reels";
        long hourly = Math.round(tracker.perHour("value"));
        String money = settings.get(SHOW_VALUE) ? FishingProfit.amount(amount("value", profile),
                amount(UNPRICED, profile) > 0)
                + Ui.perHour(hourly, FishingProfit.compact(hourly)) : null;
        card.set(new Card(percent, amount("good", profile) + " good · " + amount("great", profile)
                + " great · " + amount("outstanding", profile) + " outstanding", money,
                log.streak() + " in a row · best " + (profile ? log.bestProfile() : log.bestSession()),
                log.dryAny() + " · great " + log.dryGreat() + " · outstanding " + log.dryOutstanding(),
                threshold > 0 && log.dryAny() >= threshold, (amount("dye", profile) > 0 ? amount("dye", profile) + " found · " + log.dryDye() + " reels since"
                : "None in " + log.dryDye() + " reels"),
                since.count() == 0 ? null : odds(since.percent(), log.dyeOneIn())));
    }

    /** Every catch has the same small chance, so this never counts down to a dye. */
    static String odds(double percent, long oneIn) {
        return (percent < .1 ? "under 0.1" : "about " + String.format(Locale.ROOT, "%.1f", percent))
                + "% by now · 1 in " + FishingProfit.compact(oneIn);
    }

    static HudWidget widget() {
        return HudWidget.builder("fishing.treasure").hiddenByDefault().name("hud.fishing.treasure")
                .placement(new Placement(new Placement.Target.Widget(Id.of("fishing.areas")),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, 0, 4, 1f))
                .activity(FishingTracker.ACTIVE, SESSION)
                .happening(reader -> reader.get(CARD).isPresent())
                .content(TreasureTracker::content)
                .preview(FishingTracker.ACTIVE, true)
                .preview(CARD, new Card("12% of reels", "8 good · 3 great · 1 outstanding", "420k · 950k/h",
                        "2 in a row · best 4", "0 · great 8 · outstanding 43", false,
                        "None in 100 reels", "under 0.1% by now · 1 in 9.1k"))
                .build();
    }

    static Element content(ValueReader reader) {
        Card view = reader.get(CARD).orElse(null);
        if (view == null) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("Catches", view.grades()));
        if (view.value() != null) rows.add(Ui.row("Profit", view.value()));
        rows.add(Ui.row("Streak", view.streak()));
        rows.add(Ui.row("Reels since last", view.dry(), view.warning() ? Tone.WARNING : Tone.NEUTRAL));
        rows.add(Ui.row("Dye", view.dye()));
        if (view.odds() != null) rows.add(Ui.row("Dye chance", view.odds()));
        return Ui.card(view.share().isEmpty() ? Ui.header("Treasure") : Ui.header("Treasure", Ui.value(view.share())), rows);
    }
}
