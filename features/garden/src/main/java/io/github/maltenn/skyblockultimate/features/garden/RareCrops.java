package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import java.time.InstantSource;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@RegisterFeature(id = "garden.rare_crops", islands = {"garden"})
public final class RareCrops implements Feature {
    public static final Setting<String> ALERT = Setting.choice("garden.rare_crops.alert", "very", "off", "very", "all");
    public static final Setting<Boolean> ALWAYS = Setting.toggle("garden.rare_crops.always", false);
    public static final Setting<Long> ROWS = Setting.wholeNumber("garden.rare_crops.rows", 4, 1, 8);
    public static final Setting<Boolean> TIERS = Setting.toggle("garden.rare_crops.tiers", true);
    public static final Setting<Boolean> CHAT = Setting.toggle("garden.rare_crops.hide_chat", false);
    static final ValueKey<Double> EXPECTED = ValueKey.of("garden.rare_crop_expected", Double.class);
    static final ValueKey<String> LAST = ValueKey.of("garden.rare_crop_last", String.class);
    static final ValueKey<Long> SESSION = ValueKey.of("garden.rare_crop_session", Long.class);
    static final ValueKey<Long> TOTAL = ValueKey.of("garden.rare_crop_total", Long.class);
    static final ValueKey<Long> BREAKS = ValueKey.of("garden.rare_crop_breaks_since", Long.class);
    static final ValueKey<Long> MINUTES = ValueKey.of("garden.rare_crop_minutes_since", Long.class);
    static final ValueKey<Long> BONUS_SESSION = ValueKey.of("garden.bonus_drop_session", Long.class);
    static final ValueKey<Long> BONUS_TOTAL = ValueKey.of("garden.bonus_drop_total", Long.class);
    static final ValueKey<RareCropBook.Panel> PANEL = ValueKey.of("garden.rare_crops_panel", RareCropBook.Panel.class);

    private ValuePublisher<String> last;
    private ValuePublisher<Long> session;
    private ValuePublisher<Long> total;
    private ValuePublisher<Long> breaks;
    private ValuePublisher<Long> minutes;
    private ValuePublisher<Long> bonusSession;
    private ValuePublisher<Long> bonusTotal;
    private ValuePublisher<RareCropBook.Panel> panel;
    private ValuePublisher<Double> expected;
    private Values values;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private RareCropBook book;
    private String alert;
    private boolean always;
    private int rows;
    private boolean tiers;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        Tracker tracker = context.service(Trackers.class).tracker(context.featureId());
        last = context.own(values.publish(LAST));
        session = context.own(values.publish(SESSION));
        total = context.own(values.publish(TOTAL));
        breaks = context.own(values.publish(BREAKS));
        minutes = context.own(values.publish(MINUTES));
        bonusSession = context.own(values.publish(BONUS_SESSION));
        bonusTotal = context.own(values.publish(BONUS_TOTAL));
        panel = context.own(values.publish(PANEL));
        expected = context.own(values.publish(EXPECTED));
        var settings = context.service(Settings.class);
        context.own(context.service(ChatFilter.class).add(context.featureId(), line ->
                line.contains(RareCropPatterns.CROP.anchor().orElseThrow()) && settings.get(CHAT)
                        && RareCropPatterns.CROP.compiled().matcher(line).matches()
                        ? ChatFilter.Decision.HIDE : ChatFilter.Decision.KEEP));
        alert = settings.get(ALERT);
        always = settings.get(ALWAYS);
        rows = settings.get(ROWS).intValue();
        tiers = settings.get(TIERS);
        context.own(settings.onChange(ALERT, value -> alert = value));
        context.own(settings.onChange(ALWAYS, value -> { always = value; refresh(); }));
        context.own(settings.onChange(ROWS, value -> { rows = value.intValue(); refresh(); }));
        context.own(settings.onChange(TIERS, value -> { tiers = value; refresh(); }));
        book = new RareCropBook(tracker, values.get(SkyblockValues.PROFILE_ID).isPresent());
        context.own(values.observe(SkyblockValues.PROFILE_ID, profile -> {
            book = new RareCropBook(tracker, profile.isPresent());
            refresh();
        }));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), RareCropPatterns.CROP, this::crop));
        context.own(chat.on(context.featureId(), FarmEventPatterns.DROP, this::bonus));
        context.on(BlockBroken.class, event -> {
            if (CropBlocks.crop(event.block()).isEmpty()) return;
            book.broke();
            var gap = book.since(clock.millis());
            if (gap != null) update(BREAKS, breaks, gap.breaks());
        });
        context.own(triggers.listen(Id.of("garden.rare_crops_reset"), ignored -> {
            book.reset();
            refresh();
        }));
        context.scheduler().every(20, this::refresh);
        context.own(context.service(Hud.class).add(HudWidget.builder("garden.rare_crops")
                .name("hud.garden.rare_crops").hiddenByDefault().placement(Placement.below(Id.of("garden.hud"), 7))
                .show(Show.WHEN_ACTIVE).activity(PANEL)
                .content(v -> v.get(PANEL).map(shown -> RareCropCard.render(shown, v.get(EXPECTED).orElse(0d)))
                        .orElse(Element.EMPTY))
                .preview(PANEL, RareCropCard.PREVIEW).build()));
        refresh();
    }

    private void crop(TextMatch line) {
        String item = line.group("item").strip();
        boolean very = line.group("very") != null;
        String raw = line.group("bonus");
        double bonus = raw == null ? 0 : Double.parseDouble(raw.replace(",", ""));
        var drop = book.crop(item, clock.millis());
        var gap = drop.previous();
        refresh();
        if (alert.equals("all") || very && alert.equals("very")) {
            alerts.notice("minecraft:sunflower", item, 2);
            alerts.sound(Alerts.Sound.PING);
        }
        triggers.fire(Id.of("garden.rare_crop"), Map.of("item", item, "very", very,
                "donated", line.group("donated") != null, "bonus", bonus, "session", drop.session(),
                "total", drop.total() == null ? drop.session() : drop.total(),
                "breaks_since", gap == null ? -1L : gap.breaks(),
                "seconds_since", gap == null ? -1L : gap.millis() / 1000));
    }

    private void bonus(TextMatch line) {
        String raw = line.group("tier");
        String tier = raw.equals("PRAY TO RNGESUS") ? "Pray to RNGesus"
                : raw.charAt(0) + raw.substring(1).toLowerCase(Locale.ROOT);
        long amount = line.number("amount");
        var drop = book.tier(tier, amount, clock.millis());
        refresh();
        triggers.fire(Id.of("garden.bonus_drop"), Map.of("tier", tier, "item", line.group("item"),
                "amount", amount, "session", drop.session(), "total", drop.total() == null ? drop.session() : drop.total(),
                "breaks_since", drop.previous() == null ? -1L : drop.previous().breaks()));
    }

    private void refresh() {
        long now = clock.millis();
        var gap = book.since(now);
        update(LAST, last, book.last());
        update(SESSION, session, book.session("crops"));
        update(TOTAL, total, book.total("crops"));
        update(BREAKS, breaks, gap == null ? null : gap.breaks());
        update(MINUTES, minutes, gap == null ? null : gap.millis() / 60000);
        update(BONUS_SESSION, bonusSession, book.session("tiers"));
        update(BONUS_TOTAL, bonusTotal, book.total("tiers"));
        update(EXPECTED, expected, RareCropOdds.expected(values.get(BlocksPerSecond.CROP).orElse(""),
                values.get(BlocksPerSecond.RUN).orElse(0d), Fortune.ARMOR.stream()
                        .flatMap(key -> values.get(key).stream()).map(item -> item.id()).toList())
                .map(odds -> Math.round(odds.perHour() * 10) / 10d).orElse(null));
        update(PANEL, panel, book.panel(now, rows, tiers, always));
    }

    private <T> void update(ValueKey<T> key, ValuePublisher<T> publisher, T next) {
        if (Objects.equals(values.get(key).orElse(null), next)) return;
        if (next == null) publisher.clear();
        else publisher.set(next);
    }
}
