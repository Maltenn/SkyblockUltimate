package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.util.OptionalDouble;

record DianaGearMath(Double mf, Double tracking, Rarity tier) {
    OptionalDouble gain(Double oldM, Double oldT, Double newM, Double newT) {
        return gain(oldM, oldT, newM, newT, 0);
    }

    // Relative change for an uncapped drop. A known base probability also allows a capped comparison.
    OptionalDouble gain(Double oldM, Double oldT, Double newM, Double newT, double base) {
        if (tier == null || mf == null || tracking == null || oldM == null || oldT == null
                || newM == null || newT == null || base < 0) return OptionalDouble.empty();
        double m = mf + newM - oldM;
        double t = tracking + newT - oldT;
        if (m < 0 || t < 0 || mf < 0 || tracking < 0) return OptionalDouble.empty();
        double now = Math.min(DianaRateMath.MAGIC_FIND_CAP, mf);
        m = Math.min(DianaRateMath.MAGIC_FIND_CAP, m);
        double ratio = base == 0 ? (100 + m) / (100 + now)
                : Math.min(1, base * (1 + m / 100)) / Math.min(1, base * (1 + now / 100));
        double result = ratio * chance(t) / chance(tracking) - 1;
        return Double.isFinite(result) ? OptionalDouble.of(result) : OptionalDouble.empty();
    }

    private double chance(double t) {
        return DianaRateMath.calculate(tier, t, 0).rares().getOrDefault(RareKind.INQUISITOR, 0d);
    }
}
