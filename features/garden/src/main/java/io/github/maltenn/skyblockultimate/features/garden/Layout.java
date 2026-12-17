package io.github.maltenn.skyblockultimate.features.garden;

record Layout(double blocksPerStep, boolean diagonal, float pitchLow, float pitchHigh) {
    Layout withSteps(double steps) {
        return steps == 0 ? this : new Layout(Math.max(.5, steps), diagonal, pitchLow, pitchHigh);
    }
}
