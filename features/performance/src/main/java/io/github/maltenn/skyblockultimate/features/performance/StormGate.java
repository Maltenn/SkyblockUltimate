package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Stats;
import java.util.ArrayDeque;

/** Five seconds of client counter snapshots, with a one-second entry hold and configurable exit delay. */
final class StormGate {
    private record Sample(long at, Stats stats) {}
    record Result(long rate, long dropped, long blocks, Long share, boolean storm, boolean started,
            boolean ended, long seconds, long peak) {}

    private final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private Long highSince;
    private Long lowSince;
    private Long startedAt;
    private long peak;

    Result update(long now, Stats stats, boolean enabled, long threshold, long linger) {
        Sample last = samples.peekLast();
        if (last != null && (last.at() > now || decreased(last.stats(), stats))) {
            samples.clear();
            highSince = lowSince = startedAt = null;
            peak = 0;
        }
        while (!samples.isEmpty() && samples.getFirst().at() < now - 5000) samples.removeFirst();
        if (!samples.isEmpty() && samples.getLast().at() == now) samples.removeLast();
        samples.addLast(new Sample(now, stats));
        Sample first = samples.getFirst();
        long millis = now - first.at();
        long seen = stats.particlesSeen() - first.stats().particlesSeen();
        long dropped = stats.particlesDropped() - first.stats().particlesDropped();
        long blocks = stats.blockEffectsDropped() - first.stats().blockEffectsDropped();
        double rate = millis == 0 ? 0 : seen * 1000.0 / millis;
        boolean wasStorm = startedAt != null;
        if (enabled && rate >= threshold) {
            lowSince = null;
            if (highSince == null) highSince = now;
            if (!wasStorm && now - highSince >= 1000) {
                startedAt = now;
                peak = 0;
            }
        } else {
            highSince = null;
            if (lowSince == null) lowSince = now;
        }
        if (startedAt != null) peak = Math.max(peak, Math.round(rate));
        long seconds = startedAt == null ? 0 : (now - startedAt) / 1000;
        if (!enabled || (lowSince != null && now - lowSince >= linger * 1000)) startedAt = null;
        boolean storm = startedAt != null;
        return new Result(Math.round(rate), perSecond(dropped, millis), perSecond(blocks, millis),
                seen == 0 ? null : Math.round(dropped * 100.0 / seen), storm, !wasStorm && storm,
                wasStorm && !storm, seconds, peak);
    }

    private static long perSecond(long count, long millis) {
        return millis == 0 ? 0 : Math.round(count * 1000.0 / millis);
    }

    private static boolean decreased(Stats before, Stats after) {
        return after.particlesSeen() < before.particlesSeen() || after.particlesDropped() < before.particlesDropped()
                || after.blockEffectsDropped() < before.blockEffectsDropped();
    }
}
