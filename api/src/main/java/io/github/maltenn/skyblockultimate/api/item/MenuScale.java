package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Changes only container and tooltip drawing size and maps mouse coordinates accordingly.
 * Never moves, clicks or sends anything.
 */
@Experimental
public interface MenuScale {
    /** Applies until closed. The most recently updated open handle wins. */
    Handle apply(Config config);

    /** Whether the layout, draw and mouse hooks are available. */
    default boolean menusAvailable() { return false; }

    /** Whether the tooltip hook is available. */
    default boolean tooltipsAvailable() { return false; }

    /** Last opened type, including player_inventory, empty for an unknown container. */
    default Optional<String> lastMenuType() { return Optional.empty(); }

    /** Owned scaling request. */
    @Experimental
    interface Handle extends Subscription {
        /** Replaces this request while open. */
        void set(Config config);
    }

    /**
     * Relative factors in twentieths, bounded to 0.5 through 2.
     * @param menu default container size
     * @param perMenu type-specific sizes
     * @param tooltip independent tooltip size
     * @param tooltipEverywhere include non-container screens
     * @param fit shrink tall tooltips
     * @param fitMin lower limit for shrinking, at most one
     * @param wholePixels snap to integral pixel scales before fitting
     */
    @Experimental
    record Config(double menu, Map<String, Double> perMenu, double tooltip, boolean tooltipEverywhere,
                  boolean fit, double fitMin, boolean wholePixels) {
        /** Vanilla sizes. */
        public static final Config NONE = new Config(1, Map.of(), 1, false, false, 1, false);

        /** Normalizes factors and takes an immutable snapshot of the overrides. */
        public Config {
            menu = factor(menu);
            tooltip = factor(tooltip);
            fitMin = Math.min(1, factor(fitMin));
            var copy = new HashMap<String, Double>();
            perMenu.forEach((k, v) -> copy.put(k.toLowerCase(Locale.ROOT), factor(v)));
            perMenu = Map.copyOf(copy);
        }

        /** Normalizes a setting, rejecting NaN. */
        public static double factor(double value) {
            if (Double.isNaN(value)) throw new IllegalArgumentException("NaN scale");
            return Math.round(Math.clamp(value, 0.5, 2) * 20) / 20.0;
        }
    }
}
