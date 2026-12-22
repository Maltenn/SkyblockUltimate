package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.GeckoModifiers.*;

import io.github.maltenn.skyblockultimate.api.skyblock.ComboBar;
import java.util.Set;

final class GeckoFight {
    private static final int LIFE = 250;
    private ComboBar previous;
    private boolean warned;
    private int boss;
    private long lastHealth = -1, health = -1;
    private boolean second;
    long lastSeen;
    boolean participant;

    int combo() { return previous == null ? -1 : previous.multiplier(); }
    int filled() { return previous == null ? -1 : previous.filled(); }
    int percent() {
        return previous == null || previous.green() < 0 ? -1 : previous.green() * 100 / previous.squares();
    }

    int hits(Set<GeckoModifiers> mods, int seconds) {
        if (mods == null || previous == null) return -1;
        int target = 10;
        if (mods.contains(CULMINATION)) target--;
        if (mods.contains(TIME_SLICED) && seconds > 150) target--;
        // The server can report nine fills for an eight-hit target before rolling over.
        return Math.max(1, target - filled());
    }

    boolean bar(ComboBar bar, long threshold, long now) {
        lastSeen = now;
        participant |= bar.filled() > 0;
        int before = previous == null ? -1 : previous.green();
        previous = bar;
        if (bar.green() > before) warned = false;
        if (warned || bar.multiplier() < 2 || bar.green() <= 0
                || bar.green() > threshold || bar.green() >= before) return false;
        warned = true;
        return true;
    }

    boolean boss(int id, long hp, long now) {
        lastSeen = now;
        boolean revived = !second && lastHealth >= 0 && lastHealth <= LIFE / 10
                && (boss != id || hp >= LIFE / 2);
        second |= revived;
        boss = id;
        health = hp;
        if (hp >= 0) lastHealth = hp;
        return revived;
    }

    long maximum(Set<GeckoModifiers> mods) {
        return second || (mods != null && mods.contains(REVIVAL)) ? LIFE * 2 : LIFE;
    }

    long remaining(Set<GeckoModifiers> mods) {
        return health < 0 || second ? health : health + maximum(mods) - LIFE;
    }
}
