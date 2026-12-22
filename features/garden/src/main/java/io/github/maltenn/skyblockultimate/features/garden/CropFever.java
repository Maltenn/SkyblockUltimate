package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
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
    static final Setting<Boolean> ALERT = Setting.toggle("garden.crop_fever.alert", true);
    static final Setting<Boolean> END_ALERT = Setting.toggle("garden.crop_fever.end_alert", false);
    static final Setting<Boolean> ALWAYS = Setting.toggle("garden.crop_fever.always", false);
    static final ValueKey<Boolean> ACTIVE = ValueKey.of("garden.fever_active", Boolean.class);
    static final ValueKey<Long> SECONDS_LEFT = ValueKey.of("garden.fever_seconds_left", Long.class);
    static final ValueKey<Long> COUNT = ValueKey.of("garden.fever_count", Long.class);
    static final ValueKey<Long> BREAKS_AVG = ValueKey.of("garden.fever_breaks_avg", Long.class);
    static final ValueKey<Long> PROFIT = ValueKey.of("garden.fever_profit", Long.class);
    static final ValueKey<String> DROPS = ValueKey.of("garden.fever_drops", String.class);
    static final ValueKey<Boolean> UNPRICED = ValueKey.of("garden.fever_unpriced", Boolean.class);
    static final ValueKey<Panel> PANEL = ValueKey.of("garden.fever_panel", Panel.class);

    private record Panel(long left, long duration, long count, long outside, long during, long seconds,
            Map<String, Long> tiers, Map<String, Long> missing, long unknown, long profit, long rate) {}

    private ValuePublisher<Boolean> active;
    private ValuePublisher<Long> secondsLeft;
    private ValuePublisher<Long> count;
    private ValuePublisher<Long> breaksAvg;
    private ValuePublisher<Long> profit;
    private ValuePublisher<String> drops;
    private ValuePublisher<Boolean> unpriced;
    private ValuePublisher<Panel> panel;
    private final FeverLedger ledger = new FeverLedger();
    private final Map<String, Long> missing = new LinkedHashMap<>();
    private Settings settings;
    private InstantSource clock;
    private Prices prices;
    private Alerts alerts;
    private Triggers triggers;
    private Values values;
    private long coins;
    private long feverCoins;
    private long visibleUntil = Long.MIN_VALUE;
    private long since;
    private String summary = "";

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        prices = context.service(Prices.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        values = context.service(Values.class);
        since = clock.millis();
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
        panel = context.own(values.publish(PANEL));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), FarmEventPatterns.START, this::start));
        context.own(chat.on(context.featureId(), FarmEventPatterns.END, ignored -> {
            finish(ledger.end(clock.millis()));
            refresh();
        }));
        context.own(chat.on(context.featureId(), FarmEventPatterns.DROP, this::drop));
        context.on(BlockBroken.class, event -> CropBlocks.crop(event.block()).ifPresent(name ->
                ledger.broke(CropBlocks.resolve(name, values.get(FarmingRate.CROP).orElse("")), event.atMillis())));
        context.own(values.observe(SkyblockValues.HEALTH, hp -> {
            if (hp.orElse(-1L) == 0) {
                finish(ledger.interrupt(clock.millis()));
                refresh();
            }
        }));
        context.own(settings.onChange(ALWAYS, ignored -> refresh()));
        context.own(() -> finish(ledger.interrupt(clock.millis())));
        context.scheduler().every(20, this::refresh);
        context.own(context.service(Hud.class).add(HudWidget.builder("garden.crop_fever")
                .name("hud.garden.crop_fever").placement(Placement.below(Id.of("garden.hud"), 5))
                .show(Show.WHEN_ACTIVE).activity(PANEL)
                .content(v -> v.get(PANEL).map(CropFever::card).orElse(Element.EMPTY))
                .preview(PANEL, new Panel(32, 60, 3, 2520, 1800, 148, Map.of("Rare", 2L),
                        Map.of(), 0, 24500, 165000)).build()));
        refresh();
    }

    private void start(TextMatch line) {
        String crop = values.get(FarmingRate.CROP).filter(s -> !s.isBlank()).orElse(FeverLedger.UNKNOWN);
        finish(ledger.start(crop, line.number("seconds"), clock.millis()));
        refresh();
        if (settings.get(ALERT)) alerts.notice("minecraft:glistering_melon_slice", "Crop Fever - " + crop, 2);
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
                "value", value, "timeout", result.timeout()));
    }

    private OptionalDouble quote(String item) {
        var known = prices.idForName(item);
        if (known.isEmpty()) return OptionalDouble.empty();
        String id = known.get();
        String source = settings.get(FarmingRate.PRICE_SOURCE);
        var price = FarmingRate.price(prices, id, source);
        if (!source.equals("npc") && (price.isEmpty()
                || (prices.bazaarSell(id).isEmpty() && prices.bazaarBuy(id).isEmpty()))) {
            var bin = prices.lowestBin(id);
            if (bin.isPresent()) return bin;
        }
        return price;
    }

    private void drop(TextMatch line) {
        long now = clock.millis();
        finish(ledger.expire(now));
        String item = line.group("item");
        String tier = line.group("tier");
        long amount = line.number("amount");
        var price = quote(item);
        long value = Math.round(price.orElse(0) * amount);
        if (price.isEmpty()) missing.merge(item, amount, Long::sum);
        coins += value;
        if (ledger.active(now)) feverCoins += value;
        ledger.drop(tier.charAt(0) + tier.substring(1).toLowerCase(Locale.ROOT), item, amount, now);
        summary = ledger.tiers().entrySet().stream().map(e -> e.getKey() + " x" + e.getValue())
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
        finish(ledger.expire(now));
        boolean running = ledger.active(now);
        long left = (ledger.remainingMillis(now) + 999) / 1000;
        long n = ledger.count();
        long outside = ledger.outside();
        update(ACTIVE, active, running);
        update(SECONDS_LEFT, secondsLeft, running ? left : null);
        update(COUNT, count, n);
        update(BREAKS_AVG, breaksAvg, n == 0 ? null : outside / n);
        update(PROFIT, profit, coins);
        update(DROPS, drops, summary);
        update(UNPRICED, unpriced, !missing.isEmpty());
        long rate = now <= since ? 0 : Math.round(coins * 3600000.0 / (now - since));
        update(PANEL, panel, running || now < visibleUntil || settings.get(ALWAYS)
                ? new Panel(running ? left : -1, ledger.duration() / 1000, n, outside, ledger.during(),
                        ledger.elapsed(now) / 1000, ledger.tiers(), Map.copyOf(missing),
                        ledger.unknownCount(), coins, rate) : null);
    }

    private static Element card(Panel p) {
        List<Element> rows = new ArrayList<>();
        if (p.left >= 0) {
            rows.add(Ui.row("Time left", p.left + "s", Tone.ACCENT));
            rows.add(Ui.meter((float) p.left / Math.max(1, p.duration)));
        }
        rows.add(Ui.row("Fevers this session", Long.toString(p.count)));
        rows.add(Ui.row("Breaks per fever", p.count == 0 ? "-" : Long.toString(p.outside / p.count)));
        rows.add(Ui.row("Breaks", String.format(Locale.US, "%,d in fever · %,d outside", p.during, p.outside)));
        rows.add(Ui.row("Fever time", p.seconds + "s"));
        rows.add(Ui.hint("Drops"));
        p.tiers.forEach((tier, total) -> rows.add(Ui.row(tier, total + (p.count == 0 ? "" :
                String.format(Locale.ROOT, " · %.2f per fever", (double) total / p.count)))));
        if (p.unknown > 0) rows.add(Ui.hint("Unknown fever x" + p.unknown));
        p.missing.forEach((item, amount) -> rows.add(Ui.row(item + " ×" + amount, "Unpriced", Tone.WARNING)));
        rows.add(Ui.row("Profit", GardenHud.compact(p.profit), Tone.SUCCESS));
        rows.add(Ui.row("Profit/h", GardenHud.compact(p.rate)));
        return Ui.card("Crop Fever", rows.toArray(Element[]::new));
    }
}
