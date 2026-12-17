package io.github.maltenn.skyblockultimate.features.garden;

import java.util.OptionalInt;

final class SpeedModel {
    // One instant break per client tick, and vanilla walking distance per second at Speed 100.
    static final double CAP_BPS = 20.0;
    static final double WALK_AT_100 = 4.317;

    private SpeedModel() {}

    static int speedFor(double blocksPerStep) {
        return Math.clamp((long) Math.ceil(100 * CAP_BPS / (WALK_AT_100 * blocksPerStep)), 1, 500);
    }

    static double blocksPerSecond(int speed) {
        return WALK_AT_100 * speed / 100;
    }

    static OptionalInt tuned(int speed, double runBps, long runSeconds) {
        if (runSeconds < 20 || !(runBps >= 10 && runBps < 19.5)) return OptionalInt.empty();
        return OptionalInt.of(Math.clamp(Math.round(speed * CAP_BPS / runBps), 1, 500));
    }

    static Layout defaultLayout(String crop) {
        return switch (crop) {
            case "Wheat", "Carrot", "Potato", "Nether Wart" -> new Layout(5, false, 0, 6);
            case "Melon", "Pumpkin" -> new Layout(3, false, -60, -50);
            case "Cocoa Beans" -> new Layout(3, false, -50, -40);
            case "Sugar Cane", "Sunflower", "Moonflower", "Wild Rose" -> new Layout(Math.sqrt(2), true, -5, 5);
            case "Mushroom" -> new Layout(2, false, -5, 5);
            case "Cactus" -> new Layout(1, false, -5, 5);
            default -> throw new IllegalArgumentException(crop);
        };
    }
}
