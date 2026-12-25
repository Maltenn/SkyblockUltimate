package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

final class BarnAlarm {
    record Alarm(String kind, String text) {}
    record Limits(long cap, long total, long seconds, long warn, boolean timeAlert,
            boolean nearAlert, boolean capAlert, boolean totalAlert, boolean despawnAlert) {}

    private long previous;
    private long cycles;
    private boolean timed;
    private boolean capped;
    private long noticeAt;
    private boolean crowded;
    private Instant warned;
    private Instant title;

    List<Alarm> check(BarnCycle cycle, Limits limits, boolean notice) {
        List<Alarm> alarms = new ArrayList<>();
        if (cycles != cycle.cycles()) {
            cycles = cycle.cycles();
            timed = false;
            warned = null;
        }
        long own = cycle.own();
        if (own < noticeAt) noticeAt = 0;
        if (notice) noticeAt = own;
        boolean fullOwn = own >= limits.cap() || noticeAt > 0;
        if (limits.capAlert() && !capped && fullOwn) {
            alarms.add(new Alarm("cap", "Creature limit reached"));
        }
        capped = fullOwn && limits.capAlert();
        if (limits.nearAlert() && own > previous && own == limits.cap() - 1 && !notice) {
            alarms.add(new Alarm("near_cap", "One creature below your limit"));
        }
        previous = own;
        boolean full = limits.total() > 0 && cycle.total() >= limits.total();
        if (limits.totalAlert() && full && !crowded) {
            alarms.add(new Alarm("total", cycle.total() + " sea creatures nearby"));
        }
        crowded = full && limits.totalAlert();
        if (limits.despawnAlert() && cycle.despawnIn().orElse(Long.MAX_VALUE) <= limits.warn()
                && !cycle.oldest().equals(warned)) {
            alarms.add(new Alarm("despawn", "Oldest creature may despawn soon"));
            warned = cycle.oldest();
        }
        if (limits.timeAlert() && !timed && own > 0 && cycle.since().orElse(-1) >= limits.seconds()) {
            alarms.add(new Alarm("time", "Kill your creatures · " + SkyblockCalendar.countdown(Duration.ofSeconds(limits.seconds()))));
            timed = true;
        }
        return alarms;
    }

    boolean allowTitle(Instant now) {
        if (title != null && now.isBefore(title.plusSeconds(2))) return false;
        title = now;
        return true;
    }
}
