package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ServerHeartbeat;
import io.github.maltenn.skyblockultimate.api.skyblock.TitleShown;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The short waits of a Kuudra run, one at a time on the overview card: until the crates appear, until building
 * starts and, for the player who bought Human Cannonball, until Kuudra swallows them. Marks the pods inside.
 * The lengths are Athen's and IQ's, in server ticks.
 */
final class KuudraClocks {
    static final long SUPPLIES = 178, BUILD = 102, BLIND = 9;
    static final ValueKey<Double> SECONDS = ValueKey.of("combat.kuudra_countdown", Double.class);
    static final ValueKey<String> WHAT = ValueKey.of("combat.kuudra_countdown_to", String.class);
    private static final int CHOSEN = 0xFF55FF55, OTHER = 0x70FFFFFF;

    private final InstantSource clock;
    private final Settings settings;
    private final PlayerPosition player;
    private final Scheduler scheduler;
    private final ValuePublisher<Double> seconds;
    private final ValuePublisher<String> what;
    private final WorldShapes.Handle marks;
    private final TickCountdown countdown = new TickCountdown();
    private Subscription timer;
    private String running = "";
    /** Bought the cannonball and still outside; may meet the pods; saw the blindness already; pods are drawn. */
    private boolean cannonball, pods, blind, drawn;

    KuudraClocks(FeatureContext context) {
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        player = context.service(PlayerPosition.class);
        scheduler = context.scheduler();
        Values values = context.service(Values.class);
        seconds = context.own(values.publish(SECONDS));
        what = context.own(values.publish(WHAT));
        marks = context.own(context.service(WorldShapes.class).add(List.of()));
        context.on(ServerHeartbeat.class, countdown::accept);
        context.on(TitleShown.class, this::title);
        context.own(context.service(ChatPatterns.class).on(context.featureId(), KuudraPatterns.CANNONBALL, match -> {
            cannonball = true;
            blind = player.blinded();
            check();
        }));
        context.own(settings.onChange(KuudraOverview.CLOCKS, on -> {
            if (!on) stop();
        }));
        context.own(settings.onChange(KuudraOverview.PODS, ignored -> {
            if (drawn) draw(false);
            check();
        }));
    }

    /** What Elle says starts two of the waits. */
    void elle(String line) {
        if (KuudraPrePatterns.START.compiled().matcher(line).matches()) {
            cannonball = false;
            start("supplies", SUPPLIES);
        } else if (KuudraPatterns.COLLECTED.compiled().matcher(line).matches()) start("build", BUILD);
        else if (KuudraPatterns.SUPPLIES.compiled().matcher(line).matches()
                && "supplies".equals(current())) stop();
    }

    /** After every step of the run. */
    void step(String step, long tier) {
        pods = tier >= 3 && switch (step) {
            case "build", "eaten", "stun", "pods" -> true;
            default -> false;
        };
        if (step.equals("pods") || step.equals("dps") || step.equals("lair") || step.equals("done")) {
            // Somebody is inside, so nobody else is swallowed in this run.
            cannonball = false;
            stop();
        }
        check();
    }

    private void title(TitleShown shown) {
        if (!cannonball || !KuudraPatterns.CANNON_COUNT.compiled().matcher(shown.text().strip()).matches()) return;
        start("swallowed", 35 + 20L * Integer.parseInt(shown.text().strip()));
    }

    private String current() {
        return countdown.running() ? running : "";
    }

    private void start(String kind, long ticks) {
        if (!settings.get(KuudraOverview.CLOCKS)) return;
        countdown.start(ticks, clock.millis());
        running = kind;
        what.set(kind);
        update();
        check();
    }

    private void stop() {
        countdown.stop();
        seconds.clear();
        what.clear();
        check();
    }

    private void check() {
        boolean wanted = countdown.running() || cannonball || pods && !settings.get(KuudraOverview.PODS).equals("off");
        if (wanted && timer == null) timer = scheduler.every(2, this::update);
        else if (!wanted && timer != null) {
            timer.close();
            timer = null;
        }
        if (!wanted && drawn) draw(false);
    }

    private void update() {
        if (cannonball) {
            boolean now = player.blinded();
            // The view goes dark just before the player is inside. It corrects a late or missing title.
            boolean fell = now && !blind;
            blind = now;
            if (fell) start("swallowed", BLIND);
        }
        if (countdown.running()) {
            long left = countdown.left(clock.millis());
            if (left == 0) stop();
            else seconds.set(left / 20.0);
        }
        boolean mark = pods && !settings.get(KuudraOverview.PODS).equals("off")
                && player.feet().filter(KuudraPod::inside).isPresent();
        if (mark && cannonball) {
            cannonball = false;
            stop();
        }
        if (mark != drawn) draw(mark);
    }

    private void draw(boolean on) {
        drawn = on;
        if (!on) {
            marks.set(List.of());
            return;
        }
        String choice = settings.get(KuudraOverview.PODS);
        var shapes = new ArrayList<Shape>();
        for (var pod : KuudraPod.values()) {
            boolean mine = choice.equals("any") || pod.name().toLowerCase(Locale.ROOT).equals(choice);
            shapes.add(new Shape.Outline(pod.box, mine ? CHOSEN : OTHER, false, false));
            if (mine && !choice.equals("any")) shapes.add(new Shape.Outline(pod.aim, CHOSEN, true, false));
        }
        marks.set(shapes);
    }
}
