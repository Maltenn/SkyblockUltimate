package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.Profiles;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@RegisterFeature(id = "items.bazaar_limit")
public final class BazaarLimit implements Feature {
    private static final String ID = "items.bazaar_limit";
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Long> PANEL_FROM = Setting.wholeNumber(ID + ".panel_from", 50, 0, 100);
    public static final Setting<Long> LIMIT = Setting.wholeNumber(ID + ".limit_billions", 15, 1, 1000);
    public static final Setting<Long> WARN = Setting.wholeNumber(ID + ".warn_percent", 80, 0, 100);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", true);
    public static final ValueKey<Long> USED = ValueKey.of(ID + "_used", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of(ID + "_left", Long.class);
    public static final ValueKey<Double> PERCENT = ValueKey.of(ID + "_percent", Double.class);
    public static final ValueKey<Long> RESETS = ValueKey.of(ID + "_resets", Long.class);
    static final ValueKey<BazaarLimitCard> CARD = ValueKey.of(ID + ".card", BazaarLimitCard.class);

    private InstantSource clock;
    private Values values;
    private Tracker tracker;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Scheduler scheduler;
    private Subscription timer;
    private ValuePublisher<Long> used, left, resets;
    private ValuePublisher<Double> percent;
    private ValuePublisher<BazaarLimitCard> card;
    /** The day so far by network: the allowance belongs to the player, not to a profile. Alpha keeps its own. */
    private static final AcrossWarps<Map<Boolean, BazaarLimitDay>> PLAYER = new AcrossWarps<>(HashMap::new);
    private BazaarLimitDay day = new BazaarLimitDay();
    private String profile;
    private long limit;

    @Override
    public void activate(FeatureContext context) {
        var owner = context.featureId();
        clock =context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(owner);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        scheduler = context.scheduler();
        values = context.service(Values.class);
        used = context.own(values.publish(USED));
        left = context.own(values.publish(LEFT));
        percent = context.own(values.publish(PERCENT));
        resets = context.own(values.publish(RESETS));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Bazaar limit").hiddenByDefault()
                .placement(Placement.below(Id.of("items.bazaar_watch"), 4))
                .show(Show.WHEN_ACTIVE).happening(r -> r.get(CARD).isPresent())
                .content(r -> r.get(CARD).map(BazaarLimitCard::draw).orElse(Element.EMPTY))
                .preview(CARD, BazaarLimitCard.preview()).build()));
        context.own(context.service(MenuPanels.class).add(owner, contents ->
                settings.get(PANEL) && contents.menu().filter(BazaarLimit::bazaar).isPresent()
                        ? panel() : Element.EMPTY));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(owner, OrderPatterns.SETUP, m -> trade(m, false)));
        context.own(chat.on(owner, BazaarLimitPatterns.INSTANT, m -> trade(m, true)));
        limit = settings.get(LIMIT) * 1_000_000_000L;
        for (var setting : List.of(PANEL, PANEL_FROM, LIMIT, WARN, SOUND)) {
            context.own(settings.onChange(setting, ignored -> refresh(clock.instant(), true)));
        }
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        // The sidebar clock also changes outside menus. No idle timer.
        context.own(values.observe(SkyblockValues.TIME, ignored -> checkDay(clock.instant())));
    }

    private static boolean bazaar(Menu menu) {
        return menu.type().startsWith("bazaar") || OrderPatterns.MENU_TITLE.test(menu.title())
                || BazaarMenus.view(menu).page() != BazaarMenus.Page.NONE;
    }

    private Element panel() {
        Instant now = clock.instant();
        checkDay(now);
        var view = new BazaarLimitCard(day.read(now), limit, settings.get(WARN));
        return view.percent() >= settings.get(PANEL_FROM) ? view.draw() : Element.EMPTY;
    }

    private void checkDay(Instant now) {
        if (day.roll(now)) refresh(now, false);
    }

    private void identify(String id) {
        if (Objects.equals(profile, id)) return;
        Instant now = clock.instant();
        // Only the anonymous ledger can be carried over, and only to the first known profile.
        var pending = profile == null ? day.read(now) : null;
        profile = id;
        boolean copy = false;
        if (id == null) day = new BazaarLimitDay();
        else {
            // Each profile stores the player's whole day. The one with more trades is the later one.
            var days = PLAYER.of(values);
            var known = days.get(Profiles.alpha(id));
            day = BazaarLimitDay.load(now, tracker.label("day").orElse(""));
            if (known != null && known.read(now).trades() > day.read(now).trades()) {
                day = known;
                copy = true;
            }
            days.put(Profiles.alpha(id), day);
        }
        if (pending != null) day.include(now, pending);
        refresh(now, copy || pending != null && pending.trades() > 0);
    }

    private void trade(TextMatch match, boolean instant) {
        Instant now = clock.instant();
        checkDay(now);
        boolean buy = instant ? match.group("kind").equalsIgnoreCase("Bought")
                : match.group("side").equalsIgnoreCase("Buy Order");
        double coins = OrderPatterns.number(match.group("coins"));
        double counted = day.add(now, buy, coins);
        if (counted == 0) return;
        refresh(now, true);
        triggers.fire(Id.of("items.bazaar_traded"), Map.of("side", buy ? "buy" : "sell",
                "kind", instant ? "instant" : "order", "item", match.group("item"),
                "amount", Math.round(OrderPatterns.number(match.group("amount"))), "coins", coins, "counted", counted));
    }

    private void refresh(Instant now, boolean changed) {
        long previous = limit;
        limit = settings.get(LIMIT) * 1_000_000_000L;
        var view = new BazaarLimitCard(day.read(now), limit, settings.get(WARN));
        boolean active = view.day().trades() > 0;
        if (active) {
            card.set(view);
            if (timer == null) timer = scheduler.every(1200, () -> refresh(clock.instant(), false));
        } else {
            card.clear();
            if (timer != null) timer.close();
            timer = null;
        }
        if (!active) {
            used.clear();
            left.clear();
            resets.clear();
            percent.clear();
            return;
        }
        used.set(Math.round(view.day().total()));
        left.set(view.left());
        resets.set(view.day().seconds());
        percent.set(view.percent());
        // Wait for the saved alert flags before announcing an anonymous trade.
        if (profile == null || !changed) return;
        var crossing = day.check(now, limit, view.warning(), limit > previous);
        tracker.setLabel("day", day.encode(now));
        switch (crossing) {
            case NONE -> { return; }
            case NEAR -> {
                alerts.line("Bazaar limit " + Format.shortNumber(Math.floor(view.percent())) + "% used · "
                        + Format.coins(view.left()) + " left", 4);
                triggers.fire(Id.of(ID + "_near"), Map.of("percent", view.percent(), "left", view.left()));
            }
            case REACHED -> {
                alerts.line("Bazaar limit reached · resets in " + view.countdown(), 4);
                triggers.fire(Id.of(ID + "_reached"), Map.of("used", Math.round(view.day().total()),
                        "resets_seconds", view.day().seconds()));
            }
        }
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }
}
