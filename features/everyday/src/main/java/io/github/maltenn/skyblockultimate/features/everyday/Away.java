package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.Map;

@RegisterFeature(id = "everyday.away", where = RegisterFeature.Where.HYPIXEL)
public final class Away implements Feature {
    private static final AcrossWarps<AwayBook> BOOKS = new AcrossWarps<>(AwayBook::new);
    static final Setting<Boolean> ENABLED = Setting.toggle("everyday.away.enabled", true);
    public static final Setting<Boolean> LINE = Setting.toggle("everyday.away.line", true);
    public static final Setting<Long> MINIMUM = Setting.wholeNumber("everyday.away.min_seconds", 30, 5, 600).onlyIf(LINE);
    public static final Setting<Boolean> RETRY = Setting.toggle("everyday.away.retry_line", false);

    static final ValueKey<String> KIND = ValueKey.of("away.kind", String.class);
    static final ValueKey<Long> SECONDS = ValueKey.of("away.seconds", Long.class);
    static final ValueKey<Long> LAST = ValueKey.of("away.last_seconds", Long.class);
    static final ValueKey<Long> LIMBOS = ValueKey.of("away.limbo_count", Long.class);
    static final ValueKey<Long> LIMBO_TIME = ValueKey.of("away.limbo_seconds", Long.class);
    static final ValueKey<Long> KICKS = ValueKey.of("away.kick_count", Long.class);
    static final ValueKey<Long> KICK_TIME = ValueKey.of("away.kick_seconds", Long.class);
    static final ValueKey<Long> BEST = ValueKey.of("away.longest_limbo", Long.class);

    private AwayBook book;
    private InstantSource clock;
    private Settings settings;
    private Values values;
    private Alerts alerts;
    private Triggers triggers;
    private Tracker tracker;
    private ValuePublisher<String> kind;
    private ValuePublisher<Long> seconds, last, limbos, limboTime, kicks, kickTime, best;
    private boolean skyblock;

    @Override public void activate(FeatureContext context) {
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        settings.get(LINE);
        settings.get(MINIMUM);
        settings.get(RETRY);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        book = BOOKS.of(values);
        kind = context.own(values.publish(KIND));
        seconds = context.own(values.publish(SECONDS));
        last = context.own(values.publish(LAST));
        limbos = context.own(values.publish(LIMBOS));
        limboTime = context.own(values.publish(LIMBO_TIME));
        kicks = context.own(values.publish(KICKS));
        kickTime = context.own(values.publish(KICK_TIME));
        best = context.own(values.publish(BEST));

        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), AwayPatterns.KICKED, ignored -> message()));
        context.own(chat.on(context.featureId(), AwayPatterns.JOIN_PROBLEM, ignored -> message()));
        context.own(values.observe(SkyblockValues.LIMBO, ignored -> update()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> profile()));
        context.on(GameContextChanged.class, event -> {
            skyblock = event.current().onSkyblock();
            update();
            profile();
        });
        context.own(() -> {
            if (settings.get(ENABLED)) book.stop(clock.millis());
            else BOOKS.forget(values);
        });
        skyblock = context.gameContext().onSkyblock();
        update();
        profile();
        context.scheduler().every(20, () -> {
            if (book.running()) update();
        });
    }

    private void message() {
        book.message(clock.millis(), skyblock);
        update();
    }

    private void update() {
        long now = clock.millis();
        boolean limbo = values.get(SkyblockValues.LIMBO).isPresent();
        // The location value arrives just before the matching context change.
        book.location(now, limbo, skyblock && !limbo);
        if (book.kind() == null) {
            kind.clear();
            seconds.clear();
        } else {
            kind.set(book.kind());
            seconds.set(book.seconds(now));
        }
        if (book.last() != null) last.set(book.last().seconds());
        for (var change = book.poll(); change != null; change = book.poll()) {
            var stay = change.ended();
            if (stay == null) triggers.fire(Id.of("everyday.away_started"), Map.of("kind", change.kind()));
            else triggers.fire(Id.of("everyday.away_ended"), Map.of("kind", stay.kind(),
                    "seconds", stay.seconds(), "count", stay.count()));
        }
        if (!skyblock && book.retry(now) && settings.get(RETRY)) alerts.asked("Try SkyBlock again", 4);
    }

    private void profile() {
        if (!skyblock || values.get(SkyblockValues.PROFILE_ID).isEmpty()) {
            limbos.clear();
            limboTime.clear();
            kicks.clear();
            kickTime.clear();
            best.clear();
            return;
        }
        long previous = AwayBook.longest(tracker.label("longest_limbo").orElse("0"));
        long longest = previous;
        var stays = book.take();
        for (var stay : stays) {
            boolean limbo = stay.kind().equals(AwayBook.LIMBO);
            tracker.add(limbo ? "limbo" : "kicks", 1);
            tracker.add(limbo ? "limbo_seconds" : "kick_seconds", stay.seconds());
            if (limbo) longest = Math.max(longest, stay.seconds());
        }
        if (longest > previous) tracker.setLabel("longest_limbo", Long.toString(longest));
        limbos.set((long) tracker.total("limbo"));
        limboTime.set((long) tracker.total("limbo_seconds"));
        kicks.set((long) tracker.total("kicks"));
        kickTime.set((long) tracker.total("kick_seconds"));
        best.set(longest);
        if (!stays.isEmpty() && settings.get(LINE)) {
            String line = AwayBook.line(stays, previous, settings.get(MINIMUM));
            if (!line.isEmpty()) alerts.line(line, 4);
        }
    }
}
