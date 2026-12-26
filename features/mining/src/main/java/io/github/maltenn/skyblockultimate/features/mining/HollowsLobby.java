package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.Map;

/** The F3 day comes from the dimension clock. Only use wall time to bound visit memory. */
@RegisterFeature(id = "mining.hollows_lobby", islands = {MiningTab.CRYSTAL_HOLLOWS})
public final class HollowsLobby implements Feature {
    public static final Setting<Boolean> WARN = Setting.toggle("mining.hollows_lobby.warn", true);
    static final ValueKey<Long> DAY = ValueKey.of("mining.hollows_day", Long.class);
    static final ValueKey<Long> CLOSES = ValueKey.of("mining.hollows_closes_minutes", Long.class);
    static final Id OLD = Id.of("mining.hollows_lobby_old");
    private static final long TICKS = 24_000, MINUTE = 1_200, LOCK = 19, END = 35;
    private static final AcrossWarps<Map<String, Visit>> VISITS = new AcrossWarps<>(HashMap::new);

    private static final class Visit {
        final long firstSeen;
        long lastDay;
        boolean old, warned;

        Visit(long now) {
            firstSeen = now;
        }
    }

    private String current = "";

    @Override
    public void activate(FeatureContext context) {
        var values = context.service(Values.class);
        var alerts = context.service(Alerts.class);
        var settings = context.service(Settings.class);
        var triggers = context.service(Triggers.class);
        var clock = context.service(InstantSource.class);
        var visits = VISITS.of(values);
        var day = context.own(values.publish(DAY));
        var closes = context.own(values.publish(CLOSES));
        current = "";
        context.own(values.observe(SkyblockValues.SERVER, ignored -> {
            current = "";
            day.clear();
            closes.clear();
        }));
        context.on(ConnectionSample.class, sample -> {
            Long ticks = sample.defaultClockTicks();
            if (ticks == null || ticks < 0 || ticks / TICKS > 60
                    || !MiningTab.CRYSTAL_HOLLOWS.equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")))) {
                day.clear();
                closes.clear();
                return;
            }
            long age = ticks / TICKS;
            long left = Math.max(0, Math.ceilDiv(END * TICKS - ticks, MINUTE));
            day.set(age);
            closes.set(left);
            String server = values.get(SkyblockValues.SERVER).orElse("");
            if (server.isBlank()) return;
            boolean arrival = !current.equals(server);
            if (arrival) {
                current = server;
                long now = clock.millis();
                visits.values().removeIf(v -> now - v.firstSeen > HollowsBook.LIFETIME);
                // A correction during a visit can cross midnight. Only consider reuse on a return.
                Visit previous = visits.get(server);
                if (previous == null || age < previous.lastDay) visits.put(server, new Visit(now));
            }
            Visit visit = visits.get(server);
            visit.lastDay = age;
            if (age < LOCK || left == 0) return;
            boolean firstOld = !visit.old;
            visit.old = true;
            if (firstOld) triggers.fire(OLD, Map.of("day", age));
            boolean lastTen = left <= 10 && !visit.warned;
            if (lastTen) visit.warned = true;
            // Coming back in the last ten minutes says so too, unless that line was already shown.
            if ((arrival && firstOld || lastTen) && settings.get(WARN)) {
                alerts.line("Old lobby: closes in ~" + HollowsPass.time(left) + " at the latest", 5);
            }
        });
    }

    static String status(long day, long minutes) {
        if (day < LOCK) {
            long untilLock = minutes - (END - LOCK) * TICKS / MINUTE;
            return untilLock <= 20 ? "Locks in ~" + untilLock + "m" : "";
        }
        return minutes == 0 ? "Closing" : "Locked · ~" + HollowsPass.time(minutes) + " max";
    }
}
