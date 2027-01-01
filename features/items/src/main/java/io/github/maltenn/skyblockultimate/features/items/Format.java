package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.EstimateFormat;

final class Format {
    private Format() {}

    static String shortNumber(double value) { return EstimateFormat.shortNumber(value); }
    static String coins(double value) { return EstimateFormat.coins(value); }
    static String roman(int value) { return EstimateFormat.roman(value); }
}
