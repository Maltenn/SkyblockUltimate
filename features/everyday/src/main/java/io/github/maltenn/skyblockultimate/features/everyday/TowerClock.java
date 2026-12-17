package io.github.maltenn.skyblockultimate.features.everyday;

/** Absolute deadlines allow a single step to cover an offline interval. */
final class TowerClock {
    static final long HOUR = 3_600_000L;
    int charges = -1;
    int max = 3;
    long nextChargeAt;
    long activeUntil;
    long rechargeMillis = 8 * HOUR;
    long wastedMillis;
    long wastedCharges;
    private long accountedAt;

    record Changes(boolean charge, boolean full, boolean expired) {}

    boolean known() {
        return charges >= 0;
    }

    void read(TowerPatterns.Reading reading, long now) {
        advance(now);
        if (reading.max() != null) max = reading.max();
        if (reading.charges() != null) charges = reading.charges();
        if (charges == max) nextChargeAt = 0;
        else if (reading.nextChargeSeconds() != null) nextChargeAt = now + reading.nextChargeSeconds() * 1000;
        if (reading.activeSeconds() != null) {
            activeUntil = reading.activeSeconds() == 0 ? 0 : now + reading.activeSeconds() * 1000;
        }
        accountedAt = now;
    }

    void activated(long now) {
        activated(now, 1);
    }

    void activated(long now, int hours) {
        advance(now);
        if (!known()) return;
        if (charges == max) nextChargeAt = now + rechargeMillis;
        charges = Math.max(0, charges - 1);
        activeUntil = now + hours * HOUR;
    }

    Changes expired(long now) {
        Changes changes = advance(now);
        if (activeUntil == 0) return changes;
        activeUntil = 0;
        return new Changes(changes.charge(), changes.full(), charges > 0);
    }

    Changes advance(long now) {
        int before = charges;
        long end = activeUntil;
        if (end <= now) activeUntil = 0;
        boolean expired = end > 0 && end <= now && charges > 0;
        boolean charge = false;
        while (known() && charges < max && nextChargeAt > 0 && nextChargeAt <= now) {
            if (nextChargeAt >= end) charge = true;
            if (nextChargeAt <= end && end <= now) expired = true;
            charges++;
            accountedAt = nextChargeAt;
            nextChargeAt = charges == max ? 0 : nextChargeAt + rechargeMillis;
        }
        if (charges == max && now > accountedAt) {
            wastedMillis += now - accountedAt;
            wastedCharges = wastedMillis / rechargeMillis;
            accountedAt = now;
        }
        return new Changes(charge, before < max && charges == max, expired);
    }

    String save() {
        return charges + "," + max + "," + nextChargeAt + "," + activeUntil + "," + rechargeMillis
                + "," + wastedMillis + "," + accountedAt;
    }

    static TowerClock load(String label) {
        TowerClock tower = new TowerClock();
        String[] fields = label.split(",");
        if (fields.length != 7) return tower;
        try {
            tower.charges = Integer.parseInt(fields[0]);
            tower.max = Integer.parseInt(fields[1]);
            tower.nextChargeAt = Long.parseLong(fields[2]);
            tower.activeUntil = Long.parseLong(fields[3]);
            tower.rechargeMillis = Long.parseLong(fields[4]);
            long waste = Long.parseLong(fields[5]);
            if (tower.max < 1 || tower.max > 999 || tower.charges < 0 || tower.charges > tower.max
                    || tower.rechargeMillis <= 0 || waste < 0) return new TowerClock();
            tower.accountedAt = Long.parseLong(fields[6]);
            tower.wastedMillis = waste;
            tower.wastedCharges = tower.wastedMillis / tower.rechargeMillis;
            return tower;
        } catch (NumberFormatException ignored) {
            return new TowerClock();
        }
    }
}
