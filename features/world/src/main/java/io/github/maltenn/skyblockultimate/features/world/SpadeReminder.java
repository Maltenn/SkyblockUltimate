package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaBurrows.*;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import java.time.InstantSource;
import java.util.Map;
import java.util.function.Supplier;

/** One lobby-local deadline. Only a known fight can postpone the route check. */
final class SpadeReminder {
    private final FeatureContext context;
    private final Settings settings;
    private final Values values;
    private final InstantSource clock;
    private final ValuePublisher<Boolean> due;
    private final Supplier<String> recommendation;
    private Subscription timer, demand;
    private int length;
    private long deadline, dugAt;
    private String creature;
    private boolean waiting;

    SpadeReminder(FeatureContext context, Supplier<String> recommendation) {
        this.context = context;
        this.recommendation = recommendation;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        due = context.own(values.publish(SPADE_DUE));
        context.own(settings.onChange(SPADE_REMINDER, ignored -> reset()));
        context.own(values.observe(DianaRare.OWNER, ignored -> {
            if (waiting) resume();
        }));
        context.on(MobsUpdated.class, ignored -> {
            if (waiting && demand != null) resume();
        });
    }

    void mob(String name) {
        creature = name;
        dugAt = clock.millis();
        if (timer != null) watch();
        else due.clear();
    }

    void finish(int steps) {
        if (!settings.get(SPADE_REMINDER) || values.get(CAST_FROM).isPresent()) return;
        length = steps;
        long now = clock.millis();
        deadline = now + 60_000;
        if (creature != null && now - dugAt <= 1500) watch();
        timer = context.scheduler().after(30, this::resume);
    }

    private void watch() {
        if (demand == null) demand = context.service(Mobs.class).need();
    }

    private boolean fighting() {
        if (values.get(DianaRare.OWNER).filter("own"::equals).isPresent()) return true;
        if (demand == null) return false;
        for (var mob : context.service(Mobs.class).nearby()) {
            if (creature != null && same(mob.name(), creature) && mob.health().orElse(1) > 0
                    && (mob.ownedByPlayer() || mob.spawnedBy().isEmpty())) return true;
        }
        return false;
    }

    /**
     * The dig line names the plain creature. Its tag can add a tier ("Exalted Minotaur", SBO DianaMobDetect.kt),
     * and the lynxes have names of their own (Skysoft EventFeatureConfig.kt).
     */
    private static boolean same(String tag, String creature) {
        if (creature.regionMatches(true, 0, "Siamese Lynx", 0, 12)) {
            return ends(tag, "Siamese Lynx") || ends(tag, "Siamese Lynxes") || ends(tag, "Bagheera") || ends(tag, "Azrael");
        }
        return ends(tag, creature);
    }

    private static boolean ends(String tag, String name) {
        int at = tag.length() - name.length();
        return at >= 0 && tag.regionMatches(true, at, name, 0, name.length()) && (at == 0 || tag.charAt(at - 1) == ' ');
    }

    private void resume() {
        long left = deadline - clock.millis();
        if (left <= 0) {
            reset();
        } else if (fighting()) {
            if (!waiting) {
                waiting = true;
                timer = context.scheduler().after((int) ((left + 49) / 50), this::reset);
            }
        } else {
            reset();
            String action = recommendation.get();
            if (action == null) return;
            due.set(true);
            context.service(Triggers.class).fire(SPADE_TRIGGER, length == 0 ? Map.of() : Map.of("length", length));
            Alerts alerts = context.service(Alerts.class);
            alerts.line("Chain done · " + action, 3);
            if (settings.get(SPADE_SOUND)) alerts.sound(Alerts.Sound.PING);
        }
    }

    void cancel() {
        waiting = false;
        if (timer != null) timer.close();
        if (demand != null) demand.close();
        timer = demand = null;
        due.clear();
    }

    void reset() {
        cancel();
        creature = null;
    }
}
