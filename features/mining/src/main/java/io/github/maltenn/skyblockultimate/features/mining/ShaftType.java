package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Names the mineshaft you entered from its sidebar code and remembers how often each kind came. */
@RegisterFeature(id = "mining.shaft_type", islands = {MiningTab.MINESHAFT, "glacite_mineshafts"})
public final class ShaftType implements Feature {
    private static final String PREFIX = "mining.shaft_type.";
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "line", true);
    public static final Setting<String> WANTED = Setting.text(PREFIX + "wanted", "Vanguard").main();
    public static final Setting<Boolean> BANNER = Setting.toggle(PREFIX + "banner", false);
    public static final Setting<String> SHARE = Setting.choice(PREFIX + "share", "wanted", "wanted", "all", "off");

    static final ValueKey<String> NAME = ValueKey.of("mining.shaft_type", String.class);
    static final ValueKey<Long> COUNT = ValueKey.of("mining.shaft_type_count", Long.class);
    static final ValueKey<Long> SINCE = ValueKey.of("mining.shaft_type_since", Long.class);
    static final ValueKey<Double> PERCENT = ValueKey.of("mining.shaft_type_percent", Double.class);
    static final Id ENTERED = Id.of("mining.shaft_entered");

    /** Friends can be warped in this long. */
    private static final long OPEN_MILLIS = 60_000;
    /** Longer than anyone survives the Cold: the same server and layout after that is another shaft. */
    private static final long SAME_SHAFT_MILLIS = 3_600_000;

    private Values values;
    private Settings settings;
    private Tracker tracker;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private ShareOffers.Handle offers;
    private ValuePublisher<String> name;
    private ValuePublisher<Long> count, since;
    private ValuePublisher<Double> percent;
    private ShaftKind kind;
    private String corpses = "";
    private long openUntil;
    private boolean waited;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(Id.of("mining_shaft_type"));
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        offers = context.own(context.service(ShareOffers.class).open(context.featureId(), ignored -> { }));
        name = context.own(values.publish(NAME));
        count = context.own(values.publish(COUNT));
        since = context.own(values.publish(SINCE));
        percent = context.own(values.publish(PERCENT));
        context.own(settings.onChange(SHARE, ignored -> share()));
        context.own(settings.onChange(WANTED, ignored -> share()));
        context.own(values.observe(SkyblockValues.MINESHAFT_LAYOUT, ignored -> read()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> read()));
        MiningTab.watch(context, "Frozen Corpses", widget -> {
            corpses = corpses(widget.map(TabWidget::lines).orElse(List.of()));
            share();
        });
        // The counts belong to a profile, which a warp hides for a moment.
        context.scheduler().after(100, () -> {
            waited = true;
            read();
        });
        read();
    }

    private void read() {
        var code = values.get(SkyblockValues.MINESHAFT_LAYOUT);
        if (code.isEmpty()) {
            kind = null;
            openUntil = 0;
            offers.clear();
            name.clear();
            count.clear();
            since.clear();
            percent.clear();
            return;
        }
        if (!waited && values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        kind = ShaftKind.of(code.get());
        long now = clock.millis();
        String place = values.get(SkyblockValues.SERVER).orElse("") + " " + kind.code();
        String counter = "shaft_" + kind.id();
        if (!place.equals(tracker.label("last").orElse("")) || now - number("last_at") > SAME_SHAFT_MILLIS) {
            enter(place, counter, now);
        }
        long shafts = Math.round(tracker.total("shafts"));
        long same = Math.round(tracker.total(counter));
        name.set(kind.name());
        count.set(same);
        if (shafts > 0) percent.set(Math.round(1000.0 * same / shafts) / 10.0);
        else percent.clear();
        long between = number("since");
        if (between >= 0) since.set(between);
        else since.clear();
    }

    private void enter(String place, String counter, long now) {
        long before = Math.round(tracker.total("shafts"));
        long at = number(counter + "_at"), millis = number(counter + "_millis");
        long between = at > 0 && at <= before ? before - at : -1;
        long seconds = between >= 0 && millis > 0 ? Math.max(0, now - millis) / 1000 : -1;
        tracker.add("shafts", 1);
        tracker.add(counter, 1);
        tracker.setLabel("last", place);
        tracker.setLabel("last_at", Long.toString(now));
        tracker.setLabel("since", Long.toString(between));
        tracker.setLabel(counter + "_at", Long.toString(before + 1));
        tracker.setLabel(counter + "_millis", Long.toString(now));
        openUntil = now + OPEN_MILLIS;
        triggers.fire(ENTERED, Map.of("type", kind.name(), "layout", kind.code(),
                "count", Math.round(tracker.total(counter)), "since", between, "seconds", seconds));
        announce(kind.title() + " · " + history(between, seconds));
        share();
    }

    private void announce(String text) {
        if (kind.in(settings.get(WANTED))) {
            if (settings.get(BANNER)) alerts.title(kind.title(), 3);
            else alerts.notice("minecraft:minecart", text, 5);
            alerts.sound(Alerts.Sound.RARE);
        } else if (settings.get(LINE)) {
            alerts.line(text, 4);
        }
    }

    static String history(long between, long seconds) {
        if (between < 0) return "your first";
        String ago = seconds < 0 ? "" : seconds >= 172_800 ? seconds / 86_400 + " days" : MiningTab.duration(seconds);
        if (between == 0) return "two in a row";
        return between + (between == 1 ? " other" : " others") + " since the last"
                + (ago.isEmpty() ? "" : ", " + ago + " ago");
    }

    /** One line for the Share key while friends can still come in. Nothing is sent without that key. */
    private void share() {
        long left = openUntil - clock.millis();
        String when = settings.get(SHARE);
        if (kind == null || left < 1_000 || when.equals("off")
                || when.equals("wanted") && !kind.in(settings.get(WANTED))) {
            offers.clear();
            return;
        }
        offers.set(new ShareOffers.Offer(kind.code() + openUntil, "Mineshaft", ShareOffers.Channel.PARTY,
                kind.title() + (corpses.isEmpty() ? "" : ", corpses: " + corpses), left, true));
    }

    private static String corpses(List<String> lines) {
        return ShaftSupplies.corpses(lines, false).entrySet().stream()
                .map(e -> e.getValue() + " " + e.getKey().label()).collect(Collectors.joining(", "));
    }

    private long number(String label) {
        try {
            return Long.parseLong(tracker.label(label).orElse("-1"));
        } catch (NumberFormatException damaged) {
            return -1;
        }
    }
}
