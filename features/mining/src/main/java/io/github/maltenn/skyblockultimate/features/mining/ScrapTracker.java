package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.MiningTab.duration;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.GameContextChanged;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.Map;
import java.util.OptionalLong;

/**
 * Counts only your own EXCAVATOR! mining drops, excluding corpse loot and sack moves.
 * The Mod API location marks your own entry. Drops can be more than three minutes apart
 * and get rarer with each find, so Tracker.perHour would discard real mining time as idle.
 * We divide by shaft_seconds plus the live visit instead.
 */
@RegisterFeature(id = "mining.scrap", islands = {MiningTab.MINESHAFT, MiningTab.DWARVEN_MINES})
public final class ScrapTracker implements Feature {
    public static final ValueKey<Long> IN_SHAFT = ValueKey.of("mining.scrap_in_shaft", Long.class);
    public static final ValueKey<Long> THIS_SHAFT = ValueKey.of("mining.scrap_this_shaft", Long.class);
    public static final ValueKey<Long> FIRST_SECONDS = ValueKey.of("mining.scrap_first_seconds", Long.class);
    public static final ValueKey<Boolean> MAYHEM = ValueKey.of("mining.scrap_mayhem", Boolean.class);
    public static final ValueKey<Long> SCRAPS_SESSION = ValueKey.of("mining.scraps_session", Long.class);
    public static final ValueKey<Long> SCRAPS_TOTAL = ValueKey.of("mining.scraps_total", Long.class);
    public static final ValueKey<Double> PER_HOUR = ValueKey.of("mining.scrap_per_hour", Double.class);
    public static final ValueKey<Double> PER_HOUR_TOTAL = ValueKey.of("mining.scrap_per_hour_total", Double.class);
    public static final ValueKey<Long> BEST_FIRST = ValueKey.of("mining.scrap_best_first", Long.class);
    public static final ValueKey<Long> AVG_FIRST = ValueKey.of("mining.scrap_avg_first", Long.class);
    public static final ValueKey<Long> BUFFED_AVG_FIRST = ValueKey.of("mining.scrap_buffed_avg_first", Long.class);
    public static final ValueKey<Long> PLAIN_AVG_FIRST = ValueKey.of("mining.scrap_plain_avg_first", Long.class);
    public static final ValueKey<Double> SHAFT_SHARE = ValueKey.of("mining.scrap_shaft_share", Double.class);
    public static final ValueKey<String> LAST_SHAFT = ValueKey.of("mining.scrap_last_shaft", String.class);
    public static final ValueKey<Boolean> SCRAP_SHOW = ValueKey.of("mining.scrap_show", Boolean.class);
    public static final ValueKey<Boolean> SPLIT_MAYHEM = ValueKey.of("mining.scrap_split_mayhem", Boolean.class);

    public static final Setting<Boolean> CHAT_LINE = Setting.toggle("mining.scrap.chat_line", false);
    public static final Setting<Boolean> BEST_ALERT = Setting.toggle("mining.scrap.best_alert", false);
    public static final Setting<Boolean> SPLIT = Setting.toggle("mining.scrap.split_mayhem", true);
    public static final Setting<Boolean> SHOW_HUD = Setting.toggle("mining.scrap.show_hud", true);

    private ValuePublisher<Long> inShaft;
    private ValuePublisher<Long> thisShaft;
    private ValuePublisher<Long> firstSeconds;
    private ValuePublisher<Boolean> mayhem;
    private ValuePublisher<Long> scrapsSession;
    private ValuePublisher<Long> scrapsTotal;
    private ValuePublisher<Double> perHour;
    private ValuePublisher<Double> perHourTotal;
    private ValuePublisher<Long> bestFirst;
    private ValuePublisher<Long> avgFirst;
    private ValuePublisher<Long> buffedAvgFirst;
    private ValuePublisher<Long> plainAvgFirst;
    private ValuePublisher<Double> shaftShare;
    private ValuePublisher<String> lastShaft;
    private ValuePublisher<Boolean> scrapShow;
    private ValuePublisher<Boolean> splitMayhem;

    private final ScrapClock clock = new ScrapClock();
    private InstantSource time;
    private Settings settings;
    private Tracker tracker;
    private Alerts alerts;
    private Triggers triggers;
    private String island;
    private String server;
    private long bankedSeconds;

    @Override
    public void activate(FeatureContext context) {
        time = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(Id.of("mining_scrap"));
        context.own(tracker.onReset(() -> {
            // The part of a visit before the reset counts for the profile, not for the new session.
            long elapsed = clock.elapsed(time.millis());
            tracker.replace("shaft_seconds", tracker.total("shaft_seconds") + elapsed - bankedSeconds);
            bankedSeconds = elapsed;
            stats();
        }));
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        inShaft = context.own(values.publish(IN_SHAFT));
        thisShaft = context.own(values.publish(THIS_SHAFT));
        firstSeconds = context.own(values.publish(FIRST_SECONDS));
        mayhem = context.own(values.publish(MAYHEM));
        scrapsSession = context.own(values.publish(SCRAPS_SESSION));
        scrapsTotal = context.own(values.publish(SCRAPS_TOTAL));
        perHour = context.own(values.publish(PER_HOUR));
        perHourTotal = context.own(values.publish(PER_HOUR_TOTAL));
        bestFirst = context.own(values.publish(BEST_FIRST));
        avgFirst = context.own(values.publish(AVG_FIRST));
        buffedAvgFirst = context.own(values.publish(BUFFED_AVG_FIRST));
        plainAvgFirst = context.own(values.publish(PLAIN_AVG_FIRST));
        shaftShare = context.own(values.publish(SHAFT_SHARE));
        lastShaft = context.own(values.publish(LAST_SHAFT));
        scrapShow = context.own(values.publish(SCRAP_SHOW));
        splitMayhem = context.own(values.publish(SPLIT_MAYHEM));
        scrapShow.set(settings.get(SHOW_HUD));
        splitMayhem.set(settings.get(SPLIT));
        context.own(settings.onChange(SHOW_HUD, scrapShow::set));
        context.own(settings.onChange(SPLIT, splitMayhem::set));

        island = values.get(SkyblockValues.ISLAND).orElse("");
        server = values.get(SkyblockValues.SERVER).orElse("");
        stats();
        enter();
        context.own(values.observe(SkyblockValues.ISLAND, next -> {
            leave();
            island = next.orElse("");
            server = "";
        }));
        context.on(GameContextChanged.class, ignored -> enter());
        context.own(values.observe(SkyblockValues.SERVER, next -> next.ifPresent(id -> {
            if (!server.isEmpty() && !server.equals(id)) {
                leave();
                enter();
            }
            server = id;
        })));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            lastShaft.clear();
            // A late profile packet must preserve the physical entry time, but never carry finds across profiles.
            clock.clearFinds();
            bankedSeconds = 0;
            clearVisit();
            if (clock.inShaft()) startVisit();
            stats();
        }));
        context.own(triggers.listen(Id.of("mining.scrap_reset"), ignored -> tracker.resetSession()));
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), ScrapPatterns.FOUND, ignored -> found()));
        context.own(chat.on(context.featureId(), ScrapPatterns.MAYHEM, ignored -> {
            if (!clock.inShaft() || clock.buffed()) return;
            clock.markBuffed();
            mayhem.set(true);
            triggers.fire(MAYHEM.id(), Map.of());
        }));
        context.scheduler().every(20, this::tick);
    }

    private void enter() {
        if (!MiningTab.MINESHAFT.equals(island) || clock.inShaft()) return;
        clock.enter(time.millis());
        startVisit();
    }

    private void startVisit() {
        thisShaft.set(0L);
        mayhem.set(false);
        tick();
    }

    private void clearVisit() {
        thisShaft.clear();
        mayhem.clear();
        firstSeconds.clear();
        inShaft.clear();
    }

    private void leave() {
        if (!clock.inShaft()) return;
        var visit = clock.leave(time.millis());
        tracker.add("shafts", 1);
        tracker.add("shaft_seconds", visit.seconds() - bankedSeconds);
        bankedSeconds = 0;
        if (visit.scraps() > 0) tracker.add("shafts_with_scrap", 1);
        if (visit.buffed()) tracker.add("buffed_shafts", 1);
        clearVisit();
        var first = visit.firstScrapSeconds();
        lastShaft.set(visit.scraps() + (visit.scraps() == 1 ? " scrap" : " scraps")
                + (first.isPresent() ? " · " + duration(first.getAsLong()) + " first" : "")
                + " · " + duration(visit.seconds()));
        stats();
        triggers.fire(Id.of("mining.scrap_shaft_left"), Map.of("seconds", visit.seconds(), "scraps", visit.scraps(),
                "first_seconds", first.orElse(-1), "buffed", visit.buffed()));
    }

    private void found() {
        if (!MiningTab.MINESHAFT.equals(island)) return;
        var find = clock.scrap(time.millis());
        tracker.add("scraps", 1);
        boolean first = find.index() == 1;
        long seconds = find.secondsSinceEntry().orElse(-1);
        boolean record = false;
        if (clock.inShaft()) thisShaft.set((long) find.index());
        if (first && seconds >= 0) {
            firstSeconds.set(seconds);
            record = recordFirst("", seconds);
            if (clock.buffed()) recordFirst("buffed_", seconds);
        }
        stats();
        triggers.fire(Id.of("mining.scrap_found"), Map.of("index", find.index(), "seconds", seconds,
                "first", first, "best", record, "buffed", clock.buffed()));
        if (seconds < 0) return;
        if (settings.get(CHAT_LINE)) {
            String line = (first ? "Scrap" : "Scrap #" + find.index()) + " in " + duration(seconds);
            if (first && tracker.total("first_scraps") >= 2) {
                line += record ? " · New best!" : " · best " + duration(best().orElseThrow());
                line += " · avg " + duration(average().orElseThrow());
            }
            if (clock.buffed() && settings.get(SPLIT)) line += " · Mayhem";
            alerts.chat(line);
        }
        if (record && settings.get(BEST_ALERT)) {
            alerts.notice("SUSPICIOUS_SCRAP|minecraft:iron_nugget", "Fastest scrap yet · " + duration(seconds), 2);
            alerts.sound(Alerts.Sound.PING);
        }
    }

    private boolean recordFirst(String prefix, long seconds) {
        tracker.add(prefix + "first_scraps", 1);
        tracker.add(prefix + "first_scrap_seconds", seconds);
        String key = prefix + "best_first";
        OptionalLong previous = ScrapStats.best(tracker.label(key));
        if (previous.isPresent() && seconds >= previous.getAsLong()) return false;
        tracker.setLabel(key, Long.toString(seconds));
        return previous.isPresent();
    }

    private OptionalLong best() {
        return ScrapStats.best(tracker.label("best_first"));
    }

    private OptionalLong average() {
        return ScrapStats.average(tracker.total("first_scrap_seconds"), tracker.total("first_scraps"));
    }

    private void stats() {
        scrapsSession.set(Math.round(tracker.session("scraps")));
        scrapsTotal.set(Math.round(tracker.total("scraps")));
        best().ifPresentOrElse(bestFirst::set, bestFirst::clear);
        average().ifPresentOrElse(avgFirst::set, avgFirst::clear);
        double sum = tracker.total("buffed_first_scrap_seconds");
        double count = tracker.total("buffed_first_scraps");
        ScrapStats.average(sum, count).ifPresentOrElse(buffedAvgFirst::set, buffedAvgFirst::clear);
        ScrapStats.average(tracker.total("first_scrap_seconds") - sum, tracker.total("first_scraps") - count)
                .ifPresentOrElse(plainAvgFirst::set, plainAvgFirst::clear);
        ScrapStats.shareWithScrap(tracker.total("shafts_with_scrap"), tracker.total("shafts"))
                .ifPresentOrElse(shaftShare::set, shaftShare::clear);
        rates(clock.elapsed(time.millis()));
    }

    private void tick() {
        if (!clock.inShaft()) return;
        long elapsed = clock.elapsed(time.millis());
        inShaft.set(elapsed);
        rates(elapsed);
    }

    private void rates(long elapsed) {
        long live = elapsed - bankedSeconds;
        ScrapStats.perHour(tracker.session("scraps"), tracker.session("shaft_seconds") + live)
                .ifPresentOrElse(perHour::set, perHour::clear);
        ScrapStats.perHour(tracker.total("scraps"), tracker.total("shaft_seconds") + live)
                .ifPresentOrElse(perHourTotal::set, perHourTotal::clear);
    }
}
