package io.github.maltenn.skyblockultimate.features.everyday;

/** Absolute times in milliseconds. An observed off state has deadline zero. */
final class BeaconClock {
    long endsAt;
    String stat;
    Integer tier;
    long readAt = -1;
    Long warnedFor;
    Long expiredFor;
    long lowSeconds = 6 * 3600;

    boolean known() {
        return readAt >= 0;
    }

    void read(BeaconPatterns.Reading reading, long now) {
        long end = reading.off() || reading.secondsLeft() == 0 ? 0 : now + reading.secondsLeft() * 1000;
        if (end == 0 && expiredFor != null) {
            // A later explicit "off" confirms the expiry already announced.
            expiredFor = 0L;
            warnedFor = null;
        } else if (!known() || (end == 0) != (endsAt == 0) || Math.abs(end - endsAt) > 90_000) {
            expiredFor = null;
            warnedFor = null;
        } else {
            if (warnedFor != null) warnedFor = end;
            if (expiredFor != null) expiredFor = end;
        }
        endsAt = end;
        readAt = now;
        if (reading.stat() != null) stat = reading.stat();
        if (reading.tier() != null) tier = reading.tier();
    }

    long secondsLeft(long now) {
        return endsAt <= now ? 0 : 1 + (endsAt - now - 1) / 1000;
    }

    String state(long now) {
        long left = secondsLeft(now);
        return left == 0 ? "empty" : left <= lowSeconds ? "low" : "active";
    }

    String save() {
        return endsAt + "," + readAt + "," + field(warnedFor) + "," + field(expiredFor)
                + "," + field(tier) + "," + (stat == null ? "" : stat);
    }

    private static String field(Number number) {
        return number == null ? "" : number.toString();
    }

    static BeaconClock load(String label) {
        String[] fields = label.split(",", 6);
        if (fields.length != 6) return new BeaconClock();
        BeaconClock clock = new BeaconClock();
        try {
            clock.endsAt = Long.parseLong(fields[0]);
            clock.readAt = Long.parseLong(fields[1]);
            if (!fields[2].isEmpty()) clock.warnedFor = Long.valueOf(fields[2]);
            if (!fields[3].isEmpty()) clock.expiredFor = Long.valueOf(fields[3]);
            if (!fields[4].isEmpty()) clock.tier = Integer.valueOf(fields[4]);
            if (!fields[5].isEmpty()) clock.stat = fields[5];
            if (clock.readAt < 0 || clock.endsAt < 0 || (clock.endsAt != 0 && clock.endsAt < clock.readAt)
                    || (clock.warnedFor != null && (clock.endsAt == 0 || clock.warnedFor != clock.endsAt))
                    || (clock.expiredFor != null && clock.expiredFor != clock.endsAt)
                    || (clock.tier != null && (clock.tier < 1 || clock.tier > 5))
                    || (clock.stat != null && clock.stat.isBlank())) return new BeaconClock();
            return clock;
        } catch (NumberFormatException ignored) {
            return new BeaconClock();
        }
    }
}
