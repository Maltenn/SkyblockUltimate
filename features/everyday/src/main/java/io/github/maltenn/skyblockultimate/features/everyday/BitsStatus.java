package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.HelpOffers;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.CookieBuff;
import io.github.maltenn.skyblockultimate.api.skyblock.InFight;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Profiles;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Symbols;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;

@RegisterFeature(id = "everyday.bits")
public final class BitsStatus implements Feature {
    public static final Setting<Boolean> GAIN_LINE = Setting.toggle("everyday.bits.gain_line", true);
    public static final Setting<Long> GAIN_MIN = Setting.wholeNumber("everyday.bits.gain_min", 100, 0, 5000).onlyIf(GAIN_LINE);
    public static final ValueKey<Long> LAST_GAIN = ValueKey.of("bits.last_gain", Long.class);
    public static final ValueKey<Long> EARNED_SESSION = ValueKey.of("bits.earned_session", Long.class);
    public static final Setting<Long> WARN = Setting.wholeNumber("everyday.bits.warn_at", 500, 0, 20_000);
    public static final Setting<Boolean> EMPTY_ALERT = Setting.toggle("everyday.bits.empty_alert", true);
    public static final Setting<Boolean> DRAIN_ALERT = Setting.toggle("everyday.bits.drain_alert", true);
    public static final Setting<Boolean> NO_COOKIE_ALERT = Setting.toggle("everyday.bits.no_cookie_alert", true);
    public static final Setting<Boolean> COOKIE_ENDING = Setting.toggle("everyday.bits.cookie_ending", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle("everyday.bits.cookie_tooltip", true);
    public static final Setting<Boolean> SHOP_VALUE = Setting.toggle("everyday.bits.shop_value", true);
    public static final ValueKey<Long> AVAILABLE = ValueKey.of("bits.available", Long.class);
    public static final ValueKey<Boolean> EXACT = ValueKey.of("bits.available_exact", Boolean.class);
    public static final ValueKey<Double> RATE = ValueKey.of("bits.per_hour", Double.class);
    public static final ValueKey<Double> HOURS = ValueKey.of("bits.hours_left", Double.class);
    public static final ValueKey<Long> PER_COOKIE = ValueKey.of("bits.per_cookie", Long.class);
    public static final ValueKey<String> RANK = ValueKey.of("bits.fame_rank", String.class);
    public static final ValueKey<Boolean> EARNING = ValueKey.of("bits.earning", Boolean.class);
    private static final ValueKey<Long> COOKIE = CookieBuff.SECONDS;
    private static final ValueKey<Boolean> WAITING = ValueKey.of("bits.waiting", Boolean.class);
    private static final ValueKey<Long> LIMIT = ValueKey.of("bits.warn_at", Long.class);

    private static final class Pending {
        long amount;
    }

    private static final Kept<Pending> PENDING = new Kept<>(Pending::new);
    private Pending pending;
    private Values readings;
    private ValuePublisher<Long> lastGain;
    private ValuePublisher<Long> earnedSession;
    private final Map<String, BitsPool> profiles = new HashMap<>();
    private BitsPool pool = new BitsPool();
    private BitsRate rate = new BitsRate();
    private Long purse;
    private InstantSource clock;
    private Tracker tracker;
    private Settings settings;
    private Alerts alerts;
    private HelpOffers.Handle help;
    private Triggers triggers;
    private Prices prices;
    private SkyblockState sky;
    private ValuePublisher<Long> available;
    private ValuePublisher<Boolean> exact;
    private ValuePublisher<Double> speed;
    private ValuePublisher<Double> hours;
    private ValuePublisher<Long> perCookie;
    private ValuePublisher<String> rank;
    private ValuePublisher<Boolean> earning;
    private ValuePublisher<Boolean> waiting;

    @Override
    public void activate(FeatureContext context) {
        CookieBuff.READING.join(context);
        Values values = context.service(Values.class);
        readings = values;
        pending = PENDING.open(context);
        lastGain = context.own(values.publish(LAST_GAIN));
        earnedSession = context.own(values.publish(EARNED_SESSION));
        tracker = context.service(Trackers.class).tracker(context.featureId());
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        context.own(settings.onChange(GAIN_LINE, enabled -> {
            if (!enabled) pending.amount = 0;
        }));
        alerts = context.service(Alerts.class);
        help = context.own(context.service(HelpOffers.class).open(context.featureId()));
        triggers = context.service(Triggers.class);
        prices = context.service(Prices.class);
        sky = context.service(SkyblockState.class);
        available = context.own(values.publish(AVAILABLE));
        exact = context.own(values.publish(EXACT));
        speed = context.own(values.publish(RATE));
        hours = context.own(values.publish(HOURS));
        perCookie = context.own(values.publish(PER_COOKIE));
        rank = context.own(values.publish(RANK));
        earning = context.own(values.publish(EARNING));
        waiting = context.own(values.publish(WAITING));
        var limit = context.own(values.publish(LIMIT));
        limit.set(settings.get(WARN));
        context.own(settings.onChange(WARN, n -> {
            limit.set(n);
            refresh();
        }));

        values.get(SkyblockValues.PROFILE).ifPresent(name -> profiles.put(Profiles.nameKey(values, name), pool));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.on(ProfileChanged.class, change -> {
            String networkKey = Profiles.nameKey(values, change.current());
            if (change.previous().isEmpty()) {
                // The first name on this connection. The balance read so far is already its own.
                profiles.put(networkKey, pool);
            } else {
                pool = profiles.computeIfAbsent(networkKey, key -> new BitsPool());
                pool.detach();
                reset();
            }
        });
        // A late network signal can change the fallback before the ID arrives.
        context.own(values.observe(SkyblockValues.ALPHA, network -> {
            if (network.orElse(false) && values.get(SkyblockValues.PROFILE_ID).isEmpty()) {
                Profiles.key(values).ifPresent(key -> {
                    pool = profiles.computeIfAbsent(key, ignored -> new BitsPool());
                    pool.detach();
                    reset();
                });
            }
        }));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(this::identify)));
        purse = values.get(SkyblockValues.BITS).orElse(null);
        context.own(values.observe(SkyblockValues.BITS, bits -> sidebar(bits.orElse(null))));
        context.own(values.observe(COOKIE, seconds -> seconds.ifPresent(this::buff)));
        values.get(COOKIE).ifPresent(this::buff);
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::menu));
        sky.menu().ifPresent(this::menu);

        ChatPatterns chat = context.service(ChatPatterns.class);
        Id owner = context.featureId();
        context.own(chat.on(owner, BitsPatterns.COOKIE, m -> {
            pool.until = Math.max(clock.millis(), pool.until) + 4 * 86_400_000L;
            gain(pool.perCookie, "cookie");
        }));
        context.own(chat.on(owner, BitsPatterns.BONUS, m -> gain(m.number("amount"), "fame_rank")));
        context.own(chat.on(owner, BitsPatterns.UP, m -> {
            pool.rank(m.group("rank"));
            publish();
        }));
        context.own(context.service(Tooltips.class).add(owner, this::tooltip));
        context.own(context.service(Tooltips.class).add(owner, item -> settings.get(SHOP_VALUE)
                ? BitsShop.coinsPerBit(item, prices, SaleFees.of(values)) : List.of()));
        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.bits").hiddenByDefault()
                .name("Bits and Booster Cookie").placement(Placement.below(Id.of("everyday.coin_tracker"), 4))
                .rows(2) // the Bits on hand are on the sidebar already, so they wait for the details key
                .content(BitsStatus::content).preview(COOKIE, 3L * 86_400 + 4 * 3_600)
                .preview(SkyblockValues.BITS, 12_500L).preview(AVAILABLE, 4800L).preview(EXACT, false)
                .preview(HOURS, 12.0).preview(WAITING, false).preview(LIMIT, 500L).build()));
        context.scheduler().every(20, this::refresh);
        publish();
    }

    private void identify(String id) {
        // An ID can also change without a name event. Never attach the old profile to a new file.
        BitsPool known = profiles.get(id);
        boolean switched = known == null ? pool.attached() : known != pool;
        if (known != null) pool = known;
        else {
            if (switched) pool = new BitsPool();
            profiles.put(id, pool);
        }
        pending = PENDING.of(readings);
        pool.attach(tracker);
        // After a warp the sidebar comes before the ID: keep its balance, or the next gain is lost.
        if (switched) reset();
        else publish();
    }

    private void reset() {
        purse = null;
        lastGain.clear();
        rate = new BitsRate();
        publish();
    }

    private void buff(long seconds) {
        pool.until = clock.millis() + seconds * 1000;
        publish();
    }

    private void menu(Menu menu) {
        var reading = BitsPatterns.read(menu);
        if (reading == null) return;
        long before = pool.available;
        if (reading.rank() != null) pool.rank(reading.rank());
        if (reading.seconds() != null) pool.until = clock.millis() + reading.seconds() * 1000;
        if (reading.purse() != null && purse != null) purse = reading.purse();
        if (reading.available() != null) pool.read(reading.available(), clock.millis());
        if (before < 0) {
            // The first number of a profile is what already was, not news.
            pool.low = pool.available <= settings.get(WARN);
            pool.empty = pool.available == 0;
        }
        // The table of ranks is a fallback: the menu's own number has the profile's bonuses in it.
        if (reading.perCookie() != null && reading.perCookie() > 0) pool.perCookie = reading.perCookie();
        publish();
        if (before >= 0 && pool.available > before) gained(pool.available - before, "menu");
    }

    private void sidebar(Long current) {
        Long previous = purse;
        purse = current;
        long now = clock.millis();
        if (previous == null || current == null || (pool.until >= 0 && pool.until <= now)) return;
        long diff = current - previous;
        if (diff <= 0 || diff > 5000) return;
        lastGain.set(diff);
        long before = pool.available;
        if (pool.until > now) {
            pool.earn(diff);
            rate.add(now, diff);
            publish();
        }
        triggers.fire(Id.of("bits.gained"), pool.available < 0
                ? Map.of("amount", diff) : Map.of("amount", diff, "available", pool.available));
        if (!settings.get(GAIN_LINE)) return;
        if (before > 0 && pool.available == 0 && settings.get(EMPTY_ALERT)) {
            pending.amount = 0;
            return;
        }
        pending.amount += diff;
        if (pending.amount < settings.get(GAIN_MIN)) return;
        String left = pool.available < 0 ? "" : " · " + (pool.exact ? "" : "~")
                + Format.shortNumber(pool.available) + " left to earn";
        alerts.line("+" + pending.amount + " Bits" + left, 3);
        pending.amount = 0;
    }

    private void gain(long amount, String source) {
        pool.gain(amount, source.equals("cookie"));
        publish();
        gained(amount, source);
    }

    private void gained(long amount, String source) {
        triggers.fire(Id.of("bits.pool_gained"), Map.of("amount", amount, "source", source));
    }

    private void publish() {
        pool.save();
        if (pool.available < 0) available.clear();
        else available.set(pool.available);
        exact.set(pool.exact);
        perCookie.set(pool.perCookie);
        if (pool.rank.isEmpty()) rank.clear();
        else rank.set(pool.rank);
        refresh();
    }

    private void refresh() {
        long now = clock.millis();
        long earned = (long) tracker.session("earned");
        if (earned > 0) earnedSession.set(earned);
        else earnedSession.clear();
        boolean off = pool.until >= 0 && pool.until <= now;
        earning.set(pool.until > now && pool.available > 0);
        waiting.set(off && pool.available > 0);
        double measured = rate.perHour(now);
        if (measured > 0) speed.set(measured);
        else speed.clear();
        double left = measured > 0 && pool.available >= 0 ? pool.available / measured : -1;
        if (left >= 0) hours.set(left);
        else hours.clear();
        if (settings.get(COOKIE_ENDING) && !InFight.now(readings) && pool.tellEnding(now)) ending(pool.until - now);
        if (pool.available >= 0) warn(left, (pool.until - now) / 3_600_000.0, off);
    }

    private void ending(long millis) {
        long minutes = Math.max(1, millis / 60_000);
        String left = minutes >= 60 ? minutes / 60 + "h" : minutes + "m";
        // Nobody buys one on Ironman, so there is no price to name.
        var price = prices.valuation() == Valuation.NPC ? OptionalDouble.empty() : prices.bazaarBuy("BOOSTER_COOKIE");
        String next = price.isEmpty() ? "" : " · a new one costs " + Format.shortNumber(price.getAsDouble())
                + (pool.rank.isEmpty() ? "" : " for " + Format.shortNumber(pool.perCookie) + " Bits");
        alerts.notice("BOOSTER_COOKIE|minecraft:cookie", "Booster Cookie ends in " + left + next, 5);
        triggers.fire(Id.of("bits.cookie_ending"), Map.of("minutes_left", minutes));
    }

    private void warn(double left, double cookieHours, boolean off) {
        long count = pool.available;
        long threshold = settings.get(WARN);
        // Features restart on every world change: a pool read back from storage is not news.
        if (pool.restored) {
            pool.restored = false;
            pool.low = count <= threshold;
            pool.empty = count == 0;
            pool.waiting = off && count > 0;
        }
        if (count > threshold * 1.5) pool.low = false;
        if (count > 0) pool.empty = false;
        String title = null;
        if (count == 0 && !pool.empty) {
            pool.empty = true;
            triggers.fire(Id.of("bits.empty"), Map.of("exact", pool.exact));
            if (settings.get(EMPTY_ALERT)) title = "No Bits left to earn";
        }
        if (count > 0 && count <= threshold && !pool.low) {
            pool.low = true;
            triggers.fire(Id.of("bits.low"), Map.of("available", count, "hours_left", left));
            title = count + " Bits left to earn";
        }
        if (count > 0 && left >= 0 && cookieHours - left > 24 && !pool.drained) {
            pool.drained = true;
            if (pool.tellDrain(clock.millis())) {
                triggers.fire(Id.of("bits.drain_before_cookie"), Map.of("hours_left", left, "cookie_hours", cookieHours));
                if (settings.get(DRAIN_ALERT) && title == null) title = "Bits run out before Cookie Buff";
            }
        }
        if (count > 0 && off && !pool.waiting) {
            pool.waiting = true;
            triggers.fire(Id.of("bits.waiting_no_cookie"), Map.of("available", count));
            if (settings.get(NO_COOKIE_ALERT)) title = "Bits waiting for Cookie Buff";
        }
        if (title != null) {
            alerts.notice("minecraft:diamond", title, 2);
            alerts.sound(Alerts.Sound.BELL);
            // The Bazaar opens from anywhere only with the buff, so without it there is nothing to offer.
            if (!off && count == 0) {
                help.set(new HelpOffers.Bazaar("Booster Cookie"), title, 300_000);
            }
        }
        if (off || count > 0) help.clear();
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (!item.id().equals("BOOSTER_COOKIE") || !settings.get(TOOLTIP)) return List.of();
        long count = BitsPatterns.count(item);
        long amount = count * pool.perCookie;
        String change = pool.available < 0 ? "" : String.format(Locale.US, " (%,d to %,d left to earn)",
                pool.available, pool.available + amount);
        return List.of(new TooltipLine(String.format(Locale.US, "+%,d Bits Available%s, %d more days of Cookie Buff",
                amount, change, count * 4), TooltipLine.AQUA));
    }

    static Element content(ValueReader values) {
        var bits = values.get(SkyblockValues.BITS);
        var cookie = values.get(COOKIE);
        Element left = left(values);
        if (bits.isEmpty() && cookie.isEmpty() && left == Element.EMPTY) return Element.EMPTY;
        Element buff = cookie.map(s -> s <= 0 ? Ui.itemRow("BOOSTER_COOKIE|minecraft:cookie", "Booster Cookie", "Off", Tone.WARNING)
                : Ui.itemRow("BOOSTER_COOKIE|minecraft:cookie", "Booster Cookie", IslandBeacon.duration(s) + " left", Tone.NEUTRAL)).orElse(Element.EMPTY);
        return Ui.card(Element.EMPTY, List.of(buff, left,
                Ui.symbolRow("Bits", bits.map(Format::shortNumber).orElse("Not read yet"), Tone.NEUTRAL)));
    }

    /** What the Cookies eaten so far still give, or nothing before a menu named it. */
    static Element left(ValueReader values) {
        long count = values.get(AVAILABLE).orElse(-1L);
        if (count < 0) return Element.EMPTY;
        if (count == 0) return Ui.itemRow(Symbols.of("Bits").orElseThrow(), "Bits left to earn", "0", Tone.NEUTRAL);
        boolean off = values.get(WAITING).orElse(false);
        String number = (values.get(EXACT).orElse(false) ? "" : "~") + Format.shortNumber(count);
        String suffix = off ? " · no Cookie active" : values.get(HOURS)
                .map(h -> " · " + (h < 1 ? "<1" : Math.round(h)) + "h of play").orElse("");
        Tone tone = off || count <= values.get(LIMIT).orElse(500L) ? Tone.WARNING : Tone.NEUTRAL;
        return Ui.itemRow(Symbols.of("Bits").orElseThrow(), "Bits left to earn", number + suffix, tone);
    }
}
