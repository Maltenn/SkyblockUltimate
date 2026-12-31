package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ActionBarReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.HeadStand;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The Year of the Seal's Bouncy Beach Ball: your own ball's bounces, where it comes down, and the Fishy Treats it
 * paid. Nothing is read or shown until the game says that a ball of yours is up.
 */
@RegisterFeature(id = "everyday.beach_ball")
public final class BeachBall implements Feature {
    private static final String ID = "everyday.beach_ball";
    public static final Setting<Boolean> LANDING = Setting.toggle(ID + ".landing", true);
    public static final Setting<Boolean> FULL_LINE = Setting.toggle(ID + ".full_line", true);

    /** From here on a ball pays its full 20 treats (docs/game/guides/events-calendar.md). */
    static final int FULL = 40;
    static final long RESULT_MS = 30_000;
    private static final long GIANT_MS = 60_000;
    /** A giant ball without a result line, for example because the player left it. */
    private static final long GIANT_END_MS = 75_000;
    private static final long FIND_MS = 5_000;
    /** Reads without the ball before it counts as gone, about three seconds. */
    private static final int GONE_READS = 15;
    /** The action bar repeats at least this often while it counts. */
    private static final long BAR_MS = 3_000;
    private static final double START_RANGE = 8;
    private static final long START_AGE = 100;
    /** The catch counts within about half a block; the ring is a little larger than that. */
    private static final double CATCH = 0.5;
    private static final double RING = 0.6;
    private static final int GREEN = 0xFF7BE87B, BLUE = 0xFF7AA2F7;

    static final ValueKey<Boolean> UP = ValueKey.of("beach_ball.up", Boolean.class);
    static final ValueKey<Boolean> GIANT = ValueKey.of("beach_ball.giant", Boolean.class);
    static final ValueKey<Long> BOUNCES = ValueKey.of("beach_ball.bounces", Long.class);
    static final ValueKey<Long> SECONDS_LEFT = ValueKey.of("beach_ball.seconds_left", Long.class);
    static final ValueKey<Long> BEST = ValueKey.of("beach_ball.best", Long.class);
    /** Only for a short while after a ball. */
    static final ValueKey<Long> LAST_BOUNCES = ValueKey.of("beach_ball.last_bounces", Long.class);
    static final ValueKey<Long> LAST_TREATS = ValueKey.of("beach_ball.last_treats", Long.class);
    static final ValueKey<Long> BALLS = ValueKey.of("beach_ball.balls", Long.class);
    static final ValueKey<Long> TREATS = ValueKey.of("beach_ball.treats", Long.class);
    static final ValueKey<Long> TREATS_TOTAL = ValueKey.of("beach_ball.treats_total", Long.class);
    static final ValueKey<Double> TREATS_PER_HOUR = ValueKey.of("beach_ball.treats_per_hour", Double.class);
    static final ValueKey<Long> WORTH = ValueKey.of("beach_ball.worth", Long.class);

    private final Map<ValueKey<?>, ValuePublisher<?>> out = new HashMap<>();
    private InstantSource clock;
    private Settings settings;
    private Values values;
    private Mobs mobs;
    private PlayerPosition player;
    private Tracker tracker;
    private Prices prices;
    private Alerts alerts;
    private Triggers triggers;
    private WorldShapes.Handle shapes;
    private Subscription need;

    private boolean up;
    private boolean giant;
    private long started;
    private BeachBallFlight flight;
    private int ball;
    private boolean found;
    private int missing;
    private long reads;
    private final ArrayDeque<Double> heights = new ArrayDeque<>();
    private long resultUntil;
    /** The game's own count from the action bar, below zero without one, and when it last stood there. */
    private long bar = -1;
    private long barAt;
    private Subscription barReads;
    private FeatureContext context;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        prices = context.service(Prices.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        for (ValueKey<?> key : List.of(UP, GIANT, BOUNCES, SECONDS_LEFT, BEST, LAST_BOUNCES, LAST_TREATS, BALLS, TREATS,
                TREATS_TOTAL, TREATS_PER_HOUR, WORTH)) {
            out.put(key, context.own(values.publish(key)));
        }
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own((Subscription) this::release);
        var chat = context.service(ChatPatterns.class);
        var owner = context.featureId();
        context.own(chat.on(owner, BeachBallPatterns.START, match -> start(match.group("giant") != null)));
        context.own(chat.on(owner, BeachBallPatterns.RESULT, match -> result(match, false)));
        context.own(chat.on(owner, BeachBallPatterns.GIANT_RESULT, match -> result(match, true)));
        context.on(MobsUpdated.class, event -> {
            if (need == null) return;
            if (event.self().isEmpty()) stop();
            else read();
        });
        context.own(settings.onChange(LANDING, on -> {
            if (!on) shapes.set(List.of());
        }));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> totals()));
        context.own(tracker.onReset(this::totals));
        context.scheduler().every(20, this::second);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Beach Ball")
                .takesTurns("everyday.mayor", 30).rows(2).show(Show.WHEN_ACTIVE).activity(BOUNCES, LAST_TREATS)
                .happening(v -> v.get(UP).isPresent() || v.get(LAST_TREATS).isPresent())
                .content(BeachBall::content)
                .preview(UP, true).preview(BOUNCES, 27L).preview(BEST, 61L).preview(BALLS, 9L)
                .preview(TREATS, 132L).build()));
    }

    private void start(boolean big) {
        // Somebody's giant ball beside yours does not end the count of your own.
        if (big && up && !giant && found) return;
        stop();
        up = true;
        giant = big;
        started = clock.millis();
        resultUntil = 0;
        flight = new BeachBallFlight();
        need = mobs.need();
        barReads = context.on(ActionBarReceived.class, event -> bar(event.text()));
        set(LAST_BOUNCES, null);
        set(LAST_TREATS, null);
        set(UP, true);
        set(GIANT, big);
        if (big) set(SECONDS_LEFT, GIANT_MS / 1000);
        totals();
    }

    /** What the game counts is right in a crowd and for a ball we lost sight of; the flight is only a fallback. */
    private void bar(String text) {
        var match = BeachBallPatterns.BAR.compiled().matcher(text);
        if (!match.matches()) return;
        bar = Long.parseLong(match.group("bounces").replace(",", ""));
        barAt = clock.millis();
        count();
    }

    private boolean barCounts() {
        return bar >= 0 && clock.millis() - barAt < BAR_MS;
    }

    private long bounces() {
        return bar >= 0 ? bar : flight.bounces();
    }

    private void count() {
        long now = bounces();
        long before = values.get(BOUNCES).orElse(0L);
        set(BOUNCES, now);
        if (!giant && before < FULL && now >= FULL && settings.get(FULL_LINE)) {
            alerts.line(FULL + " bounces · full 20 Fishy Treats", 3);
        }
    }

    private void result(TextMatch match, boolean big) {
        long bounces = match.number("bounces");
        long treats = match.number("treats");
        if (up && giant == big) stop();
        tracker.count("balls", 1);
        tracker.count("treats", treats);
        // A giant ball's bounces are everybody's.
        if (!big && bounces > tracker.total("best")) tracker.replace("best", bounces);
        resultUntil = clock.millis() + RESULT_MS;
        set(LAST_BOUNCES, bounces);
        set(LAST_TREATS, treats);
        totals();
        triggers.fire(Id.of("beach_ball.done"), Map.of("bounces", bounces, "treats", treats, "giant", big,
                "session", Math.round(tracker.session("treats"))));
    }

    private void stop() {
        release();
        if (barReads != null) barReads.close();
        barReads = null;
        bar = -1;
        if (!up) return;
        up = false;
        found = false;
        flight = null;
        missing = 0;
        heights.clear();
        shapes.set(List.of());
        for (ValueKey<?> key : List.of(UP, GIANT, BOUNCES, SECONDS_LEFT)) set(key, null);
    }

    private void release() {
        if (need == null) return;
        var old = need;
        need = null;
        old.close();
    }

    private void read() {
        reads++;
        Vec3 feet = player.feet().or(mobs::player).orElse(null);
        if (feet == null) return;
        // The ground under a jump: the lowest of the last reads.
        heights.addLast(feet.y());
        if (heights.size() > 4) heights.removeFirst();
        double floor = heights.stream().mapToDouble(Double::doubleValue).min().orElse(feet.y());
        HeadStand seen = find(feet);
        if (seen == null) {
            shapes.set(List.of());
            if (barCounts()) return;
            if (found ? ++missing >= GONE_READS : clock.millis() - started > FIND_MS) {
                if (giant) release(); // Its time runs on without a count.
                else stop();
            }
            return;
        }
        found = true;
        missing = 0;
        ball = seen.id();
        flight.read(seen.ageTicks().orElse(reads * 4), seen.position(), floor);
        count();
        mark(feet, floor);
    }

    /** Your ball. At first the newest one beside you: every other ball in the crowd is older or farther away. */
    private HeadStand find(Vec3 feet) {
        var balls = mobs.heads().stream().filter(stand -> BeachBallSkins.is(stand.texture(), giant)).toList();
        if (found) {
            Optional<HeadStand> same = balls.stream().filter(stand -> stand.id() == ball).findFirst();
            if (same.isPresent()) return same.get();
        } else {
            return balls.stream().filter(stand -> stand.ageTicks().orElse(0) <= START_AGE)
                    .filter(stand -> stand.position().distanceTo(feet) <= START_RANGE)
                    .min(Comparator.comparingDouble(stand -> stand.position().distanceTo(feet))).orElse(null);
        }
        return null;
    }

    private void mark(Vec3 feet, double floor) {
        // The way of a giant ball depends on whoever hits it; SkyHanni leaves it out too.
        var landing = giant || !settings.get(LANDING) ? Optional.<Vec3>empty() : flight.landing(floor);
        if (landing.isEmpty()) {
            shapes.set(List.of());
            return;
        }
        Vec3 spot = landing.get();
        boolean there = Math.hypot(spot.x() - feet.x(), spot.z() - feet.z()) <= CATCH;
        int colour = there ? GREEN : BLUE;
        var drawn = new ArrayList<Shape>();
        drawn.add(new Shape.Round(spot.add(0, .05, 0), RING, colour, false));
        drawn.add(new Shape.Label(spot.add(0, .5, 0), Long.toString(bounces()), colour, false, false));
        shapes.set(drawn);
    }

    private void second() {
        long now = clock.millis();
        if (up && giant) {
            if (now - started >= GIANT_END_MS) stop();
            else set(SECONDS_LEFT, Math.max(0, (GIANT_MS - (now - started) + 999) / 1000));
        }
        // No reads arrive at all: the ball cannot be followed.
        if (up && !giant && !found && !barCounts() && now - started > FIND_MS * 2) stop();
        if (resultUntil != 0 && now >= resultUntil) {
            resultUntil = 0;
            set(LAST_BOUNCES, null);
            set(LAST_TREATS, null);
        }
        if (up || resultUntil != 0) totals();
    }

    private void totals() {
        number(BEST, tracker.total("best"));
        number(BALLS, tracker.session("balls"));
        number(TREATS, tracker.session("treats"));
        number(TREATS_TOTAL, tracker.total("treats"));
        double rate = tracker.perHour("treats");
        set(TREATS_PER_HOUR, rate > 0 ? (Double) (double) Math.round(rate) : null);
        number(WORTH, tracker.session("treats") * prices.worthOf("FISHY_TREAT").orElse(0));
    }

    private void number(ValueKey<Long> key, double amount) {
        long whole = Math.round(amount);
        set(key, whole > 0 ? (Long) whole : null);
    }

    @SuppressWarnings("unchecked")
    private <T> void set(ValueKey<T> key, Object value) {
        var publisher = (ValuePublisher<T>) out.get(key);
        if (value == null) publisher.clear();
        else publisher.set((T) value);
    }

    static Element content(ValueReader values) {
        boolean up = values.get(UP).isPresent();
        boolean big = values.get(GIANT).orElse(false);
        var last = values.get(LAST_TREATS);
        if (!up && last.isEmpty()) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        Element chip = Element.EMPTY;
        if (up) {
            var count = values.get(BOUNCES);
            values.get(SECONDS_LEFT).ifPresent(left -> rows.add(Ui.row("Time left", left + "s")));
            // Following it can fail in a crowd; the result line still counts then.
            if (big) count.ifPresent(n -> rows.add(Ui.row("Bounces", Long.toString(n))));
            else {
                long n = count.orElse(0L);
                rows.add(Ui.row("Bounces", n < FULL ? n + "/" + FULL : Long.toString(n)));
                if (n >= FULL) chip = Ui.chip("Full treats", Tone.SUCCESS);
                values.get(BEST).ifPresent(best -> rows.add(Ui.row("Best", best + " bounces")));
            }
        } else {
            long n = values.get(LAST_BOUNCES).orElse(0L);
            rows.add(Ui.row(n + (n == 1 ? " bounce" : " bounces"), treats(last.get()), Tone.SUCCESS));
        }
        long treats = values.get(TREATS).orElse(0L);
        long balls = values.get(BALLS).orElse(0L);
        if (balls > 0) {
            double rate = values.get(TREATS_PER_HOUR).orElse(0.0);
            rows.add(Ui.row("Session", treats(treats) + Ui.perHour(rate, Format.shortNumber(rate))));
            if (balls > 1) rows.add(Ui.row("Per ball", Format.shortNumber((double) treats / balls) + " treats"));
            values.get(WORTH).ifPresent(coins -> rows.add(Ui.row("Worth", Format.shortNumber(coins) + " coins")));
        }
        return Ui.card(Ui.header(big ? "Giant Beach Ball" : "Beach Ball", chip), rows);
    }

    private static String treats(long n) {
        return n + (n == 1 ? " treat" : " treats");
    }
}
