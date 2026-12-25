package io.github.maltenn.skyblockultimate.api.render;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** First-person drawing only. The latest open handle owns both hands. */
@Experimental
public interface HeldItems {
    Handle show(View view);
    boolean available();

    /**
     * While any subscription is open, a hand does not dip when the server only updates the item in it
     * (lore, name, counters). Changing to another item still animates. Drawing only.
     */
    Subscription keepStill();

    @Experimental
    interface Handle extends Subscription {
        void set(View view);
    }

    /** Degrees around the middle of the item. Positive tips the top forward, swings it outward, rolls it outward. */
    @Experimental
    record Turn(float tip, float swing, float roll) {
        public static final Turn NONE = new Turn(0, 0, 0);

        public Turn {
            tip = View.limit(tip, -90, 90, 0);
            swing = View.limit(swing, -90, 90, 0);
            roll = View.limit(roll, -90, 90, 0);
        }
    }

    /** A size of its own for items whose lower-case name contains {@code name}. */
    @Experimental
    record ItemSize(String name, float percent) {
        public ItemSize {
            if (name.isBlank()) throw new IllegalArgumentException("No item name");
            percent = View.limit(percent, 20, 150, 100);
        }
    }

    /** Percentages for size and speed, hundredths of a view unit for offsets. */
    @Experimental
    record View(float size, float sideways, float height, float depth, float speed,
                boolean ability, boolean steady, Turn turn, List<ItemSize> items) {
        public View(float size, float sideways, float height, float depth, float speed,
                boolean ability, boolean steady) {
            this(size, sideways, height, depth, speed, ability, steady, Turn.NONE, List.of());
        }

        /** Percent for an item by its plain name: the first entry that fits, else {@link #size}. */
        public float size(String name) {
            String lower = name.toLowerCase(Locale.ROOT);
            for (var item : items) if (lower.contains(item.name)) return item.percent;
            return size;
        }

        public View {
            Objects.requireNonNull(turn);
            items = List.copyOf(items);
            size = limit(size, 60, 120, 100);
            sideways = limit(sideways, -20, 8, 0);
            height = limit(height, -5, 20, 0);
            depth = limit(depth, -20, 5, 0);
            speed = limit(speed, 50, 200, 100);
        }

        private static float limit(float value, int min, int max, int fallback) {
            return Float.isFinite(value) ? Math.clamp(value, min, max) : fallback;
        }

        public float progress(float elapsed, int duration) {
            if (!Float.isFinite(elapsed) || duration <= 0) return 0;
            return Math.clamp(elapsed * (speed / 100f) / duration, 0f, 1f);
        }
    }
}
