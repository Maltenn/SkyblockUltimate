package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.stream.Collectors;

/** Tracks Crop Fever from chat and crop breaks. Display only. */
@RegisterFeature(id = "garden.crop_fever", islands = {"garden"})
public final class CropFever implements Feature {
    public static final Setting<Boolean> ALERT = Setting.toggle("garden.crop_fever.alert", false);
    public static final Setting<Boolean> END_ALERT = Setting.toggle("garden.crop_fever.end_alert", false);
    public static final Setting<Boolean> ALWAYS = Setting.toggle("garden.crop_fever.always", false);
    static final ValueKey<Boolean> ACTIVE = ValueKey.of("garden.fever_active", Boolean.class);
    static final ValueKey<Long> SECONDS_LEFT = ValueKey.of("garden.fever_seconds_left", Long.class);
    static final ValueKey<Long> COUNT = ValueKey.of("garden.fever_count", Long.class);
    static final ValueKey<Long> BREAKS_AVG = ValueKey.of("garden.fever_breaks_avg", Long.class);
    static final ValueKey<Long> PROFIT = ValueKey.of("garden.fever_profit", Long.class);
    static final ValueKey<String> DROPS = ValueKey.of("garden.fever_drops", String.class);
    static final ValueKey<Boolean> UNPRICED = ValueKey.of("garden.fever_unpriced", Boolean.class);
    static final ValueKey<String> CROPS = ValueKey.of("garden.fever_crops", String.class);
    static final ValueKey<Panel> PANEL = ValueKey.of("garden.fever_panel", Panel.class);

    private record Panel(long left, long duration, long count, long outside, long during, long seconds,
            Map<String, Long> tiers, Map<String, Long> missing, long unknown, long profit, long rate,
            boolean unvalued, List<FeverLedger.Share> crops) {}

    private ValuePublisher<Boolean> active;
    private ValuePublisher<Long> secondsLeft;
    private ValuePublisher<Long> count;
    private ValuePublisher<Long> breaksAvg;
    private ValuePublisher<Long> profit;
    private ValuePublisher<String> drops;
    private ValuePublisher<Boolean> unpriced;
    private ValuePublisher<String> crops;
    private ValuePublisher<Panel> panel;
    /** "This session" goes on after a warp. {@code since} moves along by the time spent elsewhere. */
    private static final class Session {
        final FeverLedger ledger = new FeverLedger();
        final Map<String, Long> missing = new LinkedHashMap<>();
        long coins;
        long since = Long.MIN_VALUE;
        long leftAt;
        String summary = "";
    }

    private static final Kept<Session> KEPT = new Kept<>(Session::new);
    private Session session;
    private Settings settings;
    private InstantSource clock;
    private Prices prices;
    private Alerts alerts;
    private Triggers triggers;
    private Values values;
    private long feverCoins;
    private long visibleUntil = Long.MIN_VALUE;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        prices = context.service(Prices.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        enter(KEPT.open(context));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            var next = KEPT.of(values);
            if (next == session) return;
            feverCoins = 0;
            visibleUntil = Long.MIN_VALUE;
            enter(next);
            refresh();
        }));
        settings.get(ALERT);
        settings.get(END_ALERT);
        settings.get(FarmingRate.PRICE_SOURCE);
        active = context.own(values.publish(ACTIVE));
        secondsLeft = context.own(values.publish(SECONDS_LEFT));
        count = context.own(values.publish(COUNT));
        breaksAvg = context.own(values.publish(BREAKS_AVG));
        profit = context.own(values.publish(PROFIT));
        drops = context.own(values.publish(DROPS));
        unpriced = context.own(values.publish(UNPRICED));
        crops = context.own(values.publish(CROPS));
        panel = context.own(values.publish(PANEL));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), FarmEventPatterns.START, this::start));
        context.own(chat.on(context.featureId(), FarmEventPatterns.END, ignored -> {
            finish(session.ledger.end(clock.millis()));
            refresh();
        }));
        context.own(chat.on(context.featureId(), FarmEventPatterns.DROP, this::drop));
        context.on(BlockBroken.class, event -> CropBlocks.crop(event.block()).ifPresent(name ->
                session.ledger.broke(CropBlocks.resolve(name, values.get(FarmingRate.CROP).orElse("")), event.atMillis())));
        context.own(values.observe(SkyblockValues.HEALTH, hp -> {
            if (hp.orElse(-1L) == 0) {
                finish(session.ledger.interrupt(clock.millis()));
                refresh();
            }
        }));
        context.own(settings.onChange(ALWAYS, ignored -> refresh()));
        context.own(() -> {
            finish(session.ledger.interrupt(clock.millis()));
            session.leftAt = clock.millis();
        });
        context.scheduler().every(20, this::refresh);
        context.own(context.service(Hud.class).add(HudWidget.builder("garden.crop_fever").hiddenByDefault()
                .name("hud.garden.crop_fever").placement(Placement.below(Id.of("garden.hud"), 5))
                .show(Show.WHEN_ACTIVE).activity(PANEL)
                .content(v -> v.get(PANEL).map(p -> card(p, v.get(HudWidget.EXPANDED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(PANEL, new Panel(32, 60, 3, 2520, 1800, 148, Map.of("Rare", 2L),
                        Map.of(), 0, 24500, 165000, false, List.of())).build()));
        refresh();
    }

    private void enter(Session next) {
        long now = clock.millis();
        next.since = next.since == Long.MIN_VALUE ? now : next.since + Math.max(0, now - next.leftAt);
        next.leftAt = now;
        session = next;
    }

    private void start(TextMatch line) {
        String crop = values.get(FarmingRate.CROP).filter(s -> !s.isBlank()).orElse(FeverLedger.UNKNOWN);
        finish(session.ledger.start(crop, line.number("seconds"), clock.millis()));
        refresh();
        if (settings.get(ALERT)) alerts.asked("minecraft:enchanted_book", crop.equals("Unknown") ? "Crop Fever" : "Crop Fever · " + crop, 2);
        triggers.fire(Id.of("garden.fever_start"), Map.of("crop", crop));
    }

    private void finish(FeverLedger.Finish result) {
        if (result == null) return;
        var fever = result.fever();
        visibleUntil = clock.millis() + 20_000;
        long value = feverCoins;
        feverCoins = 0;
        if (settings.get(END_ALERT)) alerts.sound(Alerts.Sound.PING);
        triggers.fire(Id.of("garden.fever_end"), Map.of("crop", fever.crop(), "seconds",
                (fever.end() - fever.start()) / 1000, "breaks", fever.breaksDuring(),
                "value", value, "timeout", result.timeout(), "crops", String.join(", ", result.crops())));
    }

    private OptionalDouble quote(String item) {
        var known = prices.idForName(item);
        if (known.isEmpty()) return OptionalDouble.empty();
        String id = known.get();
        String source = FarmingRate.source(settings, prices);
        var price = FarmingRate.price(prices, id, source);
        if (!source.equals("npc") && (price.isEmpty()
                || (prices.bazaarSell(id).isEmpty() && prices.bazaarBuy(id).isEmpty()))) {
            var bin = prices.usualBin(id);
            if (bin.isPresent()) return bin;
        }
        return price;
    }

    private void drop(TextMatch line) {
        long now = clock.millis();
        finish(session.ledger.expire(now));
        String item = line.group("item");
        String tier = line.group("tier");
        long amount = line.number("amount");
        var price = quote(item);
        long value = Math.round(price.orElse(0) * amount);
        if (price.isEmpty()) session.missing.merge(item, amount, Long::sum);
        session.coins += value;
        if (session.ledger.active(now)) feverCoins += value;
        session.ledger.coins(value, now);
        session.ledger.drop(tier.charAt(0) + tier.substring(1).toLowerCase(Locale.ROOT), item, amount, now);
        session.summary = session.ledger.tiers().entrySet().stream().map(e -> e.getKey() + " ×" + e.getValue())
                .collect(Collectors.joining(", "));
        refresh();
        triggers.fire(Id.of("garden.fever_drop"), Map.of("tier", tier, "item", item, "amount", amount, "value", value));
    }

    private <T> void update(ValueKey<T> key, ValuePublisher<T> publisher, T next) {
        if (java.util.Objects.equals(values.get(key).orElse(null), next)) return;
        if (next == null) publisher.clear();
        else publisher.set(next);
    }

    private void refresh() {
        long now = clock.millis();
        finish(session.ledger.expire(now));
        boolean running = session.ledger.active(now);
        long left = (session.ledger.remainingMillis(now) + 999) / 1000;
        long n = session.ledger.count();
        long outside = session.ledger.outside();
        update(ACTIVE, active, running);
        update(SECONDS_LEFT, secondsLeft, running ? left : null);
        update(COUNT, count, n);
        update(BREAKS_AVG, breaksAvg, n == 0 ? null : outside / n);
        update(PROFIT, profit, session.coins);
        update(DROPS, drops, session.summary);
        update(UNPRICED, unpriced, !session.missing.isEmpty());
        var shares = session.ledger.shares(now);
        update(CROPS, crops, shares.stream().map(CropFever::share).collect(Collectors.joining(" · ")));
        // One rare drop in the first minutes would be shown as dozens an hour.
        long rate = now - session.since < ENOUGH ? 0 : Math.round(session.coins * 3600000.0 / (now - session.since));
        update(PANEL, panel, running || now < visibleUntil || settings.get(ALWAYS)
                ? new Panel(running ? left : -1, session.ledger.duration() / 1000, n, outside, session.ledger.during(),
                        session.ledger.elapsed(now) / 1000, session.ledger.tiers(), Map.copyOf(session.missing),
                        session.ledger.unknownCount(), session.coins, rate,
                        session.coins == 0 && !session.missing.isEmpty()
                                && FarmingRate.npcOnly(settings, prices), shares) : null);
    }

    private static final long ENOUGH = 600_000;

    private static String share(FeverLedger.Share share) {
        return share.crop() + " x" + share.fevers() + (share.coins() == 0 ? "" : " " + GardenHud.compact(share.coins()));
    }

    /** One row per crop, once there is more than one. */
    private static void crops(List<Element> rows, Panel p) {
        if (p.crops.size() < 2) return;
        rows.add(Ui.hint("By crop"));
        for (var share : p.crops) {
            rows.add(Ui.row(share.crop() + " ×" + share.fevers(), share.millis() / 1000 + "s"
                    + String.format(Locale.US, " · %,d breaks", share.during())
                    + (p.unvalued ? "" : " · " + GardenHud.compact(share.coins()))));
        }
    }

    private static Element card(Panel p, boolean details) {
        List<Element> rows = new ArrayList<>();
        boolean active = p.left >= 0;
        String count = p.count + (p.count == 1 ? " fever" : " fevers");
        if (active) {
            rows.add(Ui.meter((float) p.left / Math.max(1, p.duration)));
            rows.add(Ui.row("This session", count));
        }
        if (!p.unvalued) {
            rows.add(Ui.row("Profit", GardenHud.compact(p.profit), Tone.SUCCESS));
            if (p.rate != 0) rows.add(Ui.row("Profit/h", GardenHud.compact(p.rate)));
        }
        if (p.count > 0) rows.add(Ui.row("Breaks per fever", String.format(Locale.US, "%,d", p.outside / p.count)));
        rows.add(Ui.row("Breaks", String.format(Locale.US, "%,d in fever · %,d outside", p.during, p.outside)));
        rows.add(Ui.row("Fever time", Sprays.time(p.seconds)));
        p.tiers.forEach((tier, total) -> rows.add(Ui.row(RareCropCard.tier(tier), total + (p.count == 0 ? "" :
                String.format(Locale.ROOT, " · %.2f per fever", (double) total / p.count)))));
        if (p.unknown > 0) rows.add(Ui.hint(p.unknown + (p.unknown == 1 ? " drop" : " drops") + " from a fever we did not see start"));
        p.missing.forEach((item, amount) -> rows.add(Ui.row(item + " ×" + amount, "No price", Tone.WARNING)));
        if (details) crops(rows, p);
        return Ui.card(Ui.header("Crop Fever", active ? Ui.value(p.left + "s left") : Ui.value(count)), rows);
    }
}
