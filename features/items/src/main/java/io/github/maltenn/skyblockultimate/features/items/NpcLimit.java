package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.NpcSalePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.time.LocalTime;
import java.util.Map;
import java.util.Objects;

@RegisterFeature(id = "items.npc_limit")
public final class NpcLimit implements Feature {
    private static final String ID = "items.npc_limit";
    private static final long LIMIT = 500_000_000L;
    private static final long DAY = 86_400L;
    public static final Setting<Long> WARN = Setting.wholeNumber(ID + ".warn_percent", 90, 0, 100);
    public static final ValueKey<Long> USED = ValueKey.of(ID + "_used", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of(ID + "_left", Long.class);
    public static final ValueKey<Double> PERCENT = ValueKey.of(ID + "_percent", Double.class);
    public static final ValueKey<String> SINCE = ValueKey.of(ID + "_since", String.class);

    private InstantSource clock;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Tracker tracker;
    private MenuPanels panels;
    private Values values;
    private Subscription panel;
    private ValuePublisher<Long> used, left;
    private ValuePublisher<Double> percent;
    private ValuePublisher<String> since;
    private String profile;
    private long start, sold;
    private long pendingRefund;
    private boolean warned;

    @Override
    public void activate(FeatureContext context) {
        var owner = context.featureId();
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(owner);
        panels = context.service(MenuPanels.class);
        values = context.service(Values.class);
        used = context.own(values.publish(USED));
        left = context.own(values.publish(LEFT));
        percent = context.own(values.publish(PERCENT));
        since = context.own(values.publish(SINCE));
        context.own((Subscription) this::removePanel);
        start = now();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(owner, NpcSalePatterns.SOLD, m -> change(m.number("coins"))));
        context.own(chat.on(owner, NpcSalePatterns.BUYBACK, m -> change(-m.number("coins"))));
        context.scheduler().every(20, this::roll);
    }

    /** Percent of the limit. Below it the total says nothing to a player who sells a few stacks. */
    private static final double SHOWN = 1;

    private long now() {
        return clock.millis() / 1000;
    }

    private void roll() {
        long midnight = now() / DAY * DAY;
        if (midnight <= start) return;
        start = midnight;
        sold = 0;
        pendingRefund = 0;
        warned = false;
        publish(false);
    }

    private void identify(String id) {
        if (Objects.equals(profile, id)) return;
        long time = now();
        // Like Bazaar trades, confirmations before the first profile packet belong to that profile.
        boolean carry = profile == null && start / DAY == time / DAY;
        long pending = carry ? sold : 0;
        if (!carry) start = time;
        profile = id;
        sold = 0;
        warned = false;
        if (id != null) restore(tracker.label("day").orElse(""));
        if (carry) sold = Math.max(0, sold - pendingRefund);
        pendingRefund = 0;
        change(pending);
    }

    private void restore(String label) {
        String[] fields = label.split("\\|", 4);
        if (fields.length != 3) return;
        try {
            long first = Long.parseLong(fields[0]);
            long total = Long.parseLong(fields[1]);
            if (first / DAY != now() / DAY || first < 0 || first > now() || total < 0 || total > LIMIT
                    || !(fields[2].equals("0") || fields[2].equals("1"))) return;
            start = first;
            sold = total;
            warned = fields[2].equals("1");
        } catch (NumberFormatException ignored) {
            // Discard the whole damaged day, including its warning flag.
        }
    }

    private void change(long delta) {
        roll();
        long previous = sold;
        // An early buyback may undo a sale from the saved day, before the profile arrives.
        if (profile == null && sold + delta < 0) pendingRefund = Math.min(LIMIT, pendingRefund - sold - delta);
        sold = Math.clamp(sold + delta, 0, LIMIT);
        long threshold = LIMIT * settings.get(WARN) / 100;
        boolean crossing = profile != null && !warned && previous < threshold && sold >= threshold;
        warned |= crossing;
        publish(crossing);
    }

    private void removePanel() {
        if (panel != null) panel.close();
        panel = null;
    }

    private void publish(boolean crossing) {
        removePanel();
        if (profile != null) tracker.setLabel("day", start + "|" + sold + "|" + (warned ? 1 : 0));
        if (sold == 0) {
            used.clear();
            left.clear();
            percent.clear();
            since.clear();
            return;
        }
        double share = sold * 100.0 / LIMIT;
        used.set(sold);
        left.set(LIMIT - sold);
        percent.set(share);
        String coverage = "";
        if (start % DAY != 0) {
            String time = LocalTime.ofSecondOfDay(start % DAY).withSecond(0).toString();
            since.set(time);
            coverage = " since " + time + " UTC";
        } else since.clear();
        var card = Ui.card(Ui.row((coverage.isEmpty() ? "NPC sales today" : "NPC sales" + coverage), Format.coins(sold) + "/" + Format.coins(LIMIT)));
        panel = panels.add(Id.of(ID), contents -> {
            var menu = contents.menu().orElse(null);
            if (menu == null || share < SHOWN) return Element.EMPTY;
            String island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
            return MenuFocusRules.group(menu, island) == MenuFocusRules.Group.NPC_SHOP ? card : Element.EMPTY;
        });
        if (crossing) {
            alerts.line((long) share + "% of the daily NPC sale limit used" + coverage, 4);
            triggers.fire(Id.of(ID + "_near"), Map.of("used", sold, "left", LIMIT - sold, "percent", share));
        }
    }
}
