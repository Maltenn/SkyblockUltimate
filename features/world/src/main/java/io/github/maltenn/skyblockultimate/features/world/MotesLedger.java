package io.github.maltenn.skyblockultimate.features.world;

/** One visit, in milliseconds. Pair sidebar and tab changes in either packet order. */
final class MotesLedger {
    private final long start;
    private double balance = Double.NaN;
    private long missingSince = -1;
    private double lifetime = Double.NaN;
    private long lastTab;
    private double pendingGain;
    private double pendingBalance;
    private boolean balanceFirst;
    private long balanceAt;
    private boolean saleAtBalance;
    private boolean open;
    private long soldUntil = -1;
    private double pendingOrbs;
    private long orbUntil;
    private double recentOther;
    private long gainAt;
    private double earned;
    private double spent;
    private double orbs;
    private double sold;

    MotesLedger(long now) {
        start = now;
    }

    void missing(long now) {
        if (missingSince < 0) missingSince = now;
    }

    void tick(long now) {
        if (missingSince >= 0 && now - missingSince > 30_000) {
            balance = Double.NaN;
            pendingOrbs = recentOther = 0;
            missingSince = -1;
            forgetTab();
        }
        // A purchase alone need not change lifetime. Don't pair it with a later unrelated gain.
        if (balanceFirst && pendingBalance == 0 && now - balanceAt > 1000) balanceFirst = false;
        if (Double.isFinite(lifetime) && now - lastTab > 10_000) {
            if (balanceFirst && pendingBalance > 0) gain(pendingBalance, balanceAt, saleAtBalance);
            forgetTab();
        }
    }

    private void forgetTab() {
        lifetime = Double.NaN;
        pendingGain = pendingBalance = 0;
        balanceFirst = false;
    }

    void balance(double motes, long now) {
        tick(now);
        if (!Double.isFinite(motes) || motes < 0) {
            missing(now);
            return;
        }
        missingSince = -1;
        double change = motes - balance;
        balance = motes;
        if (!Double.isFinite(change)) {
            pendingOrbs = 0;
            return;
        }
        if (!Double.isFinite(lifetime)) {
            if (change > 0) gain(change, now, selling(now));
            else spent -= change;
        } else if (pendingGain > 0) {
            spent += Math.max(0, pendingGain - change);
            pendingGain = 0;
        } else if (change != 0) {
            // A drop is already certain spending. A later tab increase may reveal more.
            spent += Math.max(0, -change);
            pendingBalance += Math.max(0, change);
            balanceFirst = true;
            balanceAt = now;
            saleAtBalance = selling(now);
        }
    }

    void lifetime(double total, long now) {
        tick(now);
        if (!Double.isFinite(total) || total < 0) return;
        if (total < lifetime) forgetTab();
        double delta = total - lifetime;
        lifetime = total;
        lastTab = now;
        if (!Double.isFinite(balance) || !(delta > 0)) return;
        gain(delta, balanceFirst ? balanceAt : now, balanceFirst ? saleAtBalance : selling(now));
        if (balanceFirst) {
            spent += Math.max(0, delta - pendingBalance);
            balanceFirst = false;
            pendingBalance = 0;
        } else {
            pendingGain += delta;
        }
    }

    void grubberOpen(boolean visible, long now) {
        if (open && !visible) soldUntil = now + 3000;
        open = visible;
    }

    boolean grubberOpen() {
        return open;
    }

    void orb(double amount, long now) {
        if (!Double.isFinite(amount) || amount <= 0 || !Double.isFinite(balance)) return;
        if (recentOther > 0 && now - gainAt <= 1000) {
            double matched = Math.min(amount, recentOther);
            orbs += matched;
            recentOther -= matched;
        } else {
            pendingOrbs = (now <= orbUntil ? pendingOrbs : 0) + amount;
            orbUntil = now + 3000;
        }
    }

    private boolean selling(long now) {
        return open || now <= soldUntil;
    }

    private void gain(double amount, long now, boolean sale) {
        earned += amount;
        double pickup = now <= orbUntil ? Math.min(pendingOrbs, amount) : 0;
        pendingOrbs = 0;
        orbs += pickup;
        gainAt = now;
        recentOther = amount - pickup;
        if (sale) {
            sold += recentOther;
            recentOther = 0;
        }
    }

    boolean hasBalance() { return Double.isFinite(balance); }
    double earned() { return earned; }
    double spent() { return spent; }
    double orbs() { return orbs; }
    double sold() { return sold; }
    double other() { return Math.max(0, earned - orbs - sold); }
    long elapsed(long now) { return Math.max(0, now - start); }

    long perHour(long now) {
        long duration = elapsed(now);
        return duration < 60_000 ? 0 : Math.round(earned * 3_600_000 / duration);
    }
}
