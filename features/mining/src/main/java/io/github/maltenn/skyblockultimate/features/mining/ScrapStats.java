package io.github.maltenn.skyblockultimate.features.mining;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;

final class ScrapStats {
    private ScrapStats() {}

    static OptionalDouble perHour(double scraps, double shaftSeconds) {
        return shaftSeconds < 60 ? OptionalDouble.empty() : OptionalDouble.of(scraps * 3600 / shaftSeconds);
    }

    static OptionalLong average(double sum, double count) {
        return count > 0 ? OptionalLong.of(Math.round(sum / count)) : OptionalLong.empty();
    }

    static OptionalLong best(Optional<String> label) {
        try {
            long seconds = Long.parseLong(label.orElse("-1"));
            return seconds < 0 ? OptionalLong.empty() : OptionalLong.of(seconds);
        } catch (NumberFormatException ignored) {
            return OptionalLong.empty();
        }
    }

    static OptionalDouble shareWithScrap(double withScrap, double shafts) {
        return shafts > 0 ? OptionalDouble.of(100 * withScrap / shafts) : OptionalDouble.empty();
    }
}
