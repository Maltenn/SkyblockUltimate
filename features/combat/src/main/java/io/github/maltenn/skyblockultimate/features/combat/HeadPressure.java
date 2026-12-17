package io.github.maltenn.skyblockultimate.features.combat;

import java.util.OptionalInt;
import java.util.OptionalLong;

final class HeadPressure {
    private HeadPressure() {}

    static OptionalInt tier(String boss) {
        if (boss == null) return OptionalInt.empty();
        String name = boss.strip();
        if (name.equalsIgnoreCase("Voidgloom Seraph III")) return OptionalInt.of(3);
        if (name.equalsIgnoreCase("Voidgloom Seraph IV")) return OptionalInt.of(4);
        return OptionalInt.empty();
    }

    static OptionalLong dps(int tier, int heads) {
        if (tier != 3 && tier != 4) return OptionalLong.empty();
        if (heads <= 0) return OptionalLong.of(0);
        long total = (tier == 3 ? 800L : 2000L) * heads;
        int shift = Math.min(62, heads - 1);
        return OptionalLong.of(total > (Long.MAX_VALUE >> shift) ? Long.MAX_VALUE : total << shift);
    }

    static double percent(long dps, long maxHealth) {
        return maxHealth > 0 ? 100.0 * dps / maxHealth : 0;
    }
}
