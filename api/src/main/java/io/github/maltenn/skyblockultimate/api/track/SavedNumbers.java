package io.github.maltenn.skyblockultimate.api.track;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Optional;

/** Reads numbers kept as {@link Tracker} labels. Damaged text reads as absent, so one bad label never stops a feature. */
@Experimental
public final class SavedNumbers {
    private SavedNumbers() {}

    public static Optional<Long> whole(String text) {
        try {
            return Optional.of(Long.parseLong(text));
        } catch (NumberFormatException damaged) {
            return Optional.empty();
        }
    }

    public static Optional<Double> decimal(String text) {
        try {
            return Optional.of(Double.parseDouble(text)).filter(Double::isFinite);
        } catch (NumberFormatException damaged) {
            return Optional.empty();
        }
    }
}
