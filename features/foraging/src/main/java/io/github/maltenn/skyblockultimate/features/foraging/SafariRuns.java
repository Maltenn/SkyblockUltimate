package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.Map;

/**
 * What each Safari visit brought: time, kinds caught by you and by your group, and the worth of the shards. It reads the
 * catches the Shards tracker counts, so the group part knows what the game shared with you and nothing more.
 */
@RegisterFeature(id = "foraging.safari_runs")
public final class SafariRuns implements Feature, ModCommands.Command {
    public static final Setting<Boolean> SUMMARY = Setting.toggle("foraging.safari_runs.summary", true);
    static final ValueKey<Long> GROUP_KINDS = ValueKey.of("foraging.safari_group_kinds", Long.class);
    static final ValueKey<Long> SECONDS = ValueKey.of("foraging.safari_seconds", Long.class);
    static final ValueKey<Long> COINS = ValueKey.of("foraging.safari_coins", Long.class);
    static final ValueKey<Long> VISITS = ValueKey.of("foraging.safari_visits", Long.class);
    /** A server keeps its name for longer than a visit lasts. */
    private static final long SAME_VISIT = 30 * 60_000;
    /** Leaving takes a loading screen. Whoever quit the game there needs no line about it the next day. */
    private static final long STILL_NEWS = 60_000;
    /** Who only looks in and leaves again needs no result in chat. The visit still counts. */
    private static final long A_VISIT = 60;

    private static final class Now {
        private boolean loaded;
        private String server = "";
        private SafariVisit visit;
    }

    private static final Kept<Now> KEPT = new Kept<>(Now::new);
    private Now now;
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private Tracker tracker;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<Long> groupKinds;
    private ValuePublisher<Long> seconds;
    private ValuePublisher<Long> coins;
    private ValuePublisher<Long> visits;
    private ValuePublisher<SafariVisitCard> card;

    @Override
    public void activate(FeatureContext context) {
        ShardCatches.SHARED.join(context);
        settings = context.service(Settings.class);
        settings.get(SUMMARY);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(Id.of("foraging_safari_runs"));
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        groupKinds = context.own(values.publish(GROUP_KINDS));
        seconds = context.own(values.publish(SECONDS));
        coins = context.own(values.publish(COINS));
        visits = context.own(values.publish(VISITS));
        card = context.own(values.publish(SafariVisitCard.KEY));
        context.own(context.service(Hud.class).add(SafariVisitCard.widget()));
        context.own(context.service(ModCommands.class).add(context.featureId(), "safari", this));
        now = KEPT.open(context);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            now = KEPT.of(values);
            show();
        }));
        context.own(triggers.listen(Id.of("foraging.shard_gained"), this::gain));
        context.scheduler().every(20, this::look);
        look();
    }

    private boolean profileKnown() {
        return values.get(SkyblockValues.PROFILE_ID).filter(id -> !id.isEmpty()).isPresent();
    }

    private void look() {
        String island = values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("");
        String server = values.get(SkyblockValues.SERVER).orElse("");
        // Between two servers nothing is known for a moment.
        boolean safari = island.equals("safari");
        if (!profileKnown() || island.isEmpty() || safari && server.isEmpty()) return;
        if (!now.loaded) load();
        long time = clock.millis();
        if (now.visit != null && (!safari || !server.equals(now.server) || time - now.visit.end() > SAME_VISIT)) finish(time);
        if (safari) {
            if (now.visit == null) {
                now.visit = SafariVisit.begin(time);
                now.server = server;
            }
            now.visit = now.visit.seen(time);
        }
        show();
    }

    /** A visit the game was closed in the middle of. */
    private void load() {
        now.loaded = true;
        if (now.visit != null) return;
        String[] open = tracker.label("open").orElse("").split("\\|", 2);
        if (open.length < 2) return;
        now.visit = SafariVisit.decode(open[1]).orElse(null);
        now.server = open[0];
    }

    private void gain(Map<String, Object> fields) {
        String source = String.valueOf(fields.get("source"));
        boolean mine = source.equals("capture");
        if (!mine && !source.equals("loot_share")) return;
        if (values.get(SkyblockValues.ISLAND).map(Islands::id).filter("safari"::equals).isEmpty()) return;
        look();
        if (now.visit == null || !(fields.get("value") instanceof Long value)) return;
        now.visit = now.visit.caught(String.valueOf(fields.get("name")), mine, value,
                String.valueOf(fields.getOrDefault("by", "")));
        tracker.setLabel("open", now.server + "|" + now.visit.encode());
        show();
    }

    private void finish(long time) {
        var visit = now.visit;
        now.visit = null;
        now.server = "";
        tracker.removeLabel("open");
        if (visit.kinds().isEmpty()) return;
        var log = SafariLog.decode(tracker.label("visits").orElse(""));
        log.add(visit);
        tracker.setLabel("visits", log.encode());
        tracker.add("visits", 1);
        triggers.fire(Id.of("foraging.safari_ended"), Map.of("kinds", (long) visit.kinds().size(),
                "own", (long) visit.own().size(), "seconds", visit.seconds(), "value", visit.coins()));
        if (settings.get(SUMMARY) && visit.seconds() >= A_VISIT && time - visit.end() < STILL_NEWS) {
            alerts.line("Safari: " + SafariLog.result(visit), 6);
        }
    }

    private void show() {
        if (profileKnown()) visits.set((long) tracker.total("visits"));
        else visits.clear();
        var visit = now.visit;
        boolean there = visit != null && values.get(SkyblockValues.ISLAND).map(Islands::id).filter("safari"::equals).isPresent();
        if (!there) {
            groupKinds.clear();
            seconds.clear();
            coins.clear();
            card.clear();
            return;
        }
        groupKinds.set((long) visit.kinds().size());
        seconds.set(visit.seconds());
        if (visit.coins() < 0) coins.clear();
        else coins.set(visit.coins());
        card.set(new SafariVisitCard(visit));
    }

    @Override
    public String run(String input) {
        if (!input.isEmpty()) throw new IllegalArgumentException("Type /sbu safari for your last visits");
        return SafariLog.decode(tracker.label("visits").orElse("")).text((long) tracker.total("visits"), clock.millis());
    }
}
