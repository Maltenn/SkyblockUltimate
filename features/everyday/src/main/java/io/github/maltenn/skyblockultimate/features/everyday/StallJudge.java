package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** A quiet socket alone says nothing about who stopped. Wait for post-gap progress. */
final class StallJudge {
    record Stall(String cause, long millis, long at) {}

    private static final class Gap {
        final ServerRate.Point before;
        final long baseline, ticksBefore;
        long end, length;
        boolean spike;

        Gap(ServerRate.Point before, long baseline, long ticksBefore) {
            this.before = before;
            this.baseline = baseline;
            this.ticksBefore = ticksBefore;
        }
    }

    private final ArrayDeque<Gap> pending = new ArrayDeque<>();
    private Gap active;
    private ServerRate.Point point;
    private Long joined;
    private long ticks, network, server, client;
    private boolean seen;
    private Stall last;

    List<Stall> accept(ConnectionSample s, long threshold, Long median) {
        long at = s.atMillis();
        if (joined == null || s.fresh()) {
            joined = at;
            seen = false;
            network = server = client = ticks = 0;
            point = null;
            last = null;
            active = null;
            pending.clear();
        }
        var results = new ArrayList<Stall>();
        ServerRate.Point next = s.gameTime() == null || s.gameTimeAtMillis() == null ? null
                : new ServerRate.Point(s.gameTime(), s.gameTimeAtMillis());
        if (next != null && point != null && next.discontinuity(point)) {
            point = null;
            pending.clear();
            active = null;
        }
        int count = s.serverTicks() == null ? 0 : s.serverTicks();
        seen |= count > 0;
        long gap = s.tickGapMillis() == null ? 0 : s.tickGapMillis();
        long age = s.sinceTickMillis() == null ? 0 : s.sinceTickMillis();
        boolean spike = median != null && s.pings().stream().anyMatch(p -> p >= Math.max(3 * median, median + 300));
        if (seen && !grace(at) && s.serverTicks() != null) {
            if (count > 0 && (active != null || gap >= threshold)) {
                if (active == null) active = new Gap(point, at - s.windowMillis(), ticks);
                active.length = Math.max(active.length, gap);
                active.end = at - age;
                pending.add(active);
                active = null;
            }
            if (age >= threshold) {
                if (active == null) active = new Gap(point, at - s.windowMillis(), ticks);
                active.length = age;
                active.spike |= spike;
            } else if (s.clientGapMillis() >= threshold && s.tickGapMillis() != null && gap < threshold) {
                results.add(new Stall("client", s.clientGapMillis(), at));
                client++;
            }
        }
        ticks += count;
        if (next != null) point = next;
        for (var it = pending.iterator(); it.hasNext();) {
            Gap g = it.next();
            g.spike |= spike;
            double progress;
            if (next != null && g.before != null && next.at() >= g.end + 1000 && next.at() <= g.end + 5000) {
                progress = 50.0 * (next.ticks() - g.before.ticks()) / (next.at() - g.before.at());
            } else if (at - g.end >= 5000 || g.before == null && at - g.end >= 1000) {
                progress = 50.0 * (ticks - g.ticksBefore) / (at - g.baseline);
            } else {
                continue;
            }
            String cause;
            if (progress <= .6) {
                server++;
                cause = "server";
            } else if (progress >= .8 || g.spike) {
                network++;
                cause = "network";
            } else {
                cause = "unclear";
            }
            results.add(new Stall(cause, g.length, at));
            it.remove();
        }
        if (!results.isEmpty()) last = results.getLast();
        return results;
    }

    boolean grace(long at) { return at - joined < 5000; }
    Long waiting() { return active == null ? null : active.length; }
    Stall last() { return last; }
    long network() { return network; }
    long server() { return server; }
    long client() { return client; }
}
