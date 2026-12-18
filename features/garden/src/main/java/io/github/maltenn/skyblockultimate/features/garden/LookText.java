package io.github.maltenn.skyblockultimate.features.garden;

import java.math.BigDecimal;
import java.math.RoundingMode;

final class LookText {
    private LookText() {}

    static String angle(float value, int decimals, boolean yaw) {
        int scale = Math.clamp(decimals, 0, 4);
        BigDecimal rounded = new BigDecimal(Float.toString(value)).setScale(scale, RoundingMode.HALF_UP);
        if (yaw && rounded.compareTo(BigDecimal.valueOf(180)) >= 0) {
            rounded = rounded.subtract(BigDecimal.valueOf(360));
        }
        return (rounded.signum() == 0 ? BigDecimal.ZERO.setScale(scale) : rounded).toPlainString();
    }

    /** Vanilla yaw starts south (+Z), with west at 90, east at -90 and north at +/-180. */
    static String facing(float yaw) {
        return switch (Math.floorMod(Math.round(yaw / 90f), 4)) {
            case 0 -> "south";
            case 1 -> "west";
            case 2 -> "north";
            default -> "east";
        };
    }

    static float axisOffset(float yaw) {
        return AngleModel.relative(yaw);
    }

    static boolean place(String island, boolean outsideGarden) {
        return "garden".equals(island) || outsideGarden;
    }
}
