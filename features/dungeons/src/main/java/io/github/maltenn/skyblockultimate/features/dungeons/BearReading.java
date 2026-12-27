package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.BlockChanges;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;

/**
 * How far the F4 fight is from its Spirit Bear, from the lamps of the room. Runs for whoever needs it, so the boss phases
 * do not depend on the switch of {@link SpiritBear}.
 */
final class BearReading implements Feature {
    static final SharedReading<BearReading> READING = new SharedReading<>(BearReading::new);
    /** The bear was called, as its number in this fight. */
    static final ValueKey<Long> CALLED = ValueKey.of("dungeons.bear_called_count", Long.class);
    /** The words for a card. */
    static final ValueKey<String> TEXT = ValueKey.of("dungeons.bear_text", String.class);

    private FeatureContext context;
    private Settings settings;
    private InstantSource time;
    private BlockChanges blocks;
    private ValuePublisher<String> state, text;
    private ValuePublisher<Long> kills, needed, rest, called;
    private ValuePublisher<Double> seconds;
    private Subscription watch, task;
    private RunClock run = new RunClock();
    private TickClock clock = new TickClock();
    private BearLamps lamps = new BearLamps();
    private boolean ended, fighting, up;
    private long anchor, delay;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        time = context.service(InstantSource.class);
        blocks = context.service(BlockChanges.class);
        var values = context.service(Values.class);
        state = context.own(values.publish(SpiritBear.STATE));
        kills = context.own(values.publish(SpiritBear.KILLS));
        needed = context.own(values.publish(SpiritBear.NEEDED));
        rest = context.own(values.publish(SpiritBear.REST));
        seconds = context.own(values.publish(SpiritBear.SECONDS));
        text = context.own(values.publish(TEXT));
        called = context.own(values.publish(CALLED));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, m -> {
            if ("Thorn".equals(m.group("boss"))) begin(true);
        }));
        context.own(chat.on(context.featureId(), SplitCues.END, m -> {
            stop();
            ended = true;
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        context.on(ConnectionSample.class, sample -> {
            if (sample.fresh()) reset();
            clock.accept(sample, time.millis());
        });
        context.on(ServerHeartbeat.class, beat -> clock.accept(beat, time.millis()));
        context.on(BlockChanged.class, this::change);
        context.on(SidebarChanged.class, event -> sidebar(DungeonText.lines(event.sidebar())));
        sidebar(DungeonText.lines(context.service(SkyblockState.class).sidebar()));
    }

    private void sidebar(List<String> lines) {
        boolean known = run.floor() != null;
        if (run.update(lines) && known) {
            stop();
            ended = false;
        }
        if (run.floor() == null) return;
        if ("F4".equals(run.floor()) || "M4".equals(run.floor())) begin(false);
        else if (watch != null) stop();
    }

    private void begin(boolean greeting) {
        if (ended || !blocks.available()) return;
        String floor = run.floor();
        if (floor != null && !"F4".equals(floor) && !"M4".equals(floor)) return;
        if (watch == null) watch = context.own(blocks.watch(BearLamps.IDS));
        lamps.floor(floor);
        if (greeting) {
            lamps.greeting();
            fighting = true;
        }
        update();
    }

    private void change(BlockChanged event) {
        if (watch == null) return;
        if (!blocks.available()) {
            stop();
            return;
        }
        long previous = lamps.count();
        if (!lamps.change(event)) return;
        fighting = true;
        if (!lamps.called()) {
            cancel();
        } else if (previous != lamps.count()) {
            anchor = event.atMillis();
            delay = settings.get(SpiritBear.SPAWN_TICKS);
            clock.since(anchor, anchor);
            task = context.scheduler().every(1, this::update);
            context.service(Triggers.class).fire(Id.of("dungeon.bear_called"),
                    Map.of("seconds", delay / 20.0, "count", lamps.count()));
            called.set(lamps.count());
        }
        update();
    }

    private void update() {
        if (!fighting) return;
        if (!blocks.available()) {
            stop();
            return;
        }
        kills.set((long) lamps.kills());
        if (lamps.needed() > 0) needed.set((long) lamps.needed());
        if (lamps.rest() > 0) rest.set((long) lamps.rest());
        else rest.clear();
        if (!lamps.called()) {
            state.set("kills");
            show(lamps.kills() == 0 ? null : lamps.progress());
        } else if (!up) {
            var reading = clock.since(anchor, time.millis());
            double left = (delay - reading.ticks()) / 20.0;
            if (left > 0) {
                state.set("spawning");
                seconds.set(left);
                boolean measured = reading.source() == TickClock.Source.EXACT || reading.source() == TickClock.Source.SERVER;
                show("in " + (measured ? "" : "~") + duration(left));
                return;
            }
            cancel();
            up = true;
            state.set("up");
            context.service(Triggers.class).fire(Id.of("dungeon.bear_spawned"), Map.of("count", lamps.count()));
        }
        if (up) show("up");
    }

    static String duration(double seconds) {
        long tenths = Math.round(seconds * 10);
        return tenths / 10 + "." + tenths % 10 + "s";
    }

    private void show(String next) {
        if (next == null) text.clear();
        else text.set(next);
    }

    private void cancel() {
        if (task != null) task.close();
        task = null;
        up = false;
        seconds.clear();
    }

    private void stop() {
        cancel();
        if (watch != null) watch.close();
        watch = null;
        fighting = false;
        lamps = new BearLamps();
        clock = new TickClock();
        state.clear();
        kills.clear();
        needed.clear();
        rest.clear();
        text.clear();
        called.clear();
    }

    private void reset() {
        stop();
        run = new RunClock();
        ended = false;
    }
}
