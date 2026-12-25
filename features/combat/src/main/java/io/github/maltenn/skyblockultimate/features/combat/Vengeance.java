package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ServerHeartbeat;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.features.combat.DaggerAdvice.Attunement;
import io.github.maltenn.skyblockultimate.features.combat.DaggerAdvice.Dagger;
import io.github.maltenn.skyblockultimate.features.combat.DaggerAdvice.DaggerLine;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Burning Vengeance on your own Inferno Demonlord. A hit with the fire dagger strikes again six seconds later, but
 * only if the shield asks for another attunement by then. Counts from your first hit on a new fire shield.
 */
final class Vengeance {
    static final ValueKey<Double> SECONDS = ValueKey.of("slayer.blaze_vengeance", Double.class);
    static final ValueKey<Boolean> READY = ValueKey.of("slayer.blaze_vengeance_ready", Boolean.class);
    /** Six seconds: the dagger's own text (Skysoft items.json, FIREDUST_DAGGER). That they run from the first hit is Athen's. */
    static final long DELAY = 120;
    /** Without the boss's tag for this long, the fight is over. */
    private static final long GONE_MILLIS = 2000;

    private static final class Strike {
        final Attunement on;
        final TickCountdown left;
        boolean switched;

        Strike(Attunement on, TickCountdown left) {
            this.on = on;
            this.left = left;
        }
    }

    private record Line(boolean immune, Attunement need, long hits) {}

    private final InstantSource clock;
    private final Values values;
    private final Settings settings;
    private final Scheduler scheduler;
    private final ValuePublisher<Double> seconds;
    private final ValuePublisher<Boolean> ready;
    /** Oldest first. A quick player starts the second before the first strikes. */
    private final List<Strike> strikes = new ArrayList<>(2);
    private Subscription timer;
    private long latest = -1;
    private int boss = -1;
    private Attunement shield;
    /** The player's first hit on this shield is still to come. */
    private boolean fresh;
    private long seenAt;

    Vengeance(FeatureContext context) {
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        scheduler = context.scheduler();
        seconds = context.own(values.publish(SECONDS));
        ready = context.own(values.publish(READY));
        context.on(ServerHeartbeat.class, beat -> {
            for (Strike strike : strikes) strike.left.accept(beat);
            latest = beat.count();
        });
        context.on(MobsUpdated.class, event -> mobs(event.mobs()));
        context.own(settings.onChange(BlazeDaggers.VENGEANCE, on -> {
            if (!on) clear();
        }));
    }

    private void mobs(List<Mob> mobs) {
        for (Mob mob : mobs) {
            if (!mob.boss() || !mob.ownedByPlayer()) continue;
            Line line = read(mob.lines());
            if (line == null) continue;
            seenAt = clock.millis();
            if (mob.id() != boss) {
                boss = mob.id();
                shield = null;
                fresh = false;
                clear();
            }
            if (line.immune) {
                shield = null;
                clear();
            } else shield(line);
            return;
        }
    }

    private void shield(Line line) {
        if (line.need != shield) {
            // A shield first seen half broken tells nothing about when its first hit was.
            fresh = shield != null || line.hits >= 8;
            shield = line.need;
            for (Strike strike : strikes) strike.switched |= strike.on != shield;
            update();
        }
        if (!fresh || line.hits >= 8) return;
        fresh = false;
        Dagger held = DaggerAdvice.held(values.get(SkyblockValues.HELD_ITEM).orElse(null));
        if (!settings.get(BlazeDaggers.VENGEANCE) || shield.line != DaggerLine.FIREDUST || held == null
                || held.line() != DaggerLine.FIREDUST || held.mode() != null && held.mode() != shield) return;
        var left = new TickCountdown();
        if (latest >= 0) left.accept(new ServerHeartbeat(latest, clock.millis()));
        left.start(DELAY, clock.millis());
        strikes.add(new Strike(shield, left));
        if (timer == null) timer = scheduler.every(2, this::update);
        update();
    }

    private void update() {
        long now = clock.millis();
        strikes.removeIf(strike -> strike.left.left(now) == 0);
        if (strikes.isEmpty() || now - seenAt > GONE_MILLIS) {
            clear();
            return;
        }
        Strike next = strikes.getFirst();
        seconds.set(next.left.left(now) / 20.0);
        ready.set(next.switched);
    }

    private void clear() {
        strikes.clear();
        if (timer == null) return;
        timer.close();
        timer = null;
        seconds.clear();
        ready.clear();
    }

    private Line read(List<String> tag) {
        Line found = null;
        for (String text : tag) {
            Line line = line(text);
            if (line != null && line.immune) return line;
            if (found == null) found = line;
        }
        return found;
    }

    private static Line line(String text) {
        if (BlazeDaggers.IMMUNE.compiled().matcher(text).find()) return new Line(true, null, 0);
        var match = BlazeDaggers.SHIELD.compiled().matcher(text);
        if (!match.find() || match.group("hits") == null || match.group("hits").length() > 9) return null;
        return new Line(false, Attunement.valueOf(match.group("attunement")), Long.parseLong(match.group("hits")));
    }

    static void rows(List<Element> rows, ValueReader values) {
        values.get(SECONDS).ifPresent(left -> {
            boolean on = values.get(READY).orElse(false);
            String time = String.format(Locale.ROOT, "%.1fs", left);
            rows.add(Ui.row("Vengeance", on ? "in " + time : "Break shield · " + time, on ? Tone.NEUTRAL : Tone.WARNING));
        });
    }
}
