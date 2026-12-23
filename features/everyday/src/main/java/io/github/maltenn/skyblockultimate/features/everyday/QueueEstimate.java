package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.TitleShown;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "everyday.queue", where = RegisterFeature.Where.HYPIXEL)
public final class QueueEstimate implements Feature {
    private static final AcrossWarps<QueueBook> BOOKS = new AcrossWarps<>(QueueBook::new);
    static final Setting<Boolean> ENABLED = Setting.toggle("everyday.queue.enabled", true);
    public static final Setting<Boolean> CARD = Setting.toggle("everyday.queue.card", true);
    public static final Setting<Boolean> LINE = Setting.toggle("everyday.queue.ready_line", true);
    public static final Setting<Boolean> SOUND = Setting.toggle("everyday.queue.ready_sound", true);
    public static final Setting<Long> MIN_WAIT = Setting.wholeNumber("everyday.queue.min_wait", 30, 0, 600);

    static final ValueKey<Long> POSITION = ValueKey.of("queue.position", Long.class);
    static final ValueKey<Long> ETA = ValueKey.of("queue.eta_seconds", Long.class);
    static final ValueKey<Double> SPEED = ValueKey.of("queue.per_minute", Double.class);
    static final ValueKey<Long> WAITED = ValueKey.of("queue.waited_seconds", Long.class);

    private QueueBook book;
    private Settings settings;
    private InstantSource clock;
    private Triggers triggers;
    private Alerts alerts;
    private Output<Long> position, eta, waited;
    private Output<Double> speed;
    private boolean skyblock;

    private static final class Output<T> {
        private final ValuePublisher<T> publisher;
        private T last;

        Output(FeatureContext context, ValueKey<T> key) {
            publisher = context.own(context.service(Values.class).publish(key));
        }

        void set(T value) {
            if (Objects.equals(last, value)) return;
            last = value;
            if (value == null) publisher.clear();
            else publisher.set(value);
        }
    }

    @Override public void activate(FeatureContext context) {
        var values = context.service(Values.class);
        settings = context.service(Settings.class);
        settings.get(CARD);
        settings.get(LINE);
        settings.get(SOUND);
        settings.get(MIN_WAIT);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        position = new Output<>(context, POSITION);
        eta = new Output<>(context, ETA);
        speed = new Output<>(context, SPEED);
        waited = new Output<>(context, WAITED);
        book = BOOKS.of(values);
        book.restart(clock.millis());
        context.own(() -> {
            if (settings.get(ENABLED)) book.stop(clock.millis());
            else BOOKS.forget(values);
        });

        var hud = context.service(Hud.class);
        context.own(hud.add(HudWidget.builder("everyday.queue").name("Queue")
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.TITLE),
                        Anchor.BOTTOM_CENTER, Anchor.TOP_CENTER, 0, 8, 1f))
                .takesTurns("combat.blaze_fire", 10).rows(1).show(Show.WHEN_ACTIVE)
                .activity(POSITION).happening(this::visible).content(this::content)
                .preview(ETA, 360L).preview(SPEED, 12.0).preview(WAITED, 180L).build()));
        context.own(settings.onChange(CARD, ignored -> hud.invalidate(context.featureId())));
        context.on(TitleShown.class, this::title);
        context.on(GameContextChanged.class, event -> {
            skyblock = event.current().onSkyblock();
            if (book.running()) update(clock.millis());
        });
        skyblock = context.gameContext().onSkyblock();
        if (book.running()) update(clock.millis());
        context.scheduler().every(20, () -> {
            if (book.running()) update(clock.millis());
        });
    }

    private void title(TitleShown event) {
        if (skyblock) return;
        long place = QueuePatterns.position(event.text());
        if (place <= 0) return;
        boolean started = book.seen(event.atMillis(), place);
        update(event.atMillis());
        if (started) triggers.fire(Id.of("everyday.queue_started"), Map.of("position", place));
    }

    private void update(long now) {
        var arrival = book.update(now, skyblock);
        var reading = book.reading(now);
        if (reading != null) {
            position.set(reading.position());
            waited.set(reading.waitedMillis() / 1000);
            speed.set(Math.round(reading.perMinute() * 10) / 10.0);
            eta.set(reading.etaMillis() == null ? null : reading.etaMillis() / 1000);
            return;
        }
        position.set(null);
        waited.set(null);
        speed.set(null);
        eta.set(null);
        if (arrival == null) return;
        long seconds = arrival.waitedMillis() / 1000;
        triggers.fire(Id.of("everyday.queue_done"),
                Map.of("first_position", arrival.firstPosition(), "waited", seconds));
        if (seconds < settings.get(MIN_WAIT)) return;
        if (settings.get(LINE)) alerts.line("You're in · waited " + duration(seconds), 5);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.BELL);
    }

    private boolean visible(ValueReader v) {
        return settings.get(CARD) && v.get(ETA).isPresent();
    }

    private Element content(ValueReader v) {
        if (!visible(v)) return Element.EMPTY;
        long seconds = v.get(ETA).orElseThrow();
        var rows = new ArrayList<Element>();
        rows.add(Ui.row("Time left", (seconds < 60 ? "" : "~") + duration(seconds)));
        double rate = v.get(SPEED).orElse(0.0);
        if (rate >= 0.1) {
            String places = rate == Math.floor(rate) ? Long.toString((long) rate) : Double.toString(rate);
            rows.add(Ui.row("Speed", places + "/min"));
        }
        rows.add(Ui.row("Time waited", duration(v.get(WAITED).orElse(0L))));
        return Ui.card(Ui.header("Queue"), rows);
    }

    private static String duration(long seconds) {
        if (seconds < 60) return "<1m";
        long minutes = seconds / 60;
        if (minutes < 60) return minutes + "m";
        return minutes / 60 + "h" + (minutes % 60 == 0 ? "" : " " + minutes % 60 + "m");
    }
}
