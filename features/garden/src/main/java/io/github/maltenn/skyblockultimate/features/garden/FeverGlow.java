package io.github.maltenn.skyblockultimate.features.garden;

final class FeverGlow {
    private FeverGlow() {}

    static int percent(long secondsLeft, int strength) {
        return (Math.clamp(secondsLeft, 0, 10) * strength + 5) / 10;
    }
}
