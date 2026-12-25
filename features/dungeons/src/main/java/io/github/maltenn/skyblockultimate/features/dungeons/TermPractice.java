package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;
import java.util.random.RandomGenerator;

@RegisterFeature(id = "dungeons.term_practice", where = RegisterFeature.Where.ALWAYS)
public final class TermPractice implements Feature {
    private static final String ID = "dungeons.term_practice";
    public static final Setting<Long> PING = Setting.wholeNumber(ID + ".ping", 0, 0, 500);
    public static final Setting<Long> JITTER = Setting.wholeNumber(ID + ".jitter", 0, 0, 100);
    public static final Setting<Long> SPEED = Setting.wholeNumber(ID + ".melody_speed", 10, 4, 20);
    public static final Setting<Boolean> MARKS = Setting.toggle(ID + ".marks", true);
    public static final Setting<Boolean> LINE = Setting.toggle(ID + ".best_line", true);
    private static final Setting<String> TIMES = Setting.text(ID + ".practice_times", "");

    public static final Id OPEN = Id.of(ID + "_open");
    public static final Id DONE = Id.of("dungeon.practice_done");
    public static final Id BEST = Id.of("dungeon.practice_best");
    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("dungeon.practice_open", Boolean.class);
    public static final ValueKey<String> LAST = ValueKey.of("dungeon.practice_last", String.class);
    public static final ValueKey<Double> SECONDS = ValueKey.of("dungeon.practice_seconds", Double.class);
    public static final ValueKey<Long> MISSES = ValueKey.of("dungeon.practice_misses", Long.class);

    private final Map<String, ValuePublisher<Double>> bests = new HashMap<>();
    private ValuePublisher<Boolean> open;
    private ValuePublisher<String> last;
    private ValuePublisher<Double> seconds;
    private ValuePublisher<Long> misses;
    private Settings settings;
    private PracticeBook book;
    private Triggers triggers;
    private FeatureContext context;
    private Subscription screen;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        book = new PracticeBook(settings.get(TIMES));
        var values = context.service(Values.class);
        open = context.own(values.publish(ACTIVE));
        open.set(false);
        last = context.own(values.publish(LAST));
        seconds = context.own(values.publish(SECONDS));
        misses = context.own(values.publish(MISSES));
        for (String id : PracticeCommand.WORDS) {
            if (id.equals("random")) continue;
            var publisher = context.own(values.publish(ValueKey.of("dungeon.practice_best_" + id, Double.class)));
            bests.put(id, publisher);
            long best = book.history(id).best();
            if (best > 0) publisher.set(best / 1000.0);
        }
        // One owner for the current screen, without retaining every past session.
        context.own((Subscription) () -> { if (screen != null) screen.close(); });
        context.own(triggers.listen(OPEN, this::show));
    }

    private void show(Map<String, Object> fields) {
        if (screen != null) return;
        String request = fields.getOrDefault("terminal", "").toString();
        if (!request.isEmpty() && !PracticeCommand.WORDS.contains(request)) return;
        int ping = fields.get("ping") instanceof Number n ? n.intValue() : settings.get(PING).intValue();
        if (ping < 0 || ping > 500) return;
        var session = new PracticeSession(context.service(InstantSource.class)::millis, RandomGenerator.getDefault(),
                settings.get(SPEED).intValue(), ping, settings.get(JITTER).intValue(), this::finish,
                reaction -> TermSounds.play(context, reaction));
        session.start(request);
        var model = new PracticeMenu(session, book, () -> settings.get(MARKS),
                () -> settings.set(MARKS, !settings.get(MARKS)), this::reset, () -> {
            screen = null;
            open.set(false);
        });
        context.service(ClientMenus.class).open(context.featureId(), model).ifPresent(handle -> {
            screen = handle;
            open.set(true);
        });
    }

    private void reset() {
        book.reset();
        settings.set(TIMES, "");
        bests.values().forEach(ValuePublisher::clear);
        last.clear();
        seconds.clear();
        misses.clear();
    }

    private void finish(PracticeSession.Run run) {
        var result = book.record(run.id(), run.ms(), run.clicks(), run.optimal());
        settings.set(TIMES, book.save());
        double time = run.ms() / 1000.0;
        if (result.previous() != result.best()) bests.get(run.id()).set(time);
        last.set(run.id());
        seconds.set(time);
        misses.set((long) run.misses());
        triggers.fire(DONE, Map.of("terminal", run.id(), "seconds", time, "clicks", run.clicks(),
                "best_clicks", run.optimal(), "misses", run.misses(), "ping", run.ping()));
        if (result.improved()) {
            triggers.fire(BEST, Map.of("terminal", run.id(), "seconds", time, "previous", result.previous() / 1000.0));
            if (settings.get(LINE)) context.service(Alerts.class).line(
                    run.label() + " " + PracticeMenu.duration(run.ms()) + " · best", 3);
        }
    }
}
